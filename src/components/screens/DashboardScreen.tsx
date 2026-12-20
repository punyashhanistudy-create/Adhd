import React, { useMemo, useState } from 'react';
import { ArrowLeft, Download, Play, Trash2 } from 'lucide-react';
import { computeDashboardSummary, formatDuration, sessionsToCsv } from '../../game/analytics';
import { SessionRecord } from '../../game/types';
import { TrendChart } from '../TrendChart';

interface DashboardScreenProps {
  sessions: SessionRecord[];
  onDeleteSession: (id: string) => void;
  onStartTraining: () => void;
  onBack: () => void;
}

export const DashboardScreen: React.FC<DashboardScreenProps> = ({
  sessions,
  onDeleteSession,
  onStartTraining,
  onBack,
}) => {
  const [filterDuration, setFilterDuration] = useState<'all' | 'short' | 'standard' | 'long'>('all');

  const filteredSessions = useMemo(() => {
    return sessions.filter((s) => {
      if (filterDuration === 'short') return s.durationSec <= 300;
      if (filterDuration === 'standard') return s.durationSec === 600;
      if (filterDuration === 'long') return s.durationSec >= 900;
      return true;
    });
  }, [sessions, filterDuration]);

  const summary = useMemo(() => computeDashboardSummary(filteredSessions), [filteredSessions]);

  // Chronological order for trend charts
  const ordered = useMemo(() => [...filteredSessions].reverse(), [filteredSessions]);

  const labelFor = (s: SessionRecord, idx: number) =>
    ordered.length <= 8
      ? new Date(s.date).toLocaleDateString(undefined, { month: 'short', day: 'numeric' })
      : `#${idx + 1}`;

  const accuracyData = ordered.map((s, i) => ({
    label: labelFor(s, i),
    value: s.overallAccuracy,
    secondaryValue: s.targetDetectionAccuracy,
  }));

  const errorData = ordered.map((s, i) => ({
    label: labelFor(s, i),
    value: s.falseAlarmRate,
    secondaryValue: s.collisions,
  }));

  const rtData = ordered
    .filter((s) => s.avgReactionTimeMs > 0)
    .map((s, i) => ({
      label: labelFor(s, i),
      value: s.avgReactionTimeMs,
    }));

  const diffData = ordered.map((s, i) => ({
    label: labelFor(s, i),
    value: s.endingDifficulty,
    secondaryValue: s.peakDifficulty,
  }));

  const downloadCsv = () => {
    const csv = sessionsToCsv(filteredSessions);
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `focusdrive-history-${new Date().toISOString().slice(0, 10)}.csv`;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="fixed inset-0 z-20 overflow-y-auto bg-[#060b14]/95">
      <div className="max-w-5xl mx-auto px-4 sm:px-6 py-6 sm:py-10 space-y-6 safe-pb">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <button
            type="button"
            onClick={onBack}
            className="inline-flex items-center gap-2 text-sm text-slate-300 hover:text-white min-h-[44px]"
          >
            <ArrowLeft className="w-4 h-4" />
            Back
          </button>

          <div className="flex items-center gap-2">
            {sessions.length > 0 && (
              <button
                type="button"
                onClick={downloadCsv}
                className="inline-flex items-center gap-2 rounded-lg border border-slate-700 bg-[#0d1726] px-3.5 py-2 text-xs font-medium text-slate-200 hover:border-cyan-400/60 min-h-[40px]"
              >
                <Download className="w-3.5 h-3.5" />
                Export CSV
              </button>
            )}
            <button
              type="button"
              onClick={onStartTraining}
              className="inline-flex items-center gap-2 rounded-lg bg-cyan-400 text-slate-950 px-4 py-2 text-xs font-display font-bold hover:bg-cyan-300 min-h-[40px]"
            >
              <Play className="w-3.5 h-3.5 fill-slate-950" />
              New Session
            </button>
          </div>
        </div>

        <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
          <div>
            <h1 className="font-display text-3xl font-bold text-white">Progress Dashboard</h1>
            <p className="text-sm text-slate-400 mt-1">
              In-game metrics tracked locally across sessions. Saved offline in your browser.
            </p>
          </div>

          <div className="flex items-center gap-1 p-1 bg-[#0d1726] border border-slate-800 rounded-lg self-start">
            {(
              [
                ['all', 'All'],
                ['short', '1–5 min'],
                ['standard', '10 min'],
                ['long', '15–20 min'],
              ] as const
            ).map(([key, label]) => (
              <button
                key={key}
                type="button"
                onClick={() => setFilterDuration(key)}
                className={`px-3 py-1.5 text-xs font-medium rounded-md transition-colors whitespace-nowrap min-h-[34px] ${
                  filterDuration === key
                    ? 'bg-cyan-400 text-slate-950 font-semibold'
                    : 'text-slate-400 hover:text-slate-100'
                }`}
              >
                {label}
              </button>
            ))}
          </div>
        </div>

        {/* KPI strip */}
        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-3">
          <Kpi label="Sessions" value={summary.totalSessions} />
          <Kpi label="Overall Acc." value={summary.totalSessions ? `${summary.avgAccuracy}%` : '—'} accent="text-cyan-300" />
          <Kpi label="Target Hit Rate" value={summary.totalSessions ? `${summary.avgTargetDetection}%` : '—'} accent="text-emerald-300" />
          <Kpi label="False Alarm Rate" value={summary.totalSessions ? `${summary.avgFalseAlarmRate}%` : '—'} accent="text-amber-300" />
          <Kpi label="Avg Reaction" value={summary.avgReactionTimeMs ? `${summary.avgReactionTimeMs} ms` : '—'} />
          <Kpi label="Peak Difficulty" value={summary.peakDifficulty ? `Lv ${summary.peakDifficulty.toFixed(1)}` : '—'} />
        </div>

        {/* 4 Trend Charts */}
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <TrendChart
            title="Accuracy & Target Detection"
            subtitle="Overall session accuracy vs. target hit rate"
            data={accuracyData}
            unit="%"
            minVal={0}
            maxVal={100}
            color="#22d3ee"
            secondaryColor="#34d399"
            primaryLabel="Overall"
            secondaryLabel="Target Hit"
          />
          <TrendChart
            title="False Alarms & Navigation Collisions"
            subtitle="False alarm rate (%) and collision count"
            data={errorData}
            minVal={0}
            color="#f59e0b"
            secondaryColor="#f43f5e"
            primaryLabel="False Alarm %"
            secondaryLabel="Collisions"
          />
          <TrendChart
            title="Average Reaction Time"
            subtitle="Lower milliseconds indicate faster in-game responses"
            data={rtData}
            unit=" ms"
            color="#38bdf8"
            primaryLabel="Avg RT"
          />
          <TrendChart
            title="Difficulty Progression"
            subtitle="Ending and peak adaptive level (1.0 – 10.0) across sessions"
            data={diffData}
            minVal={1}
            maxVal={10}
            color="#34d399"
            secondaryColor="#22d3ee"
            primaryLabel="End Lv"
            secondaryLabel="Peak Lv"
          />
        </div>

        {/* Session history table */}
        <section className="rounded-xl bg-[#0d1726] border border-slate-800 overflow-hidden">
          <div className="px-4 py-3 border-b border-slate-800 flex items-center justify-between">
            <h2 className="text-sm font-semibold text-white">Session History</h2>
            <span className="text-xs font-mono tabular-nums text-slate-400">
              {filteredSessions.length} record{filteredSessions.length !== 1 ? 's' : ''}
            </span>
          </div>

          {filteredSessions.length === 0 ? (
            <div className="p-8 text-center space-y-3">
              <p className="text-sm text-slate-400">
                No training sessions recorded for this filter yet.
              </p>
              <button
                type="button"
                onClick={onStartTraining}
                className="inline-flex items-center gap-2 rounded-lg bg-cyan-400 text-slate-950 font-display font-bold px-5 py-2.5 text-sm hover:bg-cyan-300 min-h-[44px]"
              >
                <Play className="w-4 h-4 fill-slate-950" />
                Start First Session
              </button>
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="text-slate-400 bg-[#08101c] border-b border-slate-800">
                  <tr>
                    <th className="py-2.5 px-4 font-medium">Date</th>
                    <th className="py-2.5 px-3 font-medium">Session</th>
                    <th className="py-2.5 px-3 font-medium text-right">Overall</th>
                    <th className="py-2.5 px-3 font-medium text-right">Hits / Miss</th>
                    <th className="py-2.5 px-3 font-medium text-right">False Al.</th>
                    <th className="py-2.5 px-3 font-medium text-right">d&apos;</th>
                    <th className="py-2.5 px-3 font-medium text-right">Collisions</th>
                    <th className="py-2.5 px-3 font-medium text-right">Avg RT (SD)</th>
                    <th className="py-2.5 px-3 font-medium text-right">Band</th>
                    <th className="py-2.5 px-3 font-medium text-right">Difficulty</th>
                    <th className="py-2.5 px-3 font-medium text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/70 font-mono tabular-nums">
                  {filteredSessions.map((s) => (
                    <tr key={s.id} className="hover:bg-slate-800/30">
                      <td className="py-3 px-4 text-slate-300 whitespace-nowrap font-sans">
                        {new Date(s.date).toLocaleDateString(undefined, {
                          month: 'short',
                          day: 'numeric',
                          hour: '2-digit',
                          minute: '2-digit',
                        })}
                      </td>
                      <td className="py-3 px-3 text-slate-300 whitespace-nowrap font-sans">
                        {s.presetLabel} · {formatDuration(s.actualElapsedSec)}
                      </td>
                      <td className="py-3 px-3 text-right text-cyan-300 font-semibold">
                        {s.overallAccuracy}%
                      </td>
                      <td className="py-3 px-3 text-right text-slate-200">
                        {s.targetHits} / {s.missedTargets}
                      </td>
                      <td className="py-3 px-3 text-right text-amber-300">
                        {s.falseAlarmRate}%
                      </td>
                      <td className="py-3 px-3 text-right text-cyan-200">
                        {typeof s.dPrime === 'number' ? s.dPrime.toFixed(2) : '—'}
                      </td>
                      <td className="py-3 px-3 text-right text-rose-300">
                        {s.collisions}
                      </td>
                      <td className="py-3 px-3 text-right text-slate-200 whitespace-nowrap">
                        {s.avgReactionTimeMs > 0
                          ? `${s.avgReactionTimeMs}${s.rtStdDevMs ? ` (±${s.rtStdDevMs})` : ''} ms`
                          : '—'}
                      </td>
                      <td className="py-3 px-3 text-right text-emerald-200 font-sans whitespace-nowrap">
                        {s.inGameTier ?? '—'}
                      </td>
                      <td className="py-3 px-3 text-right text-emerald-300 whitespace-nowrap">
                        Lv {s.endingDifficulty.toFixed(1)}
                      </td>
                      <td className="py-3 px-3 text-right">
                        <button
                          type="button"
                          onClick={() => onDeleteSession(s.id)}
                          aria-label={`Delete session from ${new Date(s.date).toLocaleDateString()}`}
                          className="p-2 rounded-md text-slate-400 hover:text-rose-300 hover:bg-rose-950/40 transition-colors"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>

        {/* Scientific separation statement */}
        <footer className="rounded-xl bg-[#0a1322] border border-slate-800 p-4 text-xs text-slate-400 leading-relaxed">
          <strong className="text-slate-200">About these metrics:</strong> Signal detection sensitivity (<span className="font-mono">d&apos;</span>), RT variability (SD), and in-game bands measure task performance inside FocusDrive only. This is an experimental educational game — not an official ADHD grading tool, diagnosis, or clinical treatment — and rising in-game scores do not establish everyday attention improvement.
        </footer>
      </div>
    </div>
  );
};

function Kpi({
  label,
  value,
  accent = 'text-white',
}: {
  label: string;
  value: React.ReactNode;
  accent?: string;
}) {
  return (
    <div className="rounded-xl bg-[#0d1726] border border-slate-800 p-3.5">
      <div className="text-[11px] text-slate-400">{label}</div>
      <div className={`font-display text-xl font-bold tabular-nums mt-1 ${accent}`}>{value}</div>
    </div>
  );
}
