package com.limelight.preferences;

import org.junit.Test;

import static org.junit.Assert.*;

public class SunshineDisplayPreferenceTest {
    @Test
    public void gamepadKeepsPhoneVideoSettingsControlsAndTouchMode() {
        PreferenceConfiguration session = new PreferenceConfiguration();
        session.sunshineGamepad = true;
        session.enableKeyboard = true;
        session.enableMultiTouchScreen = true;
        session.razerVD = 2;
        session.width = 2400;
        session.height = 1080;
        session.fps = 120;
        session.bitrate = 30000;
        session.applyGamepadPreview();
        assertEquals(2400, session.width);
        assertEquals(1080, session.height);
        assertEquals(120, session.fps);
        assertEquals(30000, session.bitrate);
        assertEquals(0, session.razerVD);
        assertTrue(session.playHostAudio && session.audioMute);
        assertTrue(session.enableKeyboard && session.enableMultiTouchScreen);
        assertFalse(session.touchscreenTrackpad);
        assertFalse(session.onscreenController);
    }

    @Test
    public void gamepadNeverRequestsHdrOrStretchingAndAlwaysShowsControls() {
        PreferenceConfiguration session = new PreferenceConfiguration();
        session.sunshineGamepad = true;
        session.enableHdr = true;
        session.ignoreCheckHDR = true;
        session.stretchVideo = true;
        session.applyGamepadPreview();
        assertFalse(session.enableHdr || session.ignoreCheckHDR || session.stretchVideo);
        assertTrue(session.onscreenController);
    }

    @Test
    public void ordinarySessionKeepsUserPreferences() {
        PreferenceConfiguration session = new PreferenceConfiguration();
        session.width = 1920;
        session.height = 1080;
        session.fps = 60;
        session.bitrate = 20000;
        session.razerVD = 1;
        session.touchscreenTrackpad = true;
        session.applyGamepadPreview();
        assertEquals(1920, session.width);
        assertEquals(1080, session.height);
        assertEquals(60, session.fps);
        assertEquals(20000, session.bitrate);
        assertEquals(1, session.razerVD);
        assertTrue(session.touchscreenTrackpad);
        assertFalse(session.audioMute);
    }
}
