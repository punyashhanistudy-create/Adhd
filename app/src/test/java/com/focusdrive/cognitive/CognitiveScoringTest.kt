package com.focusdrive.cognitive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CognitiveScoringTest {

    @Test
    fun handlesEmptyDatasetGracefully() {
        val m = CognitiveScoring.calculate(emptyList())
        assertEquals(0, m.validTrialCount)
        assertNull(m.accuracy)
        assertNull(m.omissionRate)
        assertNull(m.commissionRate)
        assertNull(m.medianRtMs)
        assertNull(m.rtStandardDeviationMs)
        assertNull(m.rtCoefficientOfVariation)
    }

    @Test
    fun excludesPracticeDuplicatesInvalidTimestampsAndInterrupted() {
        val trials = listOf(
            CognitiveTrial("p1", CognitiveDomain.INHIBITORY_CONTROL, TrialType.GO, 0, 400, true, true, 0f, 1f, 3f, isPractice = true),
            CognitiveTrial("t1", CognitiveDomain.INHIBITORY_CONTROL, TrialType.GO, 1000, 400, true, true, 0f, 1f, 3f),
            CognitiveTrial("t1", CognitiveDomain.INHIBITORY_CONTROL, TrialType.GO, 1000, 420, true, true, 0f, 1f, 3f), // duplicate
            CognitiveTrial("t2", CognitiveDomain.INHIBITORY_CONTROL, TrialType.GO, 2000, -50, true, false, 0f, 1f, 3f), // invalid ts
            CognitiveTrial("t3", CognitiveDomain.INHIBITORY_CONTROL, TrialType.GO, 3000, null, true, false, 0f, 1f, 3f, valid = false), // interrupted
            CognitiveTrial("t4", CognitiveDomain.INHIBITORY_CONTROL, TrialType.GO, 4000, 110, true, true, 0f, 1f, 3f), // premature <150ms
            CognitiveTrial("t5", CognitiveDomain.INHIBITORY_CONTROL, TrialType.GO, 5000, 3500, true, true, 0f, 1f, 3f), // late outlier >3000ms
            CognitiveTrial("t6", CognitiveDomain.INHIBITORY_CONTROL, TrialType.GO, 6000, 600, true, true, 0f, 1f, 3f),
            CognitiveTrial("t7", CognitiveDomain.INHIBITORY_CONTROL, TrialType.NO_GO, 7000, 320, false, false, 0f, 1f, 3f), // commission
            CognitiveTrial("t8", CognitiveDomain.INHIBITORY_CONTROL, TrialType.NO_GO, 8000, null, false, true, 0f, 1f, 3f)
        )
        val m = CognitiveScoring.calculate(trials)
        // Usable pool: t1, t4, t5, t6, t7, t8 (premature/late kept for trial counts, excluded from RT pool)
        assertEquals(6, m.validTrialCount)
        assertEquals(1, m.duplicateCount)
        assertEquals(1, m.invalidTimestampCount)
        assertEquals(1, m.interruptedCount)
        assertEquals(1, m.prematureCount)
        assertEquals(1, m.lateOutlierCount)
        assertEquals(3, m.excludedTrialCount)
        // Valid RT pool only contains t1 (400) and t6 (600) -> median 500
        assertEquals(500.0, m.medianRtMs!!, 0.01)
        assertEquals(0.5, m.commissionRate!!, 0.01)
        assertEquals(0.0, m.omissionRate!!, 0.01)
        assertNotNull(m.rtStandardDeviationMs)
        assertNotNull(m.rtCoefficientOfVariation)
        assertNotNull(m.dPrime)
    }

    @Test
    fun calculatesFlankerInterferenceAndSwitchCost() {
        val flanker = listOf(
            CognitiveTrial("f1", CognitiveDomain.SELECTIVE_ATTENTION, TrialType.CONGRUENT, 0, 400, true, true, 0f, 1f, 3f),
            CognitiveTrial("f2", CognitiveDomain.SELECTIVE_ATTENTION, TrialType.CONGRUENT, 1000, 420, true, true, 0f, 1f, 3f),
            CognitiveTrial("f3", CognitiveDomain.SELECTIVE_ATTENTION, TrialType.INCONGRUENT, 2000, 510, true, true, 0f, 1f, 3f),
            CognitiveTrial("f4", CognitiveDomain.SELECTIVE_ATTENTION, TrialType.INCONGRUENT, 3000, 530, true, true, 0f, 1f, 3f)
        )
        val fm = CognitiveScoring.calculate(flanker)
        assertEquals(110.0, fm.congruencyInterferenceMs!!, 0.01)

        val switching = listOf(
            CognitiveTrial("s1", CognitiveDomain.COGNITIVE_FLEXIBILITY, TrialType.REPEAT, 0, 500, true, true, 0f, 1f, 3f),
            CognitiveTrial("s2", CognitiveDomain.COGNITIVE_FLEXIBILITY, TrialType.SWITCH, 1000, 680, true, false, 0f, 1f, 3f),
            CognitiveTrial("s3", CognitiveDomain.COGNITIVE_FLEXIBILITY, TrialType.SWITCH, 2000, 650, true, true, 0f, 1f, 3f)
        )
        val sm = CognitiveScoring.calculate(switching)
        assertEquals(150.0, sm.switchCostMs!!, 0.01)
        assertEquals(50.0, sm.switchAccuracyCostPct!!, 0.01)
    }

    @Test
    fun calculatesDualTaskCostsSafely() {
        assertEquals(20.0, DualTaskScoring.accuracyCost(0.90, 0.72)!!, 0.01)
        assertEquals(25.0, DualTaskScoring.reactionTimeCost(400.0, 500.0)!!, 0.01)
        assertNull(DualTaskScoring.accuracyCost(0.0, 0.5))
        assertNull(DualTaskScoring.reactionTimeCost(0.0, 500.0))
        assertTrue(DualTaskScoring.reactionTimeCost(500.0, 450.0)!! < 0.0)
    }
}
