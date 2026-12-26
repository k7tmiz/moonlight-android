package com.limelight.extensions.blackout;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.limelight.LimeLog;
import com.limelight.ui.AppDialog;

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
 * remain visible in the window layer above it. In ordinary streams the video keeps running
 * behind the black surface, so leaving blackout or peeking is instant. Phone gamepad mode has
 * no picture to uncover and reconnects instead, see {@link GamepadVideoMode}.</p>
 *
 * <p>Back opens the peek/exit menu. This controller never intercepts touches.</p>
 */
public final class BlackoutModeController {
    public interface Host {
        void logBlackout(String event);

        /** @return true for content children that must stay visible above the black layer. */
        boolean isControlLayer(View child);

        /** @return true if the host reconnects to show the picture instead of uncovering it. */
        boolean peekByReconnecting();
    }

    public static final long PEEK_DURATION_MS = 3000L;
    private static final long HIT_FEEDBACK_MS = 15L;

    private final Activity activity;
    private final Host host;
    private final Runnable exitRequester;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean active;
    private AlertDialog menu;
    private final Runnable endPeekRunnable = this::endPeek;

    private SurfaceView blackSurfaceView;
    private Vibrator vibrator;
    private boolean peekActive;
    private final Runnable retryBlackFrame = () -> {
        if (active && !peekActive && blackSurfaceView.getHolder().getSurface().isValid()) {
            drawBlackSurface(blackSurfaceView.getHolder(), false);
        }
    };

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
            handler.removeCallbacks(retryBlackFrame);
            host.logBlackout("layer=destroyed");
        }
    };

    public BlackoutModeController(Activity activity, Host host, Runnable exitRequester) {
        this.activity = activity;
        this.host = host;
        this.exitRequester = exitRequester;
    }

    public boolean isActive() {
        return active;
    }

    public void showMenu() {
        if (!active || activity.isFinishing() || (menu != null && menu.isShowing())) {
            return;
        }
        menu = AppDialog.showMessage(activity, "黑屏模式", "再次按返回键可关闭菜单。",
                "退出黑屏", exitRequester, "透视 3 秒", this::startPeek, false);
        if (menu != null) {
            host.logBlackout("menu=open");
            menu.setOnDismissListener(dialog -> {
                if (menu == dialog) {
                    menu = null;
                }
            });
        }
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
            // Leave all pointer splitting to the existing control and background views.
            blackSurfaceView.setClickable(false);
            blackSurfaceView.setLongClickable(false);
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

        active = true;
        peekActive = false;
        handler.removeCallbacks(endPeekRunnable);
        host.logBlackout("layer=attached index=" + insertIndex);
    }

    public void exit() {
        handler.removeCallbacks(endPeekRunnable);
        handler.removeCallbacks(retryBlackFrame);
        active = false;
        if (menu != null) {
            menu.dismiss();
            menu = null;
        }
        peekActive = false;
        if (blackSurfaceView != null) {
            // Removing the SurfaceView destroys its surface; the video SurfaceView never
            // noticed blackout, so the live picture is visible again immediately.
            blackSurfaceView.setVisibility(View.INVISIBLE);
            if (blackSurfaceView.getParent() instanceof ViewGroup) {
                ((ViewGroup) blackSurfaceView.getParent()).removeView(blackSurfaceView);
            }
        }
    }

    public void destroy() {
        handler.removeCallbacksAndMessages(null);
        exit();
        if (blackSurfaceView != null) {
            blackSurfaceView.getHolder().removeCallback(blackSurfaceCallback);
        }
        blackSurfaceView = null;
        vibrator = null;
    }

    private void drawBlackSurface(SurfaceHolder holder) {
        handler.removeCallbacks(retryBlackFrame);
        drawBlackSurface(holder, true);
    }

    private void drawBlackSurface(SurfaceHolder holder, boolean allowRetry) {
        try {
            Canvas canvas = holder.lockCanvas();
            if (canvas != null) {
                try {
                    canvas.drawColor(Color.BLACK);
                } finally {
                    holder.unlockCanvasAndPost(canvas);
                }
                host.logBlackout("layer=posted size=" + holder.getSurfaceFrame().width()
                        + "x" + holder.getSurfaceFrame().height());
                return;
            }
        } catch (RuntimeException e) {
            host.logBlackout("layer=error type=" + e.getClass().getSimpleName());
        }
        // Creation and resize can race with the surface becoming writable. Retry only once.
        if (allowRetry) {
            host.logBlackout("layer=retry");
            handler.postDelayed(retryBlackFrame, 32);
        } else {
            host.logBlackout("layer=post-failed");
        }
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

    private int findBlackLayerInsertIndex(ViewGroup contentGroup) {
        int childCount = contentGroup.getChildCount();
        boolean[] isControlLayer = new boolean[childCount];
        for (int i = 0; i < childCount; i++) {
            View child = contentGroup.getChildAt(i);
            isControlLayer[i] = child != blackSurfaceView && host.isControlLayer(child);
        }
        return BlackoutLayerPlacement.findInsertIndex(isControlLayer);
    }

    private void startPeek() {
        if (!isActive() || host.peekByReconnecting()) {
            return;
        }
        handler.removeCallbacks(endPeekRunnable);
        peekActive = true;
        if (blackSurfaceView != null) {
            // Hiding the black SurfaceView exposes the still-running video surface below.
            blackSurfaceView.setVisibility(View.INVISIBLE);
        }
        handler.postDelayed(endPeekRunnable, PEEK_DURATION_MS);
        host.logBlackout("peek=start durationMs=" + PEEK_DURATION_MS);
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
        host.logBlackout("peek=end");
    }
}
