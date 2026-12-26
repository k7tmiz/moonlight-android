package com.limelight.binding.input.virtual_controller.keyboard;

import org.junit.Test;

import static org.junit.Assert.*;

public class HostPictureMapTest {
    @Test
    public void widePhoneFrameHasSideBars() {
        // 2560x1600 inside 2400x1080 is 1728 wide, leaving 336 pixels on each side.
        HostPictureMap map = new HostPictureMap(2400, 1080, 2560, 1600);
        assertArrayEquals(new float[] {0.14f, 0f}, map.toFrame(0, 0), 0.0001f);
        assertArrayEquals(new float[] {0.86f, 1f}, map.toFrame(1, 1), 0.0001f);
        assertNull(map.toPicture(0.1f, 0.5f));
        assertArrayEquals(new float[] {0.5f, 0.5f}, map.toPicture(0.5f, 0.5f), 0.0001f);
    }

    @Test
    public void tallFrameHasTopAndBottomBars() {
        HostPictureMap map = new HostPictureMap(1600, 1200, 1920, 1080);
        assertArrayEquals(new float[] {0f, 0.125f}, map.toFrame(0, 0), 0.0001f);
        assertNull(map.toPicture(0.5f, 0.1f));
    }

    @Test
    public void aPointSurvivesChangingThePhoneResolution() {
        for (int[] frame : new int[][] {{1024, 640}, {1920, 1080}, {2400, 1080}, {1080, 2400}}) {
            HostPictureMap map = new HostPictureMap(frame[0], frame[1], 2560, 1600);
            float[] onFrame = map.toFrame(0.8f, 0.3f);
            assertArrayEquals(new float[] {0.8f, 0.3f}, map.toPicture(onFrame[0], onFrame[1]), 0.0001f);
        }
        assertArrayEquals(new float[] {0.8f, 0.3f}, HostPictureMap.FULL.toFrame(0.8f, 0.3f), 0.0001f);
    }
}
