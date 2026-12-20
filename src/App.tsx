/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import React, { useCallback, useEffect, useRef, useState } from 'react';
import { GameplayHud } from './components/GameplayHud';
import { OfflineBanner } from './components/PWAControls';
import { DashboardScreen } from './components/screens/DashboardScreen';
import { InstructionsScreen } from './components/screens/InstructionsScreen';
import { ProfileScreen } from './components/screens/ProfileScreen';
import { ResultsScreen } from './components/screens/ResultsScreen';
import { SelectSessionScreen } from './components/screens/SelectSessionScreen';
import { SettingsScreen } from './components/screens/SettingsScreen';
import { WelcomeScreen } from './components/screens/WelcomeScreen';
import { focusAudio } from './game/audio';
import { FocusDriveEngine } from './game/FocusDriveEngine';
import {
  clearAllSessions,
  deleteSession,
  loadProfile,
  loadSessions,
  loadSettings,
  saveProfile,
  saveSession,
  saveSettings,
} from './game/storage';
import {
  AppSettings,
  HudSnapshot,
  ScreenId,
  SESSION_PRESETS,
  SessionPreset,
  SessionRecord,
  TARGET_RULES,
  TrackTheme,
  UserProfile,
} from './game/types';

const INITIAL_HUD: HudSnapshot = {
  phase: 'warmup',
  elapsedSec: 0,
  remainingSec: 300,
  score: 0,
  streak: 0,
  difficulty: 1,
  accuracy: 0,
  activeRule: TARGET_RULES[0],
  ruleBannerText: null,
  activePrompt: null,
  stats: {
    targetHits: 0,
    targetMisses: 0,
    falseAlarms: 0,
    nogoErrors: 0,
    collisions: 0,
    avgRtMs: 0,
  },
  feedback: null,
  lane: 2,
  lanes: 5,
  lateralNorm: 0,
  tiltActive: false,
  tiltMessage: 'Touch & keyboard ready',
};

