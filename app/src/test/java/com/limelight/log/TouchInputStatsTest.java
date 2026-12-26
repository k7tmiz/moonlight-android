package com.limelight.log;

import com.limelight.log.TouchInputStats.Route;

import org.junit.Test;

import static org.junit.Assert.*;

public class TouchInputStatsTest {
    @Test
    public void mixedMappedAndDirectEventsStaySeparateAcrossModeChanges() {
        TouchInputStats stats = new TouchInputStats();
        stats.record(Route.MAPPED, 0, 100, 101);
        stats.record(Route.MOUSE, 0, 110, 115);
        stats.record(Route.MOUSE, 2, 120, 132);
        stats.record(Route.MAPPED, 2, 120, 133);
        stats.record(Route.MOUSE, 3, 150, 151);
        String first = stats.drain(160);
        assertTrue(first.contains("MAPPED={down=1, move=1, cancel=0}"));
        assertTrue(first.contains("MOUSE={down=1, move=1, cancel=1}"));
        assertTrue(first.contains("lastEventAgeMs=10, maxDispatchDelayMs=13"));
        assertNull(stats.drain(200));

        stats.record(Route.NATIVE, 0, 210, 210);
        stats.record(Route.NATIVE, 5, 230, 231);
        stats.record(Route.NATIVE, 5, 240, 241);
        stats.record(Route.NATIVE, 2, 250, 252);
        String next = stats.drain(300);
        assertTrue(next.contains("NATIVE={down=3, move=1, cancel=0}"));
        assertTrue(next.contains("maxDispatchDelayMs=2"));
        assertFalse(next.contains("MAPPED"));
    }

    @Test
    public void suppressedTouchesAreNotCountedAsMouseInput() {
        TouchInputStats stats = new TouchInputStats();
        stats.record(Route.DISABLED, 0, 10, 10);
        stats.record(Route.UNGRABBED, 2, 20, 22);
        String text = stats.drain(30);
        assertTrue(text.contains("DISABLED={down=1"));
        assertTrue(text.contains("UNGRABBED={down=0, move=1"));
        assertFalse(text.contains("MOUSE"));
    }
}
