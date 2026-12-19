import { EQ_MAX_DB, EQ_MIN_DB } from '../types/dsp';

interface EqBandFaderProps {
  label: string;
  freqHz: number;
  value: number;
  onChange: (value: number) => void;
}

export function EqBandFader({ label, freqHz, value, onChange }: EqBandFaderProps) {
  const formatted = `${value > 0 ? '+' : ''}${value.toFixed(1)}`;
  const isZero = Math.abs(value) < 0.05;

  return (
    <div
      className="flex flex-col items-center gap-2 min-w-[54px] flex-1"
      onDoubleClick={() => onChange(0)}
      title={`${freqHz} Hz (double-click to reset)`}
    >
      <span className="font-mono text-[11px] font-medium text-slate-300 whitespace-nowrap">
        {label}
      </span>
      <div className="relative flex items-center justify-center h-[180px]">
        <div
          className="absolute left-1/2 -translate-x-1/2 w-5 h-px bg-slate-600 pointer-events-none"
          aria-hidden="true"
        />
        <input
          type="range"
          min={EQ_MIN_DB}
          max={EQ_MAX_DB}
          step={0.1}
          value={value}
          onChange={(e) => onChange(parseFloat(e.target.value))}
          aria-label={`EQ band ${label} Hz gain in decibels`}
          className="eq-fader"
        />
      </div>
      <span
        className={`font-mono text-[11px] tabular-nums whitespace-nowrap ${
          isZero ? 'text-slate-500' : 'text-cyan-300'
        }`}
      >
        {formatted} dB
      </span>
    </div>
  );
}
