import {
  AdaptivePoint,
  LiveStats,
  SessionConfig,
  SessionRecord,
} from './types';
import {
  computeDPrime,
  computeDualTaskBalancePct,
  computeFalseAlarmRatePct,
  computeInGameTier,
  computeMean,
  computeMedian,
  computeOmissionRatePct,
  computeOverallAccuracyPct,
  computeStdDev,
  computeTargetAccuracyPct,
} from './adaptiveEngine';

export function buildSessionRecord(
  stats: LiveStats,
  config: SessionConfig,
  elapsedSec: number,
  endingDifficulty: number,
  difficultyTimeline: AdaptivePoint[],
  completedFullDuration: boolean
): SessionRecord {
  const peakDifficulty = difficultyTimeline.reduce(
    (max, pt) => Math.max(max, pt.level),
    Math.max(config.startingDifficulty, endingDifficulty)
  );
  const overallAccuracy = computeOverallAccuracyPct(stats);
  const dPrime = computeDPrime(stats);

  return {
    id: `fd_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`,
    date: new Date().toISOString(),
    durationSec: config.durationSec,
    actualElapsedSec: Math.max(1, Math.round(elapsedSec)),
    presetLabel: config.presetLabel,
    theme: config.theme,
    lanes: config.lanes,
    score: stats.score,
    bestStreak: stats.bestStreak,
    startingDifficulty: Number(config.startingDifficulty.toFixed(1)),
    endingDifficulty: Number(endingDifficulty.toFixed(1)),
    peakDifficulty: Number(peakDifficulty.toFixed(1)),
    overallAccuracy,
    targetDetectionAccuracy: computeTargetAccuracyPct(stats),
    falseAlarmRate: computeFalseAlarmRatePct(stats),
    missedTargets: stats.targetMisses + stats.tapMisses,
    targetHits: stats.targetHits + stats.tapHits,
    distractorFalseAlarms: stats.distractorFalseAlarms + stats.tapFalseAlarms,
    nogoErrors: stats.nogoErrors,
    collisions: stats.collisions,
    obstaclesDodged: stats.obstaclesDodged,
    avgReactionTimeMs: computeMean(stats.reactionTimesMs),
    medianReactionTimeMs: computeMedian(stats.reactionTimesMs),
    rtStdDevMs: computeStdDev(stats.reactionTimesMs),
    omissionRate: computeOmissionRatePct(stats),
    dPrime,
    inGameTier: computeInGameTier(overallAccuracy, dPrime),
    dualTaskBalance: computeDualTaskBalancePct(stats),
    ruleSwitches: stats.ruleSwitches,
    tapHits: stats.tapHits,
    tapMisses: stats.tapMisses,
    tapFalseAlarms: stats.tapFalseAlarms,
    difficultyTimeline,
    completedFullDuration,
  };
}

export interface DashboardSummary {
  totalSessions: number;
  totalMinutes: number;
  avgAccuracy: number;
  avgTargetDetection: number;
  avgFalseAlarmRate: number;
  avgReactionTimeMs: number;
  totalCollisions: number;
  peakDifficulty: number;
  streakDays: number;
}

export function computeDashboardSummary(sessions: SessionRecord[]): DashboardSummary {
  if (sessions.length === 0) {
    return {
      totalSessions: 0,
      totalMinutes: 0,
      avgAccuracy: 0,
      avgTargetDetection: 0,
      avgFalseAlarmRate: 0,
      avgReactionTimeMs: 0,
      totalCollisions: 0,
      peakDifficulty: 0,
      streakDays: 0,
    };
  }

  const totalSec = sessions.reduce((acc, s) => acc + s.actualElapsedSec, 0);
  const validRTs = sessions.map((s) => s.avgReactionTimeMs).filter((rt) => rt > 0);
  const peakDifficulty = sessions.reduce((max, s) => Math.max(max, s.peakDifficulty), 0);
  const totalCollisions = sessions.reduce((acc, s) => acc + s.collisions, 0);

  // Distinct training days streak counting backward from most recent day
  const daySet = new Set(sessions.map((s) => s.date.slice(0, 10)));
  const sortedDays = Array.from(daySet).sort().reverse();
  let streakDays = 0;
  if (sortedDays.length > 0) {
    streakDays = 1;
    for (let i = 1; i < sortedDays.length; i++) {
      const prev = new Date(sortedDays[i - 1] + 'T00:00:00Z').getTime();
      const curr = new Date(sortedDays[i] + 'T00:00:00Z').getTime();
      const diffDays = Math.round((prev - curr) / 86400000);
      if (diffDays === 1) streakDays++;
      else break;
    }
  }

  return {
    totalSessions: sessions.length,
    totalMinutes: Math.max(1, Math.round(totalSec / 60)),
    avgAccuracy: computeMean(sessions.map((s) => s.overallAccuracy)),
    avgTargetDetection: computeMean(sessions.map((s) => s.targetDetectionAccuracy)),
    avgFalseAlarmRate: computeMean(sessions.map((s) => s.falseAlarmRate)),
    avgReactionTimeMs: computeMean(validRTs),
    totalCollisions,
    peakDifficulty: Number(peakDifficulty.toFixed(1)),
    streakDays,
  };
}

export function formatDuration(seconds: number): string {
  const clamped = Math.max(0, Math.floor(seconds));
  const mins = Math.floor(clamped / 60);
  const secs = clamped % 60;
  return `${mins}:${String(secs).padStart(2, '0')}`;
}

export function sessionsToCsv(sessions: SessionRecord[]): string {
  const headers = [
    'Date',
    'Preset',
    'ElapsedSec',
    'Score',
    'OverallAccuracyPct',
    'TargetDetectionPct',
    'FalseAlarmRatePct',
    'OmissionRatePct',
    'MissedTargets',
    'AvgReactionTimeMs',
    'RT_SD_ms',
    'dPrime',
    'InGameBand',
    'Collisions',
    'NoGoErrors',
    'EndingDifficulty',
    'PeakDifficulty',
    'DualTaskBalancePct',
  ];
  const rows = sessions.map((s) =>
    [
      s.date,
      `"${s.presetLabel}"`,
      s.actualElapsedSec,
      s.score,
      s.overallAccuracy,
      s.targetDetectionAccuracy,
      s.falseAlarmRate,
      s.omissionRate ?? '',
      s.missedTargets,
      s.avgReactionTimeMs,
      s.rtStdDevMs ?? '',
      s.dPrime ?? '',
      `"${s.inGameTier ?? ''}"`,
      s.collisions,
      s.nogoErrors,
      s.endingDifficulty,
      s.peakDifficulty,
      s.dualTaskBalance,
    ].join(',')
  );
  return [headers.join(','), ...rows].join('\n');
}
