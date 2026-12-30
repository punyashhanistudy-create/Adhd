package com.focusdrive.app.game

import com.focusdrive.app.research.SessionAnalytics
import java.util.Locale
import java.util.UUID

/**
 * Isolated research-infrastructure helpers: anonymous participant IDs,
 * version-controlled standardized protocols, consent records, and audit entries.
 */
object ResearchManager {
    const val PROTOCOL_VERSION = SessionAnalytics.PROTOCOL_VERSION

    val STUDY_ARMS: List<String> = listOf("control", "intervention", "pilot")
    val VISITS: List<String> = listOf("baseline", "followup")

    val PROTOCOLS: List<ResearchProtocol> = listOf(
        ResearchProtocol(
            id = "adaptive_staircase_v1",
            version = PROTOCOL_VERSION,
            title = "Adaptive Staircase (20-trial, ±0.1)",
            description = "5-minute dual-task protocol using the pre-specified 20-resolved-trial Staircase.",
            durationSec = 300,
            fixedDifficultyLevel = null,
            enableWorkingMemory = false,
            enableTapPrompts = true
        ),
        ResearchProtocol(
            id = "fixed_sustained_v1",
            version = PROTOCOL_VERSION,
            title = "Fixed Difficulty (Lv 3.0)",
            description = "5-minute locked-difficulty protocol disabling staircase changes for test-retest comparison.",
            durationSec = 300,
            fixedDifficultyLevel = 3.0,
            enableWorkingMemory = false,
            enableTapPrompts = true
        ),
        ResearchProtocol(
            id = "fixed_wm_v1",
            version = PROTOCOL_VERSION,
            title = "Fixed Lv 2.5 + 1-Back WM",
            description = "5-minute locked-difficulty protocol with 1-back working memory cues and Go/No-Go tap prompts.",
            durationSec = 300,
            fixedDifficultyLevel = 2.5,
            enableWorkingMemory = true,
            enableTapPrompts = true
        )
    )

    fun generateParticipantId(): String {
        val hex = UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.US)
        return "FD-P-$hex"
    }

    fun isValidParticipantId(id: String): Boolean {
        return Regex("^FD-P-[A-F0-9]{6}$").matches(id)
    }

    fun parseOptionalSeed(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return trimmed.toLongOrNull()
    }

    fun createConsentRecord(
        participantId: String,
        protocolId: String,
        protocolVersion: String = PROTOCOL_VERSION,
        allowLocalExport: Boolean = true,
        nowIso: String = Analytics.nowIsoUtc()
    ): ConsentRecord {
        return ConsentRecord(
            id = "consent_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
            participantId = participantId,
            protocolId = protocolId,
            protocolVersion = protocolVersion,
            consentedAtIso = nowIso,
            allowLocalExport = allowLocalExport
        )
    }

    fun createAuditEvent(
        action: String,
        detail: String,
        nowIso: String = Analytics.nowIsoUtc()
    ): AuditEvent {
        return AuditEvent(
            ts = nowIso,
            action = action,
            detail = detail
        )
    }
}
