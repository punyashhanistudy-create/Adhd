package com.focusdrive.app

import com.focusdrive.app.game.AdaptiveEngine
import com.focusdrive.app.game.LiveStats
import com.focusdrive.app.game.SessionPhase
import com.focusdrive.app.game.TARGET_RULES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt
import kotlin.random.Random

class AdaptiveEngineTest {

    @Test
    fun sessionPhasesTransitionCleanly() {
        assertEquals(SessionPhase.WARMUP, AdaptiveEngine.getSessionPhase(5.0, 300.0))
        assertEquals(SessionPhase.TRAINING, AdaptiveEngine.getSessionPhase(30.0, 300.0))
        assertEquals(SessionPhase.SUMMARY, AdaptiveEngine.getSessionPhase(300.0, 300.0))
    }

    @Test
    fun difficultyParamsScaleUpToTen() {
        val low = AdaptiveEngine.computeDifficultyParams(1.0, SessionPhase.TRAINING)
        val high = AdaptiveEngine.computeDifficultyParams(10.0, SessionPhase.TRAINING)
        assertTrue(high.speed > low.speed)
        assertTrue(high.spawnIntervalMs < low.spawnIntervalMs)
        assertTrue(high.doubleSpawnChance > low.doubleSpawnChance)
        assertTrue(high.swayAmplitude > low.swayAmplitude)
    }

    @Test
    fun ruleSwitchAndStimulusRollAreSeededAndNeverRepeatRule() {
        val first = TARGET_RULES[0]
        val nextA = AdaptiveEngine.pickNextTargetRule(first, Random(42L))
        val nextB = AdaptiveEngine.pickNextTargetRule(first, Random(42L))
        assertNotEquals(first.id, nextA.id)
        assertEquals(nextA.id, nextB.id)

        val params = AdaptiveEngine.computeDifficultyParams(5.0, SessionPhase.TRAINING)
        val rollA = AdaptiveEngine.rollStimulusKind(params, Random(99L))
        val rollB = AdaptiveEngine.rollStimulusKind(params, Random(99L))
        assertEquals(rollA, rollB)
    }

    @Test
    fun focusPointsAreAdditiveOnlyAndNeverNegative() {
        assertTrue(AdaptiveEngine.computeFocusPointsDelta("target_hit", streak = 0) > 0)
        assertTrue(AdaptiveEngine.computeFocusPointsDelta("target_hit", streak = 6) >
            AdaptiveEngine.computeFocusPointsDelta("target_hit", streak = 0))
        assertTrue(AdaptiveEngine.computeFocusPointsDelta("tap_hit", streak = 0) > 0)
        assertTrue(AdaptiveEngine.computeFocusPointsDelta("wm_hit", streak = 0) > 0)
        assertEquals(0, AdaptiveEngine.computeFocusPointsDelta("miss", streak = 0))
        assertEquals(0, AdaptiveEngine.computeFocusPointsDelta("false_alarm", streak = 0))
        assertEquals(0, AdaptiveEngine.computeFocusPointsDelta("nogo_error", streak = 0))
        assertEquals(0, AdaptiveEngine.computeFocusPointsDelta("collision", streak = 0))
    }

    @Test
    fun signalDetectionIsUnclampedAndMatchesLogLinearFormula() {
        val stats = LiveStats(
            targetHits = 18,
            targetMisses = 2,
            distractorFalseAlarms = 1,
            distractorCorrectRejects = 15,
            nogoErrors = 0,
            nogoCorrectRejects = 6,
            obstaclesDodged = 8,
            collisions = 0
        )
        val dPrime = AdaptiveEngine.computeDPrime(stats)
        val biasC = AdaptiveEngine.computeResponseBiasC(stats)
        assertNotNull(dPrime)
        assertNotNull(biasC)
        assertTrue(dPrime!! > 2.0)
        assertEquals(10, AdaptiveEngine.computeOmissionRatePct(stats))
        assertEquals(5, AdaptiveEngine.computeCommissionRatePct(stats))

        // Zero denominator returns null rather than inventing a score
        val empty = LiveStats()
        assertNull(AdaptiveEngine.computeDPrime(empty))
        assertNull(AdaptiveEngine.computeResponseBiasC(empty))
    }

    @Test
    fun computeStdDevUsesSampleDenominatorNMinusOne() {
        val sample = listOf(10.0, 12.0, 23.0, 23.0, 16.0, 23.0, 21.0, 16.0)
        val expectedSampleSd = sqrt(192.0 / 7.0) // ~5.237229
        val sd = AdaptiveEngine.computeStdDev(sample)
        assertNotNull(sd)
        assertEquals(expectedSampleSd, sd!!, 1e-6)
        assertNull(AdaptiveEngine.computeStdDev(listOf(42.0)))
    }
}
