import React, { useState } from 'react';
import { ArrowLeft, Check } from 'lucide-react';
import { computeDashboardSummary } from '../../game/analytics';
import { SESSION_PRESETS, SessionRecord, TrackTheme, UserProfile } from '../../game/types';

interface ProfileScreenProps {
  profile: UserProfile;
  sessions: SessionRecord[];
  onSave: (profile: UserProfile) => void;
  onBack: () => void;
}

export const ProfileScreen: React.FC<ProfileScreenProps> = ({
  profile,
  sessions,
  onSave,
  onBack,
}) => {
  const [name, setName] = useState(profile.displayName);
  const [goal, setGoal] = useState(profile.focusGoal);
  const [preferredDuration, setPreferredDuration] = useState(profile.preferredDurationSec);
  const [preferredTheme, setPreferredTheme] = useState<TrackTheme>(profile.preferredTheme);
  const [savedNotice, setSavedNotice] = useState(false);

  const summary = computeDashboardSummary(sessions);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const cleanedName = name.trim() || 'Driver';
    onSave({
      ...profile,
      displayName: cleanedName,
      focusGoal: goal.trim(),
      preferredDurationSec: preferredDuration,
      preferredTheme,
    });
    setSavedNotice(true);
    window.setTimeout(() => setSavedNotice(false), 2400);
  };

  return (
    <div className="fixed inset-0 z-20 overflow-y-auto bg-[#060b14]/94">
      <div className="max-w-3xl mx-auto px-4 sm:px-6 py-6 sm:py-10 space-y-8 safe-pb">
        <div className="flex items-center justify-between">
          <button
            type="button"
            onClick={onBack}
            className="inline-flex items-center gap-2 text-sm text-slate-300 hover:text-white min-h-[44px]"
          >
            <ArrowLeft className="w-4 h-4" />
            Back
          </button>
          <span className="text-xs text-slate-400">Stored locally on this device</span>
        </div>

        <div>
          <h1 className="font-display text-3xl font-bold text-white">Player Profile</h1>
          <p className="text-sm text-slate-400 mt-1">
            Personalize your FocusDrive preferences. No account or internet connection is required.
          </p>
        </div>

        {/* Local training stats strip */}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
          <div className="rounded-xl bg-[#0d1726] border border-slate-800 p-4">
            <div className="text-xs text-slate-400">Sessions</div>
            <div className="font-display text-2xl font-bold text-white tabular-nums mt-1">
              {summary.totalSessions}
            </div>
          </div>
          <div className="rounded-xl bg-[#0d1726] border border-slate-800 p-4">
            <div className="text-xs text-slate-400">Minutes Logged</div>
            <div className="font-display text-2xl font-bold text-white tabular-nums mt-1">
              {summary.totalMinutes}
            </div>
          </div>
          <div className="rounded-xl bg-[#0d1726] border border-slate-800 p-4">
            <div className="text-xs text-slate-400">Day Streak</div>
            <div className="font-display text-2xl font-bold text-cyan-300 tabular-nums mt-1">
              {summary.streakDays}
            </div>
          </div>
          <div className="rounded-xl bg-[#0d1726] border border-slate-800 p-4">
            <div className="text-xs text-slate-400">Peak Level</div>
            <div className="font-display text-2xl font-bold text-emerald-300 tabular-nums mt-1">
              {summary.peakDifficulty > 0 ? summary.peakDifficulty.toFixed(1) : '—'}
            </div>
          </div>
        </div>

        <form onSubmit={handleSubmit} className="rounded-xl bg-[#0d1726] border border-slate-800 p-5 sm:p-6 space-y-5">
          <div>
            <label htmlFor="profile-name" className="block text-sm font-medium text-slate-200 mb-1.5">
              Display Name
            </label>
            <input
              id="profile-name"
              type="text"
              maxLength={40}
              value={name}
              onChange={(e) => setName(e.target.value)}
              className="w-full rounded-lg bg-[#08101c] border border-slate-700 px-3.5 py-2.5 text-sm text-white focus:outline-none focus:border-cyan-400 min-h-[44px]"
              placeholder="Enter display name"
            />
          </div>

          <div>
            <label htmlFor="profile-goal" className="block text-sm font-medium text-slate-200 mb-1.5">
              Personal Practice Note
            </label>
            <textarea
              id="profile-goal"
              rows={2}
              maxLength={140}
              value={goal}
              onChange={(e) => setGoal(e.target.value)}
              className="w-full rounded-lg bg-[#08101c] border border-slate-700 px-3.5 py-2.5 text-sm text-white focus:outline-none focus:border-cyan-400"
              placeholder="Optional personal goal for game practice"
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label htmlFor="profile-duration" className="block text-sm font-medium text-slate-200 mb-1.5">
                Preferred Session Length
              </label>
              <select
                id="profile-duration"
                value={preferredDuration}
                onChange={(e) => setPreferredDuration(Number(e.target.value))}
                className="w-full rounded-lg bg-[#08101c] border border-slate-700 px-3.5 py-2.5 text-sm text-white focus:outline-none focus:border-cyan-400 min-h-[44px]"
              >
                {SESSION_PRESETS.map((p) => (
                  <option key={p.id} value={p.durationSec}>
                    {p.label} — {p.subtitle}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label htmlFor="profile-theme" className="block text-sm font-medium text-slate-200 mb-1.5">
                Preferred Track Theme
              </label>
              <select
                id="profile-theme"
                value={preferredTheme}
                onChange={(e) => setPreferredTheme(e.target.value as TrackTheme)}
                className="w-full rounded-lg bg-[#08101c] border border-slate-700 px-3.5 py-2.5 text-sm text-white focus:outline-none focus:border-cyan-400 min-h-[44px]"
              >
                <option value="obsidian">Obsidian Circuit</option>
                <option value="solar">Solar Ridge</option>
                <option value="cryo">Cryo Corridor</option>
              </select>
            </div>
          </div>

          <div className="flex items-center justify-between gap-3 pt-2">
            <span className="text-xs text-emerald-300 inline-flex items-center gap-1.5" role="status">
              {savedNotice && (
                <>
                  <Check className="w-4 h-4" />
                  Profile saved locally
                </>
              )}
            </span>
            <button
              type="submit"
              className="rounded-xl bg-cyan-400 text-slate-950 font-display font-bold px-6 py-2.5 text-sm hover:bg-cyan-300 transition-colors min-h-[44px]"
            >
              Save Profile
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
