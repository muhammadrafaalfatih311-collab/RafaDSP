# RAFA DSP ENGINE

Real-time web audio DSP processor rewritten as a React + Vite + TypeScript application using the Web Audio API (`AudioWorkletProcessor` with `ScriptProcessorNode` fallback).

## Included

- 15-band peaking biquad equalizer at ISO centers (`25 Hz` to `16 kHz`, Q `1.0`, `-15` to `+15 dB`) with combined frequency response curve.
- Stereo 3-band Linkwitz-Riley 4th-order (LR4) crossover (`120 Hz` and `4 kHz`).
- Linked-band stereo 3-band compressor (`Low`, `Mid`, `High`) with per-band threshold (`-48` to `0 dB`) and ratio (`1:1` to `10:1`) controls, fixed attack (`10 ms`), release (`100 ms`), and makeup (`0 dB`).
- Lookahead peak limiter ring buffer (`3 ms` lookahead, `100 ms` release, adjustable ceiling `-6.0` to `-0.1 dBFS`).
- Live 3-band gain reduction meter (`0` to `24 dB`, polled every `33 ms`).
- Built-in JSON presets: `Flat`, `Bass Boost`, `Vocal`, `Live PA`, and `Mastering`.
- `1 kHz` test-tone oscillator (`-14 dBFS`) routed through the real-time DSP chain.

## Development

```bash
npm install
npm run dev
```

Open the app on port `3000`, select a preset or adjust the EQ/compressor/limiter controls, and click **Start test audio** to audition the processing chain.

## Build & Type Check

```bash
npm run lint
npm run build
```

## Notes

- Audio runs in the browser via `public/rafa-dsp-processor.js` (`AudioWorkletProcessor`) and falls back to `ScriptProcessorNode` if AudioWorklet loading is unavailable.
- This project demonstrates the app-owned DSP processing chain using a built-in `1 kHz` test tone rather than system-wide audio loopback.
- Limiter lookahead changes take effect when restarting playback, matching the original engine behavior.
