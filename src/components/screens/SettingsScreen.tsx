import React, { useState } from 'react';
import { ArrowLeft, Compass, Download, Trash2 } from 'lucide-react';
import { AppSettings, ControlMode, SessionRecord } from '../../game/types';
import { PWAInstallButton } from '../PWAControls';

interface SettingsScreenProps {
  settings: AppSettings;
  sessions: SessionRecord[];
  tiltStatusMessage: string;
  onUpdateSettings: (partial: Partial<AppSettings>) => void;
  onToggleTilt: (enable: boolean) => Promise<void>;
  onCalibrateTilt: () => void;
  onClearHistory: () => void;
  onBack: () => void;
}

export const SettingsScreen: React.FC<SettingsScreenProps> = ({
  settings,
  sessions,
  tiltStatusMessage,
  onUpdateSettings,
  onToggleTilt,
  onCalibrateTilt,
  onClearHistory,
  onBack,
}) => {
  const [confirmClear, setConfirmClear] = useState(false);

  const exportJson = () => {
    const blob = new Blob([JSON.stringify({ settings, sessions }, null, 2)], {
      type: 'application/json',
    });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `focusdrive-backup-${new Date().toISOString().slice(0, 10)}.json`;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="fixed inset-0 z-20 overflow-y-auto bg-[#060b14]/95">
      <div className="max-w-3xl mx-auto px-4 sm:px-6 py-6 sm:py-10 space-y-6 safe-pb">
        <div className="flex items-center justify-between">
          <button
            type="button"
            onClick={onBack}
            className="inline-flex items-center gap-2 text-sm text-slate-300 hover:text-white min-h-[44px]"
          >
            <ArrowLeft className="w-4 h-4" />
            Back
          </button>
          <span className="text-xs text-slate-400">Saved locally</span>
        </div>

        <div>
          <h1 className="font-display text-3xl font-bold text-white">Settings</h1>
          <p className="text-sm text-slate-400 mt-1">
            Configure steering controls, sensitivity, accessibility options, and offline installation.
          </p>
        </div>

        {/* Control mode & tilt */}
        <section className="rounded-xl bg-[#0d1726] border border-slate-800 p-5 space-y-4">
          <h2 className="text-sm font-semibold text-white">Controls &amp; Sensitivity</h2>
          <div className="grid grid-cols-3 gap-2">
            {(
              [
                ['touch', 'Touch'],
                ['tilt', 'Device Tilt'],
                ['keyboard', 'Keyboard'],
              ] as Array<[ControlMode, string]>
            ).map(([mode, label]) => (
              <button
                key={mode}
                type="button"
                onClick={async () => {
                  onUpdateSettings({ controlMode: mode });
                  if (mode === 'tilt') {
                    await onToggleTilt(true);
                  } else {
                    await onToggleTilt(false);
                  }
                }}
                className={`rounded-lg py-2.5 text-sm font-medium border min-h-[44px] transition-colors ${
                  settings.controlMode === mode
                    ? 'border-cyan-400 bg-cyan-950/50 text-cyan-200'
                    : 'border-slate-700 bg-[#08101c] text-slate-300 hover:border-slate-500'
                }`}
              >
                {label}
              </button>
            ))}
          </div>

          <div className="pt-1 space-y-2">
            <div className="text-xs font-medium text-slate-300">Steering Style</div>
            <div className="grid grid-cols-2 gap-2">
              {([
                ['analog', 'Analog Space (smooth glide)'],
                ['lanes', 'Discrete Lanes'],
              ] as const).map(([mode, label]) => (
                <button
                  key={mode}
                  type="button"
                  onClick={() => onUpdateSettings({ movementMode: mode })}
                  className={`rounded-lg py-2.5 px-3 text-xs sm:text-sm font-medium border min-h-[44px] transition-colors ${
                    settings.movementMode === mode
                      ? 'border-cyan-400 bg-cyan-950/50 text-cyan-200'
                      : 'border-slate-700 bg-[#08101c] text-slate-300 hover:border-slate-500'
                  }`}
                >
                  {label}
                </button>
              ))}
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-400">
            <p>
              Status: <span className="text-slate-200">{tiltStatusMessage}</span>. On-screen touch controls always remain active as an accessible fallback.
            </p>
            <button
              type="button"
              onClick={onCalibrateTilt}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-[#08101c] px-3 py-2 text-xs font-medium text-cyan-300 hover:border-cyan-400/60 min-h-[38px] whitespace-nowrap"
            >
              <Compass className="w-3.5 h-3.5" />
              Recenter Tilt
            </button>
          </div>

          <div className="space-y-4 pt-1">
            <div>
              <div className="flex justify-between text-xs mb-1.5">
                <label htmlFor="steer-sens" className="text-slate-200 font-medium">
                  Steering Responsiveness
                </label>
                <span className="font-mono tabular-nums text-cyan-300">{settings.steerSensitivity} / 10</span>
              </div>
              <input
                id="steer-sens"
                type="range"
                min={1}
                max={10}
                value={settings.steerSensitivity}
                onChange={(e) => onUpdateSettings({ steerSensitivity: Number(e.target.value) })}
                className="w-full accent-cyan-400"
              />
            </div>

            <div>
              <div className="flex justify-between text-xs mb-1.5">
                <label htmlFor="tilt-sens" className="text-slate-200 font-medium">
                  Device Tilt Sensitivity
                </label>
                <span className="font-mono tabular-nums text-cyan-300">{settings.tiltSensitivity} / 10</span>
              </div>
              <input
                id="tilt-sens"
                type="range"
                min={1}
                max={10}
                value={settings.tiltSensitivity}
                onChange={(e) => onUpdateSettings({ tiltSensitivity: Number(e.target.value) })}
                className="w-full accent-cyan-400"
              />
            </div>
          </div>
        </section>

        {/* Feedback & Accessibility toggles */}
        <section className="rounded-xl bg-[#0d1726] border border-slate-800 p-5 space-y-3">
          <h2 className="text-sm font-semibold text-white">Gameplay &amp; Accessibility</h2>
          <ToggleRow
            label="Dual-task flank tap prompts"
            desc="Show occasional Go / No-Go tap signals alongside lane steering"
            checked={settings.tapPromptsEnabled}
            onChange={(v) => onUpdateSettings({ tapPromptsEnabled: v })}
          />
          <ToggleRow
            label="Synthesized audio cues"
            desc="Play offline Web Audio chimes for hits, rule changes, and errors"
            checked={settings.soundEnabled}
            onChange={(v) => onUpdateSettings({ soundEnabled: v })}
          />
          <ToggleRow
            label="Haptic vibration (Android)"
            desc="Brief tactile pulse on lane shifts, target hits, and collisions"
            checked={settings.hapticsEnabled}
            onChange={(v) => onUpdateSettings({ hapticsEnabled: v })}
          />
          <ToggleRow
            label="Reduced motion"
            desc="Soften vehicle bobbing, camera shake, and FOV widening"
            checked={settings.reducedMotion}
            onChange={(v) => onUpdateSettings({ reducedMotion: v })}
          />
          <ToggleRow
            label="Reverse thumb button order"
            desc="Swap steering pad layout for left-handed comfort"
            checked={settings.leftHandedLayout}
            onChange={(v) => onUpdateSettings({ leftHandedLayout: v })}
          />
        </section>

        {/* Offline PWA & Local Data */}
        <section className="rounded-xl bg-[#0d1726] border border-slate-800 p-5 space-y-4">
          <h2 className="text-sm font-semibold text-white">Offline App &amp; Data</h2>
          <PWAInstallButton variant="full" />

          <div className="flex flex-wrap gap-3 pt-2 border-t border-slate-800">
            <button
              type="button"
              onClick={exportJson}
              className="inline-flex items-center gap-2 rounded-lg border border-slate-700 bg-[#08101c] px-4 py-2.5 text-xs font-medium text-slate-200 hover:border-cyan-400/60 min-h-[44px]"
            >
              <Download className="w-4 h-4" />
              Export Backup (JSON)
            </button>
            <button
              type="button"
              onClick={() => setConfirmClear(true)}
              disabled={sessions.length === 0}
              className="inline-flex items-center gap-2 rounded-lg border border-rose-900/70 bg-rose-950/30 px-4 py-2.5 text-xs font-medium text-rose-200 hover:border-rose-500 disabled:opacity-40 disabled:cursor-not-allowed min-h-[44px]"
            >
              <Trash2 className="w-4 h-4" />
              Clear Session History ({sessions.length})
            </button>
          </div>
        </section>

        {/* Transparent Disclaimer */}
        <section className="rounded-xl bg-[#0a1322] border border-slate-800 p-4 text-xs text-slate-400 leading-relaxed">
          <strong className="text-slate-200">Scientific integrity disclaimer:</strong> FocusDrive is an original experimental educational game inspired by dual-task attention-training principles. It is not an FDA-cleared medical device and does not diagnose, grade, prevent, or treat ADHD. Adaptive difficulty (<span className="font-mono">1.0 – 10.0</span>) and signal-detection metrics (<span className="font-mono">d&apos;</span>, RT SD) reflect in-game performance only and have not been clinically validated.
        </section>

        {/* In-app clear confirmation modal */}
        {confirmClear && (
          <div className="fixed inset-0 z-40 flex items-center justify-center bg-black/75 p-4">
            <div className="w-full max-w-sm rounded-2xl bg-[#0d1726] border border-slate-700 p-6 space-y-4">
              <h3 className="font-display text-lg font-bold text-white">Clear all session history?</h3>
              <p className="text-xs text-slate-300 leading-relaxed">
                This removes all {sessions.length} saved session records from this browser&apos;s local storage. Export a JSON backup first if you want to keep them.
              </p>
              <div className="flex gap-2 justify-end">
                <button
                  type="button"
                  onClick={() => setConfirmClear(false)}
                  className="rounded-lg border border-slate-700 px-4 py-2 text-xs text-slate-200 min-h-[40px]"
                >
                  Cancel
                </button>
                <button
                  type="button"
                  onClick={() => {
                    onClearHistory();
                    setConfirmClear(false);
                  }}
                  className="rounded-lg bg-rose-600 text-white px-4 py-2 text-xs font-semibold hover:bg-rose-500 min-h-[40px]"
                >
                  Clear History
                </button>
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};

function ToggleRow({
  label,
  desc,
  checked,
  onChange,
}: {
  label: string;
  desc: string;
  checked: boolean;
  onChange: (value: boolean) => void;
}) {
  return (
    <div className="flex items-center justify-between gap-4 py-1.5">
      <div>
        <div className="text-sm font-medium text-slate-100">{label}</div>
        <div className="text-xs text-slate-400">{desc}</div>
      </div>
      <button
        type="button"
        role="switch"
        aria-checked={checked}
        aria-label={label}
        onClick={() => onChange(!checked)}
        className={`relative w-12 h-7 rounded-full shrink-0 transition-colors ${
          checked ? 'bg-cyan-400' : 'bg-slate-700'
        }`}
      >
        <span
          className={`absolute top-1 left-1 w-5 h-5 rounded-full bg-slate-950 transition-transform ${
            checked ? 'translate-x-5' : 'translate-x-0'
          }`}
        />
      </button>
    </div>
  );
}
