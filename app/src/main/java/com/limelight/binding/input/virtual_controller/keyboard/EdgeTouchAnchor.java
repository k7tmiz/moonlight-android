package com.limelight.binding.input.virtual_controller.keyboard;

import java.util.HashMap;
import java.util.Map;

/**
 * Lets blind swipes start in, or run into, the black bars. A contact stops at the picture edge, and
 * the distance the finger travelled past it is dropped, so moving along or back responds at once.
 */
public final class EdgeTouchAnchor {
    private final Map<Integer, float[]> offsets = new HashMap<>();

    public void begin(int pointerId) {
        offsets.put(pointerId, new float[2]);
    }

    public void end(int pointerId) {
        offsets.remove(pointerId);
    }

    public void clear() {
        offsets.clear();
    }

    /** @param bounds left, top, right, bottom; pointers without {@link #begin} stay unchanged */
    public float[] apply(int pointerId, float x, float y, float[] bounds) {
        float[] offset = offsets.get(pointerId);
        if (offset == null) {
            return new float[] {x, y};
        }
        float contactX = Math.max(bounds[0], Math.min(bounds[2], x + offset[0]));
        float contactY = Math.max(bounds[1], Math.min(bounds[3], y + offset[1]));
        offset[0] = contactX - x;
        offset[1] = contactY - y;
        return new float[] {contactX, contactY};
    }
}