export default function App() {
  const mountRef = useRef<HTMLDivElement>(null);
  const engineRef = useRef<FocusDriveEngine | null>(null);

  const [screen, setScreen] = useState<ScreenId>('welcome');
  const [isPaused, setIsPaused] = useState(false);
  const [contextLost, setContextLost] = useState(false);
  const [hud, setHud] = useState<HudSnapshot>(INITIAL_HUD);

  const [profile, setProfile] = useState<UserProfile>(() => loadProfile());
  const [settings, setSettings] = useState<AppSettings>(() => loadSettings());
  const [sessions, setSessions] = useState<SessionRecord[]>(() => loadSessions());
  const [latestResult, setLatestResult] = useState<SessionRecord | null>(null);

  const [selectedPreset, setSelectedPreset] = useState<SessionPreset>(() => {
    const p = loadProfile();
    return (
      SESSION_PRESETS.find((x) => x.durationSec === p.preferredDurationSec) || SESSION_PRESETS[0]
    );
  });
  const [theme, setTheme] = useState<TrackTheme>(() => loadProfile().preferredTheme);
  const [tiltMessage, setTiltMessage] = useState('Touch & keyboard ready');

  const startSessionWith = useCallback(
    (preset: SessionPreset, activeTheme: TrackTheme, activeSettings: AppSettings) => {
      const engine = engineRef.current;
      if (!engine) return;
      (document.activeElement as HTMLElement | null)?.blur?.();
      setIsPaused(false);
      setScreen('playing');
      engine.startSession({
        durationSec: preset.durationSec,
        presetLabel: preset.label,
        theme: activeTheme,
        lanes: activeSettings.lanes,
        startingDifficulty: activeSettings.startingDifficulty,
        settings: activeSettings,
      });
    },
    []
  );

  // Mount isolated Three.js engine exactly once
  useEffect(() => {
    const container = mountRef.current;
    if (!container) return;

    const engine = new FocusDriveEngine(container, {
      onHudUpdate: (snapshot) => {
        setHud(snapshot);
      },
      onSessionComplete: (record) => {
        const nextSessions = saveSession(record);
        setSessions(nextSessions);
        setLatestResult(record);
        setIsPaused(false);
        setScreen('results');
      },
      onContextLost: (lost) => {
        setContextLost(lost);
      },
    });
    engineRef.current = engine;

    const initialProfile = loadProfile();
    const initialSettings = loadSettings();
    engine.setPreviewTheme(initialProfile.preferredTheme, initialSettings.lanes);

    // Optional ?autostart=1 support for direct gameplay entry
    const params = new URLSearchParams(window.location.search);
    if (params.get('autostart') === '1') {
      const demoPreset = SESSION_PRESETS.find((p) => p.durationSec === 60) || SESSION_PRESETS[0];
      setSelectedPreset(demoPreset);
      setScreen('playing');
      setIsPaused(false);
      engine.startSession({
        durationSec: demoPreset.durationSec,
        presetLabel: demoPreset.label,
        theme: initialProfile.preferredTheme,
        lanes: initialSettings.lanes,
        startingDifficulty: initialSettings.startingDifficulty,
        settings: initialSettings,
      }, false);
    } else {
      document.body.dataset.state = 'title';
    }

    return () => {
      engine.dispose();
      engineRef.current = null;
    };
  }, []);

  // Sync preview theme & lane changes when not actively playing
  useEffect(() => {
    if (screen !== 'playing') {
      engineRef.current?.setPreviewTheme(theme, settings.lanes);
    }
  }, [theme, settings.lanes, screen]);

  // Global keyboard shortcuts (Enter/Space on welcome, P/Escape pause, M mute)
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      const tag = (e.target as HTMLElement | null)?.tagName;
      if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return;

      if (screen === 'welcome' && (e.key === 'Enter' || e.code === 'Space')) {
        e.preventDefault();
        startSessionWith(selectedPreset, theme, settings);
        return;
      }

      if (screen === 'playing' && (e.key === 'Escape' || e.key.toLowerCase() === 'p')) {
        e.preventDefault();
        setIsPaused((prev) => {
          const next = !prev;
          if (next) engineRef.current?.pause();
          else engineRef.current?.resume();
          return next;
        });
        return;
      }

      if (e.key.toLowerCase() === 'm') {
        setSettings((prev) => {
          const next = { ...prev, soundEnabled: !prev.soundEnabled };
          saveSettings(next);
          focusAudio.setEnabled(next.soundEnabled);
          return next;
        });
      }
    };

    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [screen, selectedPreset, theme, settings, startSessionWith]);

  const handleUpdateSettings = useCallback((partial: Partial<AppSettings>) => {
    setSettings((prev) => {
      const next = { ...prev, ...partial };
      saveSettings(next);
      focusAudio.setEnabled(next.soundEnabled);
      engineRef.current?.updateSettings(next);
      return next;
    });
  }, []);

  const handleCalibrateTilt = useCallback(() => {
    engineRef.current?.calibrateTilt();
    setTiltMessage('Tilt recentered (neutral set)');
  }, []);

  const handleToggleTilt = useCallback(async (enable: boolean) => {
    if (!engineRef.current) return;
    if (enable) {
      const res = await engineRef.current.enableTiltControls();
      setTiltMessage(res.message);
    } else {
      engineRef.current.disableTiltControls();
      setTiltMessage('Touch & keyboard active');
    }
  }, []);

  const handleSaveProfile = useCallback((next: UserProfile) => {
    setProfile(next);
    saveProfile(next);
    setTheme(next.preferredTheme);
    const matched = SESSION_PRESETS.find((p) => p.durationSec === next.preferredDurationSec);
    if (matched) setSelectedPreset(matched);
  }, []);

  const handlePauseToggle = useCallback(() => {
    setIsPaused((prev) => {
      const next = !prev;
      if (next) engineRef.current?.pause();
      else engineRef.current?.resume();
      return next;
    });
  }, []);

  const handleQuitHome = useCallback(() => {
    setIsPaused(false);
    engineRef.current?.returnToTitle();
    setScreen('welcome');
  }, []);

  return (
    <main className="relative w-full h-full overflow-hidden bg-[#060b14]">
      {/* Isolated persistent Three.js WebGL container */}
      <div
        ref={mountRef}
        className="fixed inset-0 z-0"
        aria-label="3D attention-training track"
      />

      {contextLost && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#060b14]/95 p-6 text-center">
          <div className="max-w-sm space-y-3 rounded-xl border border-slate-700 bg-[#0d1726] p-6">
            <h2 className="font-display text-lg font-bold text-white">Graphics Context Paused</h2>
            <p className="text-xs text-slate-400">
              Your device temporarily paused 3D rendering. Restoring automatically, or reload if it persists.
            </p>
          </div>
        </div>
      )}

      {screen === 'welcome' && (
        <WelcomeScreen
          profile={profile}
          sessions={sessions}
          onStartQuick={() => startSessionWith(selectedPreset, theme, settings)}
          onNavigate={setScreen}
        />
      )}

      {screen === 'select' && (
        <SelectSessionScreen
          selectedPreset={selectedPreset}
          theme={theme}
          settings={settings}
          onSelectPreset={setSelectedPreset}
          onSelectTheme={setTheme}
          onUpdateSettings={handleUpdateSettings}
          onBegin={() => startSessionWith(selectedPreset, theme, settings)}
          onBack={() => setScreen('welcome')}
        />
      )}

      {screen === 'instructions' && (
        <InstructionsScreen
          onStart={() => setScreen('select')}
          onBack={() => setScreen('welcome')}
        />
      )}

      {screen === 'profile' && (
        <ProfileScreen
          profile={profile}
          sessions={sessions}
          onSave={handleSaveProfile}
          onBack={() => setScreen('welcome')}
        />
      )}

      {screen === 'playing' && (
        <GameplayHud
          hud={hud}
          isPaused={isPaused}
          settings={settings}
          onSteer={(dir) => engineRef.current?.steer(dir)}
          onSteerHoldStart={(dir) => engineRef.current?.setSteerHold(dir)}
          onSteerHoldEnd={() => engineRef.current?.setSteerHold(0)}
          onCalibrateTilt={handleCalibrateTilt}
          onTapPrompt={() => engineRef.current?.handleTapPrompt()}
          onPauseToggle={handlePauseToggle}
          onMuteToggle={() => handleUpdateSettings({ soundEnabled: !settings.soundEnabled })}
          onRestart={() => startSessionWith(selectedPreset, theme, settings)}
          onEndAndSave={() => engineRef.current?.finishSession(false)}
          onQuitHome={handleQuitHome}
        />
      )}

      {screen === 'results' && latestResult && (
        <ResultsScreen
          session={latestResult}
          onTrainAgain={() => startSessionWith(selectedPreset, theme, settings)}
          onOpenDashboard={() => setScreen('dashboard')}
          onHome={handleQuitHome}
        />
      )}

      {screen === 'dashboard' && (
        <DashboardScreen
          sessions={sessions}
          onDeleteSession={(id) => setSessions(deleteSession(id))}
          onStartTraining={() => setScreen('select')}
          onBack={() => setScreen('welcome')}
        />
      )}

      {screen === 'settings' && (
        <SettingsScreen
          settings={settings}
          sessions={sessions}
          tiltStatusMessage={tiltMessage}
          onUpdateSettings={handleUpdateSettings}
          onToggleTilt={handleToggleTilt}
          onCalibrateTilt={handleCalibrateTilt}
          onClearHistory={() => {
            clearAllSessions();
            setSessions([]);
          }}
          onBack={() => setScreen('welcome')}
        />
      )}

      <OfflineBanner />
    </main>
  );
}
