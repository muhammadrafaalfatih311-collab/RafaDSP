import { useEffect, useRef, useState } from 'react';
import { EqBandFader } from './components/EqBandFader';
import { EqCurve } from './components/EqCurve';
import { GrMeter } from './components/GrMeter';
import { dspController } from './dsp/dspController';
import {
  BUILT_IN_PRESET_JSON,
  PRESET_NAMES,
  decodePreset,
} from './dsp/presets';
import {
  COMP_BAND_LABELS,
  COMP_DEFAULT_ATTACK_MS,
  COMP_DEFAULT_MAKEUP_DB,
  COMP_DEFAULT_RELEASE_MS,
  COMP_MAX_RATIO,
  COMP_MAX_THRESHOLD_DB,
  COMP_MIN_RATIO,
  COMP_MIN_THRESHOLD_DB,
  EQ_BANDS,
  EQ_FREQUENCIES_HZ,
  EQ_LABELS,
  LIMITER_DEFAULT_CEILING_DB,
  LIMITER_DEFAULT_LOOKAHEAD_MS,
  LIMITER_DEFAULT_RELEASE_MS,
  LIMITER_MAX_CEILING_DB,
  LIMITER_MIN_CEILING_DB,
  createInitialCompBands,
  type CompBandParams,
} from './types/dsp';

const BAND_RANGES = ['< 120 Hz', '120 Hz – 4 kHz', '> 4 kHz'] as const;

