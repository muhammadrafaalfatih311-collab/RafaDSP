import { COMP_BAND_LABELS, GR_METER_MAX_DB } from '../types/dsp';

interface GrMeterProps {
  gr: readonly [number, number, number];
}

const SCALE_TICKS = [0, 6, 12, 18, 24];

export function GrMeter({ gr }: GrMeterProps) {
  return (
    <div className="bg-[#0b1017] border border-slate-800 rounded-md p-4">
      <div className="grid grid-cols-3 gap-5">
        {COMP_BAND_LABELS.map((label, idx) => {
          const reductionDb = Math.min(GR_METER_MAX_DB, Math.max(0, Math.abs(gr[idx] ?? 0)));
          const pct = (reductionDb / GR_METER_MAX_DB) * 100;

          return (
            <div key={label} className="flex flex-col gap-2">
              <div className="flex items-baseline justify-between">
                <span className="text-xs font-medium text-slate-300">{label}</span>
                <span className="font-mono text-xs tabular-nums text-slate-200">
                  {reductionDb < 0.05 ? '0.0' : `-${reductionDb.toFixed(1)}`} dB
                </span>
              </div>

              <div className="relative h-24 bg-[#111827] border border-slate-800 rounded-sm overflow-hidden flex items-end">
                {SCALE_TICKS.slice(1, -1).map((tick) => (
                  <div
                    key={tick}
                    className="absolute inset-x-0 border-t border-slate-800/80 pointer-events-none"
                    style={{ bottom: `${(tick / GR_METER_MAX_DB) * 100}%` }}
                    aria-hidden="true"
                  />
                ))}
                <div
                  className="w-full origin-bottom transition-transform duration-75"
                  style={{
                    height: '100%',
                    backgroundColor: '#39C879',
                    transform: `scaleY(${(pct / 100).toFixed(4)})`,
                  }}
                />
              </div>
            </div>
          );
        })}
      </div>

      <div className="mt-2.5 flex items-center justify-between font-mono text-[10px] text-slate-500 tabular-nums">
        <span>0 dB</span>
        <span>6</span>
        <span>12</span>
        <span>18</span>
        <span>24 dB</span>
      </div>
    </div>
  );
}
