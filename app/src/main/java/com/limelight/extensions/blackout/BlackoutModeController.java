package com.limelight.extensions.blackout;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;

import com.limelight.LimeLog;

/**
 * EXTENSION DEVELOPMENT [EXT-BLACKOUT-MODE] [ADDED]
 *
 * <p>Blackout ("blind control") mode: the streamed video is hidden behind a dedicated black
 * {@link SurfaceView} while the custom virtual key/joystick layouts stay visible on top of it,
 * so the phone becomes a plain controller pad whose keys can always be seen.</p>
 *
 * <p>Why a SurfaceView instead of a plain black View: the streamed picture is rendered by
 * separate SurfaceView surfaces placed behind the window. A plain opaque View painted over
 * them makes the window opaque there; on some devices/compositors that makes the window layer
 * cover the video surface and the video freezes on its last frame instead of turning black.
 * The black layer is therefore a media-overlay SurfaceView ({@code setZOrderMediaOverlay(true)}
 * puts its surface above the video surfaces but still behind the window), painted solid black
 * through its SurfaceHolder. The window then keeps its normal transparent punch-hole where the
 * video/black SurfaceViews sit, while the control views (drawn after the black SurfaceView)
 * remain visible in the window layer above it. Video decoding/rendering is never paused; it
 * simply keeps running behind the black surface, so leaving blackout or peeking is instant.</p>
 *
 * <p>Hidden touch gestures while blackout mode is active (they only engage when the gesture
 * starts on empty black space, outside any virtual key/joystick, so multi-finger control
 * play such as stick + two buttons never triggers them):</p>
 * <ul>
 *   <li><b>Three-finger tap</b>: video peek. The black SurfaceView is made invisible for a few
 *   seconds so the live streamed picture can be checked, then it is shown (and repainted
 *   black) again with the keys still visible.</li>
 *   <li><b>Three-finger long press</b> (1.2 s): leave blackout mode.</li>
 * </ul>
 *
 * <p>Once the third finger lands on empty space, every event of that gesture is swallowed and
 * in-flight touches on the controls underneath are cancelled, so the exit/peek gesture cannot
 * leave keys or sticks stuck down. Physical Back / Escape also leaves blackout mode through
 * the host activity. The gesture decisions live in {@link BlackoutGestureStateMachine} and
 * the layer placement in {@link BlackoutLayerPlacement}, both pure classes covered by unit
 * tests; this class is only the Android glue (views, timers, vibration).</p>
 */
public final class BlackoutModeController {
    /** Host callbacks supplied by the Game activity. */
    public interface Host {
        /** @return true when the pointer of this event lands on a custom control view. */
        boolean isControlHitAt(MotionEvent ev, int pointerIndex);

        /** @return true for content children that must stay visible above the black layer. */
        boolean isControlLayer(View child);
    }

    private static final long PEEK_DURATION_MS = 3000L;
    private static final long HIT_FEEDBACK_MS = 15L;

    private final Activity activity;
    private final Host host;
    private final Runnable exitRequester;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final BlackoutGestureStateMachine gestureMachine;

    private final Runnable holdExitRunnable = new Runnable() {
        @Override
        public void run() {
            if (!gestureMachine.onHoldTimerFired()) {
                return;
            }
            LimeLog.info("Blackout mode: exit gesture completed");
            if (exitRequester != null) {
                exitRequester.run();
            }
            else {
                exit();
            }
        }
    };

    private final Runnable endPeekRunnable = new Runnable() {
        @Override
        public void run() {
            endPeek();
        }
    };

    private SurfaceView blackSurfaceView;
    private Vibrator vibrator;
    private boolean peekActive;

    private final SurfaceHolder.Callback blackSurfaceCallback = new SurfaceHolder.Callback() {
        @Override
        public void surfaceCreated(SurfaceHolder holder) {
            drawBlackSurface(holder);
        }

        @Override
        public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            drawBlackSurface(holder);
        }

