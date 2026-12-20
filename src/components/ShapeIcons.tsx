import React from 'react';
import { StimulusShape } from '../game/types';

export const FocusDriveLogo: React.FC<{ className?: string }> = ({ className = 'h-10' }) => (
  <svg
    viewBox="0 0 280 56"
    fill="none"
    xmlns="http://www.w3.org/2000/svg"
    className={className}
    aria-label="FocusDrive"
    role="img"
  >
    {/* Geometric track-chevron emblem */}
    <rect x="2" y="6" width="44" height="44" rx="10" fill="#0d1726" stroke="#22d3ee" strokeWidth="1.5" strokeOpacity="0.65" />
    <path d="M12 42L20 14h8l8 28" stroke="#22d3ee" strokeWidth="2.2" strokeOpacity="0.4" strokeLinecap="round" />
    <polygon points="24,14 31,32 24,28.5 17,32" fill="#22d3ee" />
    <circle cx="24" cy="39" r="3.6" fill="#34d399" />
    {/* Wordmark */}
    <text
      x="60"
      y="37"
      fill="#f8fafc"
      fontFamily="Oxanium, system-ui, sans-serif"
      fontSize="30"
      fontWeight="700"
      letterSpacing="2.5"
    >
      FOCUS<tspan fill="#22d3ee">DRIVE</tspan>
    </text>
  </svg>
);

export const ShapeGlyph: React.FC<{
  shape: StimulusShape | 'nogo' | 'obstacle';
  color?: string;
  size?: number;
}> = ({ shape, color, size = 28 }) => {
  if (shape === 'orb') {
    const c = color || '#34d399';
    return (
      <svg width={size} height={size} viewBox="0 0 32 32" fill="none" aria-hidden="true">
        <circle cx="16" cy="16" r="12" stroke={c} strokeWidth="2" strokeOpacity="0.65" />
        <circle cx="16" cy="16" r="7.5" fill={c} />
        <circle cx="13.5" cy="13.5" r="2.2" fill="#ffffff" fillOpacity="0.6" />
      </svg>
    );
  }
  if (shape === 'prism') {
    const c = color || '#22d3ee';
    return (
      <svg width={size} height={size} viewBox="0 0 32 32" fill="none" aria-hidden="true">
        <polygon points="16,3 27,9.5 27,22.5 16,29 5,22.5 5,9.5" stroke={c} strokeWidth="2" strokeOpacity="0.7" fill="none" />
        <polygon points="16,7.5 23,11.5 23,20.5 16,24.5 9,20.5 9,11.5" fill={c} />
        <polyline points="16,7.5 16,16 23,11.5" stroke="#ffffff" strokeOpacity="0.45" strokeWidth="1.5" />
      </svg>
    );
  }
  if (shape === 'diamond') {
    const c = color || '#f59e0b';
    return (
      <svg width={size} height={size} viewBox="0 0 32 32" fill="none" aria-hidden="true">
        <polygon points="16,3 28,16 16,29 4,16" stroke={c} strokeWidth="2" strokeOpacity="0.7" fill="none" />
        <polygon points="16,7 24,16 16,25 8,16" fill={c} />
        <polygon points="16,7 20,16 16,16" fill="#ffffff" fillOpacity="0.4" />
      </svg>
    );
  }
  if (shape === 'nogo') {
    return (
      <svg width={size} height={size} viewBox="0 0 32 32" fill="none" aria-hidden="true">
        <polygon
          points="11,3 21,3 29,11 29,21 21,29 11,29 3,21 3,11"
          fill="#4c0519"
          stroke="#f43f5e"
          strokeWidth="2.5"
        />
        <line x1="10.5" y1="10.5" x2="21.5" y2="21.5" stroke="#f8fafc" strokeWidth="3" strokeLinecap="round" />
        <line x1="21.5" y1="10.5" x2="10.5" y2="21.5" stroke="#f8fafc" strokeWidth="3" strokeLinecap="round" />
      </svg>
    );
  }
  return (
    <svg width={size} height={size} viewBox="0 0 32 32" fill="none" aria-hidden="true">
      <rect x="4" y="21" width="24" height="6" rx="1.5" fill="#334155" />
      <rect x="6" y="7" width="4" height="15" rx="1" fill="#475569" />
      <rect x="22" y="7" width="4" height="15" rx="1" fill="#475569" />
      <rect x="4" y="9" width="24" height="8" rx="1.5" fill="#be123c" stroke="#f43f5e" strokeWidth="1.5" />
      <path d="M10 9l-3 8M17 9l-3 8M24 9l-3 8" stroke="#f8fafc" strokeWidth="2" strokeOpacity="0.85" />
    </svg>
  );
};
