package com.limelight.nvstream.http;

import org.junit.Test;

import static org.junit.Assert.*;

public class HostDisplayModeTest {
    @Test
    public void acceptsAnyPcModeAndCommonSpellings() {
        assertEquals("2560x1600x240", HostDisplayMode.parse("2560x1600x240").toString());
        assertEquals("1920x1080x60", HostDisplayMode.parse(" 1920 × 1080 @ 60 Hz ").toString());
        assertEquals("3440x1440x165", HostDisplayMode.parse("3440X1440@165").toString());
        assertNull(HostDisplayMode.parse(""));
        assertNull(HostDisplayMode.parse(null));
    }

    @Test
    public void rejectsIncompleteOrImpossibleModes() {
        for (String text : new String[] {"1920x1080", "0x0x0", "1920x1080x0", "99999x1080x60", "abc"}) {
            assertThrows(text, IllegalArgumentException.class, () -> HostDisplayMode.parse(text));
        }
    }

    @Test
    public void readsOnlyTheActivePrimaryDisplay() {
        String second = "{\"primary\":false,\"active\":true,\"width\":1920,\"height\":1080,\"refresh_hz\":60}";
        String main = "{\"primary\":true,\"active\":true,\"width\":3840,\"height\":2160,\"refresh_hz\":143.98}";
        assertEquals("3840x2160x144",
                HostDisplayMode.fromInventory("{\"devices\":[" + second + "," + main + "]}").toString());
        assertNull(HostDisplayMode.fromInventory("{\"devices\":[" + second + "]}"));
        assertNull(HostDisplayMode.fromInventory("{\"devices\":[{\"primary\":true,\"active\":true}]}"));
        assertNull(HostDisplayMode.fromInventory("not json"));
    }
}
