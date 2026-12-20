import React from 'react';
import { ArrowLeft, Play } from 'lucide-react';
import {
  AppSettings,
  SESSION_PRESETS,
  SessionPreset,
  TrackTheme,
} from '../../game/types';

interface SelectSessionScreenProps {
  selectedPreset: SessionPreset;
  theme: TrackTheme;
  settings: AppSettings;
  onSelectPreset: (preset: SessionPreset) => void;
  onSelectTheme: (theme: TrackTheme) => void;
  onUpdateSettings: (partial: Partial<AppSettings>) => void;
  onBegin: () => void;
  onBack: () => void;
}

const THEMES: Array<{ id: TrackTheme; name: string; desc: string; swatch: string }> = [
  { id: 'obsidian', name: 'Obsidian Circuit', desc: 'Cool slate & cyan', swatch: '#22d3ee' },
  { id: 'solar', name: 'Solar Ridge', desc: 'Warm dusk & amber', swatch: '#f59e0b' },
  { id: 'cryo', name: 'Cryo Corridor', desc: 'Deep teal & mint', swatch: '#5eead4' },
];

export const SelectSessionScreen: React.FC<SelectSessionScreenProps> = ({
  selectedPreset,
  theme,
  settings,
  onSelectPreset,
  onSelectTheme,
  onUpdateSettings,
  onBegin,
  onBack,
}) => {
  return (
    <div className="fixed inset-0 z-20 overflow-y-auto bg-[#060b14]/92">
      <div className="max-w-4xl mx-auto px-4 sm:px-6 py-6 sm:py-10 space-y-8 safe-pb">
        <div className="flex items-center justify-between gap-4">
          <button
            type="button"
            onClick={onBack}
            className="inline-flex items-center gap-2 text-sm text-slate-300 hover:text-white min-h-[44px]"
          >
            <ArrowLeft className="w-4 h-4" />
            Back
          </button>
          <span className="text-xs text-slate-400">Warm-up → Adaptive Training → Summary</span>
        </div>

        <div>
          <h1 className="font-display text-3xl font-bold text-white">Select Training Session</h1>
          <p className="text-sm text-slate-400 mt-1">
            Each session starts with a brief warm-up before enabling rule shifts, No-Go inhibition cues, and adaptive difficulty scaling.
          </p>
        </div>

        {/* Duration presets */}
        <section className="space-y-3">
          <h2 className="text-sm font-semibold text-slate-200">Session Duration</h2>
          <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-3">
            {SESSION_PRESETS.map((preset) => {
              const active = selectedPreset.id === preset.id;
              return (
                <button
                  key={preset.id}
                  type="button"
                  onClick={() => onSelectPreset(preset)}
                  className={`rounded-xl border p-4 text-left transition-colors min-h-[96px] flex flex-col justify-between ${
                    active
                      ? 'border-cyan-400 bg-cyan-950/40'
                      : 'border-slate-800 bg-[#0d1726] hover:border-slate-600'
                  }`}
                >
                  <div className="font-display text-2xl font-bold text-white tabular-nums">
                    {preset.label}
                  </div>
                  <div className="text-xs text-slate-400 mt-1">
                    {preset.subtitle}
                    {preset.recommended ? ' · Default' : ''}
                  </div>
                </button>
              );
            })}
          </div>
        </section>

        {/* Track Environment Theme */}
        <section className="space-y-3">
          <h2 className="text-sm font-semibold text-slate-200">Track Environment</h2>
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            {THEMES.map((t) => {
              const active = theme === t.id;
              return (
                <button
                  key={t.id}
                  type="button"
                  onClick={() => onSelectTheme(t.id)}
                  className={`rounded-xl border p-4 flex items-center gap-3.5 text-left transition-colors min-h-[68px] ${
                    active
                      ? 'border-cyan-400 bg-cyan-950/35'
                      : 'border-slate-800 bg-[#0d1726] hover:border-slate-600'
                  }`}
                >
                  <span
                    className="w-8 h-8 rounded-lg shrink-0 border border-white/15"
                    style={{ backgroundColor: t.swatch }}
                  />
                  <div>
                    <div className="font-medium text-sm text-white">{t.name}</div>
                    <div className="text-xs text-slate-400">{t.desc}</div>
                  </div>
                </button>
              );
            })}
          </div>
        </section>

        {/* Steering Style, Track Width & Starting Difficulty */}
        <section className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          <div className="rounded-xl bg-[#0d1726] border border-slate-800 p-4 space-y-3">
            <div>
              <h2 className="text-sm font-semibold text-slate-200">Steering Style</h2>
              <p className="text-xs text-slate-400">Smooth real-time space glide or discrete lane steps.</p>
            </div>
            <div className="grid grid-cols-2 gap-2">
              {([
                ['analog', 'Analog Space'],
                ['lanes', 'Lanes'],
              ] as const).map(([mode, label]) => (
                <button
                  key={mode}
                  type="button"
                  onClick={() => onUpdateSettings({ movementMode: mode })}
                  className={`rounded-lg py-2.5 text-sm font-medium border min-h-[44px] transition-colors ${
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

          <div className="rounded-xl bg-[#0d1726] border border-slate-800 p-4 space-y-3">
            <div>
              <h2 className="text-sm font-semibold text-slate-200">Track Width</h2>
              <p className="text-xs text-slate-400">5x fits phones cleanly; 7x widens lateral space.</p>
            </div>
            <div className="grid grid-cols-2 gap-2">
              {([5, 7] as const).map((count) => (
                <button
                  key={count}
                  type="button"
                  onClick={() => onUpdateSettings({ lanes: count })}
                  className={`rounded-lg py-2.5 text-sm font-medium border min-h-[44px] transition-colors ${
                    settings.lanes === count
                      ? 'border-cyan-400 bg-cyan-950/50 text-cyan-200'
                      : 'border-slate-700 bg-[#08101c] text-slate-300 hover:border-slate-500'
                  }`}
                >
                  {count === 5 ? 'Standard (5)' : 'Wide (7)'}
                </button>
              ))}
            </div>
          </div>

          <div className="rounded-xl bg-[#0d1726] border border-slate-800 p-4 space-y-3">
            <div>
              <h2 className="text-sm font-semibold text-slate-200">Starting Difficulty</h2>
              <p className="text-xs text-slate-400">Escalates adaptively from level 1.0 up to 10.0.</p>
            </div>
            <div className="grid grid-cols-3 gap-2">
              {[1, 2, 3].map((lvl) => (
                <button
                  key={lvl}
                  type="button"
                  onClick={() => onUpdateSettings({ startingDifficulty: lvl })}
                  className={`rounded-lg py-2.5 text-sm font-medium border min-h-[44px] transition-colors ${
                    settings.startingDifficulty === lvl
                      ? 'border-cyan-400 bg-cyan-950/50 text-cyan-200'
                      : 'border-slate-700 bg-[#08101c] text-slate-300 hover:border-slate-500'
                  }`}
                >
                  Lv {lvl}
                </button>
              ))}
            </div>
          </div>
        </section>

        {/* Begin CTA */}
        <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-4 pt-2 border-t border-slate-800/80">
          <div className="text-xs text-slate-400">
            Selected: <strong className="text-slate-100">{selectedPreset.label} ({selectedPreset.subtitle})</strong> · {settings.movementMode === 'analog' ? 'Analog space' : `${settings.lanes} lanes`} · Starts Lv {settings.startingDifficulty}.0 / 10
          </div>
          <button
            type="button"
            data-start="true"
            onClick={onBegin}
            className="inline-flex items-center justify-center gap-2 rounded-xl bg-cyan-400 text-slate-950 font-display font-bold px-8 py-3.5 text-base hover:bg-cyan-300 transition-colors min-h-[52px] whitespace-nowrap"
          >
            <Play className="w-5 h-5 fill-slate-950" />
            Begin Session
          </button>
        </div>
      </div>
    </div>
  );
};
