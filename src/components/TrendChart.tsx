import React, { useState } from 'react';

export interface ChartPoint {
  label: string;
  value: number;
  secondaryValue?: number;
}

interface TrendChartProps {
  title: string;
  subtitle?: string;
  data: ChartPoint[];
  unit?: string;
  minVal?: number;
  maxVal?: number;
  color?: string;
  secondaryColor?: string;
  primaryLabel?: string;
  secondaryLabel?: string;
  emptyText?: string;
}

export const TrendChart: React.FC<TrendChartProps> = ({
  title,
  subtitle,
  data,
  unit = '',
  minVal,
  maxVal,
  color = '#22d3ee',
  secondaryColor = '#34d399',
  primaryLabel,
  secondaryLabel,
  emptyText = 'Complete a session to plot trend data.',
}) => {
  const [hoverIdx, setHoverIdx] = useState<number | null>(null);

  const width = 560;
  const height = 190;
  const padL = 44;
  const padR = 16;
  const padT = 16;
  const padB = 30;
  const plotW = width - padL - padR;
  const plotH = height - padT - padB;

  const allValues = data.flatMap((d) =>
    d.secondaryValue !== undefined ? [d.value, d.secondaryValue] : [d.value]
  );
  const lo = minVal !== undefined ? minVal : Math.min(...(allValues.length ? allValues : [0]));
  const rawHi = maxVal !== undefined ? maxVal : Math.max(...(allValues.length ? allValues : [100]));
  const hi = rawHi <= lo ? lo + 1 : rawHi;

  const xFor = (i: number) =>
    data.length <= 1 ? padL + plotW / 2 : padL + (i / (data.length - 1)) * plotW;
  const yFor = (v: number) => {
    const clamped = Math.max(lo, Math.min(hi, v));
    return padT + (1 - (clamped - lo) / (hi - lo)) * plotH;
  };

  const makePath = (vals: number[]) =>
    vals.map((v, i) => `${i === 0 ? 'M' : 'L'} ${xFor(i).toFixed(1)} ${yFor(v).toFixed(1)}`).join(' ');

  const areaPath =
    data.length > 1
      ? `${makePath(data.map((d) => d.value))} L ${xFor(data.length - 1).toFixed(1)} ${(padT + plotH).toFixed(1)} L ${xFor(0).toFixed(1)} ${(padT + plotH).toFixed(1)} Z`
      : '';

  const ticks = [lo, (lo + hi) / 2, hi];

  return (
    <div className="rounded-xl bg-[#0d1726] border border-slate-800/90 p-4 flex flex-col gap-3">
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <div>
          <h3 className="text-sm font-semibold text-slate-100">{title}</h3>
          {subtitle && <p className="text-xs text-slate-400 mt-0.5">{subtitle}</p>}
        </div>
        {(primaryLabel || secondaryLabel) && (
          <div className="flex items-center gap-3 text-xs text-slate-400">
            {primaryLabel && (
              <span className="flex items-center gap-1.5 whitespace-nowrap">
                <span className="inline-block w-2.5 h-0.5" style={{ backgroundColor: color }} />
                {primaryLabel}
              </span>
            )}
            {secondaryLabel && (
              <span className="flex items-center gap-1.5 whitespace-nowrap">
                <span
                  className="inline-block w-2.5 h-0.5"
                  style={{ backgroundColor: secondaryColor }}
                />
                {secondaryLabel}
              </span>
            )}
          </div>
        )}
      </div>

      {data.length === 0 ? (
        <div className="h-[168px] flex items-center justify-center rounded-lg bg-[#08101c] border border-slate-800/60 text-xs text-slate-500 px-4 text-center">
          {emptyText}
        </div>
      ) : (
        <div className="relative w-full">
          <svg
            viewBox={`0 0 ${width} ${height}`}
            className="w-full h-auto overflow-visible"
            role="img"
            aria-label={title}
            onMouseLeave={() => setHoverIdx(null)}
          >
            {ticks.map((t, i) => {
              const y = yFor(t);
              return (
                <g key={i}>
                  <line
                    x1={padL}
                    x2={width - padR}
                    y1={y}
                    y2={y}
                    stroke="#1e293b"
                    strokeDasharray={i === 0 ? undefined : '4 4'}
                    strokeWidth="1"
                  />
                  <text
                    x={padL - 8}
                    y={y + 4}
                    textAnchor="end"
                    fill="#94a3b8"
                    fontSize="11"
                    fontFamily="JetBrains Mono, monospace"
                  >
                    {Math.round(t * 10) / 10}
                    {unit}
                  </text>
                </g>
              );
            })}

            {areaPath && <path d={areaPath} fill={color} fillOpacity="0.09" />}

            {data.length > 1 && (
              <path
                d={makePath(data.map((d) => d.value))}
                fill="none"
                stroke={color}
                strokeWidth="2.5"
                strokeLinecap="round"
                strokeLinejoin="round"
              />
            )}

            {data.some((d) => d.secondaryValue !== undefined) && data.length > 1 && (
              <path
                d={makePath(data.map((d) => d.secondaryValue ?? 0))}
                fill="none"
                stroke={secondaryColor}
                strokeWidth="2"
                strokeDasharray="5 4"
                strokeLinecap="round"
                strokeLinejoin="round"
              />
            )}

            {data.map((d, i) => {
              const cx = xFor(i);
              const cy = yFor(d.value);
              const showLabel =
                data.length <= 6 || i === 0 || i === data.length - 1 || i === Math.floor(data.length / 2);
              return (
                <g key={i} onMouseEnter={() => setHoverIdx(i)} className="cursor-pointer">
                  <rect
                    x={cx - Math.max(10, plotW / Math.max(2, data.length * 2))}
                    y={padT}
                    width={Math.max(20, plotW / Math.max(1, data.length))}
                    height={plotH}
                    fill="transparent"
                  />
                  <circle
                    cx={cx}
                    cy={cy}
                    r={hoverIdx === i ? 5 : 3.2}
                    fill={color}
                    stroke="#060b14"
                    strokeWidth="1.5"
                  />
                  {d.secondaryValue !== undefined && (
                    <circle
                      cx={cx}
                      cy={yFor(d.secondaryValue)}
                      r={hoverIdx === i ? 4.5 : 2.8}
                      fill={secondaryColor}
                      stroke="#060b14"
                      strokeWidth="1.5"
                    />
                  )}
                  {showLabel && (
                    <text
                      x={cx}
                      y={height - 8}
                      textAnchor="middle"
                      fill="#94a3b8"
                      fontSize="10.5"
                      fontFamily="JetBrains Mono, monospace"
                    >
                      {d.label}
                    </text>
                  )}
                </g>
              );
            })}
          </svg>

          {hoverIdx !== null && data[hoverIdx] && (
            <div className="mt-1 flex items-center justify-between text-xs font-mono tabular-nums text-slate-300 bg-[#08101c] border border-slate-800 rounded-md px-3 py-1.5">
              <span>{data[hoverIdx].label}</span>
              <span>
                {primaryLabel || 'Value'}: <strong className="text-slate-100">{data[hoverIdx].value}{unit}</strong>
                {data[hoverIdx].secondaryValue !== undefined && (
                  <>
                    {' · '}
                    {secondaryLabel || 'Alt'}:{' '}
                    <strong className="text-slate-100">
                      {data[hoverIdx].secondaryValue}
                      {unit}
                    </strong>
                  </>
                )}
              </span>
            </div>
          )}
        </div>
      )}
    </div>
  );
};
