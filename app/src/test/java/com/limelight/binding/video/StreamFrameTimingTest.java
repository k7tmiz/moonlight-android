package com.limelight.binding.video;

import org.junit.Test;

import static org.junit.Assert.assertTrue;

public class StreamFrameTimingTest {
    @Test
    public void shortBurstSurvivesRecoveryBeforeNextSample() {
        StreamFrameTiming timing = new StreamFrameTiming();
        timing.onFrame(10, 13, 5010, 0);
        timing.onRelease(5014);
        timing.onFrame(350, 358, 5355, 19);
        timing.onRelease(5360);
        timing.onFrame(367, 368, 5370, 0);
        timing.onRelease(5374);
        String text = timing.drain(6000);
        assertTrue(text.contains("maxReceiveGapMs=340, maxAssemblyMs=8"));
        assertTrue(text.contains("maxSubmitGapMs=345, maxReleaseGapMs=346"));
        assertTrue(text.contains("maxReleaseGapAgeMs=640, lastReleaseAgeMs=626, missingFrames=19"));
    }

    @Test
    public void sampleBoundaryKeepsBaselineAndBackgroundResetDiscardsIt() {
        StreamFrameTiming timing = new StreamFrameTiming();
        timing.onFrame(1000, 1003, 2000, 0);
        timing.onRelease(2005);
        timing.drain(2010);
        timing.onFrame(1017, 1018, 2017, 0);
        timing.onRelease(2120);
        String text = timing.drain(2150);
        assertTrue(text.contains("maxReceiveGapMs=17, maxAssemblyMs=1"));
        assertTrue(text.contains("maxSubmitGapMs=17, maxReleaseGapMs=115"));
        assertTrue(timing.drain(2500).contains("maxReleaseGapAgeMs=-1, lastReleaseAgeMs=380"));
        timing.reset();
        timing.onFrame(8000, 8002, 9000, 0);
        assertTrue(timing.drain(9002).contains("maxReceiveGapMs=0, maxAssemblyMs=2, maxSubmitGapMs=0"));
        timing.onRelease(9005);
        assertTrue(timing.drain(9010).contains("maxReleaseGapMs=0"));
    }
}
