package com.focusdrive.assessment

import com.focusdrive.cognitive.CognitiveDomain
import com.focusdrive.cognitive.TrialType
import kotlin.random.Random

/**
 * Version-controlled, fixed-difficulty standardised assessment protocol descriptor.
 * Difficulty, timing, target probability, and seeded trial sequences NEVER adapt during assessment.
 */
data class AssessmentProtocol(
    val id: String,
    val version: String,
    val domain: CognitiveDomain,
    val title: String,
    val subtitle: String,
    val instructions: String,
    val practiceTrials: Int,
    val scoredTrials: Int,
    val showMs: Long,
    val responseWindowMs: Long,
    val isiGapMs: Long,
    val fixedDifficulty: Float,
    val targetProbability: Double,
    val defaultSeed: Long,
    val isExperimentalBeta: Boolean = false,
    val nBackLevel: Int = 1
)

/** Single pre-generated stimulus cue in a reproducible assessment sequence. */
data class AssessmentStimulusItem(
    val index: Int,
    val isPractice: Boolean,
    val domain: CognitiveDomain,
    val trialType: TrialType,
    val responseExpected: Boolean,
    val expectedAction: String, // "TAP", "WITHHOLD", "LEFT", "RIGHT", "MATCH"
    val glyphLabel: String,
    val colourHex: Long,
    val ruleLabel: String,
    val distractorPresent: Boolean = false,
    val blockIndex: Int = 0
)

object AssessmentProtocols {
    const val PROTOCOL_VERSION = "2.0.0"

    val CPT_SUSTAINED = AssessmentProtocol(
        id = "cpt_v2",
        version = PROTOCOL_VERSION,
        domain = CognitiveDomain.SUSTAINED_ATTENTION,
        title = "Sustained Attention (CPT)",
        subtitle = "Fixed 20% target probability · Vigilance blocks",
        instructions = "Tap as soon as you see the CYAN STAR (● TARGET). Do NOT tap for neutral slate circles. Practice comes first; scored trials follow at fixed speed.",
        practiceTrials = 6,
        scoredTrials = 36,
        showMs = 650L,
        responseWindowMs = 1350L,
        isiGapMs = 600L,
        fixedDifficulty = 3f,
        targetProbability = 0.22,
        defaultSeed = 202501L
    )

    val GO_NOGO = AssessmentProtocol(
        id = "gonogo_v2",
        version = PROTOCOL_VERSION,
        domain = CognitiveDomain.INHIBITORY_CONTROL,
        title = "Inhibitory Control (Go/No-Go)",
        subtitle = "Fixed 70% Go / 30% No-Go · Commission tracking",
        instructions = "Tap rapidly on GREEN GO circles. Withhold your tap on RED NO-GO octagons. Fixed stimulus timing throughout.",
        practiceTrials = 6,
        scoredTrials = 30,
        showMs = 600L,
        responseWindowMs = 1200L,
        isiGapMs = 550L,
        fixedDifficulty = 3f,
        targetProbability = 0.70,
        defaultSeed = 202502L
    )

    val FLANKER = AssessmentProtocol(
        id = "flanker_v2",
        version = PROTOCOL_VERSION,
        domain = CognitiveDomain.SELECTIVE_ATTENTION,
        title = "Selective Attention (Flanker)",
        subtitle = "Congruent vs Incongruent arrows · Interference cost",
        instructions = "Focus strictly on the CENTER arrow and ignore surrounding arrows. Tap LEFT if the center points ◄, or RIGHT if it points ►.",
        practiceTrials = 6,
        scoredTrials = 28,
        showMs = 1400L,
        responseWindowMs = 1600L,
        isiGapMs = 550L,
        fixedDifficulty = 3f,
        targetProbability = 1.0,
        defaultSeed = 202503L
    )

    val TASK_SWITCH = AssessmentProtocol(
        id = "switch_v2",
        version = PROTOCOL_VERSION,
        domain = CognitiveDomain.COGNITIVE_FLEXIBILITY,
        title = "Cognitive Flexibility (Task-Switch)",
        subtitle = "Colour vs Shape rules · Switch-cost measurement",
        instructions = "Watch the rule cue above the item. Under COLOUR rule: tap CYAN (Left) or AMBER (Right). Under SHAPE rule: tap CIRCLE (Left) or DIAMOND (Right).",
        practiceTrials = 6,
        scoredTrials = 28,
        showMs = 1800L,
        responseWindowMs = 2000L,
        isiGapMs = 500L,
        fixedDifficulty = 3f,
        targetProbability = 1.0,
        defaultSeed = 202504L
    )

