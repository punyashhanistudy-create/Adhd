package com.focusdrive.app

import com.focusdrive.app.game.AttentionScoring
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class AttentionScoringTest {

    @Test
    fun probitMatchesKnownQuantiles() {
        assertEquals(0.0, AttentionScoring.probit(0.5), 1e-4)
        assertEquals(1.64485, AttentionScoring.probit(0.95), 1e-3)
        assertEquals(-1.64485, AttentionScoring.probit(0.05), 1e-3)
        assertEquals(2.32635, AttentionScoring.probit(0.99), 1e-3)
    }

    @Test
    fun metricsFiltersSub150msGuessesAndAppliesLogLinearCorrection() {
        val trials = listOf(
            AttentionScoring.Trial(isTarget = true, rtMs = 110.0), // guess -> excluded
            AttentionScoring.Trial(isTarget = true, rtMs = 400.0),
            AttentionScoring.Trial(isTarget = true, rtMs = 500.0),
            AttentionScoring.Trial(isTarget = true, rtMs = null),
            AttentionScoring.Trial(isTarget = false, rtMs = null),
            AttentionScoring.Trial(isTarget = false, rtMs = 350.0)
        )
        val m = AttentionScoring.metrics(trials)
        assertNotNull(m)
        m!!
        assertEquals(50.0, m.accuracy, 0.01)
        assertEquals(50.0, m.omissions, 0.01)
        assertEquals(50.0, m.commissions, 0.01)
        assertEquals(450.0, m.meanRt!!, 0.01)
        assertEquals(70.71, m.rtSd!!, 0.1)
        assertTrue(m.dPrime.isFinite())
    }

    @Test
    fun gameScoreAndCompositeZBehaveAsExpected() {
        val trials = (0 until 40).map { i ->
            val isTarget = i % 2 == 0
            AttentionScoring.Trial(
                isTarget = isTarget,
                rtMs = if (isTarget) 400.0 + (i % 4) * 10.0 else null
            )
        }
        val ref = AttentionScoring.ReferenceNorms(
            rtH1 = AttentionScoring.RefBand(mean = 450.0, sd = 25.0),
            dPrimeH2 = AttentionScoring.RefBand(mean = 2.5, sd = 0.4),
            rtSd = AttentionScoring.RefBand(mean = 30.0, sd = 10.0)
        )
        val res = AttentionScoring.scoreSession(trials, baseline = 80, ref = ref)
        assertNotNull(res.score)
        assertTrue(res.score!! >= 90)
        assertEquals("Improving", res.progress)
        assertNotNull(res.compositeZ)
        assertTrue(res.compositeZ!! > 1.0)

        assertNull(AttentionScoring.compositeZ(trials, null))
    }

    @Test
    fun progressLabelThresholdsWork() {
        assertEquals("Not enough data", AttentionScoring.progressLabel(null, 75))
        assertEquals("Not enough data", AttentionScoring.progressLabel(80, null))
        assertEquals("Improving", AttentionScoring.progressLabel(85, 80))
        assertEquals("Lower today", AttentionScoring.progressLabel(75, 80))
        assertEquals("Stable", AttentionScoring.progressLabel(82, 80))
    }

    @Test
    fun levelsMakeBlockAndNextLevelFollowSpec() {
        val l1 = AttentionScoring.levelSettings(1)
        assertEquals(1000L, l1.showMs)
        assertEquals(1500L, l1.windowMs)
        assertEquals(1000L, l1.gapMs)

        val l10 = AttentionScoring.levelSettings(10)
        assertEquals(460L, l10.showMs)
        assertEquals(780L, l10.windowMs)
        assertEquals(550L, l10.gapMs)

        val block = AttentionScoring.makeBlock(3, 40, Random(42))
        assertEquals(40, block.size)
        assertEquals(20, block.count { it })
        assertEquals(20, block.count { !it })

        val highResult = AttentionScoring.ScoredSessionResult(
            metrics = AttentionScoring.AttentionMetrics(90.0, 10.0, 10.0, 420.0, 40.0, 2.8),
            score = 88, compositeZ = null, progress = "Improving", rtH1Mean = 420.0, dPrimeH2 = 2.8, totalTrials = 40
        )
        assertEquals(6, AttentionScoring.nextLevel(5, highResult))
        assertEquals(10, AttentionScoring.nextLevel(10, highResult))

        val lowResult = highResult.copy(score = 52)
        assertEquals(4, AttentionScoring.nextLevel(5, lowResult))
        assertEquals(1, AttentionScoring.nextLevel(1, lowResult))

        val holdResult = highResult.copy(score = 72)
        assertEquals(5, AttentionScoring.nextLevel(5, holdResult))
        assertTrue(abs(AttentionScoring.speedForLevel(10)) > abs(AttentionScoring.speedForLevel(1)))
    }
}
