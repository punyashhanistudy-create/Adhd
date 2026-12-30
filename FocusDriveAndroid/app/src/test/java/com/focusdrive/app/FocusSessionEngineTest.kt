package com.focusdrive.app

import com.focusdrive.app.game.BreathPhase
import com.focusdrive.app.game.FocusSessionEngine
import com.focusdrive.app.game.FocusTimerPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusSessionEngineTest {

    @Test
    fun transitionsFromFocusToBreakToComplete() {
        var state = FocusSessionEngine.start("Write outline", focusMinutes = 1, breakMinutes = 1)
        assertEquals(FocusTimerPhase.FOCUS, state.phase)
        state = FocusSessionEngine.tick(state, 60)
        assertEquals(FocusTimerPhase.BREAK, state.phase)
        assertEquals(60, state.elapsedFocusSec)
        state = FocusSessionEngine.tick(state, 60)
        assertEquals(FocusTimerPhase.COMPLETE, state.phase)
    }

    @Test
    fun pauseResumeAndInterruptionLoggingPreserveProgress() {
        var state = FocusSessionEngine.start("Study notes", focusMinutes = 10, breakMinutes = 5)
        state = FocusSessionEngine.tick(state, 120)
        state = FocusSessionEngine.pause(state)
        assertEquals(FocusTimerPhase.PAUSED, state.phase)
        state = FocusSessionEngine.tick(state, 30)
        assertEquals(120, state.elapsedFocusSec) // Does not advance while paused
        state = FocusSessionEngine.logInterruption(state, "Phone call")
        assertEquals(1, state.interruptions)
        assertEquals("Phone call", state.recoveryNote)
        state = FocusSessionEngine.resume(state)
        assertEquals(FocusTimerPhase.FOCUS, state.phase)
        val log = FocusSessionEngine.toLogRecord(state, "foc_1", "2026-12-20T00:00:00Z")
        assertEquals(2, log.elapsedMinutes)
        assertEquals(1, log.interruptions)
    }

    @Test
    fun boxBreathingCyclesAcrossSixteenSeconds() {
        assertEquals(BreathPhase.INHALE, FocusSessionEngine.breathingPhaseAt(0))
        assertEquals(BreathPhase.HOLD_IN, FocusSessionEngine.breathingPhaseAt(5))
        assertEquals(BreathPhase.EXHALE, FocusSessionEngine.breathingPhaseAt(9))
        assertEquals(BreathPhase.HOLD_OUT, FocusSessionEngine.breathingPhaseAt(13))
        assertEquals(BreathPhase.INHALE, FocusSessionEngine.breathingPhaseAt(16))
        assertTrue(BreathPhase.INHALE.durationSec == 4)
    }
}