    val N_BACK_1 = AssessmentProtocol(
        id = "nback1_v2",
        version = PROTOCOL_VERSION,
        domain = CognitiveDomain.WORKING_MEMORY,
        title = "Working Memory (1-Back Beta)",
        subtitle = "Experimental module · Excluded from core battery",
        instructions = "Tap MATCH whenever the current letter is identical to the letter immediately BEFORE it (1-back). Otherwise wait.",
        practiceTrials = 6,
        scoredTrials = 24,
        showMs = 1100L,
        responseWindowMs = 1500L,
        isiGapMs = 600L,
        fixedDifficulty = 2f,
        targetProbability = 0.33,
        defaultSeed = 202505L,
        isExperimentalBeta = true,
        nBackLevel = 1
    )

    val N_BACK_2 = AssessmentProtocol(
        id = "nback2_v2",
        version = PROTOCOL_VERSION,
        domain = CognitiveDomain.WORKING_MEMORY,
        title = "Working Memory (2-Back Beta)",
        subtitle = "Experimental module · Excluded from core battery",
        instructions = "Tap MATCH whenever the current letter matches the letter shown TWO items earlier (2-back). Otherwise wait.",
        practiceTrials = 6,
        scoredTrials = 24,
        showMs = 1100L,
        responseWindowMs = 1500L,
        isiGapMs = 600L,
        fixedDifficulty = 4f,
        targetProbability = 0.33,
        defaultSeed = 202506L,
        isExperimentalBeta = true,
        nBackLevel = 2
    )

    val ALL_PROTOCOLS: List<AssessmentProtocol> = listOf(
        CPT_SUSTAINED,
        GO_NOGO,
        FLANKER,
        TASK_SWITCH,
        N_BACK_1,
        N_BACK_2
    )

    fun byId(id: String): AssessmentProtocol? = ALL_PROTOCOLS.find { it.id == id }

    /** Reproducible sequence generator seeded strictly by [seed] (zero adaptive modification). */
    fun generateSequence(protocol: AssessmentProtocol, seed: Long = protocol.defaultSeed): List<AssessmentStimulusItem> {
        val rng = Random(seed)
        val practice = buildPhase(protocol, protocol.practiceTrials, isPractice = true, rng = rng, startOffset = 0)
        val scored = buildPhase(protocol, protocol.scoredTrials, isPractice = false, rng = rng, startOffset = protocol.practiceTrials)
        return practice + scored
    }

