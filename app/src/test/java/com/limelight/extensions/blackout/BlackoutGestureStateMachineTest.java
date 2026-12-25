package com.limelight.extensions.blackout;

import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * EXTENSION DEVELOPMENT [EXT-BLACKOUT-MODE] [ADDED]
 * Regression coverage for the pure blackout gesture state machine.
 */
public class BlackoutGestureStateMachineTest {
    private static final int DOWN = BlackoutGestureStateMachine.ACTION_DOWN;
    private static final int UP = BlackoutGestureStateMachine.ACTION_UP;
    private static final int MOVE = BlackoutGestureStateMachine.ACTION_MOVE;
    private static final int CANCEL = BlackoutGestureStateMachine.ACTION_CANCEL;
    private static final int POINTER_DOWN = BlackoutGestureStateMachine.ACTION_POINTER_DOWN;
    private static final int POINTER_UP = BlackoutGestureStateMachine.ACTION_POINTER_UP;

    private static final class RecordingListener implements BlackoutGestureStateMachine.Listener {
        int holdScheduled;
        int holdCanceled;
        int peekRequested;

        @Override
        public void onScheduleHoldTimer() {
            holdScheduled++;
        }

        @Override
        public void onCancelHoldTimer() {
            holdCanceled++;
        }

        @Override
        public void onPeekRequested() {
            peekRequested++;
        }
    }

    private RecordingListener listener;
    private BlackoutGestureStateMachine machine;

    @Before
    public void setUp() {
        listener = new RecordingListener();
        machine = new BlackoutGestureStateMachine(listener);
        machine.setActive(true);
    }

    private boolean touch(int action, int pointerCount, long time) {
        return machine.onTouchEvent(action, pointerCount, time, false, false);
    }

    private void startThreeFingerHold(long time) {
        assertFalse(machine.onTouchEvent(DOWN, 1, time, false, false));
        assertFalse(machine.onTouchEvent(POINTER_DOWN, 2, time, false, false));
        assertTrue(machine.onTouchEvent(POINTER_DOWN, 3, time + 50, false, false));
        assertTrue(machine.isHijacked());
        assertEquals(1, listener.holdScheduled);
    }

    @Test
    public void inactiveMachinePassesEverythingThrough() {
        machine.setActive(false);
        assertFalse(touch(DOWN, 1, 0));
        assertFalse(machine.onTouchEvent(POINTER_DOWN, 2, 10, false, false));
        assertFalse(machine.onTouchEvent(POINTER_DOWN, 3, 20, false, false));
        assertFalse(machine.onTouchEvent(UP, 1, 30, false, false));
        assertEquals(0, listener.holdScheduled);
        assertFalse(machine.isHijacked());
    }

    @Test
    public void singleAndTwoFingerTouchesPassThrough() {
        assertFalse(touch(DOWN, 1, 0));
        assertFalse(touch(MOVE, 1, 10));
        assertFalse(touch(UP, 1, 20));

        assertFalse(touch(DOWN, 1, 100));
        assertFalse(touch(POINTER_DOWN, 2, 110));
        assertFalse(touch(MOVE, 2, 120));
        assertFalse(touch(POINTER_UP, 2, 130));
        assertFalse(touch(UP, 1, 140));
        assertEquals(0, listener.holdScheduled);
        assertFalse(machine.isHijacked());
    }

    @Test
    public void threeFingerTapOnEmptySpaceRequestsPeek() {
        assertFalse(machine.onTouchEvent(DOWN, 1, 1000, false, false));
        assertFalse(machine.onTouchEvent(POINTER_DOWN, 2, 1010, false, false));
        assertTrue(machine.onTouchEvent(POINTER_DOWN, 3, 1020, false, false));
        assertTrue(machine.isHijacked());
        assertTrue(machine.isHoldTimerScheduled());

        assertTrue(machine.onTouchEvent(POINTER_UP, 3, 1100, false, false));
        assertFalse(machine.isHoldTimerScheduled());
        assertTrue(machine.onTouchEvent(POINTER_UP, 2, 1120, false, false));
        assertTrue(machine.onTouchEvent(UP, 1, 1200, false, false));
        assertFalse(machine.isHijacked());
        assertFalse(machine.isSwallowUntilUp());
        assertEquals(1, listener.peekRequested);
    }

    @Test
    public void peekBoundaryIsInclusiveAtFiveHundredMilliseconds() {
        startThreeFingerHold(1000);
        // Hijack time is 1050 (time + 50); 1550 is exactly 500 ms later.
        assertTrue(touch(UP, 1, 1550));
        assertEquals(1, listener.peekRequested);
    }

    @Test
    public void longTapBeyondFiveHundredMillisecondsDoesNotPeek() {
        startThreeFingerHold(1000);
        assertTrue(touch(UP, 1, 1551));
        assertFalse(machine.isHijacked());
        assertFalse(machine.isHoldTimerScheduled());
        assertEquals(0, listener.peekRequested);
    }

