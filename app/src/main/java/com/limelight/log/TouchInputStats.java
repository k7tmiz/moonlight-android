package com.limelight.log;

/** UI-thread counters, partitioned by the view/handler that actually accepted the event. */
public final class TouchInputStats {
    public enum Route { MAPPED, NATIVE, MOUSE, GESTURE_PAD, DISABLED, UNGRABBED }

    private final int[] downs = new int[Route.values().length];
    private final int[] moves = new int[downs.length];
    private final int[] cancels = new int[downs.length];
    private long lastEventMs = -1;
    private long maxDelayMs;

    // MotionEvent.getEventTime() and uptimeMillis() use the same time base.
    public void record(Route route, int action, long eventMs, long nowMs) {
        switch (action) {
            case 0: // DOWN
            case 5: // POINTER_DOWN
                downs[route.ordinal()]++;
                break;
            case 2: // MOVE
                moves[route.ordinal()]++;
                break;
            case 3: // CANCEL
                cancels[route.ordinal()]++;
                break;
            default:
                return;
        }
        lastEventMs = eventMs;
        maxDelayMs = Math.max(maxDelayMs, nowMs - eventMs);
    }

    public String drain(long nowMs) {
        if (lastEventMs < 0) {
            return null;
        }
        StringBuilder text = new StringBuilder("lastEventAgeMs=").append(Math.max(0, nowMs - lastEventMs))
                .append(", maxDispatchDelayMs=").append(maxDelayMs);
        for (Route route : Route.values()) {
            int i = route.ordinal();
            if (downs[i] + moves[i] + cancels[i] > 0) {
                text.append(", ").append(route).append("={down=").append(downs[i])
                        .append(", move=").append(moves[i]).append(", cancel=").append(cancels[i]).append('}');
                downs[i] = moves[i] = cancels[i] = 0;
            }
        }
        lastEventMs = -1;
        maxDelayMs = 0;
        return text.toString();
    }
}