    private fun buildPhase(
        p: AssessmentProtocol,
        count: Int,
        isPractice: Boolean,
        rng: Random,
        startOffset: Int
    ): List<AssessmentStimulusItem> = when (p.domain) {
        CognitiveDomain.SUSTAINED_ATTENTION -> {
            val targetCount = maxOf(1, (count * p.targetProbability).toInt())
            val flags = MutableList(count) { i -> i < targetCount }.shuffled(rng)
            flags.mapIndexed { idx, isTarget ->
                AssessmentStimulusItem(
                    index = startOffset + idx,
                    isPractice = isPractice,
                    domain = p.domain,
                    trialType = if (isTarget) TrialType.TARGET else TrialType.DISTRACTOR,
                    responseExpected = isTarget,
                    expectedAction = if (isTarget) "TAP" else "WITHHOLD",
                    glyphLabel = if (isTarget) "★" else "○",
                    colourHex = if (isTarget) 0xFF22D3EE else 0xFF64748B,
                    ruleLabel = if (isPractice) "Practice · Tap ★ only" else "Tap ★ only",
                    distractorPresent = !isTarget,
                    blockIndex = if (isPractice) -1 else (idx * 3) / maxOf(1, count)
                )
            }
        }

        CognitiveDomain.INHIBITORY_CONTROL -> {
            val goCount = maxOf(1, (count * p.targetProbability).toInt())
            val flags = MutableList(count) { i -> i < goCount }.shuffled(rng)
            flags.mapIndexed { idx, isGo ->
                AssessmentStimulusItem(
                    index = startOffset + idx,
                    isPractice = isPractice,
                    domain = p.domain,
                    trialType = if (isGo) TrialType.GO else TrialType.NO_GO,
                    responseExpected = isGo,
                    expectedAction = if (isGo) "TAP" else "WITHHOLD",
                    glyphLabel = if (isGo) "GO" else "STOP",
                    colourHex = if (isGo) 0xFF34D399 else 0xFFF43F5E,
                    ruleLabel = if (isPractice) "Practice · Tap GO, skip STOP" else "Tap GO · Withhold STOP",
                    distractorPresent = !isGo,
                    blockIndex = if (isPractice) -1 else (idx * 2) / maxOf(1, count)
                )
            }
        }

        CognitiveDomain.SELECTIVE_ATTENTION -> {
            val congCount = count / 2
            val congruents = MutableList(count) { i -> i < congCount }.shuffled(rng)
            congruents.mapIndexed { idx, isCong ->
                val centerRight = rng.nextBoolean()
                val flankRight = if (isCong) centerRight else !centerRight
                val cArrow = if (centerRight) "►" else "◄"
                val fArrow = if (flankRight) "►" else "◄"
                AssessmentStimulusItem(
                    index = startOffset + idx,
                    isPractice = isPractice,
                    domain = p.domain,
                    trialType = if (isCong) TrialType.CONGRUENT else TrialType.INCONGRUENT,
                    responseExpected = true,
                    expectedAction = if (centerRight) "RIGHT" else "LEFT",
                    glyphLabel = "$fArrow $fArrow $cArrow $fArrow $fArrow",
                    colourHex = if (isCong) 0xFF22D3EE else 0xFFF59E0B,
                    ruleLabel = if (isPractice) "Practice · Center arrow" else "Match CENTER arrow",
                    distractorPresent = !isCong,
                    blockIndex = if (isPractice) -1 else (idx * 2) / maxOf(1, count)
                )
            }
        }

        CognitiveDomain.COGNITIVE_FLEXIBILITY -> {
            var currentRule = if (rng.nextBoolean()) "COLOUR" else "SHAPE"
            List(count) { idx ->
                val isSwitch = idx > 0 && rng.nextDouble() < 0.45
                if (isSwitch) currentRule = if (currentRule == "COLOUR") "SHAPE" else "COLOUR"
                val isCyan = rng.nextBoolean()
                val isCircle = rng.nextBoolean()
                val expected = if (currentRule == "COLOUR") {
                    if (isCyan) "LEFT" else "RIGHT"
                } else {
                    if (isCircle) "LEFT" else "RIGHT"
                }
                AssessmentStimulusItem(
                    index = startOffset + idx,
                    isPractice = isPractice,
                    domain = p.domain,
                    trialType = if (isSwitch) TrialType.SWITCH else TrialType.REPEAT,
                    responseExpected = true,
                    expectedAction = expected,
                    glyphLabel = if (isCircle) "●" else "◆",
                    colourHex = if (isCyan) 0xFF22D3EE else 0xFFF59E0B,
                    ruleLabel = if (currentRule == "COLOUR") "RULE: COLOUR (Cyan=L · Amber=R)" else "RULE: SHAPE (●=L · ◆=R)",
                    distractorPresent = true,
                    blockIndex = if (isPractice) -1 else (idx * 2) / maxOf(1, count)
                )
            }
        }

        CognitiveDomain.WORKING_MEMORY -> {
            val pool = listOf("A", "B", "C", "D", "E", "H", "K", "M")
            val n = p.nBackLevel.coerceIn(1, 3)
            val stream = mutableListOf<String>()
            List(count) { idx ->
                val canMatch = idx >= n
                val isMatch = canMatch && rng.nextDouble() < p.targetProbability
                val letter = if (isMatch) {
                    stream[idx - n]
                } else {
                    val forbidden = if (canMatch) stream[idx - n] else null
                    pool.filter { it != forbidden }.random(rng)
                }
                stream.add(letter)
                AssessmentStimulusItem(
                    index = startOffset + idx,
                    isPractice = isPractice,
                    domain = p.domain,
                    trialType = if (isMatch) TrialType.N_BACK_MATCH else TrialType.N_BACK_NON_MATCH,
                    responseExpected = isMatch,
                    expectedAction = if (isMatch) "TAP" else "WITHHOLD",
                    glyphLabel = letter,
                    colourHex = 0xFF5EEAD4,
                    ruleLabel = if (isPractice) "Practice · $n-Back Match" else "$n-Back: Tap if same as $n ago",
                    distractorPresent = !isMatch,
                    blockIndex = if (isPractice) -1 else 0
                )
            }
        }

        CognitiveDomain.DIVIDED_ATTENTION -> emptyList()
    }
}
