package com.limelight.binding.input.virtual_controller.keyboard;

import java.util.HashMap;
import java.util.Map;

/**
 * Presses mapped to a fixed position of the PC picture. Coordinates are normalized to the video
 * frame (0..1), so phone resolution, black bars and control layout never affect them.
 *
 * <p>Native touch gives every control its own contact. The mouse fallback has a single cursor and
 * left button, so the most recent control owns it and an older one is released first.</p>
 */
public final class HostPointInput {
    public enum Phase { DOWN, MOVE, UP, CANCEL }

    public interface Transport {
        /** @return false if the host does not accept native touch. */
        boolean touch(Phase phase, int pointerId, float x, float y);

        void mousePosition(float x, float y);

        void mouseButton(boolean down);
    }

    /** Android pointer ids stay below 32, so mapped contacts never collide with direct touches. */
    static final int FIRST_POINTER_ID = 64;

    private static final class Contact {
        boolean touch;
        float x, y;
    }

    private final Transport transport;
    private final Map<Integer, Contact> contacts = new HashMap<>();
    private Integer mouseOwner;

    public HostPointInput(Transport transport) {
        this.transport = transport;
    }

    public void press(int slot, float x, float y, boolean preferTouch) {
        release(slot, true);
        Contact contact = new Contact();
        contact.x = clamp(x);
        contact.y = clamp(y);
        contact.touch = preferTouch
                && transport.touch(Phase.DOWN, FIRST_POINTER_ID + slot, contact.x, contact.y);
        contacts.put(slot, contact);
        if (!contact.touch) {
            if (mouseOwner != null) {
                transport.mouseButton(false);
            }
            mouseOwner = slot;
            transport.mousePosition(contact.x, contact.y);
            transport.mouseButton(true);
        }
    }

    public void move(int slot, float x, float y) {
        Contact contact = contacts.get(slot);
        if (contact == null) {
            return;
        }
        contact.x = clamp(x);
        contact.y = clamp(y);
        if (contact.touch) {
            transport.touch(Phase.MOVE, FIRST_POINTER_ID + slot, contact.x, contact.y);
        } else if (isMouseOwner(slot)) {
            transport.mousePosition(contact.x, contact.y);
        }
    }

    public void release(int slot, boolean cancelled) {
        Contact contact = contacts.remove(slot);
        if (contact == null) {
            return;
        }
        if (contact.touch) {
            transport.touch(cancelled ? Phase.CANCEL : Phase.UP, FIRST_POINTER_ID + slot,
                    contact.x, contact.y);
        } else if (isMouseOwner(slot)) {
            mouseOwner = null;
            transport.mouseButton(false);
        }
    }

    private boolean isMouseOwner(int slot) {
        return mouseOwner != null && mouseOwner == slot;
    }

    static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }
}
