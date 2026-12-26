package com.limelight.binding.input.virtual_controller.keyboard;

/**
 * Locates the PC picture inside the video frame. Sunshine keeps the PC aspect ratio and centers the
 * picture, so a phone resolution with another shape has black bars inside the frame itself. All
 * coordinates are normalized to 0..1.
 */
public final class HostPictureMap {
    /** The picture fills the frame. */
    public static final HostPictureMap FULL = new HostPictureMap(1, 1, 1, 1);

    private final float left, top, width, height;

    public HostPictureMap(int frameWidth, int frameHeight, int pcWidth, int pcHeight) {
        double scale = Math.min((double) frameWidth / pcWidth, (double) frameHeight / pcHeight);
        width = (float) (pcWidth * scale / frameWidth);
        height = (float) (pcHeight * scale / frameHeight);
        left = (1 - width) / 2;
        top = (1 - height) / 2;
    }

    public float[] toFrame(float x, float y) {
        return new float[] {left + x * width, top + y * height};
    }

    /** @return the position in the PC picture, or null in the bars around it */
    public float[] toPicture(float x, float y) {
        float px = (x - left) / width;
        float py = (y - top) / height;
        return px < 0 || px > 1 || py < 0 || py > 1 ? null : new float[] {px, py};
    }
}
