import React from 'react';
import { BarChart3, BookOpen, Play, Settings, SlidersHorizontal, User } from 'lucide-react';
import { ScreenId, SessionRecord, UserProfile } from '../../game/types';
import { PWAInstallButton } from '../PWAControls';
import { FocusDriveLogo } from '../ShapeIcons';

interface WelcomeScreenProps {
  profile: UserProfile;
  sessions: SessionRecord[];
  onStartQuick: () => void;
  onNavigate: (screen: ScreenId) => void;
}

export const WelcomeScreen: React.FC<WelcomeScreenProps> = ({
  profile,
  sessions,
  onStartQuick,
  onNavigate,
}) => {
  const totalMinutes = Math.round(
    sessions.reduce((sum, s) => sum + s.actualElapsedSec, 0) / 60
  );

  return (
    <div className="fixed inset-0 z-10 flex flex-col justify-between p-5 sm:p-8 lg:p-12 overflow-y-auto">
      {/* Subtle scrim on left/top so text stays crisp over live 3D track */}
      <div
        aria-hidden="true"
        className="fixed inset-0 pointer-events-none"
        style={{
          background:
            'linear-gradient(100deg, rgba(6,11,20,0.88) 0%, rgba(6,11,20,0.48) 44%, rgba(6,11,20,0.06) 100%)',
        }}
      />

      {/* Top row: Brand & quiet utility links */}
      <div className="relative z-10 flex items-center justify-between gap-4">
        <FocusDriveLogo className="h-9 sm:h-10 w-auto" />
        <div className="flex items-center gap-1.5 sm:gap-2">
          <PWAInstallButton variant="compact" />
          <button
            type="button"
            onClick={() => onNavigate('profile')}
            aria-label="Open user profile"
            className="inline-flex items-center gap-2 rounded-lg px-3 py-2 text-xs sm:text-sm font-medium text-slate-300 hover:text-white hover:bg-slate-900/70 transition-colors min-h-[44px] whitespace-nowrap"
          >
            <User className="w-4 h-4 text-cyan-300" />
            <span className="hidden sm:inline">{profile.displayName}</span>
          </button>
          <button
            type="button"
            onClick={() => onNavigate('settings')}
            aria-label="Open settings"
            className="inline-flex items-center gap-2 rounded-lg px-3 py-2 text-xs sm:text-sm font-medium text-slate-300 hover:text-white hover:bg-slate-900/70 transition-colors min-h-[44px] whitespace-nowrap"
          >
            <Settings className="w-4 h-4" />
            <span className="hidden sm:inline">Settings</span>
          </button>
        </div>
      </div>

      {/* Main hero left-third focal lockup keeping right 3D track clear */}
      <div className="relative z-10 max-w-xl my-auto py-8 space-y-6">
        <div className="space-y-3">
          <h1
            className="font-display text-4xl sm:text-5xl lg:text-[54px] font-bold tracking-tight text-white leading-[1.06]"
            style={{ textWrap: 'balance' }}
          >
            Dual-task attention training on a dynamic 3D track.
          </h1>
          <p className="text-sm sm:text-base text-slate-300 leading-relaxed max-w-md">
            Glide smoothly in real-time space with touch, drag, or device tilt. Avoid obstacles, collect only the active target shape, inhibit No-Go cues, and adapt as difficulty escalates to level 10.
          </p>
        </div>

        {/* Single primary CTA + secondary session selector */}
        <div className="flex flex-wrap items-center gap-3">
          <button
            type="button"
            data-start="true"
            onClick={onStartQuick}
            className="inline-flex items-center justify-center gap-2.5 rounded-xl bg-cyan-400 text-slate-950 font-display font-bold px-7 py-3.5 text-base hover:bg-cyan-300 transition-colors min-h-[52px] whitespace-nowrap"
          >
            <Play className="w-5 h-5 fill-slate-950" />
            Start Training
          </button>
          <button
            type="button"
            onClick={() => onNavigate('select')}
            className="inline-flex items-center justify-center gap-2 rounded-xl border border-slate-600/90 text-slate-100 font-medium px-5 py-3.5 text-sm hover:border-cyan-400 transition-colors min-h-[52px] whitespace-nowrap"
            style={{ backgroundColor: 'rgba(13, 23, 38, 0.85)' }}
          >
            <SlidersHorizontal className="w-4 h-4 text-cyan-300" />
            Choose Session
          </button>
        </div>

        {/* Clean secondary navigation row */}
        <nav aria-label="Primary sections" className="flex flex-wrap items-center gap-x-6 gap-y-2 pt-1">
          <button
            type="button"
            onClick={() => onNavigate('instructions')}
            className="inline-flex items-center gap-2 text-sm font-medium text-slate-300 hover:text-cyan-300 transition-colors min-h-[40px] whitespace-nowrap"
          >
            <BookOpen className="w-4 h-4" />
            Instructions
          </button>
          <button
            type="button"
            onClick={() => onNavigate('dashboard')}
            className="inline-flex items-center gap-2 text-sm font-medium text-slate-300 hover:text-cyan-300 transition-colors min-h-[40px] whitespace-nowrap"
          >
            <BarChart3 className="w-4 h-4" />
            Progress Dashboard
          </button>
          {sessions.length > 0 && (
            <span className="text-xs font-mono tabular-nums text-slate-400">
              {sessions.length} session{sessions.length !== 1 ? 's' : ''} · {totalMinutes} min logged
            </span>
          )}
        </nav>
      </div>

      {/* Bottom safe margin: concise controls hint & scientific integrity notice */}
      <div className="relative z-10 -mx-5 sm:-mx-8 lg:-mx-12 -mb-5 sm:-mb-8 lg:-mb-12 px-5 sm:px-8 lg:px-12 pb-5 sm:pb-8 pt-6 flex flex-col sm:flex-row sm:items-end justify-between gap-2 text-xs text-slate-300"
        style={{ background: 'linear-gradient(to top, rgba(6,11,20,0.92) 0%, rgba(6,11,20,0.65) 55%, rgba(6,11,20,0) 100%)' }}
      >
        <p className="text-slate-200/95">
          Touch buttons · Swipe · Optional tilt · Arrow / A-D keys · Space for prompts
        </p>
        <p className="max-w-md sm:text-right leading-relaxed text-slate-300/90">
          Experimental cognitive-training game. Not an FDA-cleared medical device and does not diagnose or treat ADHD. Game scores do not establish everyday attention gains.
        </p>
      </div>
    </div>
  );
};
