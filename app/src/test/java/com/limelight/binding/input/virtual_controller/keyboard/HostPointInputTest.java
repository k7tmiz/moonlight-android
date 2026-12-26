package com.limelight.binding.input.virtual_controller.keyboard;

import com.limelight.binding.input.virtual_controller.keyboard.HostPointInput.Phase;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class HostPointInputTest {
    private final List<String> sent = new ArrayList<>();
    private boolean touchSupported = true;
    private final HostPointInput input = new HostPointInput(new HostPointInput.Transport() {
        @Override
        public boolean touch(Phase phase, int id, float x, float y) {
            if (touchSupported) {
                sent.add(phase + " " + id + " " + x + "," + y);
            }
            return touchSupported;
        }

        @Override
        public void mousePosition(float x, float y) {
            sent.add("pos " + x + "," + y);
        }

        @Override
        public void mouseButton(boolean down) {
            sent.add(down ? "press" : "release");
        }
    });

    private void assertSent(String... expected) {
        assertEquals(Arrays.asList(expected), sent);
        sent.clear();
    }

    @Test
    public void nativeTouchKeepsIndependentContactsAwayFromAndroidPointerIds() {
        input.press(0, 0.25f, 0.5f, true);
        input.press(1, 0.75f, 0.5f, true);
        input.release(0, false);
        input.move(1, 0.5f, 0.5f);
        input.release(1, true);
        assertSent("DOWN 64 0.25,0.5", "DOWN 65 0.75,0.5", "UP 64 0.25,0.5",
                "MOVE 65 0.5,0.5", "CANCEL 65 0.5,0.5");
    }

    @Test
    public void mouseMovesBeforePressingAndNewestControlOwnsTheButton() {
        input.press(0, 0.25f, 0.5f, false);
        input.press(1, 0.75f, 0.5f, false);
        assertSent("pos 0.25,0.5", "press", "release", "pos 0.75,0.5", "press");
        input.move(0, 0f, 0f);
        input.release(0, false);
        assertSent();
        input.release(1, false);
        assertSent("release");
    }

    @Test
    public void unsupportedTouchFallsBackToMouse() {
        touchSupported = false;
        input.press(3, 0.5f, 0.5f, true);
        input.release(3, false);
        assertSent("pos 0.5,0.5", "press", "release");
    }

    @Test
    public void repeatedReleaseIsSilentAndDragStaysInsideThePicture() {
        input.press(0, 0.5f, 0.5f, false);
        input.move(0, 1.5f, -1f);
        input.release(0, false);
        input.release(0, true);
        assertSent("pos 0.5,0.5", "press", "pos 1.0,0.0", "release");
    }
}
