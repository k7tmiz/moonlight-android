package com.limelight.nvstream.http;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Resolution and refresh rate the PC should keep while the phone is only a controller. */
public final class HostDisplayMode {
    private static final Pattern TEXT = Pattern.compile(
            "(\\d{3,5})\\s*[x×*]\\s*(\\d{3,5})\\s*[x×*@ ]\\s*(\\d{1,4})\\s*(?:hz)?");

    public final int width;
    public final int height;
    public final int refreshRate;

    HostDisplayMode(int width, int height, int refreshRate) {
        if (width < 320 || width > 16384 || height < 200 || height > 16384
                || refreshRate < 1 || refreshRate > 1000) {
            throw new IllegalArgumentException("Invalid display mode");
        }
        this.width = width;
        this.height = height;
        this.refreshRate = refreshRate;
    }

    /** @return null for blank text, which means reading the mode from the PC */
    public static HostDisplayMode parse(String text) {
        String value = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty()) {
            return null;
        }
        Matcher match = TEXT.matcher(value);
        if (!match.matches()) {
            throw new IllegalArgumentException("Expected width x height x refresh rate");
        }
        return new HostDisplayMode(Integer.parseInt(match.group(1)), Integer.parseInt(match.group(2)),
                Integer.parseInt(match.group(3)));
    }

    /** @return the active primary display's mode, or null if the PC did not report a usable one */
    static HostDisplayMode fromInventory(String response) {
        try {
            for (JsonElement entry : JsonParser.parseString(response).getAsJsonObject().getAsJsonArray("devices")) {
                JsonObject device = entry.getAsJsonObject();
                if (isTrue(device, "primary") && isTrue(device, "active")) {
                    return new HostDisplayMode(device.get("width").getAsInt(), device.get("height").getAsInt(),
                            (int) Math.round(device.get("refresh_hz").getAsDouble()));
                }
            }
        } catch (RuntimeException invalid) {
            return null;
        }
        return null;
    }

    private static boolean isTrue(JsonObject device, String key) {
        return device.has(key) && device.get(key).getAsBoolean();
    }

    /** The launch and resume query format. */
    @Override
    public String toString() {
        return width + "x" + height + "x" + refreshRate;
    }
}
