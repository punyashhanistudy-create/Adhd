import React, { useEffect, useState } from 'react';
import { ChevronLeft, ChevronRight, Compass, Pause, Play, RotateCcw, Volume2, VolumeX } from 'lucide-react';
import { formatDuration } from '../game/analytics';
import { AppSettings, HudSnapshot } from '../game/types';
import { ShapeGlyph } from './ShapeIcons';

interface GameplayHudProps {
  hud: HudSnapshot;
  isPaused: boolean;
  settings: AppSettings;
  onSteer: (dir: -1 | 0 | 1) => void;
  onSteerHoldStart: (dir: -1 | 1) => void;
  onSteerHoldEnd: () => void;
  onCalibrateTilt: () => void;
  onTapPrompt: () => void;
  onPauseToggle: () => void;
  onMuteToggle: () => void;
  onRestart: () => void;
  onEndAndSave: () => void;
  onQuitHome: () => void;
}

export const GameplayHud: React.FC<GameplayHudProps> = ({
  hud,
  isPaused,
  settings,
  onSteer,
  onSteerHoldStart,
  onSteerHoldEnd,
  onCalibrateTilt,
  onTapPrompt,
  onPauseToggle,
  onMuteToggle,
  onRestart,
  onEndAndSave,
  onQuitHome,
}) => {
  const [promptProgress, setPromptProgress] = useState(1);

  useEffect(() => {
    if (!hud.activePrompt || isPaused) return;
    const p = hud.activePrompt;
    let raf = 0;
    const update = () => {
      const rem = Math.max(0, p.expiresAtMs - performance.now());
      setPromptProgress(rem / p.durationMs);
      if (rem > 0) raf = requestAnimationFrame(update);
    };
    raf = requestAnimationFrame(update);
    return () => cancelAnimationFrame(raf);
  }, [hud.activePrompt, isPaused]);

  const feedbackColor =
    hud.feedback?.kind === 'hit'
      ? 'text-emerald-300 border-emerald-500/40 bg-emerald-950/80'
      : hud.feedback?.kind === 'rule_switch'
        ? 'text-cyan-200 border-cyan-400/50 bg-cyan-950/85'
        : hud.feedback?.kind === 'miss'
          ? 'text-amber-200 border-amber-500/40 bg-amber-950/80'
          : 'text-rose-200 border-rose-500/50 bg-rose-950/85';

  return (
    <div className="fixed inset-0 z-20 pointer-events-none flex flex-col justify-between">
      {/* Top perimeter HUD — NO backdrop-filter over active WebGL */}
      <div className="safe-pt px-3 sm:px-5 flex items-start justify-between gap-2">
        {/* Left cluster: Phase / Timer / Difficulty */}
        <div
          className="rounded-xl px-3 py-2 border border-slate-700/70 min-w-[104px]"
          style={{ backgroundColor: 'rgba(6, 11, 20, 0.84)' }}
        >
          <div className="text-[11px] font-medium tracking-wider uppercase text-slate-400 leading-none">
            {hud.phase === 'warmup' ? 'Warm-up' : 'Training'}
          </div>
          <div
            data-testid="hud-timer"
            className="font-display text-2xl sm:text-[26px] font-bold text-slate-100 tabular-nums leading-tight mt-0.5"
          >
            {formatDuration(hud.remainingSec)}
          </div>
          <div className="text-[11px] font-mono tabular-nums text-cyan-300 mt-0.5">
            Lv {hud.difficulty.toFixed(1)}/10 · {hud.accuracy}%
          </div>
        </div>

        {/* Center cluster: Active Target Rule (shape + color + text) */}
        <div
          data-testid="hud-active-rule"
          className="rounded-xl px-3.5 py-2 border flex items-center gap-2.5 max-w-[46vw] sm:max-w-xs"
          style={{
            backgroundColor: 'rgba(6, 11, 20, 0.88)',
            borderColor: hud.activeRule.colorHex,
          }}
        >
          <ShapeGlyph shape={hud.activeRule.shape} color={hud.activeRule.colorHex} size={30} />
          <div className="min-w-0">
            <div className="text-[10px] font-semibold tracking-wider uppercase text-slate-400 leading-none">
              Collect Target
            </div>
            <div
              className="font-display text-sm sm:text-base font-bold truncate leading-snug mt-0.5"
              style={{ color: hud.activeRule.colorHex }}
            >
              {hud.activeRule.shortLabel}
            </div>
          </div>
        </div>

        {/* Right cluster: Score & utility buttons */}
        <div className="flex items-start gap-2 pointer-events-auto">
          <div
            className="rounded-xl px-3 py-2 border border-slate-700/70 text-right hidden sm:block min-w-[84px]"
            style={{ backgroundColor: 'rgba(6, 11, 20, 0.84)' }}
          >
            <div className="text-[11px] font-medium tracking-wider uppercase text-slate-400 leading-none">
              Score
            </div>
            <div
              data-testid="hud-score"
              className="font-display text-2xl font-bold text-slate-100 tabular-nums leading-tight mt-0.5"
            >
              {hud.score}
            </div>
            <div className="text-[11px] font-mono tabular-nums text-emerald-300 mt-0.5">
              {hud.stats.targetHits} hits
            </div>
          </div>

          <div className="flex flex-col sm:flex-row gap-1.5">
            {hud.tiltActive && (
              <button
                type="button"
                tabIndex={-1}
                aria-label="Recenter device tilt"
                title="Recenter tilt neutral angle"
                onClick={(e) => {
                  e.currentTarget.blur();
                  onCalibrateTilt();
                }}
                className="w-11 h-11 rounded-xl border border-cyan-500/60 flex items-center justify-center text-cyan-300 hover:border-cyan-300 transition-colors"
                style={{ backgroundColor: 'rgba(6, 11, 20, 0.84)' }}
              >
                <Compass className="w-5 h-5" />
              </button>
            )}
            <button
              type="button"
              tabIndex={-1}
              aria-label={settings.soundEnabled ? 'Mute sound' : 'Unmute sound'}
              onClick={(e) => {
                e.currentTarget.blur();
                onMuteToggle();
              }}
              className="w-11 h-11 rounded-xl border border-slate-700/80 flex items-center justify-center text-slate-200 hover:border-cyan-400 transition-colors"
              style={{ backgroundColor: 'rgba(6, 11, 20, 0.84)' }}
            >
              {settings.soundEnabled ? <Volume2 className="w-5 h-5" /> : <VolumeX className="w-5 h-5" />}
            </button>
            <button
              type="button"
              tabIndex={-1}
              aria-label={isPaused ? 'Resume session' : 'Pause session'}
              onClick={(e) => {
                e.currentTarget.blur();
                onPauseToggle();
              }}
              className="w-11 h-11 rounded-xl border border-slate-700/80 flex items-center justify-center text-slate-200 hover:border-cyan-400 transition-colors"
              style={{ backgroundColor: 'rgba(6, 11, 20, 0.84)' }}
            >
              {isPaused ? <Play className="w-5 h-5" /> : <Pause className="w-5 h-5" />}
            </button>
          </div>
        </div>
      </div>

      {/* Transient Rule Change Banner & Brief Event Feedback */}
      <div className="flex-1 relative">
        {hud.ruleBannerText && (
          <div className="absolute top-3 left-1/2 -translate-x-1/2 px-4 py-2 rounded-lg border border-cyan-400/70 text-cyan-100 font-display text-sm sm:text-base font-semibold whitespace-nowrap hud-text-shadow"
            style={{ backgroundColor: 'rgba(8, 28, 48, 0.92)' }}
          >
            {hud.ruleBannerText}
          </div>
        )}

        {hud.feedback && !hud.ruleBannerText && (
          <div
            className={`absolute top-3 left-1/2 -translate-x-1/2 px-3 py-1 rounded-md border text-xs font-semibold whitespace-nowrap ${feedbackColor}`}
          >
            {hud.feedback.text}
          </div>
        )}

        {/* Dual-Task Simultaneous Tap Prompt (outer flank, never blocking center track) */}
        {hud.activePrompt && !isPaused && (
          <button
            type="button"
            onPointerDown={(e) => {
              e.stopPropagation();
              onTapPrompt();
            }}
            aria-label={
              hud.activePrompt.kind === 'go'
                ? `Tap target ${hud.activePrompt.rule.label}`
                : 'Do not tap no-go signal'
            }
            className="pointer-events-auto absolute w-20 h-20 sm:w-24 sm:h-24 rounded-2xl border-2 flex flex-col items-center justify-center gap-1 transition-transform active:scale-95"
            style={{
              top: `${hud.activePrompt.topPct}%`,
              [hud.activePrompt.side === 'left' ? 'left' : 'right']: '14px',
              backgroundColor:
                hud.activePrompt.kind === 'go'
                  ? 'rgba(6, 28, 28, 0.92)'
                  : 'rgba(56, 8, 22, 0.92)',
              borderColor:
                hud.activePrompt.kind === 'go'
                  ? hud.activePrompt.rule.colorHex
                  : '#f43f5e',
            }}
          >
            <ShapeGlyph
              shape={hud.activePrompt.kind === 'go' ? hud.activePrompt.rule.shape : 'nogo'}
              color={hud.activePrompt.rule.colorHex}
              size={34}
            />
            <span
              className={`text-[10px] font-display font-bold uppercase tracking-wider ${
                hud.activePrompt.kind === 'go' ? 'text-emerald-200' : 'text-rose-200'
              }`}
            >
              {hud.activePrompt.kind === 'go' ? 'Tap!' : 'No-Go'}
            </span>
            <div className="w-14 h-1 rounded-full bg-slate-800 overflow-hidden">
              <div
                className="h-full"
                style={{
                  width: `${Math.round(promptProgress * 100)}%`,
                  backgroundColor:
                    hud.activePrompt.kind === 'go'
                      ? hud.activePrompt.rule.colorHex
                      : '#f43f5e',
                }}
              />
            </div>
          </button>
        )}
      </div>

      {/* Bottom mobile-first thumb steering dock (zero backdrop-filter) */}
      <div className="safe-pb px-3 sm:px-5 flex flex-col items-center gap-1.5">
        <div className="flex items-center justify-between w-full max-w-lg text-[11px] text-slate-300/90 px-1 sm:hidden font-mono tabular-nums hud-text-shadow">
          <span>Score {hud.score}</span>
          <span>Hits {hud.stats.targetHits} · Err {hud.stats.collisions + hud.stats.falseAlarms + hud.stats.nogoErrors}</span>
        </div>

        {/* Continuous real-time lateral space indicator */}
        {settings.movementMode === 'analog' && (
          <div
            aria-hidden="true"
            className="w-full max-w-lg h-1 rounded-full bg-slate-800/80 relative overflow-hidden"
          >
            <div className="absolute left-1/2 top-0 bottom-0 w-px bg-slate-500/60" />
            <div
              className="absolute top-0 bottom-0 w-6 -ml-3 rounded-full bg-cyan-400"
              style={{
                left: `${Math.round(((hud.lateralNorm + 1) / 2) * 100)}%`,
                transition: 'left 45ms linear',
              }}
            />
          </div>
        )}

        <div className="pointer-events-auto grid grid-cols-3 gap-2 w-full max-w-lg">
          <button
            type="button"
            tabIndex={-1}
            aria-label="Steer left"
            onPointerDown={(e) => {
              e.preventDefault();
              onSteerHoldStart(-1);
            }}
            onPointerUp={onSteerHoldEnd}
            onPointerLeave={onSteerHoldEnd}
            onPointerCancel={onSteerHoldEnd}
            className={`h-16 sm:h-14 rounded-2xl border border-slate-600/80 text-slate-100 flex items-center justify-center gap-1.5 font-display font-semibold text-base active:scale-95 active:border-cyan-400 transition-transform touch-none select-none ${
              settings.leftHandedLayout ? 'order-3' : 'order-1'
            }`}
            style={{ backgroundColor: 'rgba(10, 19, 34, 0.88)' }}
          >
            <ChevronLeft className="w-6 h-6 text-cyan-300" />
            <span>Left</span>
          </button>
          <button
            type="button"
            tabIndex={-1}
            aria-label="Center position"
            onPointerDown={(e) => {
              e.preventDefault();
              onSteer(0);
            }}
            className="order-2 h-16 sm:h-14 rounded-2xl border border-slate-700/80 text-slate-200 flex items-center justify-center font-display font-semibold text-xs tracking-wider uppercase active:scale-95 active:border-cyan-400 transition-transform touch-none select-none"
            style={{ backgroundColor: 'rgba(10, 19, 34, 0.84)' }}
          >
            Center
          </button>
          <button
            type="button"
            tabIndex={-1}
            aria-label="Steer right"
            onPointerDown={(e) => {
              e.preventDefault();
              onSteerHoldStart(1);
            }}
            onPointerUp={onSteerHoldEnd}
            onPointerLeave={onSteerHoldEnd}
            onPointerCancel={onSteerHoldEnd}
            className={`h-16 sm:h-14 rounded-2xl border border-slate-600/80 text-slate-100 flex items-center justify-center gap-1.5 font-display font-semibold text-base active:scale-95 active:border-cyan-400 transition-transform touch-none select-none ${
              settings.leftHandedLayout ? 'order-1' : 'order-3'
            }`}
            style={{ backgroundColor: 'rgba(10, 19, 34, 0.88)' }}
          >
            <span>Right</span>
            <ChevronRight className="w-6 h-6 text-cyan-300" />
          </button>
        </div>

        <div className="hidden sm:block text-[11px] text-slate-400 hud-text-shadow">
          {settings.movementMode === 'analog'
            ? 'Hold Arrows / A-D or drag track to glide · Space to tap Go prompt · P to pause'
            : 'Arrows / A-D to steer lanes · Space to tap Go prompt · P to pause'}
        </div>
      </div>

      {/* Pause Modal */}
      {isPaused && (
        <div className="fixed inset-0 z-30 pointer-events-auto flex items-center justify-center bg-black/70 p-4">
          <div className="w-full max-w-sm rounded-2xl bg-[#0d1726] border border-slate-700 p-6 space-y-5">
            <div>
              <h2 className="font-display text-2xl font-bold text-white">Session Paused</h2>
              <p className="text-xs text-slate-400 mt-1 tabular-nums">
                {formatDuration(hud.remainingSec)} remaining · Difficulty {hud.difficulty.toFixed(1)} · Score {hud.score}
              </p>
            </div>

            <div className="grid grid-cols-3 gap-2 text-center">
              <div className="rounded-lg bg-[#08101c] p-2.5">
                <div className="text-[10px] uppercase text-slate-400">Hits</div>
                <div className="font-mono font-bold text-emerald-300 tabular-nums">{hud.stats.targetHits}</div>
              </div>
              <div className="rounded-lg bg-[#08101c] p-2.5">
                <div className="text-[10px] uppercase text-slate-400">Misses</div>
                <div className="font-mono font-bold text-amber-300 tabular-nums">{hud.stats.targetMisses}</div>
              </div>
              <div className="rounded-lg bg-[#08101c] p-2.5">
                <div className="text-[10px] uppercase text-slate-400">Collisions</div>
                <div className="font-mono font-bold text-rose-300 tabular-nums">{hud.stats.collisions}</div>
              </div>
            </div>

            <div className="flex flex-col gap-2.5">
              <button
                type="button"
                onClick={onPauseToggle}
                className="w-full rounded-xl bg-cyan-400 text-slate-950 font-display font-bold py-3 text-sm hover:bg-cyan-300 transition-colors min-h-[48px]"
              >
                Resume Training
              </button>
              <button
                type="button"
                onClick={onRestart}
                className="w-full rounded-xl border border-slate-700 bg-slate-900 text-slate-100 font-medium py-3 text-sm hover:border-cyan-400/60 transition-colors min-h-[44px] inline-flex items-center justify-center gap-2"
              >
                <RotateCcw className="w-4 h-4" />
                Restart Session
              </button>
              <button
                type="button"
                onClick={onEndAndSave}
                className="w-full rounded-xl border border-slate-700 bg-slate-900 text-amber-200 font-medium py-3 text-sm hover:border-amber-400/60 transition-colors min-h-[44px]"
              >
                End &amp; Save Summary
              </button>
              <button
                type="button"
                onClick={onQuitHome}
                className="w-full rounded-xl py-2.5 text-xs text-slate-400 hover:text-slate-200 transition-colors min-h-[40px]"
              >
                Exit to Home without saving
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