export default function App() {
  const [gains, setGains] = useState<number[]>(() => Array(EQ_BANDS).fill(0));
  const [compBands, setCompBands] = useState<
    [CompBandParams, CompBandParams, CompBandParams]
  >(() => createInitialCompBands());
  const [ceilingDb, setCeilingDb] = useState<number>(LIMITER_DEFAULT_CEILING_DB);
  const [selectedPreset, setSelectedPreset] = useState<string>('Flat');
  const [gr, setGr] = useState<[number, number, number]>([0, 0, 0]);
  const [isPlaying, setIsPlaying] = useState<boolean>(false);
  const [sampleRate, setSampleRate] = useState<number>(48000);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const pollTimerRef = useRef<number | null>(null);

  useEffect(() => {
    pollTimerRef.current = window.setInterval(() => {
      const next = dspController.readGainReduction();
      setGr((prev) =>
        Math.abs(prev[0] - next[0]) < 0.01 &&
        Math.abs(prev[1] - next[1]) < 0.01 &&
        Math.abs(prev[2] - next[2]) < 0.01
          ? prev
          : [next[0], next[1], next[2]],
      );
    }, 33);

    return () => {
      if (pollTimerRef.current !== null) {
        window.clearInterval(pollTimerRef.current);
      }
      void dspController.stop();
    };
  }, []);

  async function handleStart() {
    setErrorMessage(null);
    const ok = await dspController.start({
      eqGains: gains,
      compBands,
      limiter: {
        ceilingDb,
        releaseMs: LIMITER_DEFAULT_RELEASE_MS,
        lookaheadMs: LIMITER_DEFAULT_LOOKAHEAD_MS,
      },
    });
    if (ok) {
      setIsPlaying(true);
      setSampleRate(dspController.sampleRate ?? 48000);
    } else {
      setIsPlaying(false);
      setErrorMessage('Unable to start Web Audio playback in this browser.');
    }
  }

  async function handleStop() {
    await dspController.stop();
    setIsPlaying(false);
    setGr([0, 0, 0]);
  }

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

  function handleCompChange(band: 0 | 1 | 2, thresholdDb: number, ratio: number) {
    setCompBands((prev) => {
      const next: [CompBandParams, CompBandParams, CompBandParams] = [
        { ...prev[0] },
        { ...prev[1] },
        { ...prev[2] },
      ];
      next[band] = {
        ...next[band],
        thresholdDb,
        ratio,
        attackMs: COMP_DEFAULT_ATTACK_MS,
        releaseMs: COMP_DEFAULT_RELEASE_MS,
        makeupDb: COMP_DEFAULT_MAKEUP_DB,
      };
      return next;
    });
    dspController.setComp(
      band,
      thresholdDb,
      ratio,
      COMP_DEFAULT_ATTACK_MS,
      COMP_DEFAULT_RELEASE_MS,
      COMP_DEFAULT_MAKEUP_DB,
    );
  }

  function handleCeilingChange(nextCeiling: number) {
    setCeilingDb(nextCeiling);
    dspController.setLimiter(
      nextCeiling,
      LIMITER_DEFAULT_RELEASE_MS,
      LIMITER_DEFAULT_LOOKAHEAD_MS,
    );
  }

  return (
    <div className="min-h-screen bg-[#090d12] text-[#e6edf3] flex flex-col">
      {/* Top Bar */}
      <header className="border-b border-slate-800 bg-[#0b1017]">
        <div className="max-w-[1280px] mx-auto px-6 h-16 flex items-center justify-between gap-8">
          <a
            href="#top"
            className="text-base font-semibold tracking-tight text-slate-100 whitespace-nowrap shrink-0"
          >
            RAFA DSP ENGINE
          </a>

          <nav className="hidden md:flex items-center gap-6 text-sm font-medium text-slate-400">
            <a
              href="#equalizer"
              className="hover:text-slate-100 transition-colors whitespace-nowrap shrink-0"
            >
              Equalizer
            </a>
            <a
              href="#compressor"
              className="hover:text-slate-100 transition-colors whitespace-nowrap shrink-0"
            >
              Compressor
            </a>
            <a
              href="#limiter"
              className="hover:text-slate-100 transition-colors whitespace-nowrap shrink-0"
            >
              Limiter
            </a>
            <a
              href="#metering"
              className="hover:text-slate-100 transition-colors whitespace-nowrap shrink-0"
            >
              Gain reduction
            </a>
          </nav>

          <button
            type="button"
            onClick={isPlaying ? handleStop : handleStart}
            className={`px-4 py-2 text-xs font-semibold rounded-md transition-colors whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-cyan-400 ${
              isPlaying
                ? 'bg-slate-800 text-slate-100 border border-slate-600 hover:bg-slate-700'
                : 'bg-cyan-400 text-[#090d12] hover:bg-cyan-300'
            }`}
          >
            {isPlaying ? 'Stop' : 'Start test audio'}
          </button>
        </div>
      </header>

      {/* Main Console Workspace */}
      <main
        id="top"
        className="flex-1 max-w-[1280px] w-full mx-auto px-6 py-8 flex flex-col gap-6"
      >
        {/* Transport & Preset Toolbar */}
        <div className="flex flex-wrap items-center justify-between gap-4 pb-5 border-b border-slate-800">
          <div className="flex flex-wrap items-center gap-3">
            <button
              type="button"
              onClick={handleStart}
              disabled={isPlaying}
              className="px-4 py-2 text-xs font-semibold rounded-md bg-cyan-400 text-[#090d12] hover:bg-cyan-300 disabled:opacity-40 disabled:cursor-not-allowed transition-colors whitespace-nowrap shrink-0 cursor-pointer"
            >
              Start test audio
            </button>
            <button
              type="button"
              onClick={handleStop}
              disabled={!isPlaying}
              className="px-4 py-2 text-xs font-medium rounded-md border border-slate-700 text-slate-200 hover:bg-slate-800 disabled:opacity-40 disabled:cursor-not-allowed transition-colors whitespace-nowrap shrink-0 cursor-pointer"
            >
              Stop
            </button>
            <span className="text-xs text-slate-400 font-mono tabular-nums pl-2">
              {isPlaying
                ? `Active · 1 kHz test tone · ${(sampleRate / 1000).toFixed(1)} kHz`
                : 'Stopped · 1 kHz test tone ready'}
            </span>
          </div>

          <div className="flex items-center gap-3">
            <label htmlFor="preset-select" className="text-xs font-medium text-slate-400">
              Preset
            </label>
            <select
              id="preset-select"
              value={selectedPreset}
              onChange={(e) => handlePresetChange(e.target.value)}
              className="bg-[#0f1620] border border-slate-700 rounded-md px-3 py-1.5 text-xs font-medium text-slate-100 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-cyan-400 cursor-pointer"
            >
              {PRESET_NAMES.map((name) => (
                <option key={name} value={name}>
                  {name}
                </option>
              ))}
            </select>
          </div>
        </div>

        {errorMessage && (
          <div
            role="alert"
            className="text-xs text-rose-300 border border-rose-800/70 bg-rose-950/30 rounded-md px-4 py-2.5"
          >
            {errorMessage}
          </div>
        )}

        {/* 15-Band Equalizer */}
        <section
          id="equalizer"
          className="bg-[#0f1620] border border-slate-800 rounded-md p-6 flex flex-col gap-5"
        >
          <div className="flex flex-wrap items-baseline justify-between gap-2">
            <div>
              <h1 className="text-base font-semibold text-slate-100">
                15-band equalizer
              </h1>
              <p className="text-xs text-slate-400 mt-0.5">
                ISO peaking biquad filters · Q 1.0 · -15.0 to +15.0 dB · Double-click any band to reset
              </p>
            </div>
            <span className="font-mono text-xs text-slate-400 tabular-nums">
              LR4 crossovers: 120 Hz / 4 kHz
            </span>
          </div>

          <EqCurve gains={gains} sampleRate={sampleRate} />

          <div className="overflow-x-auto pb-1">
            <div className="flex items-stretch justify-between gap-1.5 min-w-[840px] pt-2">
              {gains.map((value, idx) => (
                <EqBandFader
                  key={EQ_FREQUENCIES_HZ[idx]}
                  label={EQ_LABELS[idx]}
                  freqHz={EQ_FREQUENCIES_HZ[idx]}
                  value={value}
                  onChange={(next) => handleEqChange(idx, next)}
                />
              ))}
            </div>
          </div>
        </section>

        {/* Bottom 2-Column Row: Compressor + Limiter / GR Meter */}
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-stretch">
          {/* 3-Band Compressor */}
          <section
            id="compressor"
            className="lg:col-span-7 bg-[#0f1620] border border-slate-800 rounded-md p-6 flex flex-col gap-5"
          >
            <div className="flex flex-wrap items-baseline justify-between gap-2">
              <h2 className="text-base font-semibold text-slate-100">
                3-band compressor
              </h2>
              <span className="font-mono text-xs text-slate-400 tabular-nums">
                Attack 10 ms · Release 100 ms · Makeup 0 dB
              </span>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-6 flex-1">
              {COMP_BAND_LABELS.map((label, bandIdx) => {
                const idx = bandIdx as 0 | 1 | 2;
                const band = compBands[idx];
                return (
                  <div
                    key={label}
                    className="flex flex-col gap-4 pt-3 border-t border-slate-800"
                  >
                    <div className="flex items-baseline justify-between">
                      <h3 className="text-sm font-semibold text-slate-100">{label}</h3>
                      <span className="font-mono text-[11px] text-slate-500">
                        {BAND_RANGES[idx]}
                      </span>
                    </div>

                    <div className="flex flex-col gap-1.5">
                      <div className="flex items-baseline justify-between text-xs">
                        <label
                          htmlFor={`thr-${idx}`}
                          className="text-slate-400"
                        >
                          Threshold
                        </label>
                        <span className="font-mono tabular-nums text-slate-200">
                          Thr {band.thresholdDb.toFixed(0)} dB
                        </span>
                      </div>
                      <input
                        id={`thr-${idx}`}
                        type="range"
                        min={COMP_MIN_THRESHOLD_DB}
                        max={COMP_MAX_THRESHOLD_DB}
                        step={1}
                        value={band.thresholdDb}
                        onChange={(e) =>
                          handleCompChange(idx, parseFloat(e.target.value), band.ratio)
                        }
                        className="dsp-slider w-full"
                      />
                    </div>

                    <div className="flex flex-col gap-1.5">
                      <div className="flex items-baseline justify-between text-xs">
                        <label
                          htmlFor={`ratio-${idx}`}
                          className="text-slate-400"
                        >
                          Ratio
                        </label>
                        <span className="font-mono tabular-nums text-slate-200">
                          Ratio {band.ratio.toFixed(1)}:1
                        </span>
                      </div>
                      <input
                        id={`ratio-${idx}`}
                        type="range"
                        min={COMP_MIN_RATIO}
                        max={COMP_MAX_RATIO}
                        step={0.1}
                        value={band.ratio}
                        onChange={(e) =>
                          handleCompChange(idx, band.thresholdDb, parseFloat(e.target.value))
                        }
                        className="dsp-slider w-full"
                      />
                    </div>
                  </div>
                );
              })}
            </div>
          </section>

          {/* Limiter & Gain Reduction */}
          <div className="lg:col-span-5 flex flex-col gap-6">
            <section
              id="limiter"
              className="bg-[#0f1620] border border-slate-800 rounded-md p-6 flex flex-col gap-4"
            >
              <div className="flex items-baseline justify-between gap-2">
                <h2 className="text-base font-semibold text-slate-100">Limiter</h2>
                <span className="font-mono text-sm font-medium tabular-nums text-cyan-300">
                  {ceilingDb.toFixed(1)} dBFS
                </span>
              </div>

              <div className="flex flex-col gap-2">
                <div className="flex items-baseline justify-between text-xs text-slate-400">
                  <label htmlFor="limiter-ceiling">
                    Limiter ceiling: {ceilingDb.toFixed(1)} dBFS
                  </label>
                  <span className="font-mono tabular-nums">-6.0 to -0.1</span>
                </div>
                <input
                  id="limiter-ceiling"
                  type="range"
                  min={LIMITER_MIN_CEILING_DB}
                  max={LIMITER_MAX_CEILING_DB}
                  step={0.1}
                  value={ceilingDb}
                  onChange={(e) => handleCeilingChange(parseFloat(e.target.value))}
                  className="dsp-slider w-full"
                />
              </div>

              <p className="text-xs text-slate-400 leading-relaxed">
                Lookahead is 3 ms for the current stream; restart playback to apply a changed lookahead.
              </p>
            </section>

            <section
              id="metering"
              className="bg-[#0f1620] border border-slate-800 rounded-md p-6 flex flex-col gap-4 flex-1"
            >
              <div className="flex items-baseline justify-between gap-2">
                <h2 className="text-base font-semibold text-slate-100">
                  Gain reduction (dB)
                </h2>
                <span className="font-mono text-xs text-slate-400 tabular-nums">
                  33 ms poll
                </span>
              </div>
              <GrMeter gr={gr} />
            </section>
          </div>
        </div>
      </main>
    </div>
  );
}
