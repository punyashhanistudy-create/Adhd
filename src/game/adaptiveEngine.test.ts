import test from 'node:test';
import assert from 'node:assert/strict';
import {
  applyScoreDelta,
  computeDifficultyParams,
  computeDPrime,
  computeDualTaskBalancePct,
  computeFalseAlarmRatePct,
  computeInGameTier,
  computeMean,
  computeMedian,
  computeOmissionRatePct,
  computeOverallAccuracyPct,
  computeScoreDelta,
  computeStdDev,
  computeTargetAccuracyPct,
  createEmptyStats,
  evaluateAdaptiveDifficulty,
  getSessionPhase,
  MAX_DIFFICULTY,
  MIN_DIFFICULTY,
  pickDistractorRule,
  pickNextTargetRule,
  rollStimulusKind,
} from './adaptiveEngine';
import {
  buildSessionRecord,
  computeDashboardSummary,
  formatDuration,
  sessionsToCsv,
} from './analytics';
import { DEFAULT_SETTINGS } from './storage';
import { TARGET_RULES } from './types';

test('session phases transition cleanly from warmup to training to summary', () => {
  assert.equal(getSessionPhase(0, 300), 'warmup');
  assert.equal(getSessionPhase(24, 300), 'warmup');
  assert.equal(getSessionPhase(25, 300), 'training');
  assert.equal(getSessionPhase(299, 300), 'training');
  assert.equal(getSessionPhase(300, 300), 'summary');

  assert.equal(getSessionPhase(5, 60), 'warmup');
  assert.equal(getSessionPhase(8, 60), 'training');
  assert.equal(getSessionPhase(60, 60), 'summary');
});

test('difficulty params scale monotonically up to 10.0 and unlock waves/sway', () => {
  const warmup = computeDifficultyParams(3, 'warmup');
  assert.equal(warmup.nogoRatio, 0);
  assert.equal(warmup.doubleSpawnChance, 0);
  assert.equal(warmup.swayAmplitude, 0);

  const easy = computeDifficultyParams(1, 'training');
  const hard = computeDifficultyParams(10, 'training');
  assert.ok(hard.speed > easy.speed);
  assert.ok(hard.spawnIntervalMs < easy.spawnIntervalMs);
  assert.ok(hard.ruleSwitchIntervalSec < easy.ruleSwitchIntervalSec);
  assert.ok(hard.nogoRatio > easy.nogoRatio);
  assert.ok(hard.doubleSpawnChance > easy.doubleSpawnChance);
  assert.ok(hard.swayAmplitude > easy.swayAmplitude);
});

test('adaptive engine steps up on strong performance and clamps at MAX_DIFFICULTY', () => {
  const res = evaluateAdaptiveDifficulty(2.0, {
    hits: 9,
    misses: 1,
    falseAlarms: 0,
    correctRejects: 5,
    collisions: 0,
    avgReactionMs: 700,
    elapsedSec: 40,
  });
  assert.equal(res.reason, 'step_up');
  assert.ok(res.nextLevel > 2.0);

  const clamped = evaluateAdaptiveDifficulty(MAX_DIFFICULTY, {
    hits: 10,
    misses: 0,
    falseAlarms: 0,
    correctRejects: 5,
    collisions: 0,
    avgReactionMs: 500,
  });
  assert.equal(clamped.nextLevel, MAX_DIFFICULTY);
  assert.equal(clamped.delta, 0);
});

test('adaptive engine steps down on poor accuracy or collisions and clamps at MIN_DIFFICULTY', () => {
  const drop = evaluateAdaptiveDifficulty(5.0, {
    hits: 3,
    misses: 5,
    falseAlarms: 2,
    correctRejects: 2,
    collisions: 2,
    avgReactionMs: 1100,
  });
  assert.equal(drop.reason, 'step_down');
  assert.ok(drop.nextLevel < 5.0);

  const clamped = evaluateAdaptiveDifficulty(MIN_DIFFICULTY, {
    hits: 1,
    misses: 6,
    falseAlarms: 3,
    correctRejects: 0,
    collisions: 3,
    avgReactionMs: 1400,
  });
  assert.equal(clamped.nextLevel, MIN_DIFFICULTY);
});

test('adaptive engine escalates gradually over time when steady and holds early with few samples', () => {
  const few = evaluateAdaptiveDifficulty(2.0, {
    hits: 1,
    misses: 0,
    falseAlarms: 0,
    correctRejects: 1,
    collisions: 0,
    avgReactionMs: 500,
  });
  assert.equal(few.reason, 'hold');

  const steady = evaluateAdaptiveDifficulty(2.0, {
    hits: 7,
    misses: 3,
    falseAlarms: 1,
    correctRejects: 4,
    collisions: 1,
    avgReactionMs: 900,
    elapsedSec: 60,
  });
  assert.equal(steady.reason, 'step_up');
  assert.ok(steady.nextLevel > 2.0);
});