        @Override
        public void surfaceDestroyed(SurfaceHolder holder) {
        }
    };

    public BlackoutModeController(Activity activity, Host host, Runnable exitRequester) {
        this.activity = activity;
        this.host = host;
        this.exitRequester = exitRequester;
        this.gestureMachine = new BlackoutGestureStateMachine(
                new BlackoutGestureStateMachine.Listener() {
                    @Override
                    public void onScheduleHoldTimer() {
                        handler.removeCallbacks(holdExitRunnable);
                        handler.postDelayed(holdExitRunnable,
                                BlackoutGestureStateMachine.EXIT_HOLD_MS);
                    }

                    @Override
                    public void onCancelHoldTimer() {
                        handler.removeCallbacks(holdExitRunnable);
                    }

                    @Override
                    public void onPeekRequested() {
                        startPeek();
                    }
                });
    }

    public boolean isActive() {
        return gestureMachine.isActive();
    }

    public void enter() {
        if (isActive() || activity.isFinishing()) {
            return;
        }
        View content = activity.findViewById(android.R.id.content);
        if (!(content instanceof ViewGroup)) {
            return;
        }
        ViewGroup contentGroup = (ViewGroup) content;

        if (blackSurfaceView == null) {
            blackSurfaceView = new SurfaceView(activity);
            // Media-overlay surfaces sit above the video SurfaceViews but still behind the
            // window; the window keeps its normal transparent hole and only the control views
            // drawn after this sibling stay visible above the black surface.
            blackSurfaceView.setZOrderMediaOverlay(true);
            blackSurfaceView.setFocusable(false);
            blackSurfaceView.setFocusableInTouchMode(false);
            blackSurfaceView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            blackSurfaceView.getHolder().addCallback(blackSurfaceCallback);
        }
        if (blackSurfaceView.getParent() instanceof ViewGroup) {
            ((ViewGroup) blackSurfaceView.getParent()).removeView(blackSurfaceView);
        }
        // Insert directly before the lowest control layer so the black SurfaceView's window
        // punch-hole is cleared before the controls draw, keeping the keys visible on top.
        int insertIndex = findBlackLayerInsertIndex(contentGroup);
        contentGroup.addView(blackSurfaceView, insertIndex, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        blackSurfaceView.setVisibility(View.VISIBLE);

        gestureMachine.setActive(true);
        peekActive = false;
        handler.removeCallbacks(endPeekRunnable);
        LimeLog.info("Blackout mode: entered");
    }

    public void exit() {
        handler.removeCallbacks(endPeekRunnable);
        boolean wasActive = isActive();
        // Keep any in-flight hijacked/swallowed gesture swallowing until fingers lift.
        gestureMachine.setActive(false);
        peekActive = false;
        if (blackSurfaceView != null) {
            // Removing the SurfaceView destroys its surface; the video SurfaceView never
            // noticed blackout, so the live picture is visible again immediately.
            blackSurfaceView.setVisibility(View.INVISIBLE);
            if (blackSurfaceView.getParent() instanceof ViewGroup) {
                ((ViewGroup) blackSurfaceView.getParent()).removeView(blackSurfaceView);
            }
        }
        if (wasActive) {
            LimeLog.info("Blackout mode: exited");
        }
    }

    public void destroy() {
        handler.removeCallbacksAndMessages(null);
        gestureMachine.reset();
        exit();
        if (blackSurfaceView != null) {
            blackSurfaceView.getHolder().removeCallback(blackSurfaceCallback);
        }
        blackSurfaceView = null;
        vibrator = null;
    }

    private void drawBlackSurface(SurfaceHolder holder) {
        Canvas canvas = null;
        try {
            canvas = holder.lockCanvas();
            if (canvas != null) {
                canvas.drawColor(Color.BLACK);
            }
        }
        catch (RuntimeException e) {
            LimeLog.warning("Blackout mode: failed to lock black surface canvas: "
                    + e.getMessage());
        }
        finally {
            if (canvas != null) {
                try {
                    holder.unlockCanvasAndPost(canvas);
                }
                catch (RuntimeException e) {
                    LimeLog.warning("Blackout mode: failed to post black surface frame: "
                            + e.getMessage());
                }
            }
        }
    }

    /**
     * Feeds a touch event from the host activity before it is dispatched to the view hierarchy.
     *
     * @return true if the event belongs to the blackout peek/exit gesture and must be swallowed.
     */
    public boolean shouldSwallowTouchEvent(MotionEvent ev) {
        final int action = ev.getActionMasked();
        final int pointerCount = ev.getPointerCount();
        boolean startedOnControl = false;
        if (action == MotionEvent.ACTION_DOWN) {
            startedOnControl = host != null && host.isControlHitAt(ev, 0);
        }
        boolean anyPointerOnControl = false;
        if (gestureMachine.isActive() && !gestureMachine.isHijacked()
                && !gestureMachine.isSwallowUntilUp()
                && !gestureMachine.isGestureStartedOnControl()
                && action != MotionEvent.ACTION_DOWN
                && pointerCount >= BlackoutGestureStateMachine.EXIT_MIN_FINGERS) {
            anyPointerOnControl = anyPointerOnControl(ev);
        }
        boolean wasHijacked = gestureMachine.isHijacked();
        boolean swallow = gestureMachine.onTouchEvent(action, pointerCount, ev.getEventTime(),
                startedOnControl, anyPointerOnControl);
        if (!wasHijacked && gestureMachine.isHijacked()) {
            // The third finger landed on empty space: cancel whatever the earlier fingers
            // touched so no control stays pressed while the gesture is swallowed.
            cancelUnderlyingTouches(ev);
        }
        return swallow;
    }

    /** Light vibration confirming that a blind tap landed on a virtual key or joystick. */
    public void performHitFeedback() {
        if (!isActive()) {
            return;
        }
        try {
            if (vibrator == null) {
                vibrator = (Vibrator) activity.getSystemService(Context.VIBRATOR_SERVICE);
            }
            if (vibrator == null || !vibrator.hasVibrator()) {
                return;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(HIT_FEEDBACK_MS,
                        VibrationEffect.DEFAULT_AMPLITUDE));
            }
            else {
                vibrateLegacy(HIT_FEEDBACK_MS);
            }
        }
        catch (RuntimeException e) {
            LimeLog.warning("Blackout mode: hit feedback failed: " + e.getMessage());
        }
    }

    @SuppressWarnings("deprecation")
    private void vibrateLegacy(long durationMs) {
        vibrator.vibrate(durationMs);
    }

    private boolean anyPointerOnControl(MotionEvent ev) {
        if (host == null) {
            return false;
        }
        for (int i = 0; i < ev.getPointerCount(); i++) {
            if (host.isControlHitAt(ev, i)) {
                return true;
            }
        }
        return false;
    }

    private int findBlackLayerInsertIndex(ViewGroup contentGroup) {
        if (host == null) {
            return contentGroup.getChildCount();
        }
        int childCount = contentGroup.getChildCount();
        boolean[] isControlLayer = new boolean[childCount];
        for (int i = 0; i < childCount; i++) {
            View child = contentGroup.getChildAt(i);
            isControlLayer[i] = child != blackSurfaceView && host.isControlLayer(child);
        }
        return BlackoutLayerPlacement.findInsertIndex(isControlLayer);
    }

    private void startPeek() {
        if (!isActive()) {
            return;
        }
        if (peekActive) {
            // Another three-finger tap while peeking extends the peek window.
            handler.removeCallbacks(endPeekRunnable);
            handler.postDelayed(endPeekRunnable, PEEK_DURATION_MS);
            return;
        }
        peekActive = true;
        if (blackSurfaceView != null) {
            // Hiding the black SurfaceView exposes the still-running video surface below.
            blackSurfaceView.setVisibility(View.INVISIBLE);
        }
        handler.postDelayed(endPeekRunnable, PEEK_DURATION_MS);
        LimeLog.info("Blackout mode: video peek shown");
    }

    private void endPeek() {
        handler.removeCallbacks(endPeekRunnable);
        if (!peekActive) {
            return;
        }
        peekActive = false;
        if (!isActive()) {
            return;
        }
        if (blackSurfaceView != null) {
            // Showing it recreates the surface; surfaceCreated redraws it solid black.
            blackSurfaceView.setVisibility(View.VISIBLE);
        }
        LimeLog.info("Blackout mode: video peek hidden");
    }

    private void cancelUnderlyingTouches(MotionEvent ev) {
        Window window = activity.getWindow();
        if (window == null) {
            return;
        }
        MotionEvent cancel = MotionEvent.obtain(ev);
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        try {
            window.getDecorView().dispatchTouchEvent(cancel);
        }
        catch (RuntimeException e) {
            LimeLog.warning("Blackout mode: failed to cancel underlying touches: " + e.getMessage());
        }
        finally {
            cancel.recycle();
        }
    }
}
