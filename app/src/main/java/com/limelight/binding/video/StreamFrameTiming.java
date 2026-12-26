package com.limelight.binding.video;

/** Per-session maxima between log samples. No allocations on the decoder or renderer paths. */
final class StreamFrameTiming {
    private long lastReceive = -1;
    private long lastSubmit = -1;
    private long lastRelease = -1;
    private long maxReceiveGap;
    private long maxAssembly;
    private long maxSubmitGap;
    private long maxReleaseGap;
    private long maxReleaseAt = -1;
    private int missing;

    // Core timestamps have a different origin from Android uptime. Only subtract like clocks.
    synchronized void onFrame(long receiveMs, long enqueueMs, long uptimeMs, int skipped) {
        if (lastReceive >= 0) {
            maxReceiveGap = Math.max(maxReceiveGap, receiveMs - lastReceive);
            maxSubmitGap = Math.max(maxSubmitGap, uptimeMs - lastSubmit);
        }
        lastReceive = receiveMs;
        lastSubmit = uptimeMs;
        maxAssembly = Math.max(maxAssembly, enqueueMs - receiveMs);
        missing += Math.max(0, skipped);
    }

    // Output submitted to the Surface, not proof of presentation on the display.
    synchronized void onRelease(long uptimeMs) {
        if (lastRelease >= 0 && uptimeMs - lastRelease > maxReleaseGap) {
            maxReleaseGap = uptimeMs - lastRelease;
            maxReleaseAt = uptimeMs;
        }
        lastRelease = uptimeMs;
    }

    synchronized void reset() {
        lastReceive = lastSubmit = lastRelease = -1;
        clearWindow();
    }

    synchronized String drain(long nowMs) {
        String result = "maxReceiveGapMs=" + maxReceiveGap + ", maxAssemblyMs=" + maxAssembly
                + ", maxSubmitGapMs=" + maxSubmitGap + ", maxReleaseGapMs=" + maxReleaseGap
                + ", maxReleaseGapAgeMs=" + age(nowMs, maxReleaseAt)
                + ", lastReleaseAgeMs=" + age(nowMs, lastRelease) + ", missingFrames=" + missing;
        clearWindow();
        return result;
    }

    private static long age(long nowMs, long timeMs) {
        return timeMs < 0 ? -1 : Math.max(0, nowMs - timeMs);
    }

    private void clearWindow() {
        maxReceiveGap = maxAssembly = maxSubmitGap = maxReleaseGap = 0;
        maxReleaseAt = -1;
        missing = 0;
    }
}
