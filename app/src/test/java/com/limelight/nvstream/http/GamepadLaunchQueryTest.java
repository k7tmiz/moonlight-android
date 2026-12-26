package com.limelight.nvstream.http;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class GamepadLaunchQueryTest {
    @Test
    public void gamepadKeepsPreviewSizeOutOfBothLaunchAndResume() {
        assertEquals("&mode=2560x1600x240&customScreenMode=0&useVdd=0",
                NvHTTP.displayLaunchQuery(true, false, 1024, 640, 30, null));
    }

    @Test
    public void normalStreamingAndGfeKeepOriginalModes() {
        assertEquals("&mode=1920x1080x60", NvHTTP.displayLaunchQuery(false, false, 1920, 1080, 60, null));
        assertEquals("&mode=1920x1080x120", NvHTTP.displayLaunchQuery(false, false, 1920, 1080, 120, null));
        assertEquals("&mode=1920x1080x0", NvHTTP.displayLaunchQuery(false, true, 1920, 1080, 120, null));
        assertEquals("&mode=1920x1080x60", NvHTTP.displayLaunchQuery(false, true, 1920, 1080, 60, null));
    }
}
