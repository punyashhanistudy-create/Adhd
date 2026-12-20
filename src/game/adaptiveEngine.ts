import {
  DifficultyParams,
  LiveStats,
  SessionPhase,
  StimulusKind,
  TARGET_RULES,
  TargetRule,
} from './types';

export const MIN_DIFFICULTY = 1.0;
export const MAX_DIFFICULTY = 10.0;

export function createEmptyStats(): LiveStats {
  return {
    score: 0,
    streak: 0,
    bestStreak: 0,
    targetHits: 0,
    targetMisses: 0,
    distractorFalseAlarms: 0,
    distractorCorrectRejects: 0,
    nogoErrors: 0,
    nogoCorrectRejects: 0,
    obstaclesDodged: 0,
    collisions: 0,
    tapHits: 0,
    tapMisses: 0,
    tapFalseAlarms: 0,
    reactionTimesMs: [],
    ruleSwitches: 0,
    postSwitchHits: 0,
    postSwitchMisses: 0,
  };
}

/**
 * Computes the current session phase (warm-up vs training).
 * Warm-up is capped at 25 seconds for longer sessions so players
 * enter adaptive dual-task training promptly.
 */
export function getSessionPhase(elapsedSec: number, totalDurationSec: number): SessionPhase {
  if (elapsedSec >= totalDurationSec) return 'summary';
  const warmupDuration = Math.min(25, Math.max(8, Math.round(totalDurationSec * 0.12)));
  return elapsedSec < warmupDuration ? 'warmup' : 'training';
}

export interface ExtendedDifficultyParams extends DifficultyParams {
  doubleSpawnChance: number;
  swayAmplitude: number;
  promptDurationMs: number;
}

/**
 * Maps a continuous difficulty level [1.0, 10.0] to gameplay parameters.
 * Transparent heuristic scaling (not clinically validated).
 */
export function computeDifficultyParams(
  level: number,
  phase: SessionPhase
): ExtendedDifficultyParams {
  const clamped = Math.max(MIN_DIFFICULTY, Math.min(MAX_DIFFICULTY, level));
  const t = (clamped - MIN_DIFFICULTY) / (MAX_DIFFICULTY - MIN_DIFFICULTY); // 0..1

  if (phase === 'warmup') {
    return {
      level: clamped,
      speed: 24,
      spawnIntervalMs: 1220,
      distractorRatio: 0.2,
      nogoRatio: 0.0,
      obstacleRatio: 0.22,
      ruleSwitchIntervalSec: 9999,
      tapPromptIntervalSec: 18,
      doubleSpawnChance: 0,
      swayAmplitude: 0,
      promptDurationMs: 3200,
    };
  }

  return {
    level: clamped,
    speed: 27 + t * 35, // 27 -> 62 units/sec
    spawnIntervalMs: Math.round(1080 - t * 620), // 1080ms -> 460ms
    distractorRatio: 0.22 + t * 0.14, // 22% -> 36%
    nogoRatio: 0.11 + t * 0.1, // 11% -> 21%
    obstacleRatio: 0.22 + t * 0.12, // 22% -> 34%
    ruleSwitchIntervalSec: Math.round(28 - t * 16), // 28s -> 12s
    tapPromptIntervalSec: Math.round(13 - t * 7.5), // 13s -> 5.5s
    doubleSpawnChance: t < 0.12 ? 0 : Math.min(0.68, (t - 0.1) * 0.8),
    swayAmplitude: t < 0.28 ? 0 : (t - 0.28) * 1.45, // lateral stimulus drift at higher tiers
    promptDurationMs: Math.round(Math.max(1350, 3100 - t * 1750)),
  };
}

export interface AdaptiveWindowMetrics {
  hits: number;
  misses: number;
  falseAlarms: number;
  correctRejects: number;
  collisions: number;
  avgReactionMs: number;
  elapsedSec?: number;
}

export interface AdaptiveDecision {
  nextLevel: number;
  delta: number;
  reason: 'step_up' | 'step_down' | 'hold';
}

/**
 * Transparent rolling-window adaptive staircase heuristic (1.0 -> 10.0).
 * Includes a gentle progressive time climb so longer sessions grow harder steadily.
 * - Step up when hit rate >= 80%, false alarms <= 18%, and 0 collisions.
 * - Step down when hit rate < 58%, false alarms > 32%, or >= 2 collisions.
 * - Otherwise apply a slight progressive ramp over time if performance is steady.
 */
