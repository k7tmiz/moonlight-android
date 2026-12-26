package com.limelight.extensions.blackout;

/**
 * Video received in phone gamepad mode. Sunshine only positions touches while it captures the
 * screen, so blackout keeps a tiny stream that the phone discards without decoding.
 */
public enum GamepadVideoMode {
    /** Blackout: tiny stream, never decoded. */
    CONTROL,
    /** The user's own quality for a few seconds, then back to {@link #CONTROL}. */
    PEEK,
    /** The user's own quality until blackout is entered again. */
    FULL;

    public static final int CONTROL_FPS = 10;
    public static final int CONTROL_BITRATE_KBPS = 500;
    private static final int CONTROL_LONG_SIDE = 640;

    /** @return the saved mode; a new stream starts in blackout */
    public static GamepadVideoMode fromName(String name) {
        for (GamepadVideoMode mode : values()) {
            if (mode.name().equals(name)) {
                return mode;
            }
        }
        return CONTROL;
    }

    /** @return width and height with the phone stream's shape, so touches map the same way */
    public static int[] controlSize(int width, int height) {
        double scale = Math.min(1, (double) CONTROL_LONG_SIDE / Math.max(width, height));
        return new int[] {even(width * scale), even(height * scale)};
    }

    private static int even(double value) {
        return Math.max(2, (int) Math.round(value / 2) * 2);
    }
}
