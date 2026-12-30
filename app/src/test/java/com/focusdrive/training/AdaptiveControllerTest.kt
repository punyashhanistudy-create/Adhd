package com.focusdrive.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveControllerTest {

    @Test
    fun requiresMinimum20ValidTrialsBeforeAdjusting() {
        val current = 3.0f
        val next = AdaptiveController.update(current, TrainingObservation(accuracy = 0.99, validTrials = 19, medianRtMs = 420.0))
        assertEquals(current, next, 0.0001f)
    }

    @Test
    fun adjustsOnlyTargetDomainAndBoundsToRange() {
        val start = DifficultyVector(
            sustainedAttention = 3f,
            inhibition = 3f,
            flexibility = 4f,
            workingMemory = 2f,
            motor = 5f,
            temporalPressure = 3f
        )
        val updated = AdaptiveController.updateDomain(
            start,
            DifficultyVector.DOMAIN_INHIBITION,
            TrainingObservation(accuracy = 0.60, validTrials = 25, medianRtMs = 450.0)
        )
        assertEquals(2.8f, updated.inhibition, 0.001f)
        // Other dimensions MUST remain untouched
        assertEquals(3f, updated.sustainedAttention, 0.001f)
        assertEquals(4f, updated.flexibility, 0.001f)
        assertEquals(2f, updated.workingMemory, 0.001f)
        assertEquals(5f, updated.motor, 0.001f)
        assertEquals(3f, updated.temporalPressure, 0.001f)

        assertEquals(10f, AdaptiveController.update(9.9f, TrainingObservation(0.95, 25, 420.0)), 0.001f)
        assertEquals(1f, AdaptiveController.update(1.1f, TrainingObservation(0.50, 25, 420.0)), 0.001f)
    }

    @Test
    fun statefulControllerEnforcesHysteresisAndLogsHistory() {
        val s0 = DimensionState(domain = DifficultyVector.DOMAIN_INHIBITION, currentLevel = 3.0f)
        val s1 = AdaptiveController.evaluateDimension(s0, TrainingObservation(0.95, 24, 420.0), nowMs = 1000L)
        // First qualifying window arms hysteresis — level must NOT jump yet
        assertEquals(3.0f, s1.currentLevel, 0.001f)
        assertEquals(0, s1.history.size)

        val s2 = AdaptiveController.evaluateDimension(s1, TrainingObservation(0.94, 24, 410.0), nowMs = 2000L)
        assertEquals(3.2f, s2.currentLevel, 0.001f)
        assertEquals(1, s2.history.size)

        // Speed-accuracy trade-off (rushed fast RT + low accuracy) eases difficulty after hysteresis
        val t1 = AdaptiveController.evaluateDimension(s2, TrainingObservation(0.72, 24, 240.0), nowMs = 3000L)
        val t2 = AdaptiveController.evaluateDimension(t1, TrainingObservation(0.71, 24, 235.0), nowMs = 4000L)
        assertEquals(3.0f, t2.currentLevel, 0.001f)
        assertTrue(t2.history.last().reason.contains("Speed-accuracy"))
    }
}
