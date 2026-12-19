import { useMemo, useState } from 'react';
import { computeCombinedEqResponseDb } from '../dsp/rafaDspCore';
import {
  CROSSOVER_HZ,
  EQ_BAND_COLORS,
  EQ_FREQUENCIES_HZ,
  EQ_LABELS,
  EQ_MAX_DB,
  EQ_MIN_DB,
} from '../types/dsp';

interface EqCurveProps {
  gains: readonly number[];
  sampleRate?: number;
}

const VIEW_WIDTH = 720;
const VIEW_HEIGHT = 212;
const PAD_LEFT = 30;
const PAD_RIGHT = 14;
const PAD_TOP = 18;
const PAD_BOTTOM = 20;
const PLOT_W = VIEW_WIDTH - PAD_LEFT - PAD_RIGHT;
const PLOT_H = VIEW_HEIGHT - PAD_TOP - PAD_BOTTOM;
const MIN_LOG_F = Math.log10(20);
const MAX_LOG_F = Math.log10(20000);
const DB_TICKS = [15, 10, 5, 0, -5, -10, -15];

function freqToX(hz: number): number {
  const t = (Math.log10(hz) - MIN_LOG_F) / (MAX_LOG_F - MIN_LOG_F);
  return PAD_LEFT + Math.min(1, Math.max(0, t)) * PLOT_W;
}

function dbToY(db: number): number {
  const clamped = Math.min(EQ_MAX_DB, Math.max(EQ_MIN_DB, db));
  const normalized = (EQ_MAX_DB - clamped) / (EQ_MAX_DB * 2);
  return PAD_TOP + normalized * PLOT_H;
}