test('rule switching never selects the same rule twice in a row', () => {
  for (const rule of TARGET_RULES) {
    const next = pickNextTargetRule(rule, 0.25);
    assert.notEqual(next.id, rule.id);
    const distractor = pickDistractorRule(rule, 0.8);
    assert.notEqual(distractor.id, rule.id);
  }
});

test('rollStimulusKind maps probability intervals cleanly', () => {
  const params = computeDifficultyParams(1, 'training');
  assert.equal(rollStimulusKind(params, 0.01), 'obstacle');
  assert.equal(rollStimulusKind(params, params.obstacleRatio + 0.01), 'nogo');
  assert.equal(rollStimulusKind(params, params.obstacleRatio + params.nogoRatio + 0.01), 'distractor');
  assert.equal(rollStimulusKind(params, 0.99), 'target');
});

test('signal detection metrics (d-prime, RT SD, omission rate, tier) calculate accurately', () => {
  const stats = createEmptyStats();
  stats.targetHits = 8;
  stats.targetMisses = 2;
  stats.distractorCorrectRejects = 4;
  stats.distractorFalseAlarms = 1;
  stats.nogoCorrectRejects = 2;
  stats.nogoErrors = 0;
  stats.obstaclesDodged = 5;
  stats.collisions = 1;
  stats.reactionTimesMs = [420, 580, 500];

  assert.equal(computeTargetAccuracyPct(stats), 80);
  assert.equal(computeOmissionRatePct(stats), 20);
  assert.equal(computeFalseAlarmRatePct(stats), 14);
  assert.equal(computeOverallAccuracyPct(stats), 83);
  assert.ok(computeDualTaskBalancePct(stats) >= 75);
  assert.equal(computeMean(stats.reactionTimesMs), 500);
  assert.equal(computeMedian(stats.reactionTimesMs), 500);
  assert.equal(computeMedian([400, 600, 800, 1000]), 700);
  assert.ok(computeStdDev(stats.reactionTimesMs) > 60 && computeStdDev(stats.reactionTimesMs) < 70);

  const dp = computeDPrime(stats);
  assert.ok(dp > 1.2 && dp < 2.6);
  assert.equal(computeInGameTier(90, 2.3), 'Peak Focus');
  assert.equal(computeInGameTier(80, 1.5), 'Strong');
  assert.equal(computeInGameTier(62, 0.8), 'Consistent');
  assert.equal(computeInGameTier(45, 0.2), 'Developing');

  assert.ok(computeScoreDelta('target_hit', 3, 6) > computeScoreDelta('target_hit', 1, 0));
  assert.equal(applyScoreDelta(4, -12), 0);
});

test('analytics builds session records with signal-detection metrics, CSV, and duration strings', () => {
  const stats = createEmptyStats();
  stats.score = 120;
  stats.targetHits = 6;
  stats.targetMisses = 2;
  stats.distractorCorrectRejects = 4;
  stats.obstaclesDodged = 3;
  stats.reactionTimesMs = [450, 550];

  const record = buildSessionRecord(
    stats,
    {
      durationSec: 60,
      presetLabel: '1 min',
      theme: 'obsidian',
      lanes: 5,
      startingDifficulty: 1,
      settings: DEFAULT_SETTINGS,
    },
    60,
    3.6,
    [
      { tSec: 0, level: 1, accuracy: 100, phase: 'warmup' },
      { tSec: 30, level: 2.4, accuracy: 75, phase: 'training' },
      { tSec: 60, level: 3.6, accuracy: 80, phase: 'training' },
    ],
    true
  );

  assert.equal(record.peakDifficulty, 3.6);
  assert.equal(record.avgReactionTimeMs, 500);
  assert.equal(record.rtStdDevMs, 50);
  assert.equal(record.omissionRate, 25);
  assert.ok((record.dPrime ?? 0) > 1.0);
  assert.ok(Boolean(record.inGameTier));

  const summary = computeDashboardSummary([record]);
  assert.equal(summary.totalSessions, 1);
  assert.equal(summary.peakDifficulty, 3.6);
  assert.equal(summary.streakDays, 1);

  const csv = sessionsToCsv([record]);
  assert.ok(csv.startsWith('Date,Preset,ElapsedSec'));
  assert.ok(csv.includes('1 min'));

  assert.equal(formatDuration(0), '0:00');
  assert.equal(formatDuration(75), '1:15');
  assert.equal(formatDuration(605), '10:05');
});