export function evaluateAdaptiveDifficulty(
  currentLevel: number,
  window: AdaptiveWindowMetrics
): AdaptiveDecision {
  const totalTargets = window.hits + window.misses;
  const totalNonTargets = window.falseAlarms + window.correctRejects;
  if (totalTargets + totalNonTargets < 4 && window.collisions < 2) {
    return { nextLevel: currentLevel, delta: 0, reason: 'hold' };
  }

  const hitRate = totalTargets > 0 ? window.hits / totalTargets : 0.75;
  const falseAlarmRate = totalNonTargets > 0 ? window.falseAlarms / totalNonTargets : 0;

  let delta = 0;
  let reason: AdaptiveDecision['reason'] = 'hold';

  if (hitRate >= 0.8 && falseAlarmRate <= 0.18 && window.collisions === 0) {
    const speedBonus = window.avgReactionMs > 0 && window.avgReactionMs < 820 ? 0.18 : 0;
    const masteryBonus = hitRate >= 0.92 ? 0.18 : 0;
    delta = 0.35 + speedBonus + masteryBonus;
    reason = 'step_up';
  } else if (hitRate < 0.58 || falseAlarmRate > 0.32 || window.collisions >= 2) {
    const severity = window.collisions >= 2 || hitRate < 0.42 ? 0.42 : 0.25;
    delta = -severity;
    reason = 'step_down';
  } else if ((window.elapsedSec ?? 0) >= 30 && hitRate >= 0.68 && window.collisions <= 1) {
    // Gentle baseline escalation over time when the player stays steady
    delta = 0.12;
    reason = 'step_up';
  }

  const nextLevel = Math.max(
    MIN_DIFFICULTY,
    Math.min(MAX_DIFFICULTY, Number((currentLevel + delta).toFixed(2)))
  );

  return {
    nextLevel,
    delta: Number((nextLevel - currentLevel).toFixed(2)),
    reason: nextLevel === currentLevel ? 'hold' : reason,
  };
}

export function pickNextTargetRule(currentRule: TargetRule, randomValue = Math.random()): TargetRule {
  const candidates = TARGET_RULES.filter((r) => r.id !== currentRule.id);
  const idx = Math.floor(Math.max(0, Math.min(0.9999, randomValue)) * candidates.length);
  return candidates[idx];
}

export function pickDistractorRule(activeRule: TargetRule, randomValue = Math.random()): TargetRule {
  const candidates = TARGET_RULES.filter((r) => r.id !== activeRule.id);
  const idx = Math.floor(Math.max(0, Math.min(0.9999, randomValue)) * candidates.length);
  return candidates[idx];
}

export function rollStimulusKind(params: DifficultyParams, roll = Math.random()): StimulusKind {
  if (roll < params.obstacleRatio) return 'obstacle';
  if (roll < params.obstacleRatio + params.nogoRatio) return 'nogo';
  if (roll < params.obstacleRatio + params.nogoRatio + params.distractorRatio) return 'distractor';
  return 'target';
}

export function computeTargetAccuracyPct(stats: LiveStats): number {
  const totalTargets = stats.targetHits + stats.targetMisses + stats.tapHits + stats.tapMisses;
  if (totalTargets === 0) return 0;
  return Math.round(((stats.targetHits + stats.tapHits) / totalTargets) * 100);
}

export function computeFalseAlarmRatePct(stats: LiveStats): number {
  const falseAlarms = stats.distractorFalseAlarms + stats.nogoErrors + stats.tapFalseAlarms;
  const correctRejects = stats.distractorCorrectRejects + stats.nogoCorrectRejects;
  const total = falseAlarms + correctRejects;
  if (total === 0) return 0;
  return Math.round((falseAlarms / total) * 100);
}

export function computeOverallAccuracyPct(stats: LiveStats): number {
  const correct =
    stats.targetHits +
    stats.tapHits +
    stats.distractorCorrectRejects +
    stats.nogoCorrectRejects +
    stats.obstaclesDodged;
  const total =
    correct +
    stats.targetMisses +
    stats.tapMisses +
    stats.distractorFalseAlarms +
    stats.nogoErrors +
    stats.tapFalseAlarms +
    stats.collisions;
  if (total === 0) return 0;
  return Math.round((correct / total) * 100);
}

export function computeDualTaskBalancePct(stats: LiveStats): number {
  const navTotal = stats.obstaclesDodged + stats.collisions;
  const navRate = navTotal > 0 ? stats.obstaclesDodged / navTotal : 1;

  const targetTotal = stats.targetHits + stats.targetMisses + stats.tapHits + stats.tapMisses;
  const targetRate = targetTotal > 0 ? (stats.targetHits + stats.tapHits) / targetTotal : 1;

  const nonTargetTotal =
    stats.distractorFalseAlarms +
    stats.distractorCorrectRejects +
    stats.nogoErrors +
    stats.nogoCorrectRejects;
  const inhibitionRate =
    nonTargetTotal > 0
      ? (stats.distractorCorrectRejects + stats.nogoCorrectRejects) / nonTargetTotal
      : 1;

  const cogRate = (targetRate * 0.65 + inhibitionRate * 0.35);
  return Math.round(((navRate + cogRate) / 2) * 100);
}

