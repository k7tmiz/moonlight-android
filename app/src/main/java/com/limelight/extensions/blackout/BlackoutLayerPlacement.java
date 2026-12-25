package com.limelight.extensions.blackout;

/**
 * EXTENSION DEVELOPMENT [EXT-BLACKOUT-MODE] [ADDED]
 *
 * <p>Pure helper deciding where the black overlay belongs in the content view's child list.
 * {@code SurfaceView.draw()} punches a hole through everything drawn before it, so the black
 * layer must be drawn after the video views to hide them. It must also be drawn before every
 * control layer (virtual key/joystick elements and the full-keyboard view) so those stay
 * visible on top of the black frame.</p>
 */
public final class BlackoutLayerPlacement {
    private BlackoutLayerPlacement() {
    }

    /**
     * @param isControlLayer flags for the existing content children in draw order
     * @return index right before the first control layer, or the child count when there is no
     *         control layer (the black layer then becomes the topmost child)
     */
    public static int findInsertIndex(boolean[] isControlLayer) {
        if (isControlLayer == null) {
            return 0;
        }
        for (int i = 0; i < isControlLayer.length; i++) {
            if (isControlLayer[i]) {
                return i;
            }
        }
        return isControlLayer.length;
    }
}
