package com.focusdrive.app.game

import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure working-memory (N-back) and processing-speed sequence engine.
 * Can run standalone in the Train tab OR as an optional dual-task cue during 3D driving.
 */
object WorkingMemoryEngine {
    val SYMBOLS: List<String> = listOf("A", "B", "C", "D", "K", "M", "S", "T")

    data class NBackSequenceItem(
        val index: Int,
        val symbol: String,
        val isMatch: Boolean
    )

    fun generateSequence(
        length: Int,
        nLevel: Int = 2,
        targetMatchRate: Double = 0.30,
        random: Random = Random.Default
    ): List<NBackSequenceItem> {
        val safeN = nLevel.coerceIn(1, 3)
        val safeLen = length.coerceAtLeast(safeN + 2)
        val items = mutableListOf<NBackSequenceItem>()

        for (i in 0 until safeLen) {
            val canMatch = i >= safeN
            val makeMatch = canMatch && random.nextDouble() < targetMatchRate
            val sym = if (makeMatch) {
                items[i - safeN].symbol
            } else {
                val avoid = if (canMatch) items[i - safeN].symbol else null
                val choices = if (avoid != null) SYMBOLS.filter { it != avoid } else SYMBOLS
                choices[random.nextInt(choices.size)]
            }
            items.add(NBackSequenceItem(index = i, symbol = sym, isMatch = makeMatch))
        }
        return items
    }

    fun pickNextSymbol(
        history: List<String>,
        nLevel: Int = 1,
        matchProbability: Double = 0.32,
        random: Random = Random.Default
    ): Pair<String, Boolean> {
        val safeN = nLevel.coerceIn(1, 2)
        val canMatch = history.size >= safeN
        val isMatch = canMatch && random.nextDouble() < matchProbability
        val sym = if (isMatch) {
            history[history.size - safeN]
        } else {
            val avoid = if (canMatch) history[history.size - safeN] else null
            val pool = if (avoid != null) SYMBOLS.filter { it != avoid } else SYMBOLS
            pool[random.nextInt(pool.size)]
        }
        return sym to isMatch
    }

    fun buildSummary(
        id: String,
        dateIso: String,
        nLevel: Int,
        hits: Int,
        misses: Int,
        falseAlarms: Int,
        correctRejects: Int,
        reactionTimesMs: List<Int>
    ): WorkingMemorySummary {
        val total = hits + misses + falseAlarms + correctRejects
        val acc = if (total == 0) 0 else (((hits + correctRejects).toDouble() / total) * 100.0).roundToInt()
        return WorkingMemorySummary(
            id = id,
            dateIso = dateIso,
            nLevel = nLevel,
            totalTrials = total,
            hits = hits,
            misses = misses,
            falseAlarms = falseAlarms,
            correctRejects = correctRejects,
            avgRtMs = AdaptiveEngine.computeMeanInt(reactionTimesMs),
            accuracyPct = acc
        )
    }
}
