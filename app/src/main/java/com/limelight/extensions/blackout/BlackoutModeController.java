package com.limelight.extensions.blackout;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;

import com.limelight.LimeLog;

/**
 * EXTENSION DEVELOPMENT [EXT-BLACKOUT-MODE] [ADDED]
 *
 * <p>Blackout ("blind control") mode: the streamed video is hidden behind a full-screen opaque
 * black layer while the custom virtual key/joystick layouts stay visible on top of it, so the
 * phone becomes a plain controller pad whose keys can always be seen. The black layer is
 * inserted into the activity content view directly above the video/punch-hole layers
 * (SurfaceView punches a hole in everything drawn before it, so the layer must come after the
 * video views) and directly below the control layers (virtual key/joystick elements and the
 * full-keyboard view), which therefore stay drawn and interactive above the black frame.</p>
 *
 * <p>Hidden touch gestures while blackout mode is active (they only engage when the gesture
 * starts on empty black space, outside any virtual key/joystick, so multi-finger control
 * play such as stick + two buttons never triggers them):</p>
 * <ul>
 *   <li><b>Three-finger tap</b>: video peek. The black layer is hidden for a few seconds so
 *   the live streamed picture can be checked, then the screen returns to black with the keys
 *   still visible.</li>
 *   <li><b>Three-finger long press</b> (1.2 s): leave blackout mode.</li>
 * </ul>
 *
 * <p>Once the third finger lands on empty space, every event of that gesture is swallowed and
 * in-flight touches on the controls underneath are cancelled, so the exit/peek gesture cannot
 * leave keys or sticks stuck down. Physical Back / Escape also leaves blackout mode through
 * the host activity.</p>
 */
public final class BlackoutModeController {
    /** Host callbacks supplied by the Game activity. */
    public interface Host {
        /** @return true when the pointer of this event lands on a custom control view. */
        boolean isControlHitAt(MotionEvent ev, int pointerIndex);

        /** @return true for content children that must stay visible above the black layer. */
        boolean isControlLayer(View child);
    }

    private static final long EXIT_HOLD_MS = 1200L;
    private static final long PEEK_TAP_MAX_MS = 500L;
    private static final long PEEK_DURATION_MS = 3000L;
    private static final int EXIT_MIN_FINGERS = 3;
    private static final long HIT_FEEDBACK_MS = 15L;

