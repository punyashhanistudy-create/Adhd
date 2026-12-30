package com.focusdrive.assessment

import com.focusdrive.cognitive.TrialType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssessmentProtocolsTest {

    @Test
    fun seededSequencesAreStrictlyReproducible() {
        val a = AssessmentProtocols.generateSequence(AssessmentProtocols.CPT_SUSTAINED, seed = 12345L)
        val b = AssessmentProtocols.generateSequence(AssessmentProtocols.CPT_SUSTAINED, seed = 12345L)
        assertEquals(a, b)
    }

    @Test
    fun separatesPracticeAndScoredTrialsAcrossAllProtocols() {
        for (protocol in AssessmentProtocols.ALL_PROTOCOLS) {
            val seq = AssessmentProtocols.generateSequence(protocol)
            val practice = seq.filter { it.isPractice }
            val scored = seq.filterNot { it.isPractice }
            assertEquals(protocol.practiceTrials, practice.size)
            assertEquals(protocol.scoredTrials, scored.size)
            assertTrue(protocol.fixedDifficulty in 1f..10f)
        }
    }

    @Test
    fun nBackProtocolsAreFlaggedBetaAndGenerateValidMatches() {
        assertTrue(AssessmentProtocols.N_BACK_1.isExperimentalBeta)
        assertTrue(AssessmentProtocols.N_BACK_2.isExperimentalBeta)
        assertFalse(AssessmentProtocols.CPT_SUSTAINED.isExperimentalBeta)

        val seq = AssessmentProtocols.generateSequence(AssessmentProtocols.N_BACK_1, seed = 99L)
            .filterNot { it.isPractice }
        for (i in seq.indices) {
            if (seq[i].trialType == TrialType.N_BACK_MATCH) {
                assertTrue(i >= 1)
                assertEquals(seq[i - 1].glyphLabel, seq[i].glyphLabel)
            }
        }
    }
}
