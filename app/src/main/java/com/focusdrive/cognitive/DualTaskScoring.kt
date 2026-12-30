package com.focusdrive.cognitive

/**
 * Computes matched dual-task interference costs against single-task baselines.
 * Positive accuracy cost = accuracy dropped under dual-task load.
 * Positive RT cost = responses slowed under dual-task load.
 */
object DualTaskScoring {
    fun accuracyCost(
        singleTaskAccuracy: Double,
        dualTaskAccuracy: Double
    ): Double? {
        if (singleTaskAccuracy <= 0.0) return null
        return ((singleTaskAccuracy - dualTaskAccuracy) / singleTaskAccuracy) * 100.0
    }

    fun reactionTimeCost(
        singleTaskRt: Double,
        dualTaskRt: Double
    ): Double? {
        if (singleTaskRt <= 0.0) return null
        return ((dualTaskRt - singleTaskRt) / singleTaskRt) * 100.0
    }
}

data class DualTaskCostReport(
    val singleAccuracy: Double?,
    val dualAccuracy: Double?,
    val accuracyCostPct: Double?,
    val singleMedianRtMs: Double?,
    val dualMedianRtMs: Double?,
    val rtCostPct: Double?,
    val motorBaseline: MotorMetrics? = null
)
