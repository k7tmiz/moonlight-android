package com.limelight.nvstream.http;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class GamepadLaunchQueryTest {
    @Test
    public void gamepadRequestsThePcModeInsteadOfThePhoneMode() {
        assertEquals("&mode=2560x1600x240&customScreenMode=0&useVdd=0",
                NvHTTP.displayLaunchQuery(new HostDisplayMode(2560, 1600, 240), false, 2400, 1080, 120, null));
    }

    @Test
    public void normalStreamingAndGfeKeepOriginalModes() {
        assertEquals("&mode=1920x1080x60", NvHTTP.displayLaunchQuery(null, false, 1920, 1080, 60, null));
        assertEquals("&mode=1920x1080x120", NvHTTP.displayLaunchQuery(null, false, 1920, 1080, 120, null));
        assertEquals("&mode=1920x1080x0", NvHTTP.displayLaunchQuery(null, true, 1920, 1080, 120, null));
        assertEquals("&mode=1920x1080x60", NvHTTP.displayLaunchQuery(null, true, 1920, 1080, 60, null));
    }
}
