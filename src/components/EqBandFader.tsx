import { EQ_MAX_DB, EQ_MIN_DB } from '../types/dsp';

interface EqBandFaderProps {
  label: string;
  freqHz: number;
  value: number;
  color: string;
  onChange: (value: number) => void;
}

const TICK_PERCENTS = [0, 16.67, 33.33, 50, 66.67, 83.33, 100];

export function EqBandFader({ label, freqHz, value, color, onChange }: EqBandFaderProps) {
  const formattedFull = `${value > 0 ? '+' : ''}${value.toFixed(1)}`;
  const rounded = Math.round(value);
  const formattedCompact = `${rounded > 0 ? '+' : ''}${rounded}`;
  const isZero = Math.abs(value) < 0.05;
  const pct = ((value - EQ_MIN_DB) / (EQ_MAX_DB - EQ_MIN_DB)) * 100;
  const isBoost = value >= 0;
  const barHeightPct = Math.abs(pct - 50);

  return (
    <div
      className="flex flex-col items-center gap-1 sm:gap-1.5 min-w-0 flex-1 group"
      onDoubleClick={() => onChange(0)}
      title={`${freqHz} Hz (double-click to reset)`}
    >
      {/* Angled label on narrow portrait phones so all 15 labels stay clear without overlap */}
      <div className="h-5 sm:h-auto flex items-end sm:items-center justify-center w-full">
        <span
          className="font-mono text-[7.5px] sm:text-[9px] font-medium whitespace-nowrap -rotate-45 sm:rotate-0 origin-center sm:origin-auto transition-opacity group-hover:opacity-100 leading-none"
          style={{ color, opacity: isZero ? 0.72 : 0.95 }}
        >
          {label}
        </span>
      </div>

      {/* Sculpted console fader bay */}
      <div className="relative w-full max-w-[44px] h-[160px] sm:h-[196px] flex items-center justify-center rounded-[3px] sm:rounded bg-[#0a0e1d] border border-indigo-900/40 group-hover:border-indigo-700/60 transition-colors">
        {/* Inner travel track bounds (10px-12px cap padding top/bottom) */}
        <div className="absolute inset-x-0 top-2.5 bottom-2.5 sm:top-3 sm:bottom-3 pointer-events-none">
          {/* Side scale tick marks (center line always visible, outer ticks on sm+) */}
          {TICK_PERCENTS.map((tick) => {
            const isCenter = tick === 50;
            return (
              <div
                key={tick}
                className={`absolute inset-x-0.5 sm:inset-x-1.5 items-center justify-between ${
                  isCenter ? 'flex' : 'hidden sm:flex'
                }`}
                style={{ bottom: `${tick}%`, transform: 'translateY(50%)' }}
                aria-hidden="true"
              >
                <span
                  className={
                    isCenter
                      ? 'w-1 sm:w-2 h-[1.5px] bg-slate-400'
                      : 'w-1.5 h-px bg-slate-700'
                  }
                />
                <span
                  className={
                    isCenter
                      ? 'w-1 sm:w-2 h-[1.5px] bg-slate-400'
                      : 'w-1.5 h-px bg-slate-700'
                  }
                />
              </div>
            );
          })}

          {/* Recessed center groove */}
          <div className="absolute left-1/2 -translate-x-1/2 inset-y-0 w-[4px] sm:w-[6px] rounded-full bg-[#060913] border border-slate-800/80 overflow-hidden">
            {/* Bipolar glowing boost/cut fill from 0 dB center */}
            {!isZero && (
              <div
                className="absolute inset-x-0 rounded-full transition-all duration-75"
                style={{
                  backgroundColor: color,
                  boxShadow: `0 0 8px ${color}`,
                  bottom: isBoost ? '50%' : `${pct}%`,
                  height: `${barHeightPct}%`,
                }}
              />
            )}
          </div>

          {/* Hardware fader cap */}
          <div
            className="absolute left-1/2 w-[15px] sm:w-[26px] h-[12px] sm:h-[16px] rounded-[2px] sm:rounded-[3px] flex items-center justify-center transition-transform duration-75"
            style={{
              bottom: `${pct}%`,
              transform: 'translate(-50%, 50%)',
              background:
                'linear-gradient(180deg, #333e5e 0%, #1c233a 48%, #101525 100%)',
              border: `1px solid ${isZero ? '#475569' : color}`,
              boxShadow: isZero
                ? '0 2px 5px rgba(0,0,0,0.65)'
                : `0 2px 6px rgba(0,0,0,0.75), 0 0 8px ${color}55`,
            }}
            aria-hidden="true"
          >
            {/* Glowing LED center notch */}
            <span
              className="w-2.5 sm:w-4 h-[2px] sm:h-[2.5px] rounded-full"
              style={{
                backgroundColor: color,
                boxShadow: `0 0 5px ${color}`,
              }}
            />
          </div>
        </div>

        {/* Accessible native vertical range overlay */}
        <input
          type="range"
          min={EQ_MIN_DB}
          max={EQ_MAX_DB}
          step={0.1}
          value={value}
          onChange={(e) => onChange(parseFloat(e.target.value))}
          aria-label={`EQ band ${label} Hz gain in decibels`}
          className="relative z-10 w-full h-full opacity-0 cursor-ns-resize focus-visible:outline-none peer touch-none"
          style={{ writingMode: 'vertical-lr', direction: 'rtl' }}
        />

        {/* Focus ring shown only on keyboard focus */}
        <div
          className="absolute inset-0 rounded pointer-events-none opacity-0 peer-focus-visible:opacity-100 ring-2 ring-offset-1 ring-offset-[#11162a]"
          style={{ borderColor: color, boxShadow: `0 0 0 2px ${color}` }}
          aria-hidden="true"
        />
      </div>

      {/* Compact integer readout on portrait phones, full decimal on sm+ */}
      <span
        className={`sm:hidden font-mono text-[7.5px] leading-none tracking-tighter tabular-nums whitespace-nowrap ${
          isZero ? 'text-slate-500' : 'font-medium'
        }`}
        style={isZero ? undefined : { color }}
      >
        {formattedCompact}
      </span>
      <span
        className={`hidden sm:inline font-mono text-[9px] leading-none tabular-nums whitespace-nowrap ${
          isZero ? 'text-slate-500' : 'font-medium'
        }`}
        style={isZero ? undefined : { color }}
      >
        {formattedFull}
      </span>
    </div>
  );
}
