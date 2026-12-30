package com.focusdrive.persistence

import com.focusdrive.cognitive.BaselineCondition
import com.focusdrive.cognitive.CognitiveDomain
import com.focusdrive.cognitive.DomainMetrics
import com.focusdrive.cognitive.DualTaskCostReport

/**
 * Immutable standardised assessment session record.
 * Stored strictly separately from adaptive training sessions.
 */
data class AssessmentSessionRecord(
    val id: String,
    val profileId: String,
    val dateIso: String,
    val protocolId: String,
    val protocolVersion: String,
    val domain: CognitiveDomain,
    val seed: Long,
    val fixedDifficulty: Float,
    val completedFull: Boolean,
    val interrupted: Boolean,
    val inputMethod: String,
    val deviceInfo: String,
    val isExperimentalBeta: Boolean,
    val condition: BaselineCondition = BaselineCondition.COGNITIVE_ONLY,
    val metrics: DomainMetrics,
    val dualTaskCost: DualTaskCostReport? = null
)
