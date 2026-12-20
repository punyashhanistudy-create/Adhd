export type ScreenId =
  | 'welcome'
  | 'profile'
  | 'instructions'
  | 'select'
  | 'playing'
  | 'results'
  | 'dashboard'
  | 'settings';

export type StimulusShape = 'orb' | 'prism' | 'diamond';

export type StimulusKind = 'target' | 'distractor' | 'nogo' | 'obstacle';

export type TrackTheme = 'obsidian' | 'solar' | 'cryo';

export type ControlMode = 'touch' | 'tilt' | 'keyboard';

export type SessionPhase = 'warmup' | 'training' | 'summary';

export interface TargetRule {
  id: string;
  shape: StimulusShape;
  label: string;
  shortLabel: string;
  colorHex: string;
  emissiveHex: string;
  symbol: string;
}

export const TARGET_RULES: TargetRule[] = [
  {
    id: 'emerald_orb',
    shape: 'orb',
    label: 'Emerald Sphere',
    shortLabel: 'Sphere',
    colorHex: '#34d399',
    emissiveHex: '#059669',
    symbol: '●',
  },
  {
    id: 'cyan_prism',
    shape: 'prism',
    label: 'Cyan Hex Prism',
    shortLabel: 'Hex Prism',
    colorHex: '#22d3ee',
    emissiveHex: '#0891b2',
    symbol: '⬡',
  },
  {
    id: 'amber_diamond',
    shape: 'diamond',
    label: 'Amber Diamond',
    shortLabel: 'Diamond',
    colorHex: '#f59e0b',
    emissiveHex: '#d97706',
    symbol: '◆',
  },
];

export interface SessionPreset {
  id: string;
  durationSec: number;
  label: string;
  subtitle: string;
  recommended?: boolean;
}

export const SESSION_PRESETS: SessionPreset[] = [
  {
    id: 'intro_5',
    durationSec: 300,
    label: '5 min',
    subtitle: 'Introductory',
    recommended: true,
  },
  {
    id: 'standard_10',
    durationSec: 600,
    label: '10 min',
    subtitle: 'Standard',
  },
  {
    id: 'extended_15',
    durationSec: 900,
    label: '15 min',
    subtitle: 'Extended',
  },
  {
    id: 'optional_20',
    durationSec: 1200,
    label: '20 min',
    subtitle: 'Optional',
  },
  {
    id: 'calibration_1',
    durationSec: 60,
    label: '1 min',
    subtitle: 'Quick Calibration',
  },
];

export interface DifficultyParams {
  level: number;
  speed: number;
  spawnIntervalMs: number;
  distractorRatio: number;
  nogoRatio: number;
  obstacleRatio: number;
  ruleSwitchIntervalSec: number;
  tapPromptIntervalSec: number;
}

export interface AdaptivePoint {
  tSec: number;
  level: number;
  accuracy: number;
  phase: SessionPhase;
}

export interface TapPromptState {
  id: number;
  kind: 'go' | 'nogo';
  rule: TargetRule;
  side: 'left' | 'right';
  topPct: number;
  spawnedAtMs: number;
  expiresAtMs: number;
  durationMs: number;
}

export interface LiveStats {
  score: number;
  streak: number;
  bestStreak: number;
  targetHits: number;
  targetMisses: number;
  distractorFalseAlarms: number;
  distractorCorrectRejects: number;
  nogoErrors: number;
  nogoCorrectRejects: number;
  obstaclesDodged: number;
  collisions: number;
  tapHits: number;
  tapMisses: number;
  tapFalseAlarms: number;
  reactionTimesMs: number[];
  ruleSwitches: number;
  postSwitchHits: number;
  postSwitchMisses: number;
}

export interface SessionRecord {
  id: string;
  date: string;
  durationSec: number;
  actualElapsedSec: number;
  presetLabel: string;
  theme: TrackTheme;
  lanes: 5 | 7;
  score: number;
  bestStreak: number;
  startingDifficulty: number;
  endingDifficulty: number;
  peakDifficulty: number;
  overallAccuracy: number;
  targetDetectionAccuracy: number;
  falseAlarmRate: number;
  missedTargets: number;
  targetHits: number;
  distractorFalseAlarms: number;
  nogoErrors: number;
  collisions: number;
  obstaclesDodged: number;
  avgReactionTimeMs: number;
  medianReactionTimeMs: number;
  rtStdDevMs?: number;
  omissionRate?: number;
  dPrime?: number;
  inGameTier?: string;
  dualTaskBalance: number;
  ruleSwitches: number;
  tapHits: number;
  tapMisses: number;
  tapFalseAlarms: number;
  difficultyTimeline: AdaptivePoint[];
  completedFullDuration: boolean;
}

export interface UserProfile {
  displayName: string;
  focusGoal: string;
  preferredDurationSec: number;
  preferredTheme: TrackTheme;
  createdAt: string;
}

export interface AppSettings {
  controlMode: ControlMode;
  movementMode: 'analog' | 'lanes';
  tiltSensitivity: number; // 1..10
  steerSensitivity: number; // 1..10
  soundEnabled: boolean;
  hapticsEnabled: boolean;
  reducedMotion: boolean;
  highContrastShapes: boolean;
  leftHandedLayout: boolean;
  tapPromptsEnabled: boolean;
  lanes: 5 | 7;
  startingDifficulty: number; // 1..3
}

export interface FeedbackEvent {
  id: number;
  kind: 'hit' | 'miss' | 'false_alarm' | 'nogo_error' | 'collision' | 'rule_switch';
  text: string;
  timestampMs: number;
}

export interface HudSnapshot {
  phase: SessionPhase;
  elapsedSec: number;
  remainingSec: number;
  score: number;
  streak: number;
  difficulty: number;
  accuracy: number;
  activeRule: TargetRule;
  ruleBannerText: string | null;
  activePrompt: TapPromptState | null;
  stats: {
    targetHits: number;
    targetMisses: number;
    falseAlarms: number;
    nogoErrors: number;
    collisions: number;
    avgRtMs: number;
  };
  feedback: FeedbackEvent | null;
  lane: number;
  lanes: 5 | 7;
  lateralNorm: number; // -1..+1 in continuous real-time space
  tiltActive: boolean;
  tiltMessage: string;
}

export interface SessionConfig {
  durationSec: number;
  presetLabel: string;
  theme: TrackTheme;
  lanes: 5 | 7;
  startingDifficulty: number;
  settings: AppSettings;
}
