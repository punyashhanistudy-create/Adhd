import React from 'react';
import { ArrowLeft, Play } from 'lucide-react';
import { TARGET_RULES } from '../../game/types';
import { ShapeGlyph } from '../ShapeIcons';

interface InstructionsScreenProps {
  onStart: () => void;
  onBack: () => void;
}

export const InstructionsScreen: React.FC<InstructionsScreenProps> = ({
  onStart,
  onBack,
}) => {
  return (
    <div className="fixed inset-0 z-20 overflow-y-auto bg-[#060b14]/94">
      <div className="max-w-4xl mx-auto px-4 sm:px-6 py-6 sm:py-10 space-y-8 safe-pb">
        <div className="flex items-center justify-between">
          <button
            type="button"
            onClick={onBack}
            className="inline-flex items-center gap-2 text-sm text-slate-300 hover:text-white min-h-[44px]"
          >
            <ArrowLeft className="w-4 h-4" />
            Back
          </button>
          <span className="text-xs text-slate-400">Dual-task guide</span>
        </div>

        <div>
          <h1 className="font-display text-3xl font-bold text-white">How FocusDrive Works</h1>
          <p className="text-sm text-slate-400 mt-1 max-w-2xl">
            Steering navigation and selective target detection run simultaneously on the same track. Use shape and color cues together — every rule displays an explicit text label.
          </p>
        </div>

        {/* Visual Object Key */}
        <section className="space-y-3">
          <h2 className="text-sm font-semibold text-slate-200">Track Objects &amp; Actions</h2>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
            {TARGET_RULES.map((rule) => (
              <div
                key={rule.id}
                className="rounded-xl bg-[#0d1726] border border-slate-800 p-4 flex items-start gap-3"
              >
                <ShapeGlyph shape={rule.shape} color={rule.colorHex} size={36} />
                <div>
                  <div className="font-medium text-sm text-white">{rule.label}</div>
                  <p className="text-xs text-slate-400 mt-1 leading-relaxed">
                    Collect when shown as the active target rule. Ignore when it acts as a distractor.
                  </p>
                </div>
              </div>
            ))}

            <div className="rounded-xl bg-[#0d1726] border border-rose-900/60 p-4 flex items-start gap-3">
              <ShapeGlyph shape="nogo" size={36} />
              <div>
                <div className="font-medium text-sm text-rose-200">No-Go Octagon</div>
                <p className="text-xs text-slate-400 mt-1 leading-relaxed">
                  Response inhibition cue. Never steer into it or tap it when it appears as a flank prompt.
                </p>
              </div>
            </div>

            <div className="rounded-xl bg-[#0d1726] border border-slate-800 p-4 flex items-start gap-3 sm:col-span-2">
              <ShapeGlyph shape="obstacle" size={36} />
              <div>
                <div className="font-medium text-sm text-white">Track Barrier Obstacle</div>
                <p className="text-xs text-slate-400 mt-1 leading-relaxed">
                  Solid hazard blockade spanning one lane. Steer left or right to pass safely around it. Collisions count as navigation errors.
                </p>
              </div>
            </div>
          </div>
        </section>

        {/* Five Cognitive Task Components */}
        <section className="rounded-xl bg-[#0d1726] border border-slate-800 p-5 space-y-4">
          <h2 className="text-base font-semibold text-white">Five Simultaneous Task Principles</h2>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4 text-sm text-slate-300 leading-relaxed">
            <div>
              <h3 className="font-medium text-cyan-300">1. Sustained Attention</h3>
              <p className="text-xs text-slate-400 mt-1">Continuous stream of targets and non-targets throughout the session. Tracks hits and missed targets (omissions).</p>
            </div>
            <div>
              <h3 className="font-medium text-cyan-300">2. Selective Attention</h3>
              <p className="text-xs text-slate-400 mt-1">Non-matching shapes appear beside active targets. Ignore irrelevant distractors to avoid false alarms.</p>
            </div>
            <div>
              <h3 className="font-medium text-cyan-300">3. Response Inhibition</h3>
              <p className="text-xs text-slate-400 mt-1">Crimson No-Go signals require withholding movement or tap responses. False responses are logged separately.</p>
            </div>
            <div>
              <h3 className="font-medium text-cyan-300">4. Cognitive Flexibility</h3>
              <p className="text-xs text-slate-400 mt-1">Periodically, the target rule changes (for example, Emerald Sphere → Cyan Hex Prism) with a banner and chime.</p>
            </div>
            <div className="md:col-span-2">
              <h3 className="font-medium text-cyan-300">5. Dual-Task Performance &amp; Prompted Taps</h3>
              <p className="text-xs text-slate-400 mt-1">Navigate barriers while watching for targets and occasional flank tap prompts (Go or No-Go). Both navigation errors and target accuracy are measured independently.</p>
            </div>
          </div>
        </section>

        {/* Transparent Adaptive Algorithm Documentation */}
        <section className="rounded-xl bg-[#0d1726] border border-slate-800 p-5 space-y-2">
          <h2 className="text-base font-semibold text-white">Transparent Adaptive Difficulty Heuristic (1.0 – 10.0)</h2>
          <p className="text-xs text-slate-300 leading-relaxed">
            Every 10 seconds during Training, FocusDrive evaluates a rolling window across a <span className="font-mono">1.0 – 10.0</span> scale. Higher levels increase track speed, spawn double waves, add subtle lateral target/distractor sway, and shorten rule-switch intervals:
          </p>
          <ul className="text-xs text-slate-400 space-y-1.5 list-disc pl-5 leading-relaxed">
            <li><strong className="text-emerald-300">Step Up (+0.35 to +0.71):</strong> Target detection &ge; 80%, false alarms &le; 18%, and 0 collisions (with bonuses for speed &lt; 820 ms and &ge; 92% accuracy).</li>
            <li><strong className="text-cyan-300">Steady Progression (+0.12):</strong> After 30 seconds, consistent performance (&ge; 68% hits, &le; 1 collision) gently climbs over time.</li>
            <li><strong className="text-amber-300">Step Down (-0.25 to -0.42):</strong> Target detection &lt; 58%, false alarms &gt; 32%, or 2+ collisions in the window.</li>
          </ul>
          <p className="text-xs text-slate-400 pt-1">
            <strong className="text-slate-200">Metrics reported:</strong> Standard experimental Signal Detection Theory sensitivity (<span className="font-mono">d&apos;</span>), RT variability (SD), omission rate, and non-clinical in-game bands. These do <em>not</em> constitute an official ADHD grade, diagnosis, or clinically validated outcome.
          </p>
        </section>

        {/* Controls */}
        <section className="grid grid-cols-1 sm:grid-cols-3 gap-3 text-xs">
          <div className="rounded-xl bg-[#0d1726] border border-slate-800 p-4">
            <div className="font-semibold text-white mb-1">Analog Touch &amp; Drag</div>
            <p className="text-slate-400">Hold Left / Right pads to glide smoothly, drag directly across the track, or tap Center to realign. Switch to discrete lanes anytime.</p>
          </div>
          <div className="rounded-xl bg-[#0d1726] border border-slate-800 p-4">
            <div className="font-semibold text-white mb-1">Real-Time Device Tilt</div>
            <p className="text-slate-400">Enable gyroscope steering in Settings for proportional real-time tilt across the track. Use the Compass icon to recenter your neutral angle.</p>
          </div>
          <div className="rounded-xl bg-[#0d1726] border border-slate-800 p-4">
            <div className="font-semibold text-white mb-1">Keyboard</div>
            <p className="text-slate-400">Hold Left / Right arrows or A / D to glide smoothly, Space to tap active Go prompt, P or Escape to pause, M to mute audio.</p>
          </div>
        </section>

        <div className="flex justify-end">
          <button
            type="button"
            onClick={onStart}
            className="inline-flex items-center justify-center gap-2 rounded-xl bg-cyan-400 text-slate-950 font-display font-bold px-7 py-3.5 text-sm hover:bg-cyan-300 transition-colors min-h-[48px]"
          >
            <Play className="w-4 h-4 fill-slate-950" />
            Choose Session
          </button>
        </div>
      </div>
    </div>
  );
};
