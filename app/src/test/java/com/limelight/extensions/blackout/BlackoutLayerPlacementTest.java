package com.limelight.extensions.blackout;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * EXTENSION DEVELOPMENT [EXT-BLACKOUT-MODE] [ADDED]
 * Regression coverage for blackout layer placement in the content view.
 */
public class BlackoutLayerPlacementTest {
    @Test
    public void noChildrenInsertsAtIndexZero() {
        assertEquals(0, BlackoutLayerPlacement.findInsertIndex(new boolean[0]));
    }

    @Test
    public void noControlLayersGoesOnTop() {
        assertEquals(4, BlackoutLayerPlacement.findInsertIndex(
                new boolean[]{false, false, false, false}));
    }

    @Test
    public void insertsDirectlyBeforeFirstControlLayer() {
        assertEquals(3, BlackoutLayerPlacement.findInsertIndex(
                new boolean[]{false, false, false, true, true}));
    }

    @Test
    public void scatteredControlLayersUseLowestIndex() {
        assertEquals(1, BlackoutLayerPlacement.findInsertIndex(
                new boolean[]{false, true, false, true}));
    }

    @Test
    public void controlLayerAtBottomInsertsFirst() {
        assertEquals(0, BlackoutLayerPlacement.findInsertIndex(
                new boolean[]{true, false}));
    }

    @Test
    public void nullArrayIsSafe() {
        assertEquals(0, BlackoutLayerPlacement.findInsertIndex(null));
    }
}
