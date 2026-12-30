package com.focusdrive.app

import com.focusdrive.app.game.WorkingMemoryEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class WorkingMemoryEngineTest {

    @Test
    fun generatedNBackSequenceFlagsMatchesAccurately() {
        val seq = WorkingMemoryEngine.generateSequence(length = 24, nLevel = 2, targetMatchRate = 0.35, random = Random(42))
        assertEquals(24, seq.size)
        for (i in seq.indices) {
            if (i < 2) {
                assertFalse(seq[i].isMatch)
            } else if (seq[i].isMatch) {
                assertEquals(seq[i - 2].symbol, seq[i].symbol)
            } else {
                assertTrue(seq[i - 2].symbol != seq[i].symbol)
            }
        }
    }

    @Test
    fun summaryCalculatesAccuracyAndMeanRt() {
        val s = WorkingMemoryEngine.buildSummary(
            id = "wm_1",
            dateIso = "2026-12-20T00:00:00Z",
            nLevel = 1,
            hits = 4,
            misses = 1,
            falseAlarms = 1,
            correctRejects = 10,
            reactionTimesMs = listOf(400, 600, 500, 500)
        )
        assertEquals(16, s.totalTrials)
        assertEquals(88, s.accuracyPct)
        assertEquals(500, s.avgRtMs)
    }
}
