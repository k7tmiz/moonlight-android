package com.limelight.extensions.blackout;

import org.junit.Test;

import static org.junit.Assert.*;

public class GamepadVideoModeTest {
    @Test
    public void newStreamsStartWithoutDecoding() {
        assertEquals(GamepadVideoMode.CONTROL, GamepadVideoMode.fromName(null));
        assertEquals(GamepadVideoMode.CONTROL, GamepadVideoMode.fromName("unknown"));
        for (GamepadVideoMode mode : GamepadVideoMode.values()) {
            assertEquals(mode, GamepadVideoMode.fromName(mode.name()));
        }
    }

    @Test
    public void controlStreamIsSmallEvenAndKeepsTheShape() {
        assertArrayEquals(new int[] {640, 400}, GamepadVideoMode.controlSize(2560, 1600));
        assertArrayEquals(new int[] {640, 288}, GamepadVideoMode.controlSize(2400, 1080));
        assertArrayEquals(new int[] {288, 640}, GamepadVideoMode.controlSize(1080, 2400));
        assertArrayEquals(new int[] {480, 270}, GamepadVideoMode.controlSize(480, 270));
        int[] size = GamepadVideoMode.controlSize(3120, 1440);
        assertEquals(0, size[0] % 2 + size[1] % 2);
        assertEquals(3120.0 / 1440, (double) size[0] / size[1], 0.02);
    }
}
