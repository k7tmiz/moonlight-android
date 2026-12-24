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
import android.view.WindowManager;
import android.widget.FrameLayout;

import com.limelight.LimeLog;

/**
 * EXTENSION DEVELOPMENT [EXT-BLACKOUT-MODE] [ADDED]
 *
 * <p>Blackout ("blind control") mode: an opaque black, non-clickable view is mounted as the
 * topmost child of the activity window, hiding the streamed video, performance overlays,
 * virtual key/joystick layouts and floating widgets from the phone screen. Because the
 * overlay does not consume touches, the custom virtual layouts underneath keep receiving
 * input for blind operation, while the host PC keeps showing the game.</p>
 *
 * <p>Hidden touch gestures while blackout mode is active:</p>
 * <ul>
 *   <li><b>Three-finger tap</b>: peek. The overlay is hidden for a few seconds so the live
 *   video and the key/joystick layout can be checked, then the screen turns black again.</li>
 *   <li><b>Three-finger long press</b> (1.2 s): leave blackout mode.</li>
 * </ul>
 *
 * <p>Once the third finger lands, every event of that gesture is swallowed and in-flight
 * touches on the controls underneath are cancelled, so the exit/peek gesture cannot leave
 * keys or sticks stuck down. Physical Back / Escape also leaves blackout mode through the
 * host activity.</p>
 */
public final class BlackoutModeController {
    private static final long EXIT_HOLD_MS = 1200L;
    private static final long PEEK_TAP_MAX_MS = 500L;
    private static final long PEEK_DURATION_MS = 3000L;
    private static final int EXIT_MIN_FINGERS = 3;
    private static final long HIT_FEEDBACK_MS = 15L;
    // Lowest practical window brightness so LCD backlights do not glow through the black frame.
    private static final float BLACKOUT_WINDOW_BRIGHTNESS = 0.01f;

    private final Activity activity;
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
    private long gestureStartEventTime;
    private boolean brightnessSaved;
    private float savedScreenBrightness;

    public BlackoutModeController(Activity activity, Runnable exitRequester) {
        this.activity = activity;
        this.exitRequester = exitRequester;
    }

    public boolean isActive() {
        return active;
    }

    public void enter() {
        if (active || activity.isFinishing()) {
            return;
        }
        Window window = activity.getWindow();
        if (window == null) {
            return;
        }
        View decorView = window.getDecorView();
        if (!(decorView instanceof ViewGroup)) {
            return;
        }

        if (overlayView == null) {
            overlayView = new View(activity);
            overlayView.setBackgroundColor(Color.BLACK);
            overlayView.setClickable(false);
            overlayView.setFocusable(false);
            overlayView.setFocusableInTouchMode(false);
            overlayView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        ViewGroup decorGroup = (ViewGroup) decorView;
        if (overlayView.getParent() instanceof ViewGroup) {
            ((ViewGroup) overlayView.getParent()).removeView(overlayView);
        }
        decorGroup.addView(overlayView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        overlayView.bringToFront();
        overlayView.setVisibility(View.VISIBLE);

        // Dim the window as far as possible so an LCD backlight does not glow through the
        // black frame. Touch input is unaffected by window brightness.
        savedScreenBrightness = window.getAttributes().screenBrightness;
        brightnessSaved = true;
        applyWindowBrightness(BLACKOUT_WINDOW_BRIGHTNESS);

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
        restoreSavedBrightness();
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
            // A new gesture begins: drop leftovers from the previous one.
            swallowUntilUp = false;
            gestureHijacked = false;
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
                // A short three-finger tap peeks at the live video and key layout.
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

        if (pointerCount >= EXIT_MIN_FINGERS) {
            // The third finger landed: this gesture now belongs to the peek/exit detector.
            // Cancel whatever the earlier fingers pressed and swallow every event.
            gestureHijacked = true;
            gestureStartEventTime = ev.getEventTime();
            cancelUnderlyingTouches(ev);
            scheduleHoldTimer();
            return true;
        }

        return false;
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
        if (brightnessSaved) {
            applyWindowBrightness(savedScreenBrightness);
        }
        handler.postDelayed(endPeekRunnable, PEEK_DURATION_MS);
        LimeLog.info("Blackout mode: layout peek shown");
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
        if (brightnessSaved) {
            applyWindowBrightness(BLACKOUT_WINDOW_BRIGHTNESS);
        }
        LimeLog.info("Blackout mode: layout peek hidden");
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

    private void applyWindowBrightness(float brightness) {
        Window window = activity.getWindow();
        if (window == null) {
            return;
        }
        try {
            WindowManager.LayoutParams params = window.getAttributes();
            params.screenBrightness = brightness;
            window.setAttributes(params);
        }
        catch (RuntimeException e) {
            LimeLog.warning("Blackout mode: failed to update window brightness: "
                    + e.getMessage());
        }
    }

    private void restoreSavedBrightness() {
        if (!brightnessSaved) {
            return;
        }
        brightnessSaved = false;
        applyWindowBrightness(savedScreenBrightness);
    }
}