    private final Activity activity;
    private final Host host;
    private final Runnable exitRequester;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable holdExitRunnable = new Runnable() {
        @Override
        public void run() {
            holdTimerScheduled = false;
            if (!active || !gestureHijacked) {
                return;
            }
            LimeLog.info("Blackout mode: exit gesture completed");
            gestureHijacked = false;
            swallowUntilUp = true;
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

    private View overlayView;
    private Vibrator vibrator;
    private boolean active;
    private boolean gestureHijacked;
    private boolean swallowUntilUp;
    private boolean holdTimerScheduled;
    private boolean peekActive;
    private boolean gestureStartedOnControl;
    private long gestureStartEventTime;

    public BlackoutModeController(Activity activity, Host host, Runnable exitRequester) {
        this.activity = activity;
        this.host = host;
        this.exitRequester = exitRequester;
    }

    public boolean isActive() {
        return active;
    }

    public void enter() {
        if (active || activity.isFinishing()) {
            return;
        }
        View content = activity.findViewById(android.R.id.content);
        if (!(content instanceof ViewGroup)) {
            return;
        }
        ViewGroup contentGroup = (ViewGroup) content;

        if (overlayView == null) {
            overlayView = new View(activity);
            overlayView.setBackgroundColor(Color.BLACK);
            overlayView.setClickable(false);
            overlayView.setFocusable(false);
            overlayView.setFocusableInTouchMode(false);
            overlayView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        if (overlayView.getParent() instanceof ViewGroup) {
            ((ViewGroup) overlayView.getParent()).removeView(overlayView);
        }
        // Insert directly above the video layers and directly below the lowest control layer.
        // SurfaceView.draw() punches a hole through everything drawn before it, so a black
        // layer placed below the video views would be erased by the streamed picture; placing
        // it after them hides the video while the control layers drawn after it stay visible.
        int insertIndex = findBlackLayerInsertIndex(contentGroup);
        contentGroup.addView(overlayView, insertIndex, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        overlayView.setVisibility(View.VISIBLE);

        active = true;
        gestureHijacked = false;
        swallowUntilUp = false;
        peekActive = false;
        handler.removeCallbacks(endPeekRunnable);
        cancelHoldTimer();
        LimeLog.info("Blackout mode: entered");
    }

    public void exit() {
        cancelHoldTimer();
        handler.removeCallbacks(endPeekRunnable);
        if (!active && overlayView == null) {
            return;
        }
        boolean wasActive = active;
        active = false;
        peekActive = false;
        if (overlayView != null) {
            overlayView.setVisibility(View.VISIBLE);
            if (overlayView.getParent() instanceof ViewGroup) {
                ((ViewGroup) overlayView.getParent()).removeView(overlayView);
            }
        }
        if (wasActive) {
            LimeLog.info("Blackout mode: exited");
        }
    }

    public void destroy() {
        handler.removeCallbacksAndMessages(null);
        holdTimerScheduled = false;
        exit();
        gestureHijacked = false;
        swallowUntilUp = false;
        overlayView = null;
        vibrator = null;
    }

    /**
     * Feeds a touch event from the host activity before it is dispatched to the view hierarchy.
     *
     * @return true if the event belongs to the blackout peek/exit gesture and must be swallowed.
     */
    public boolean shouldSwallowTouchEvent(MotionEvent ev) {
        final int action = ev.getActionMasked();
        final int pointerCount = ev.getPointerCount();
        final boolean endOfGesture = action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_CANCEL;
        final int remainingPointers = action == MotionEvent.ACTION_POINTER_UP
                ? pointerCount - 1 : pointerCount;

        if (action == MotionEvent.ACTION_DOWN) {
            // A new gesture begins: drop leftovers from the previous one and remember whether
            // the first finger landed on a virtual control (those gestures are never hijacked).
            swallowUntilUp = false;
            gestureHijacked = false;
            gestureStartedOnControl = host != null && host.isControlHitAt(ev, 0);
            cancelHoldTimer();
        }

        if (!active) {
            if (gestureHijacked || swallowUntilUp) {
                if (endOfGesture) {
                    gestureHijacked = false;
                    swallowUntilUp = false;
                    cancelHoldTimer();
                }
                return true;
            }
            return false;
        }

        if (swallowUntilUp) {
            if (endOfGesture) {
                swallowUntilUp = false;
            }
            return true;
        }

        if (gestureHijacked) {
            if (endOfGesture) {
                gestureHijacked = false;
                cancelHoldTimer();
                // A short three-finger tap peeks at the live video for a few seconds.
                if (action == MotionEvent.ACTION_UP && active
                        && ev.getEventTime() - gestureStartEventTime <= PEEK_TAP_MAX_MS) {
                    startPeek();
                }
            }
            else if (remainingPointers >= EXIT_MIN_FINGERS) {
                // Still holding enough fingers (covers a fourth finger lifting, or a finger
                // being put back after a short dip).
                scheduleHoldTimer();
            }
            else {
                // Dropped below the finger count before the hold completed. Keep swallowing
                // the rest of the gesture, but invalidate the long-press exit.
                cancelHoldTimer();
            }
            return true;
        }

        if (pointerCount >= EXIT_MIN_FINGERS && !gestureStartedOnControl
                && !anyPointerOnControl(ev)) {
            // Three or more fingers on empty black space: this gesture now belongs to the
            // peek/exit detector. Gestures that start on (or land on) virtual keys/joysticks
            // are left alone so multi-finger control play keeps working normally.
            gestureHijacked = true;
            gestureStartEventTime = ev.getEventTime();
            cancelUnderlyingTouches(ev);
            scheduleHoldTimer();
            return true;
        }

        return false;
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
        int insertIndex = contentGroup.getChildCount();
        for (int i = 0; i < contentGroup.getChildCount(); i++) {
            View child = contentGroup.getChildAt(i);
            if (child != overlayView && host.isControlLayer(child)) {
                insertIndex = i;
                break;
            }
        }
        return insertIndex;
    }

    /** Light vibration confirming that a blind tap landed on a virtual key or joystick. */
    public void performHitFeedback() {
        if (!active) {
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

    private void startPeek() {
        if (!active) {
            return;
        }
        if (peekActive) {
            // Another three-finger tap while peeking extends the peek window.
            handler.removeCallbacks(endPeekRunnable);
            handler.postDelayed(endPeekRunnable, PEEK_DURATION_MS);
            return;
        }
        peekActive = true;
        if (overlayView != null) {
            overlayView.setVisibility(View.INVISIBLE);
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
        if (!active) {
            return;
        }
        if (overlayView != null) {
            overlayView.setVisibility(View.VISIBLE);
        }
        LimeLog.info("Blackout mode: video peek hidden");
    }

    private void scheduleHoldTimer() {
        if (holdTimerScheduled) {
            return;
        }
        holdTimerScheduled = true;
        handler.postDelayed(holdExitRunnable, EXIT_HOLD_MS);
    }

    private void cancelHoldTimer() {
        if (!holdTimerScheduled) {
            return;
        }
        holdTimerScheduled = false;
        handler.removeCallbacks(holdExitRunnable);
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
