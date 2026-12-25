package com.limelight.extensions.blackout;

/**
 * EXTENSION DEVELOPMENT [EXT-BLACKOUT-MODE] [ADDED]
 *
 * <p>Pure (Android-free) touch-gesture state machine for blackout mode's hidden controls:
 * a three-finger tap on empty black space requests a short video peek and a three-finger
 * long press requests leaving blackout mode. Gestures that start on or land on a custom
 * control layer never engage it, so multi-finger play (stick + several buttons) keeps working
 * normally.</p>
 *
 * <p>Action values intentionally match {@code MotionEvent.ACTION_*} so the Android controller
 * can pass {@code ev.getActionMasked()} directly.</p>
 */
public final class BlackoutGestureStateMachine {
    public static final int ACTION_DOWN = 0;
    public static final int ACTION_UP = 1;
    public static final int ACTION_MOVE = 2;
    public static final int ACTION_CANCEL = 3;
    public static final int ACTION_POINTER_DOWN = 5;
    public static final int ACTION_POINTER_UP = 6;

    public static final int EXIT_MIN_FINGERS = 3;
    public static final long EXIT_HOLD_MS = 1200L;
    public static final long PEEK_TAP_MAX_MS = 500L;

    public interface Listener {
        void onScheduleHoldTimer();

        void onCancelHoldTimer();

        void onPeekRequested();
    }

    private final Listener listener;

    private boolean active;
    private boolean gestureHijacked;
    private boolean swallowUntilUp;
    private boolean holdTimerScheduled;
    private boolean gestureStartedOnControl;
    private long gestureStartEventTime;

    public BlackoutGestureStateMachine(Listener listener) {
        this.listener = listener;
    }

    public boolean isActive() {
        return active;
    }

    public boolean isHijacked() {
        return gestureHijacked;
    }

    public boolean isSwallowUntilUp() {
        return swallowUntilUp;
    }

    public boolean isHoldTimerScheduled() {
        return holdTimerScheduled;
    }

    public boolean isGestureStartedOnControl() {
        return gestureStartedOnControl;
    }

    /**
     * Enables or disables the machine. Activating resets any leftover gesture state from a
     * previous session; deactivating keeps an in-flight hijacked/swallowed gesture being
     * swallowed until all fingers lift.
     */
    public void setActive(boolean active) {
        this.active = active;
        if (active) {
            gestureHijacked = false;
            swallowUntilUp = false;
            gestureStartedOnControl = false;
        }
        cancelHoldTimer();
    }

    /** Full reset used when the host activity is destroyed. */
    public void reset() {
        active = false;
        gestureHijacked = false;
        swallowUntilUp = false;
        gestureStartedOnControl = false;
        cancelHoldTimer();
    }

    /**
     * @param action             MotionEvent action mask
     * @param pointerCount       current pointer count
     * @param eventTime          MotionEvent event time
     * @param startedOnControl   ACTION_DOWN only: whether the first pointer hit a control
     * @param anyPointerOnControl when queried by the caller: whether any current pointer hits a control
     * @return true if the event must be swallowed instead of dispatched to the view hierarchy
     */
    public boolean onTouchEvent(int action, int pointerCount, long eventTime,
                                boolean startedOnControl, boolean anyPointerOnControl) {
        final boolean endOfGesture = action == ACTION_UP || action == ACTION_CANCEL;
        final int remainingPointers = action == ACTION_POINTER_UP
                ? pointerCount - 1 : pointerCount;

        if (action == ACTION_DOWN) {
            // A new gesture begins: drop leftovers from the previous one and remember whether
            // the first finger landed on a virtual control (those gestures are never hijacked).
            swallowUntilUp = false;
            gestureHijacked = false;
            gestureStartedOnControl = startedOnControl;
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
                if (action == ACTION_UP && active
                        && eventTime - gestureStartEventTime <= PEEK_TAP_MAX_MS) {
                    if (listener != null) {
                        listener.onPeekRequested();
                    }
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
                && !anyPointerOnControl) {
            // Three or more fingers on empty black space: this gesture now belongs to the
            // peek/exit detector. Gestures that start on (or land on) virtual keys/joysticks
            // are left alone so multi-finger control play keeps working normally.
            gestureHijacked = true;
            gestureStartEventTime = eventTime;
            scheduleHoldTimer();
            return true;
        }

        return false;
    }

    /**
     * Called by the host when the hold timer fires.
     *
     * @return true when blackout should be exited now; the gesture stays swallowed until all
     *         fingers lift so no stray events reach the controls.
     */
    public boolean onHoldTimerFired() {
        holdTimerScheduled = false;
        if (!active || !gestureHijacked) {
            return false;
        }
        gestureHijacked = false;
        swallowUntilUp = true;
        return true;
    }

    private void scheduleHoldTimer() {
        if (holdTimerScheduled) {
            return;
        }
        holdTimerScheduled = true;
        if (listener != null) {
            listener.onScheduleHoldTimer();
        }
    }

    private void cancelHoldTimer() {
        if (!holdTimerScheduled) {
            return;
        }
        holdTimerScheduled = false;
        if (listener != null) {
            listener.onCancelHoldTimer();
        }
    }
}