export function computeScoreDelta(
  event: 'target_hit' | 'tap_hit' | 'target_miss' | 'distractor_fa' | 'nogo_error' | 'collision',
  difficulty: number,
  streak: number
): number {
  const mult = 1 + (Math.max(1, difficulty) - 1) * 0.15;
  switch (event) {
    case 'target_hit': {
      const streakBonus = Math.min(8, Math.floor(streak / 3) * 2);
      return Math.round((12 + streakBonus) * mult);
    }
    case 'tap_hit':
      return Math.round(15 * mult);
    case 'target_miss':
      return 0;
    case 'distractor_fa':
      return -6;
    case 'nogo_error':
      return -10;
    case 'collision':
      return -12;
  }
}

export function applyScoreDelta(currentScore: number, delta: number): number {
  return Math.max(0, currentScore + delta);
}

export function computeMedian(values: number[]): number {
  if (values.length === 0) return 0;
  const sorted = [...values].sort((a, b) => a - b);
  const mid = Math.floor(sorted.length / 2);
  if (sorted.length % 2 === 0) {
    return Math.round((sorted[mid - 1] + sorted[mid]) / 2);
  }
  return Math.round(sorted[mid]);
}

export function computeMean(values: number[]): number {
  if (values.length === 0) return 0;
  return Math.round(values.reduce((acc, v) => acc + v, 0) / values.length);
}

export function computeStdDev(values: number[]): number {
  if (values.length < 2) return 0;
  const mean = values.reduce((acc, v) => acc + v, 0) / values.length;
  const variance = values.reduce((acc, v) => acc + (v - mean) ** 2, 0) / values.length;
  return Math.round(Math.sqrt(variance));
}

export function computeOmissionRatePct(stats: LiveStats): number {
  const totalTargets = stats.targetHits + stats.targetMisses + stats.tapHits + stats.tapMisses;
  if (totalTargets === 0) return 0;
  return Math.round(((stats.targetMisses + stats.tapMisses) / totalTargets) * 100);
}

/**
 * Peter John Acklam rational approximation for the inverse standard normal CDF.
 * Used solely for computing in-game Signal Detection Theory d' (not a clinical score).
 */
export function inverseNormalCDF(p: number): number {
  const clamped = Math.max(0.01, Math.min(0.99, p));
  const a = [
    -3.969683028665376e1, 2.209460984245205e2, -2.759285104469687e2,
    1.38357751867269e2, -3.066479806614716e1, 2.506628277459239,
  ];
  const b = [
    -5.447609879822406e1, 1.615858368580409e2, -1.556989798598866e2,
    6.680131188771972e1, -1.328068155288572e1,
  ];
  const c = [
    -7.784894002430293e-3, -3.223964580411365e-1, -2.400758277161838,
    -2.549732539343734, 4.374664141464968, 2.938163982698783,
  ];
  const d = [
    7.784695709041462e-3, 3.224671290700398e-1, 2.445134137142996, 3.754408661907416,
  ];

  const pLow = 0.02425;
  const pHigh = 1 - pLow;
  if (clamped < pLow) {
    const q = Math.sqrt(-2 * Math.log(clamped));
    return (
      (((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) /
      ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1)
    );
  }
  if (clamped <= pHigh) {
    const q = clamped - 0.5;
    const r = q * q;
    return (
      ((((((a[0] * r + a[1]) * r + a[2]) * r + a[3]) * r + a[4]) * r + a[5]) * q) /
      (((((b[0] * r + b[1]) * r + b[2]) * r + b[3]) * r + b[4]) * r + 1)
    );
  }
  const q = Math.sqrt(-2 * Math.log(1 - clamped));
  return -(
    (((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) /
    ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1)
  );
}

/**
 * Signal Detection Theory sensitivity index d' = Z(hitRate) - Z(falseAlarmRate).
 * Uses standard Hautus/Macmillan log-linear edge adjustment (0.01..0.99 clamp).
 * Strictly an in-game response-discrimination metric, NOT a clinical ADHD grade.
 */
export function computeDPrime(stats: LiveStats): number {
  const hits = stats.targetHits + stats.tapHits;
  const totalTargets = hits + stats.targetMisses + stats.tapMisses;
  const falseAlarms = stats.distractorFalseAlarms + stats.nogoErrors + stats.tapFalseAlarms;
  const totalNonTargets =
    falseAlarms + stats.distractorCorrectRejects + stats.nogoCorrectRejects;

  if (totalTargets === 0 || totalNonTargets === 0) return 0;

  // Log-linear smoothing prevents infinities on perfect/zero runs
  const hitRate = (hits + 0.5) / (totalTargets + 1);
  const faRate = (falseAlarms + 0.5) / (totalNonTargets + 1);
  const raw = inverseNormalCDF(hitRate) - inverseNormalCDF(faRate);
  return Number(raw.toFixed(2));
}

/**
 * Non-clinical in-game performance band based on this session's accuracy & d'.
 */
export function computeInGameTier(overallAccuracyPct: number, dPrime: number): string {
  if (overallAccuracyPct >= 88 && dPrime >= 2.0) return 'Peak Focus';
  if (overallAccuracyPct >= 75 && dPrime >= 1.2) return 'Strong';
  if (overallAccuracyPct >= 58) return 'Consistent';
  return 'Developing';
}
