package com.limelight.preferences;

import org.junit.Test;

import static org.junit.Assert.*;

public class SunshineDisplayPreferenceTest {
    @Test
    public void gamepadPreviewLeavesControlsAndTouchModeAlone() {
        PreferenceConfiguration session = new PreferenceConfiguration();
        session.sunshineGamepad = true;
        session.enableKeyboard = true;
        session.enableMultiTouchScreen = true;
        session.razerVD = 2;
        session.applyGamepadPreview();
        assertEquals(1024, session.width);
        assertEquals(640, session.height);
        assertEquals(30, session.fps);
        assertEquals(2000, session.bitrate);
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
