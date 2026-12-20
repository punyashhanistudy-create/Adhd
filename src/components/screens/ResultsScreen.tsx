import React from 'react';
import { BarChart3, Home, RotateCcw } from 'lucide-react';
import { formatDuration } from '../../game/analytics';
import { SessionRecord } from '../../game/types';
import { TrendChart } from '../TrendChart';

interface ResultsScreenProps {
  session: SessionRecord;
  onTrainAgain: () => void;
  onOpenDashboard: () => void;
  onHome: () => void;
}

export const ResultsScreen: React.FC<ResultsScreenProps> = ({
  session,
  onTrainAgain,
  onOpenDashboard,
  onHome,
}) => {
  const timelineData = session.difficultyTimeline.map((pt) => ({
    label: formatDuration(pt.tSec),
    value: pt.level,
  }));

  const accuracyTimeline = session.difficultyTimeline.map((pt) => ({
    label: formatDuration(pt.tSec),
    value: pt.accuracy,
  }));

  return (
    <div className="fixed inset-0 z-20 overflow-y-auto bg-[#060b14]/95">
      <div className="max-w-4xl mx-auto px-4 sm:px-6 py-6 sm:py-10 space-y-6 safe-pb">
        <div className="flex flex-wrap items-baseline justify-between gap-2">
          <div>
            <h1 className="font-display text-3xl font-bold text-white">
              {session.completedFullDuration ? 'Session Complete' : 'Session Summary'}
            </h1>
            <p className="text-xs text-slate-400 mt-1 tabular-nums">
              {session.presetLabel} · {formatDuration(session.actualElapsedSec)} elapsed · {session.lanes} lanes · Rule switches: {session.ruleSwitches}
            </p>
          </div>
          <div className="text-right">
            <div className="text-[11px] uppercase tracking-wider text-slate-400">Game Score</div>
            <div className="font-display text-3xl font-bold text-cyan-300 tabular-nums">
              {session.score}
            </div>
            {session.inGameTier && (
              <div className="text-[11px] font-medium text-emerald-300 mt-0.5">
                In-game band: {session.inGameTier}
              </div>
            )}
          </div>
        </div>

        {/* Core separated cognitive & navigation metrics */}
        <section className="grid grid-cols-2 sm:grid-cols-4 gap-3">
          <MetricCard label="Overall Accuracy" value={`${session.overallAccuracy}%`} accent="text-cyan-300" />
          <MetricCard label="Target Detection" value={`${session.targetDetectionAccuracy}%`} accent="text-emerald-300" />
          <MetricCard label="False Alarm Rate" value={`${session.falseAlarmRate}%`} accent="text-amber-300" />
          <MetricCard
            label="Avg Reaction Time"
            value={session.avgReactionTimeMs > 0 ? `${session.avgReactionTimeMs} ms` : '—'}
            accent="text-white"
          />
          <MetricCard
            label="Sensitivity (d')"
            value={typeof session.dPrime === 'number' ? session.dPrime.toFixed(2) : '—'}
            accent="text-cyan-200"
          />
          <MetricCard
            label="RT Variability (SD)"
            value={session.rtStdDevMs && session.rtStdDevMs > 0 ? `${session.rtStdDevMs} ms` : '—'}
          />
          <MetricCard
            label="Omission Rate"
            value={typeof session.omissionRate === 'number' ? `${session.omissionRate}%` : '—'}
            accent={session.omissionRate && session.omissionRate > 25 ? 'text-amber-300' : 'text-slate-100'}
          />
          <MetricCard label="Navigation Collisions" value={session.collisions} accent={session.collisions > 0 ? 'text-rose-300' : 'text-slate-100'} />
        </section>

        {/* Secondary dual-task metrics strip */}
        <section className="rounded-xl bg-[#0d1726] border border-slate-800 px-4 py-3 flex flex-wrap items-center justify-between gap-3 text-xs text-slate-300 font-mono tabular-nums">
          <span>Dual-task balance: <strong className="text-white">{session.dualTaskBalance}%</strong></span>
          <span>Difficulty: <strong className="text-cyan-300">Lv {session.startingDifficulty.toFixed(1)} → {session.endingDifficulty.toFixed(1)} / 10</strong> (peak {session.peakDifficulty.toFixed(1)})</span>
          <span>Hits / Miss: <strong className="text-white">{session.targetHits} / {session.missedTargets}</strong></span>
          <span>No-Go Err: <strong className={session.nogoErrors > 0 ? 'text-rose-300' : 'text-white'}>{session.nogoErrors}</strong></span>
          <span>Median RT: <strong className="text-white">{session.medianReactionTimeMs > 0 ? `${session.medianReactionTimeMs} ms` : '—'}</strong></span>
        </section>

        {/* Graphs */}
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <TrendChart
            title="Adaptive Difficulty Progression"
            subtitle="Heuristic level adjustments (1.0 – 10.0) during this session"
            data={timelineData}
            minVal={1}
            maxVal={10}
            color="#22d3ee"
            primaryLabel="Level"
          />
          <TrendChart
            title="Overall Accuracy Over Session"
            subtitle="Combined target, inhibition, and navigation accuracy"
            data={accuracyTimeline}
            unit="%"
            minVal={0}
            maxVal={100}
            color="#34d399"
            primaryLabel="Accuracy"
          />
        </div>

        {/* Scientific Integrity Notice */}
        <div className="rounded-xl bg-[#0a1322] border border-slate-800 p-4 text-xs text-slate-400 leading-relaxed">
          <strong className="text-slate-200">Experimental metrics notice:</strong> Sensitivity (<span className="font-mono">d&apos;</span>), RT variability (SD), omission rate, and in-game bands are standard task-level statistics reflecting this session only. FocusDrive is not an FDA-cleared medical device, does not provide an official ADHD grade or diagnosis, and does not claim clinical attention improvements.
        </div>

        {/* Actions */}
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
          <button
            type="button"
            onClick={onTrainAgain}
            className="inline-flex items-center justify-center gap-2 rounded-xl bg-cyan-400 text-slate-950 font-display font-bold py-3.5 text-sm hover:bg-cyan-300 transition-colors min-h-[48px]"
          >
            <RotateCcw className="w-4 h-4" />
            Train Again
          </button>
          <button
            type="button"
            onClick={onOpenDashboard}
            className="inline-flex items-center justify-center gap-2 rounded-xl border border-slate-700 bg-[#0d1726] text-slate-100 font-medium py-3.5 text-sm hover:border-cyan-400/60 transition-colors min-h-[48px]"
          >
            <BarChart3 className="w-4 h-4 text-cyan-300" />
            Progress Dashboard
          </button>
          <button
            type="button"
            onClick={onHome}
            className="inline-flex items-center justify-center gap-2 rounded-xl border border-slate-800 bg-slate-900/70 text-slate-300 font-medium py-3.5 text-sm hover:text-white transition-colors min-h-[48px]"
          >
            <Home className="w-4 h-4" />
            Home
          </button>
        </div>
      </div>
    </div>
  );
};

function MetricCard({
  label,
  value,
  accent = 'text-white',
}: {
  label: string;
  value: React.ReactNode;
  accent?: string;
}) {
  return (
    <div className="rounded-xl bg-[#0d1726] border border-slate-800 p-4">
      <div className="text-xs text-slate-400">{label}</div>
      <div className={`font-display text-2xl font-bold tabular-nums mt-1 ${accent}`}>{value}</div>
    </div>
  );
}
