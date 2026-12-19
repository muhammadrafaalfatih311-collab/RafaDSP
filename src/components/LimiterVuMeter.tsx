import { useEffect, useState } from 'react';
import { VU_MAX_DB, VU_MIN_DB, clamp, type OutputMeters } from '../types/dsp';

interface LimiterVuMeterProps {
  meters: OutputMeters;
  ceilingDb: number;
}

const SCALE_TICKS = [0, -6, -12, -24, -36, -48];

function dbToPercent(db: number): number {
  const clamped = clamp(db, VU_MIN_DB, VU_MAX_DB);
  return ((clamped - VU_MIN_DB) / (VU_MAX_DB - VU_MIN_DB)) * 100;
}

export function LimiterVuMeter({ meters, ceilingDb }: LimiterVuMeterProps) {
  const [peakHold, setPeakHold] = useState<{ l: number; r: number }>({
    l: VU_MIN_DB,
    r: VU_MIN_DB,
  });

  useEffect(() => {
    setPeakHold((prev) => ({
      l: meters.peakDbL >= prev.l ? meters.peakDbL : Math.max(VU_MIN_DB, prev.l - 0.6),
      r: meters.peakDbR >= prev.r ? meters.peakDbR : Math.max(VU_MIN_DB, prev.r - 0.6),
    }));
  }, [meters.peakDbL, meters.peakDbR]);

  const ceilingPct = dbToPercent(ceilingDb);
  const channels = [
    { label: 'L', rmsDb: meters.rmsDbL, peakDb: peakHold.l },
    { label: 'R', rmsDb: meters.rmsDbR, peakDb: peakHold.r },
  ];

  return (
    <div className="flex flex-col items-center gap-1 sm:gap-1.5 shrink-0">
      <div className="flex items-center gap-1 sm:gap-1.5">
        <div className="flex flex-col justify-between h-[104px] sm:h-[138px] font-mono text-[7.5px] sm:text-[9px] text-slate-400 tabular-nums text-right leading-none">
          {SCALE_TICKS.map((tick) => (
            <span key={tick}>{tick === 0 ? '0' : tick}</span>
          ))}
        </div>

        <div className="relative flex items-end gap-1 sm:gap-1.5 h-[104px] sm:h-[138px]">
          {/* Horizontal gridlines */}
          {SCALE_TICKS.slice(1, -1).map((tick) => (
            <div
              key={tick}
              className="absolute inset-x-0 border-t border-indigo-200/10 pointer-events-none z-10"
              style={{ bottom: `${dbToPercent(tick)}%` }}
              aria-hidden="true"
            />
          ))}

          {/* Live limiter ceiling reference line */}
          <div
            className="absolute -inset-x-1 border-t border-dashed border-[#f472b6] pointer-events-none z-20"
            style={{ bottom: `${ceilingPct}%` }}
            title={`Ceiling: ${ceilingDb.toFixed(1)} dBFS`}
            aria-hidden="true"
          />

          {channels.map((ch) => {
            const rmsPct = dbToPercent(ch.rmsDb);
            const peakPct = dbToPercent(ch.peakDb);
            return (
              <div
                key={ch.label}
                className="relative w-3 sm:w-4 h-full bg-[#090d1b] border border-indigo-900/60 rounded-sm overflow-hidden flex items-end"
                role="meter"
                aria-label={`Limiter processed output channel ${ch.label}`}
                aria-valuemin={VU_MIN_DB}
                aria-valuemax={VU_MAX_DB}
                aria-valuenow={Math.round(ch.rmsDb * 10) / 10}
              >
                <div
                  className="w-full origin-bottom transition-transform duration-75"
                  style={{
                    height: '100%',
                    backgroundImage:
                      'linear-gradient(to top, #10b981 0%, #2dd4bf 38%, #facc15 68%, #ff8c3b 86%, #ff4d6d 100%)',
                    transform: `scaleY(${(rmsPct / 100).toFixed(4)})`,
                  }}
                />
                {ch.peakDb > VU_MIN_DB + 0.5 && (
                  <div
                    className="absolute inset-x-0 h-[2px] bg-white pointer-events-none transition-[bottom] duration-75"
                    style={{
                      bottom: `calc(${Math.min(100, peakPct)}% - 1px)`,
                      boxShadow: '0 0 6px rgba(255,255,255,0.75)',
                    }}
                    aria-hidden="true"
                  />
                )}
              </div>
            );
          })}
        </div>
      </div>

      <div className="flex items-center gap-2 sm:gap-2.5 pl-3.5 sm:pl-4 font-mono text-[8px] sm:text-[9.5px] tabular-nums whitespace-nowrap">
        <span className="text-[#2dd4bf]">
          L{meters.rmsDbL <= VU_MIN_DB + 0.2 ? '' : ` ${meters.rmsDbL.toFixed(0)}`}
        </span>
        <span className="text-[#38bdf8]">
          R{meters.rmsDbR <= VU_MIN_DB + 0.2 ? '' : ` ${meters.rmsDbR.toFixed(0)}`}
        </span>
      </div>
    </div>
  );
}