export function EqCurve({ gains, sampleRate = 48000 }: EqCurveProps) {
  const [hoveredIdx, setHoveredIdx] = useState<number | null>(null);

  const { responsePath, nodePoints, areaPath } = useMemo(() => {
    const samples = 260;
    const pts: Array<{ x: number; y: number }> = [];
    for (let i = 0; i <= samples; i++) {
      const logF = MIN_LOG_F + (i / samples) * (MAX_LOG_F - MIN_LOG_F);
      const hz = Math.pow(10, logF);
      const db = computeCombinedEqResponseDb(gains, hz, sampleRate);
      pts.push({ x: freqToX(hz), y: dbToY(db) });
    }

    const line = pts
      .map((p, i) => `${i === 0 ? 'M' : 'L'} ${p.x.toFixed(1)} ${p.y.toFixed(1)}`)
      .join(' ');

    const zeroY = dbToY(0);
    const area =
      `${line} L ${pts[pts.length - 1].x.toFixed(1)} ${zeroY.toFixed(1)} ` +
      `L ${pts[0].x.toFixed(1)} ${zeroY.toFixed(1)} Z`;

    const nodes = EQ_FREQUENCIES_HZ.map((hz, i) => ({
      x: freqToX(hz),
      y: dbToY(gains[i] ?? 0),
      hz,
      label: EQ_LABELS[i],
      gain: gains[i] ?? 0,
      color: EQ_BAND_COLORS[i],
    }));

    return {
      responsePath: line,
      nodePoints: nodes,
      areaPath: area,
    };
  }, [gains, sampleRate]);

  const xOver1 = freqToX(CROSSOVER_HZ[0]);
  const xOver2 = freqToX(CROSSOVER_HZ[1]);
  const zeroY = dbToY(0);
  const hovered = hoveredIdx !== null ? nodePoints[hoveredIdx] : null;

  return (
    <div className="w-full bg-[#090d1b] border border-indigo-900/60 rounded-md overflow-hidden shadow-inner">
      <svg
        viewBox={`0 0 ${VIEW_WIDTH} ${VIEW_HEIGHT}`}
        className="w-full h-auto block select-none"
        role="img"
        aria-label="15-band equalizer frequency response curve"
      >
        <defs>
          <linearGradient id="eqStrokeSpectrum" x1="0%" y1="0%" x2="100%" y2="0%">
            <stop offset="0%" stopColor="#ff4d6d" />
            <stop offset="16%" stopColor="#ff8c3b" />
            <stop offset="32%" stopColor="#facc15" />
            <stop offset="49%" stopColor="#10b981" />
            <stop offset="64%" stopColor="#22d3ee" />
            <stop offset="82%" stopColor="#818cf8" />
            <stop offset="100%" stopColor="#f472b6" />
          </linearGradient>
          <linearGradient id="eqAreaSpectrum" x1="0%" y1="0%" x2="100%" y2="0%">
            <stop offset="0%" stopColor="#ff4d6d" stopOpacity="0.34" />
            <stop offset="16%" stopColor="#ff8c3b" stopOpacity="0.28" />
            <stop offset="32%" stopColor="#facc15" stopOpacity="0.24" />
            <stop offset="49%" stopColor="#10b981" stopOpacity="0.26" />
            <stop offset="64%" stopColor="#22d3ee" stopOpacity="0.28" />
            <stop offset="82%" stopColor="#818cf8" stopOpacity="0.30" />
            <stop offset="100%" stopColor="#f472b6" stopOpacity="0.34" />
          </linearGradient>
          <filter id="eqCurveGlow" x="-4%" y="-25%" width="108%" height="150%">
            <feGaussianBlur stdDeviation="3.2" result="blur" />
            <feMerge>
              <feMergeNode in="blur" />
              <feMergeNode in="SourceGraphic" />
            </feMerge>
          </filter>
          <clipPath id="eqPlotClip">
            <rect x={PAD_LEFT} y={PAD_TOP} width={PLOT_W} height={PLOT_H} />
          </clipPath>
        </defs>

        {/* Band zone washes */}
        <rect
          x={PAD_LEFT}
          y={PAD_TOP}
          width={xOver1 - PAD_LEFT}
          height={PLOT_H}
          fill="#ff6b4a"
          fillOpacity="0.05"
        />
        <rect
          x={xOver1}
          y={PAD_TOP}
          width={xOver2 - xOver1}
          height={PLOT_H}
          fill="#2dd4bf"
          fillOpacity="0.035"
        />
        <rect
          x={xOver2}
          y={PAD_TOP}
          width={VIEW_WIDTH - PAD_RIGHT - xOver2}
          height={PLOT_H}
          fill="#a855f7"
          fillOpacity="0.055"
        />

        {/* Top band zone titles */}
        <text
          x={(PAD_LEFT + xOver1) / 2}
          y={11}
          textAnchor="middle"
          className="font-mono fill-[#ff8c3b]/70 text-[7.5px] font-medium tracking-wider"
        >
          LOW
        </text>
        <text
          x={(xOver1 + xOver2) / 2}
          y={11}
          textAnchor="middle"
          className="font-mono fill-[#2dd4bf]/70 text-[7.5px] font-medium tracking-wider"
        >
          MID
        </text>
        <text
          x={(xOver2 + (VIEW_WIDTH - PAD_RIGHT)) / 2}
          y={11}
          textAnchor="middle"
          className="font-mono fill-[#c084fc]/70 text-[7.5px] font-medium tracking-wider"
        >
          HIGH
        </text>

        {/* Outer frame */}
        <rect
          x={PAD_LEFT}
          y={PAD_TOP}
          width={PLOT_W}
          height={PLOT_H}
          fill="none"
          stroke="#1e2542"
          strokeWidth={1}
        />

        {/* Horizontal dB gridlines */}
        {DB_TICKS.map((tick) => {
          const y = dbToY(tick);
          const isZero = tick === 0;
          const showOnMobile = tick === 15 || tick === 0 || tick === -15;
          return (
            <g key={tick}>
              <line
                x1={PAD_LEFT}
                y1={y}
                x2={VIEW_WIDTH - PAD_RIGHT}
                y2={y}
                stroke={isZero ? '#64748b' : '#1b223d'}
                strokeWidth={isZero ? 1.3 : 1}
                strokeDasharray={isZero ? undefined : '2 3'}
              />
              <text
                x={PAD_LEFT - 5}
                y={y + 3}
                textAnchor="end"
                className={`font-mono text-[9px] sm:text-[8.5px] ${
                  isZero ? 'fill-slate-300 font-semibold' : 'fill-slate-500'
                } ${showOnMobile ? '' : 'hidden sm:inline'}`}
              >
                {tick > 0 ? `+${tick}` : `${tick}`}
              </text>
            </g>
          );
        })}

        {/* Vertical ISO gridlines and frequency labels */}
        {nodePoints.map((n, i) => {
          const isHovered = hoveredIdx === i;
          const showLabelOnMobile = i % 2 === 0;
          return (
            <g key={n.hz}>
              <line
                x1={n.x}
                y1={PAD_TOP}
                x2={n.x}
                y2={VIEW_HEIGHT - PAD_BOTTOM}
                stroke={n.color}
                strokeOpacity={isHovered ? 0.45 : 0.14}
                strokeWidth={isHovered ? 1.5 : 1}
              />
              <text
                x={n.x}
                y={VIEW_HEIGHT - 6}
                textAnchor="middle"
                fill={n.color}
                fillOpacity={isHovered ? 1 : 0.78}
                className={`font-mono text-[9px] sm:text-[8.5px] ${
                  isHovered ? 'font-bold' : ''
                } ${showLabelOnMobile ? '' : 'hidden sm:inline'}`}
              >
                {n.label}
              </text>
            </g>
          );
        })}

        {/* LR4 Crossover reference lines */}
        <line
          x1={xOver1}
          y1={PAD_TOP}
          x2={xOver1}
          y2={VIEW_HEIGHT - PAD_BOTTOM}
          stroke="#ff8c3b"
          strokeOpacity="0.6"
          strokeWidth={1.25}
          strokeDasharray="4 4"
        />
        <text
          x={xOver1 + 4}
          y={PAD_TOP + 10}
          className="font-mono fill-[#ff8c3b]/80 text-[7.5px] font-medium"
        >
          120 Hz
        </text>

        <line
          x1={xOver2}
          y1={PAD_TOP}
          x2={xOver2}
          y2={VIEW_HEIGHT - PAD_BOTTOM}
          stroke="#a855f7"
          strokeOpacity="0.7"
          strokeWidth={1.25}
          strokeDasharray="4 4"
        />
        <text
          x={xOver2 + 4}
          y={PAD_TOP + 10}
          className="font-mono fill-[#c084fc]/80 text-[7.5px] font-medium"
        >
          4 kHz
        </text>

        {/* Clipped response curve & spectrum area */}
        <g clipPath="url(#eqPlotClip)">
          <path d={areaPath} fill="url(#eqAreaSpectrum)" />

          {/* Glowing outer curve */}
          <path
            d={responsePath}
            fill="none"
            stroke="url(#eqStrokeSpectrum)"
            strokeWidth={3}
            strokeLinejoin="round"
            filter="url(#eqCurveGlow)"
          />
        </g>

        {/* Per-band vertical stems from 0 dB to node */}
        {nodePoints.map((n, i) => {
          if (Math.abs(n.gain) < 0.05) return null;
          return (
            <line
              key={`stem-${n.hz}`}
              x1={n.x}
              y1={zeroY}
              x2={n.x}
              y2={n.y}
              stroke={n.color}
              strokeOpacity={hoveredIdx === i ? 0.9 : 0.45}
              strokeWidth={hoveredIdx === i ? 2 : 1.25}
            />
          );
        })}

        {/* 15 EQ band nodes with generous hover hit area */}
        {nodePoints.map((n, i) => {
          const isHovered = hoveredIdx === i;
          const isActive = Math.abs(n.gain) >= 0.05;
          return (
            <g
              key={`node-${n.hz}`}
              onMouseEnter={() => setHoveredIdx(i)}
              onMouseLeave={() => setHoveredIdx(null)}
              className="cursor-default"
            >
              <circle cx={n.x} cy={n.y} r={11} fill="transparent" />
              {isHovered && (
                <circle
                  cx={n.x}
                  cy={n.y}
                  r={8}
                  fill={n.color}
                  fillOpacity="0.22"
                />
              )}
              <circle
                cx={n.x}
                cy={n.y}
                r={isHovered ? 5.2 : isActive ? 4.2 : 3.2}
                fill={isActive ? n.color : '#090d1b'}
                stroke={isHovered ? '#ffffff' : n.color}
                strokeWidth={isHovered ? 2 : 2}
              />
            </g>
          );
        })}

        {/* Dynamic hover readout */}
        {hovered && (
          <g pointerEvents="none">
            <rect
              x={Math.min(VIEW_WIDTH - PAD_RIGHT - 92, Math.max(PAD_LEFT + 4, hovered.x - 44))}
              y={hovered.y < PAD_TOP + 34 ? hovered.y + 12 : hovered.y - 30}
              width={88}
              height={22}
              rx={4}
              fill="#11162a"
              stroke={hovered.color}
              strokeWidth={1}
            />
            <text
              x={Math.min(VIEW_WIDTH - PAD_RIGHT - 48, Math.max(PAD_LEFT + 48, hovered.x))}
              y={hovered.y < PAD_TOP + 34 ? hovered.y + 27 : hovered.y - 15}
              textAnchor="middle"
              fill={hovered.color}
              className="font-mono text-[10px] font-semibold"
            >
              {`${hovered.label} · ${hovered.gain > 0 ? '+' : ''}${hovered.gain.toFixed(1)} dB`}
            </text>
          </g>
        )}
      </svg>
    </div>
  );
}
