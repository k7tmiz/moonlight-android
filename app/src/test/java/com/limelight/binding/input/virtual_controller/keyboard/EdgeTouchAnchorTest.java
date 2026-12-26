package com.limelight.binding.input.virtual_controller.keyboard;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;

public class EdgeTouchAnchorTest {
    private static final float[] PICTURE = {100, 0, 900, 500};
    private final EdgeTouchAnchor anchor = new EdgeTouchAnchor();

    private void check(int id, float x, float y, float expectedX, float expectedY) {
        assertArrayEquals(new float[] {expectedX, expectedY}, anchor.apply(id, x, y, PICTURE), 0.001f);
    }

    @Test
    public void swipeStartingInABarMovesImmediately() {
        anchor.begin(0);
        check(0, 20, 200, 100, 200);
        check(0, 50, 220, 130, 220);
    }

    @Test
    public void reversingPastTheEdgeRespondsImmediately() {
        anchor.begin(0);
        check(0, 880, 200, 880, 200);
        check(0, 980, 200, 900, 200);
        check(0, 970, 200, 890, 200);
    }

    @Test
    public void fingersAreIndependentAndUntrackedOnesUnchanged() {
        anchor.begin(1);
        check(1, 950, 100, 900, 100);
        check(0, 950, 100, 950, 100);
        anchor.end(1);
        check(1, 950, 100, 950, 100);
    }
}
