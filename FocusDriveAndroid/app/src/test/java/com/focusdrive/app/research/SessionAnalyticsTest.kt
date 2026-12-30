package com.focusdrive.app.research

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionAnalyticsTest {

    @Test
    fun computesSeparateMetricsWithoutCombining() {
        val nsPerSec = 1_000_000_000L
        val events = listOf(
            // Block 0: distractor active from 1s to 10s
            TrialEvent(1 * nsPerSec, EventType.SPAWN, 10, "distractor"),
            TrialEvent(5 * nsPerSec, EventType.CONTACT, 1, "target", rtMs = 740.0),
            TrialEvent(8 * nsPerSec, EventType.OMISSION, 2, "target"),
            TrialEvent(10 * nsPerSec, EventType.AVOID, 10, "distractor"),
            // Outside distractor interval
            TrialEvent(20 * nsPerSec, EventType.CONTACT, 3, "target", rtMs = 680.0),
            TrialEvent(25 * nsPerSec, EventType.CONTACT, 11, "nogo"),
            // Tap prompts (true RT)
            TrialEvent(30 * nsPerSec, EventType.TAP_RESPONSE, 100, "tap_go", rtMs = 420.0),
            TrialEvent(35 * nsPerSec, EventType.TAP_RESPONSE, 101, "tap_go", rtMs = 520.0),
            TrialEvent(40 * nsPerSec, EventType.PREMATURE, 0, "none"),
            TrialEvent(45 * nsPerSec, EventType.FRAME_DROP, 0, "frame", value = 33.4),
            TrialEvent(50 * nsPerSec, EventType.PAUSE, 0, "user_pause"),
            // Block 1: target missed
            TrialEvent(70 * nsPerSec, EventType.OMISSION, 4, "target")
        )

        val m = SessionAnalytics.compute(events, totalDurationSec = 120)
        // Targets: 2 hits + 2 tapHits = 4 hits out of (2+1+2+0)=5 targets
        assertEquals(0.8, m.hitRate!!, 1e-9)
        assertEquals(0.2, m.omissionRate!!, 1e-9)
        // Non-targets: 1 contact (nogo) / (1 contact + 1 avoid) = 0.5
        assertEquals(0.5, m.commissionRate!!, 1e-9)
        assertNotNull(m.dPrime)
        assertNotNull(m.criterionC)

        // True tap RT uses ONLY TAP_RESPONSE (420, 520)
        assertEquals(470.0, m.tapRtMeanMs!!, 1e-9)
        assertEquals(470.0, m.tapRtMedianMs!!, 1e-9)
        assertEquals(70.710678, m.tapRtSdMs!!, 1e-4)
        assertNull(m.exGaussianMu) // n=2 < 30

        // Interception latency uses ONLY target CONTACT (740, 680)
        assertEquals(710.0, m.interceptionLatencyMeanMs!!, 1e-9)
        assertEquals(710.0, m.interceptionLatencyMedianMs!!, 1e-9)

        // Distractor overlap: during 1..10s -> 1 hit, 1 miss (0.5); outside -> 2 hits, 1 miss (0.6667)
        assertEquals(0.5, m.hitRateWithDistractor!!, 1e-9)
        assertEquals(2.0 / 3.0, m.hitRateWithoutDistractor!!, 1e-9)

        // Block 0: 4 hits / 5 targets = 0.8; Block 1: 0/1 = 0.0 -> slope = -0.8
        assertEquals(0.8, m.blockHitRates[0]!!, 1e-9)
        assertEquals(0.0, m.blockHitRates[1]!!, 1e-9)
        assertEquals(-0.8, m.vigilanceDecrementSlope!!, 1e-9)

        assertEquals(1, m.prematureTaps)
        assertEquals(1, m.frameDrops)
        assertEquals(1, m.pauses)
        assertTrue(SessionAnalytics.DATA_DICTIONARY.any { it.field == "interception_latency_ms" })
    }
}
