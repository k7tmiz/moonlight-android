package com.limelight.extensions.blackout;

import org.junit.Test;

import static org.junit.Assert.*;

public class BlackoutVideoModeTest {
    @Test
    public void savedModeWinsOverTheInitialOne() {
        for (BlackoutVideoMode initial : new BlackoutVideoMode[] {
                BlackoutVideoMode.CONTROL, BlackoutVideoMode.FULL}) {
            assertEquals(initial, BlackoutVideoMode.fromName(null, initial));
            assertEquals(initial, BlackoutVideoMode.fromName("unknown", initial));
        }
        for (BlackoutVideoMode mode : BlackoutVideoMode.values()) {
            assertEquals(mode, BlackoutVideoMode.fromName(mode.name(), BlackoutVideoMode.FULL));
        }
    }

    @Test
    public void controlStreamIsSmallEvenAndKeepsTheShape() {
        assertArrayEquals(new int[] {640, 400}, BlackoutVideoMode.controlSize(2560, 1600));
        assertArrayEquals(new int[] {640, 288}, BlackoutVideoMode.controlSize(2400, 1080));
        assertArrayEquals(new int[] {288, 640}, BlackoutVideoMode.controlSize(1080, 2400));
        assertArrayEquals(new int[] {480, 270}, BlackoutVideoMode.controlSize(480, 270));
        int[] size = BlackoutVideoMode.controlSize(3120, 1440);
        assertEquals(0, size[0] % 2 + size[1] % 2);
        assertEquals(3120.0 / 1440, (double) size[0] / size[1], 0.02);
    }
}
