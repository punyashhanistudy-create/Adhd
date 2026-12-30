package com.focusdrive.app.game

import kotlin.math.max

enum class FocusTimerPhase {
    IDLE,
    FOCUS,
    BREAK,
    PAUSED,
    COMPLETE
}

enum class BreathPhase(val label: String, val instruction: String, val durationSec: Int) {
    INHALE("Inhale", "Breathe in gently through your nose", 4),
    HOLD_IN("Hold", "Soften your shoulders", 4),
    EXHALE("Exhale", "Release slowly", 4),
    HOLD_OUT("Rest", "Notice your posture and gaze", 4)
}

data class FocusTimerState(
    val taskTitle: String = "Deep Work Block",
    val phase: FocusTimerPhase = FocusTimerPhase.IDLE,
    val previousActivePhase: FocusTimerPhase = FocusTimerPhase.FOCUS,
    val plannedFocusMinutes: Int = 25,
    val plannedBreakMinutes: Int = 5,
    val remainingSec: Int = 25 * 60,
    val elapsedFocusSec: Int = 0,
    val interruptions: Int = 0,
    val recoveryNote: String = ""
) {
    val totalPhaseSec: Int
        get() = when (phase) {
            FocusTimerPhase.BREAK -> max(1, plannedBreakMinutes * 60)
            FocusTimerPhase.PAUSED -> max(
                1,
                if (previousActivePhase == FocusTimerPhase.BREAK) plannedBreakMinutes * 60 else plannedFocusMinutes * 60
            )
            else -> max(1, plannedFocusMinutes * 60)
        }

    val progressFraction: Float
        get() = (1f - remainingSec.toFloat() / totalPhaseSec.toFloat()).coerceIn(0f, 1f)
}

/**
 * Pure, unit-testable state machine for flexible focus sessions, breaks,
 * distraction recovery, interruption logging, and box-breathing attention resets.
 */
object FocusSessionEngine {

    fun start(
        taskTitle: String,
        focusMinutes: Int,
        breakMinutes: Int
    ): FocusTimerState {
        val safeFocus = focusMinutes.coerceIn(1, 90)
        val safeBreak = breakMinutes.coerceIn(1, 30)
        return FocusTimerState(
            taskTitle = taskTitle.ifBlank { "Focus Session" },
            phase = FocusTimerPhase.FOCUS,
            previousActivePhase = FocusTimerPhase.FOCUS,
            plannedFocusMinutes = safeFocus,
            plannedBreakMinutes = safeBreak,
            remainingSec = safeFocus * 60,
            elapsedFocusSec = 0,
            interruptions = 0,
            recoveryNote = ""
        )
    }

    fun tick(state: FocusTimerState, deltaSec: Int = 1): FocusTimerState {
        if (state.phase != FocusTimerPhase.FOCUS && state.phase != FocusTimerPhase.BREAK) return state
        val step = max(1, deltaSec)
        val nextRemaining = max(0, state.remainingSec - step)
        val addedFocus = if (state.phase == FocusTimerPhase.FOCUS) step else 0

        if (nextRemaining > 0) {
            return state.copy(
                remainingSec = nextRemaining,
                elapsedFocusSec = state.elapsedFocusSec + addedFocus
            )
        }

        return if (state.phase == FocusTimerPhase.FOCUS) {
            // Transition gently into restorative break
            state.copy(
                phase = FocusTimerPhase.BREAK,
                previousActivePhase = FocusTimerPhase.BREAK,
                remainingSec = state.plannedBreakMinutes * 60,
                elapsedFocusSec = state.elapsedFocusSec + addedFocus
            )
        } else {
            state.copy(
                phase = FocusTimerPhase.COMPLETE,
                remainingSec = 0
            )
        }
    }

    fun pause(state: FocusTimerState): FocusTimerState {
        if (state.phase != FocusTimerPhase.FOCUS && state.phase != FocusTimerPhase.BREAK) return state
        return state.copy(phase = FocusTimerPhase.PAUSED, previousActivePhase = state.phase)
    }

    fun resume(state: FocusTimerState): FocusTimerState {
        if (state.phase != FocusTimerPhase.PAUSED) return state
        return state.copy(phase = state.previousActivePhase)
    }

    /** Logs a distraction/interruption neutrally without punitive loss of progress. */
    fun logInterruption(state: FocusTimerState, note: String = ""): FocusTimerState {
        return state.copy(
            interruptions = state.interruptions + 1,
            recoveryNote = note.ifBlank { state.recoveryNote }
        )
    }

    fun toLogRecord(state: FocusTimerState, id: String, dateIso: String): FocusSessionLog {
        return FocusSessionLog(
            id = id,
            dateIso = dateIso,
            taskTitle = state.taskTitle,
            plannedMinutes = state.plannedFocusMinutes,
            elapsedMinutes = max(1, (state.elapsedFocusSec + 30) / 60),
            interruptions = state.interruptions,
            completed = state.phase == FocusTimerPhase.COMPLETE || state.elapsedFocusSec >= state.plannedFocusMinutes * 60,
            recoveryNote = state.recoveryNote
        )
    }

    /** Computes current box-breathing phase from total elapsed seconds. */
    fun breathingPhaseAt(elapsedSec: Int): BreathPhase {
        val phases = BreathPhase.entries
        val total = phases.sumOf { it.durationSec }
        var pos = elapsedSec.coerceAtLeast(0) % total
        for (p in phases) {
            if (pos < p.durationSec) return p
            pos -= p.durationSec
        }
        return BreathPhase.INHALE
    }
}
