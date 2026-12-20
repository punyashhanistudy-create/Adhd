package com.focusdrive.app

import com.focusdrive.app.game.AdaptiveEngine
import com.focusdrive.app.game.LiveStats
import com.focusdrive.app.game.SessionPhase
import com.focusdrive.app.game.TARGET_RULES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun adaptiveStepUpAndStepDownClampProperly() {
        val up = AdaptiveEngine.evaluateAdaptiveDifficulty(
            9.8,
            AdaptiveEngine.AdaptiveWindow(hits = 10, misses = 0, falseAlarms = 0, correctRejects = 6, collisions = 0, avgReactionMs = 600)
        )
        assertEquals(AdaptiveEngine.MAX_DIFFICULTY, up.nextLevel, 0.001)

        val down = AdaptiveEngine.evaluateAdaptiveDifficulty(
            1.1,
            AdaptiveEngine.AdaptiveWindow(hits = 1, misses = 6, falseAlarms = 3, correctRejects = 1, collisions = 2, avgReactionMs = 1500)
        )
        assertEquals(AdaptiveEngine.MIN_DIFFICULTY, down.nextLevel, 0.001)
    }

    @Test
    fun ruleSwitchNeverRepeatsCurrentRule() {
        val first = TARGET_RULES[0]
        val next = AdaptiveEngine.pickNextTargetRule(first, 0.4)
        assertNotEquals(first.id, next.id)
    }

    @Test
    fun signalDetectionMetricsCalculateAccurately() {
        val stats = LiveStats(
            targetHits = 18,
            targetMisses = 2,
            distractorFalseAlarms = 1,
            distractorCorrectRejects = 15,
            nogoErrors = 0,
            nogoCorrectRejects = 6,
            obstaclesDodged = 8,
            collisions = 0,
            reactionTimesMs = mutableListOf(520, 610, 580, 640)
        )
        val dPrime = AdaptiveEngine.computeDPrime(stats)
        assertTrue(dPrime > 1.8)
        assertEquals(10, AdaptiveEngine.computeOmissionRatePct(stats))
        assertTrue(AdaptiveEngine.computeStdDev(stats.reactionTimesMs) > 0)
        assertEquals("Peak Focus", AdaptiveEngine.computeInGameTier(AdaptiveEngine.computeOverallAccuracyPct(stats), dPrime))
    }
}
