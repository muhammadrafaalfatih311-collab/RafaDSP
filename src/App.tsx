import { useEffect, useRef, useState, type CSSProperties } from 'react';
import { EqBandFader } from './components/EqBandFader';
import { EqCurve } from './components/EqCurve';
import { LimiterVuMeter } from './components/LimiterVuMeter';
import { CreatorCredit } from './components/CreatorCredit';
import { dspController } from './dsp/dspController';
import {
  BUILT_IN_PRESET_JSON,
  PRESET_NAMES,
  decodePreset,
} from './dsp/presets';
import {
  EQ_BANDS,
  EQ_BAND_COLORS,
  EQ_FREQUENCIES_HZ,
  EQ_LABELS,
  LIMITER_DEFAULT_CEILING_DB,
  LIMITER_DEFAULT_LOOKAHEAD_MS,
  LIMITER_DEFAULT_RELEASE_MS,
  LIMITER_MAX_CEILING_DB,
  LIMITER_MIN_CEILING_DB,
  SILENT_OUTPUT_METERS,
  type OutputMeters,
} from './types/dsp';

const PRESET_COLORS: Record<string, string> = {
  'BASS HOREG': '#ff4d6d',
  FLAT: '#38bdf8',
  CLARITY: '#2dd4bf',
};

export default function App() {
  const [gains, setGains] = useState<number[]>(() => Array(EQ_BANDS).fill(0));
  const [ceilingDb, setCeilingDb] = useState<number>(LIMITER_DEFAULT_CEILING_DB);
  const [selectedPreset, setSelectedPreset] = useState<string>('FLAT');
  const [isBypassed, setIsBypassed] = useState<boolean>(false);
  const [vuMeters, setVuMeters] = useState<OutputMeters>(() => ({ ...SILENT_OUTPUT_METERS }));
  const sampleRate = 48000;

  const pollTimerRef = useRef<number | null>(null);

  useEffect(() => {
    pollTimerRef.current = window.setInterval(() => {
      const nextVu = dspController.readOutputMeters();
      setVuMeters((prev) =>
        Math.abs(prev.rmsDbL - nextVu.rmsDbL) < 0.05 &&
        Math.abs(prev.rmsDbR - nextVu.rmsDbR) < 0.05 &&
        Math.abs(prev.peakDbL - nextVu.peakDbL) < 0.05 &&
        Math.abs(prev.peakDbR - nextVu.peakDbR) < 0.05
          ? prev
          : nextVu,
      );
    }, 33);

    return () => {
      if (pollTimerRef.current !== null) {
        window.clearInterval(pollTimerRef.current);
      }
      void dspController.stop();
    };
  }, []);

  function handlePresetChange(name: string) {
    setSelectedPreset(name);
    const json = BUILT_IN_PRESET_JSON[name];
    if (!json) return;
    const { gains: presetGains } = decodePreset(json);
    setGains(presetGains);
    presetGains.forEach((value, idx) => {
      dspController.setEqBand(idx, value);
    });
  }

  function handleEqChange(index: number, value: number) {
    setGains((prev) => {
      const next = prev.slice();
      next[index] = value;
      return next;
    });
    dspController.setEqBand(index, value);
  }

  function handleCeilingChange(nextCeiling: number) {
    setCeilingDb(nextCeiling);
    dspController.setLimiter(
      nextCeiling,
      LIMITER_DEFAULT_RELEASE_MS,
      LIMITER_DEFAULT_LOOKAHEAD_MS,
    );
  }

  function handleBypassChange(bypassed: boolean) {
    setIsBypassed(bypassed);
    dspController.setBypass(bypassed);
  }

  return (
    <div className="min-h-screen text-slate-100 flex flex-col">
      {/* Top Bar */}
      <header className="border-b border-indigo-900/50 bg-[#0d1122]/90 backdrop-blur-sm sticky top-0 z-30">
        <div className="spectrum-bar h-[3px] w-full" aria-hidden="true" />
        <div className="max-w-[1280px] mx-auto px-4 sm:px-6 h-14 sm:h-16 flex items-center justify-between gap-3 sm:gap-8">
          <a
            href="#top"
            className="text-sm sm:text-base font-bold tracking-tight spectrum-text whitespace-nowrap shrink-0"
          >
            RAFA DSP ENGINE
          </a>

          <div className="flex items-center gap-4 sm:gap-6 shrink-0">
            <nav className="hidden md:flex items-center gap-6 text-sm font-medium text-slate-300">
              <a
                href="#equalizer"
                className="hover:text-[#38bdf8] transition-colors whitespace-nowrap shrink-0"
              >
                Equalizer
              </a>
              <a
                href="#limiter"
                className="hover:text-[#f472b6] transition-colors whitespace-nowrap shrink-0"
              >
                Limiter
              </a>
              <a
                href="#credit"
                className="hover:text-[#2dd4bf] transition-colors whitespace-nowrap shrink-0"
              >
                Credit
              </a>
            </nav>

            <div
              role="group"
              aria-label="Global audio output processing"
              className="flex items-center p-0.5 bg-[#090d1b] border border-indigo-900/60 rounded-md shrink-0"
            >
              <button
                type="button"
                aria-pressed={!isBypassed}
                onClick={() => handleBypassChange(false)}
                className={`px-2.5 sm:px-3 py-1 text-[11px] sm:text-xs font-semibold rounded transition-all whitespace-nowrap cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#10b981] ${
                  !isBypassed
                    ? 'bg-[#10b981] text-[#052016] shadow-[0_0_10px_rgba(16,185,129,0.45)]'
                    : 'text-slate-400 hover:text-slate-200'
                }`}
              >
                ON
              </button>
              <button
                type="button"
                aria-pressed={isBypassed}
                onClick={() => handleBypassChange(true)}
                className={`px-2.5 sm:px-3 py-1 text-[11px] sm:text-xs font-semibold rounded transition-all whitespace-nowrap cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#f59e0b] ${
                  isBypassed
                    ? 'bg-[#f59e0b] text-[#1c1202] shadow-[0_0_10px_rgba(245,158,11,0.45)]'
                    : 'text-slate-400 hover:text-slate-200'
                }`}
              >
                BYPASS
              </button>
            </div>
          </div>
        </div>
      </header>

      {/* Main Console Workspace */}
      <main
        id="top"
        className="flex-1 max-w-[1280px] w-full mx-auto px-3 sm:px-6 py-4 sm:py-8 flex flex-col gap-4 sm:gap-6"
      >
        {/* Preset Selector Bar */}
        <div className="flex items-center justify-between gap-3 pb-4 sm:pb-5 border-b border-indigo-900/50">
          <div
            role="group"
            aria-label="EQ presets"
            className="flex flex-wrap items-center gap-1.5 p-1 bg-[#0c1020] border border-indigo-900/50 rounded-md"
          >
            {PRESET_NAMES.map((name) => {
              const isActive = selectedPreset === name;
              const color = PRESET_COLORS[name] ?? '#38bdf8';
              return (
                <button
                  key={name}
                  type="button"
                  aria-pressed={isActive}
                  onClick={() => handlePresetChange(name)}
                  className={`px-3.5 py-1.5 text-xs font-medium rounded transition-all whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 ${
                    isActive
                      ? 'text-[#090d16] font-semibold'
                      : 'text-slate-300 hover:text-white hover:bg-white/5'
                  }`}
                  style={
                    isActive
                      ? { backgroundColor: color, outlineColor: color }
                      : { outlineColor: color }
                  }
                >
                  {name}
                </button>
              );
            })}
          </div>
        </div>

        {/* 15-Band Equalizer */}
        <section
          id="equalizer"
          className={`bg-[#11162a]/90 border rounded-md p-2.5 sm:p-4 flex flex-col gap-2 sm:gap-3 scroll-mt-16 transition-all ${
            isBypassed ? 'border-[#f59e0b]/40 opacity-70' : 'border-indigo-900/55'
          }`}
        >
          <div className="flex flex-wrap items-baseline justify-between gap-x-3 gap-y-0.5">
            <div className="flex flex-wrap items-baseline gap-x-2 gap-y-0.5 min-w-0">
              <h1 className="text-xs sm:text-sm font-semibold text-slate-200 leading-tight">
                15-band equalizer
              </h1>
              {isBypassed && (
                <span className="font-mono text-[9px] sm:text-[10px] font-medium text-[#f59e0b]">
                  Bypassed
                </span>
              )}
              <span className="text-[9px] sm:text-[10px] text-slate-500 leading-tight">
                Q 1.0 · ±15 dB · Double-click to reset
              </span>
            </div>
            <span className="font-mono text-[9px] sm:text-[10px] text-slate-400 tabular-nums shrink-0">
              LR4:{' '}
              <span className="text-[#ff8c3b]">120 Hz</span> /{' '}
              <span className="text-[#c084fc]">4 kHz</span>
            </span>
          </div>

          <EqCurve gains={gains} sampleRate={sampleRate} />

          <div className="flex items-stretch gap-[2px] sm:gap-1.5 pt-0.5 w-full">
            {/* Aligned dB reference scale column (visible on sm+) */}
            <div
              className="hidden sm:flex flex-col items-end gap-1.5 shrink-0 pr-1 select-none"
              aria-hidden="true"
            >
              <span className="font-mono text-[9px] invisible">dB</span>
              <div className="flex flex-col justify-between h-[196px] py-3 font-mono text-[8.5px] tabular-nums text-right leading-none">
                <span className="text-slate-500">+15</span>
                <span className="text-slate-600">+10</span>
                <span className="text-slate-600">+5</span>
                <span className="text-slate-300 font-semibold">0</span>
                <span className="text-slate-600">-5</span>
                <span className="text-slate-600">-10</span>
                <span className="text-slate-500">-15</span>
              </div>
              <span className="font-mono text-[9px] invisible">dB</span>
            </div>

            <div className="flex items-stretch justify-between gap-[2px] sm:gap-1.5 flex-1 min-w-0">
              {gains.map((value, idx) => (
                <EqBandFader
                  key={EQ_FREQUENCIES_HZ[idx]}
                  label={EQ_LABELS[idx]}
                  freqHz={EQ_FREQUENCIES_HZ[idx]}
                  value={value}
                  color={EQ_BAND_COLORS[idx]}
                  onChange={(next) => handleEqChange(idx, next)}
                />
              ))}
            </div>
          </div>
        </section>

        {/* Compact Limiter + Spectrum Analyzer Row */}
        <div className="flex flex-row items-stretch gap-2.5 sm:gap-5 w-full">
          {/* Compact Limiter Column */}
          <section
            id="limiter"
            className={`w-[138px] sm:w-[196px] shrink-0 bg-[#11162a]/90 border rounded-md p-2.5 sm:p-4 flex flex-col justify-between gap-2 sm:gap-3 scroll-mt-16 transition-all ${
              isBypassed ? 'border-[#f59e0b]/40 opacity-70' : 'border-indigo-900/55'
            }`}
          >
            <div className="flex flex-col gap-0.5">
              <div className="flex items-baseline justify-between gap-1">
                <h2 className="text-xs sm:text-sm font-semibold text-slate-100 leading-tight">
                  Limiter
                </h2>
                {isBypassed && (
                  <span className="font-mono text-[8.5px] sm:text-[10px] font-medium text-[#f59e0b]">
                    Bypass
                  </span>
                )}
              </div>
              <div className="flex items-baseline gap-1">
                <span className="font-mono text-lg sm:text-2xl font-semibold tabular-nums text-[#f472b6] leading-none">
                  {ceilingDb.toFixed(1)}
                </span>
                <span className="font-mono text-[9px] sm:text-[10px] text-slate-400">dBFS</span>
              </div>
            </div>

            <div className="flex items-start justify-center gap-2 sm:gap-4 pt-1 border-t border-indigo-900/50">
              <LimiterVuMeter
                meters={vuMeters}
                ceilingDb={ceilingDb}
              />

              <div
                className="flex flex-col items-center gap-1 sm:gap-1.5"
                onDoubleClick={() => handleCeilingChange(LIMITER_DEFAULT_CEILING_DB)}
                title="Limiter ceiling (double-click to reset to -1.0 dBFS)"
              >
                <div className="flex items-center gap-1 sm:gap-1.5">
                  <div className="flex flex-col justify-between h-[104px] sm:h-[138px] font-mono text-[7.5px] sm:text-[9px] text-slate-400 tabular-nums text-right leading-none">
                    <span>-0.1</span>
                    <span>-1.5</span>
                    <span>-3.0</span>
                    <span>-4.5</span>
                    <span>-6.0</span>
                  </div>
                  <input
                    id="limiter-ceiling"
                    type="range"
                    min={LIMITER_MIN_CEILING_DB}
                    max={LIMITER_MAX_CEILING_DB}
                    step={0.1}
                    value={ceilingDb}
                    onChange={(e) => handleCeilingChange(parseFloat(e.target.value))}
                    aria-label="Limiter ceiling in dBFS"
                    className="eq-fader touch-none w-5! sm:w-6! h-[104px]! sm:h-[138px]!"
                    style={{ '--slider-color': '#f472b6' } as CSSProperties}
                  />
                </div>
                <label
                  htmlFor="limiter-ceiling"
                  className="font-mono text-[8px] sm:text-[9.5px] text-[#f472b6] whitespace-nowrap"
                >
                  Ceiling
                </label>
              </div>
            </div>

            <span className="font-mono text-[8px] sm:text-[9.5px] tabular-nums text-[#facc15] text-center leading-none">
              -6.0 to -0.1 dBFS
            </span>
          </section>

          {/* Creator Credit Column */}
          <section
            id="credit"
            className="flex-1 min-w-0 bg-[#11162a]/90 border border-indigo-900/55 rounded-md p-2.5 sm:p-4 flex flex-col gap-1.5 sm:gap-2.5 scroll-mt-16"
          >
            <div className="flex items-baseline justify-between gap-2 shrink-0">
              <h2 className="text-xs sm:text-sm font-semibold text-slate-100 leading-tight truncate">
                Credit
              </h2>
              <span className="hidden sm:inline font-mono text-[10px] text-slate-500 shrink-0 whitespace-nowrap">
                Creator info
              </span>
            </div>

            <CreatorCredit />
          </section>
        </div>
      </main>
    </div>
  );
}
