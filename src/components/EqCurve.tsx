import { useMemo } from 'react';
import { computeCombinedEqResponseDb } from '../dsp/rafaDspCore';
import {
  CROSSOVER_HZ,
  EQ_FREQUENCIES_HZ,
  EQ_LABELS,
  EQ_MAX_DB,
} from '../types/dsp';

interface EqCurveProps {
  gains: readonly number[];
  sampleRate?: number;
}

const VIEW_WIDTH = 960;
const VIEW_HEIGHT = 188;
const PAD_LEFT = 42;
const PAD_RIGHT = 18;
const PAD_TOP = 16;
const PAD_BOTTOM = 26;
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
  const clamped = Math.min(EQ_MAX_DB, Math.max(-EQ_MAX_DB, db));
  const normalized = (EQ_MAX_DB - clamped) / (EQ_MAX_DB * 2);
  return PAD_TOP + normalized * PLOT_H;
}

export function EqCurve({ gains, sampleRate = 48000 }: EqCurveProps) {
  const { responsePath, nodePoints, bandLinePoints, areaPath } = useMemo(() => {
    const samples = 220;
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
      label: EQ_LABELS[i],
      gain: gains[i] ?? 0,
    }));

    const bandLine = nodes
      .map((n, i) => `${i === 0 ? 'M' : 'L'} ${n.x.toFixed(1)} ${n.y.toFixed(1)}`)
      .join(' ');

    return {
      responsePath: line,
      nodePoints: nodes,
      bandLinePoints: bandLine,
      areaPath: area,
    };
  }, [gains, sampleRate]);

  const xOver1 = freqToX(CROSSOVER_HZ[0]);
  const xOver2 = freqToX(CROSSOVER_HZ[1]);

  return (
    <div className="w-full bg-[#0b1017] border border-slate-800 rounded-md overflow-hidden">
      <svg
        viewBox={`0 0 ${VIEW_WIDTH} ${VIEW_HEIGHT}`}
        className="w-full h-[188px] block select-none"
        role="img"
        aria-label="15-band equalizer frequency response curve"
      >
        <defs>
          <linearGradient id="eqAreaFill" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#22d3ee" stopOpacity="0.18" />
            <stop offset="100%" stopColor="#22d3ee" stopOpacity="0.02" />
          </linearGradient>
        </defs>

        {/* Horizontal dB gridlines */}
        {DB_TICKS.map((tick) => {
          const y = dbToY(tick);
          const isZero = tick === 0;
          return (
            <g key={tick}>
              <line
                x1={PAD_LEFT}
                y1={y}
                x2={VIEW_WIDTH - PAD_RIGHT}
                y2={y}
                stroke={isZero ? '#64748b' : '#1e293b'}
                strokeWidth={isZero ? 1.25 : 1}
              />
              <text
                x={PAD_LEFT - 8}
                y={y + 3.5}
                textAnchor="end"
                className="font-mono fill-slate-500 text-[10px]"
              >
                {tick > 0 ? `+${tick}` : `${tick}`}
              </text>
            </g>
          );
        })}

        {/* Vertical ISO center lines */}
        {EQ_FREQUENCIES_HZ.map((hz, i) => {
          const x = freqToX(hz);
          return (
            <g key={hz}>
              <line
                x1={x}
                y1={PAD_TOP}
                x2={x}
                y2={VIEW_HEIGHT - PAD_BOTTOM}
                stroke="#161f2c"
                strokeWidth={1}
              />
              <text
                x={x}
                y={VIEW_HEIGHT - 8}
                textAnchor="middle"
                className="font-mono fill-slate-500 text-[10px]"
              >
                {EQ_LABELS[i]}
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
          stroke="#475569"
          strokeWidth={1}
          strokeDasharray="3 4"
        />
        <text
          x={xOver1 + 4}
          y={PAD_TOP + 10}
          className="font-mono fill-slate-400 text-[9px]"
        >
          120 Hz
        </text>

        <line
          x1={xOver2}
          y1={PAD_TOP}
          x2={xOver2}
          y2={VIEW_HEIGHT - PAD_BOTTOM}
          stroke="#475569"
          strokeWidth={1}
          strokeDasharray="3 4"
        />
        <text
          x={xOver2 + 4}
          y={PAD_TOP + 10}
          className="font-mono fill-slate-400 text-[9px]"
        >
          4 kHz
        </text>

        {/* Subtle target polyline connecting fader nodes */}
        <path
          d={bandLinePoints}
          fill="none"
          stroke="#22d3ee"
          strokeOpacity="0.3"
          strokeWidth={1.25}
          strokeDasharray="2 3"
        />

        {/* Combined biquad magnitude response */}
        <path d={areaPath} fill="url(#eqAreaFill)" />
        <path
          d={responsePath}
          fill="none"
          stroke="#22d3ee"
          strokeWidth={2.25}
          strokeLinejoin="round"
        />

        {/* 15 EQ band gain node markers */}
        {nodePoints.map((n, i) => (
          <circle
            key={EQ_FREQUENCIES_HZ[i]}
            cx={n.x}
            cy={n.y}
            r={3.5}
            fill="#090d12"
            stroke="#22d3ee"
            strokeWidth={2}
          />
        ))}
      </svg>
    </div>
  );
}
