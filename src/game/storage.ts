import { AppSettings, SessionRecord, UserProfile } from './types';

const SESSIONS_KEY = 'focusdrive_sessions_v1';
const PROFILE_KEY = 'focusdrive_profile_v1';
const SETTINGS_KEY = 'focusdrive_settings_v1';

export const DEFAULT_SETTINGS: AppSettings = {
  controlMode: 'touch',
  movementMode: 'analog',
  tiltSensitivity: 6,
  steerSensitivity: 7,
  soundEnabled: true,
  hapticsEnabled: true,
  reducedMotion: false,
  highContrastShapes: true,
  leftHandedLayout: false,
  tapPromptsEnabled: true,
  lanes: 5,
  startingDifficulty: 1,
};

export const DEFAULT_PROFILE: UserProfile = {
  displayName: 'Driver',
  focusGoal: 'Practice sustained focus and dual-task steering',
  preferredDurationSec: 300,
  preferredTheme: 'obsidian',
  createdAt: new Date().toISOString(),
};

function safeRead<T>(key: string, fallback: T): T {
  try {
    if (typeof window === 'undefined' || !window.localStorage) return fallback;
    const raw = window.localStorage.getItem(key);
    if (!raw) return fallback;
    return JSON.parse(raw) as T;
  } catch {
    return fallback;
  }
}

function safeWrite(key: string, value: unknown): boolean {
  try {
    if (typeof window === 'undefined' || !window.localStorage) return false;
    window.localStorage.setItem(key, JSON.stringify(value));
    return true;
  } catch {
    return false;
  }
}

export function loadSessions(): SessionRecord[] {
  const data = safeRead<unknown>(SESSIONS_KEY, []);
  if (!Array.isArray(data)) return [];
  return data.filter(
    (s): s is SessionRecord =>
      Boolean(s) && typeof s === 'object' && typeof (s as SessionRecord).id === 'string'
  );
}

export function saveSession(record: SessionRecord): SessionRecord[] {
  const existing = loadSessions();
  const next = [record, ...existing].slice(0, 120);
  safeWrite(SESSIONS_KEY, next);
  return next;
}

export function deleteSession(id: string): SessionRecord[] {
  const next = loadSessions().filter((s) => s.id !== id);
  safeWrite(SESSIONS_KEY, next);
  return next;
}

export function clearAllSessions(): void {
  safeWrite(SESSIONS_KEY, []);
}

export function loadProfile(): UserProfile {
  const saved = safeRead<Partial<UserProfile>>(PROFILE_KEY, {});
  return { ...DEFAULT_PROFILE, ...saved };
}

export function saveProfile(profile: UserProfile): boolean {
  return safeWrite(PROFILE_KEY, profile);
}

export function loadSettings(): AppSettings {
  const saved = safeRead<Partial<AppSettings>>(SETTINGS_KEY, {});
  return { ...DEFAULT_SETTINGS, ...saved };
}

export function saveSettings(settings: AppSettings): boolean {
  return safeWrite(SETTINGS_KEY, settings);
}