    @Test
    public void threeFingerHoldFiresExitAndSwallowsUntilLift() {
        startThreeFingerHold(1000);
        assertTrue(machine.onHoldTimerFired());
        assertFalse(machine.isHijacked());
        assertTrue(machine.isSwallowUntilUp());
        assertFalse(machine.onHoldTimerFired());

        // The host exits immediately; the rest of the gesture stays swallowed.
        machine.setActive(false);
        assertTrue(touch(MOVE, 3, 1300));
        assertTrue(touch(UP, 1, 1400));
        assertFalse(machine.isSwallowUntilUp());
        assertFalse(machine.isHijacked());

        // A fresh gesture passes through normally again.
        assertFalse(touch(DOWN, 1, 2000));
        assertFalse(touch(UP, 1, 2010));
    }

    @Test
    public void gestureStartingOnControlNeverHijacks() {
        assertFalse(machine.onTouchEvent(DOWN, 1, 0, true, false));
        assertFalse(machine.onTouchEvent(POINTER_DOWN, 2, 10, false, true));
        assertFalse(machine.onTouchEvent(POINTER_DOWN, 3, 20, false, true));
        assertFalse(machine.onTouchEvent(POINTER_DOWN, 4, 30, false, true));
        assertFalse(touch(MOVE, 4, 40));
        assertFalse(touch(POINTER_UP, 4, 50));
        assertFalse(touch(UP, 1, 60));
        assertFalse(machine.isHijacked());
        assertEquals(0, listener.holdScheduled);
    }

    @Test
    public void pointerLandingOnControlPreventsHijack() {
        assertFalse(machine.onTouchEvent(DOWN, 1, 0, false, false));
        assertFalse(machine.onTouchEvent(POINTER_DOWN, 2, 10, false, true));
        // Third finger lands and hits a control in the current event.
        assertFalse(machine.onTouchEvent(POINTER_DOWN, 3, 20, false, true));
        // The caller keeps hit-testing while fingers are down; one pointer is still on a key.
        assertFalse(machine.onTouchEvent(MOVE, 3, 30, false, true));
        assertFalse(machine.isHijacked());
        assertEquals(0, listener.holdScheduled);
    }

    @Test
    public void droppingBelowThreeFingersCancelsHoldButKeepsSwallowing() {
        startThreeFingerHold(1000);
        assertTrue(machine.onTouchEvent(POINTER_UP, 3, 1100, false, false));
        assertFalse(machine.isHoldTimerScheduled());
        assertEquals(1, listener.holdCanceled);
        assertTrue(machine.isHijacked());
        assertTrue(touch(MOVE, 2, 1150));

        // Putting a finger back re-arms a fresh hold.
        assertTrue(machine.onTouchEvent(POINTER_DOWN, 3, 1200, false, false));
        assertTrue(machine.isHoldTimerScheduled());
        assertEquals(2, listener.holdScheduled);
    }

    @Test
    public void liftingOneOfFourFingersKeepsHoldScheduled() {
        startThreeFingerHold(1000);
        assertTrue(machine.onTouchEvent(POINTER_DOWN, 4, 1050, false, false));
        assertTrue(machine.isHoldTimerScheduled());
        assertEquals(1, listener.holdScheduled);

        assertTrue(machine.onTouchEvent(POINTER_UP, 4, 1100, false, false));
        assertTrue(machine.isHoldTimerScheduled());
        assertEquals(1, listener.holdScheduled);
        assertEquals(0, listener.holdCanceled);
    }

    @Test
    public void cancelEndsGestureWithoutPeekOrExit() {
        startThreeFingerHold(1000);
        assertTrue(machine.onTouchEvent(CANCEL, 3, 1050, false, false));
        assertFalse(machine.isHijacked());
        assertFalse(machine.isHoldTimerScheduled());
        assertEquals(0, listener.peekRequested);
    }

    @Test
    public void exitWhileHijackedKeepsSwallowingUntilFingersLift() {
        startThreeFingerHold(1000);
        machine.setActive(false);
        assertFalse(machine.isHoldTimerScheduled());
        assertTrue(machine.isHijacked());

        assertTrue(touch(MOVE, 3, 1100));
        assertTrue(touch(POINTER_UP, 3, 1150));
        assertTrue(touch(UP, 1, 1200));
        assertFalse(machine.isHijacked());
        assertFalse(touch(DOWN, 1, 1300));
    }

    @Test
    public void activatingResetsLeftoverGestureState() {
        startThreeFingerHold(1000);
        machine.setActive(false);
        machine.setActive(true);

        assertFalse(machine.isHijacked());
        assertFalse(machine.isSwallowUntilUp());
        assertFalse(machine.isHoldTimerScheduled());
        assertFalse(touch(DOWN, 1, 2000));
        assertFalse(touch(UP, 1, 2010));
    }
}
