import {
  EQ_BANDS,
  EQ_FREQUENCIES_HZ,
  MAX_LOOKAHEAD_FRAMES,
  clamp,
} from '../types/dsp';

const TWO_PI = 2 * Math.PI;
const DELAY_SIZE = MAX_LOOKAHEAD_FRAMES + 1;
const SQRT1_2 = 0.70710678;

export class Biquad {
  b0 = 1;
  b1 = 0;
  b2 = 0;
  a1 = 0;
  a2 = 0;
  z1 = 0;
  z2 = 0;

  process(x: number): number {
    const y = this.b0 * x + this.z1;
    this.z1 = this.b1 * x - this.a1 * y + this.z2;
    this.z2 = this.b2 * x - this.a2 * y;
    return y;
  }

  peaking(sr: number, hz: number, q: number, db: number): void {
    const f = clamp(hz, 10, sr * 0.49);
    const qSafe = Math.max(q, 0.1);
    const A = Math.pow(10, db / 40);
    const w = (TWO_PI * f) / sr;
    const c = Math.cos(w);
    const s = Math.sin(w);
    const alpha = s / (2 * qSafe);
    const a0 = 1 + alpha / A;
    this.b0 = (1 + alpha * A) / a0;
    this.b1 = (-2 * c) / a0;
    this.b2 = (1 - alpha * A) / a0;
    this.a1 = (-2 * c) / a0;
    this.a2 = (1 - alpha / A) / a0;
  }

  lowpass(sr: number, hz: number): void {
    const f = clamp(hz, 10, sr * 0.49);
    const w = (TWO_PI * f) / sr;
    const c = Math.cos(w);
    const s = Math.sin(w);
    const alpha = s * SQRT1_2;
    const a0 = 1 + alpha;
    this.b0 = ((1 - c) * 0.5) / a0;
    this.b1 = (1 - c) / a0;
    this.b2 = this.b0;
    this.a1 = (-2 * c) / a0;
    this.a2 = (1 - alpha) / a0;
  }

  highpass(sr: number, hz: number): void {
    const f = clamp(hz, 10, sr * 0.49);
    const w = (TWO_PI * f) / sr;
    const c = Math.cos(w);
    const s = Math.sin(w);
    const alpha = s * SQRT1_2;
    const a0 = 1 + alpha;
    this.b0 = ((1 + c) * 0.5) / a0;
    this.b1 = -(1 + c) / a0;
    this.b2 = this.b0;
    this.a1 = (-2 * c) / a0;
    this.a2 = (1 - alpha) / a0;
  }

  magnitudeDbAt(sr: number, freqHz: number): number {
    const w = (TWO_PI * clamp(freqHz, 1, sr * 0.49)) / sr;
    const cosW = Math.cos(w);
    const sinW = Math.sin(w);
    const cos2W = Math.cos(2 * w);
    const sin2W = Math.sin(2 * w);

    const numRe = this.b0 + this.b1 * cosW + this.b2 * cos2W;
    const numIm = -(this.b1 * sinW + this.b2 * sin2W);
    const denRe = 1 + this.a1 * cosW + this.a2 * cos2W;
    const denIm = -(this.a1 * sinW + this.a2 * sin2W);

    const numMagSq = numRe * numRe + numIm * numIm;
    const denMagSq = Math.max(denRe * denRe + denIm * denIm, 1e-18);
    return 10 * Math.log10(Math.max(numMagSq / denMagSq, 1e-18));
  }
}

export class LR4 {
  private readonly lp1 = new Biquad();
  private readonly lp2 = new Biquad();
  private readonly hp1 = new Biquad();
  private readonly hp2 = new Biquad();

  configure(sr: number, hz: number): void {
    this.lp1.lowpass(sr, hz);
    this.lp2.lowpass(sr, hz);
    this.hp1.highpass(sr, hz);
    this.hp2.highpass(sr, hz);
  }

  low(x: number): number {
    return this.lp2.process(this.lp1.process(x));
  }

  high(x: number): number {
    return this.hp2.process(this.hp1.process(x));
  }
}

export class Compressor {
  private envelope = 0;
  grDb = 0;

  gain(
    detector: number,
    sr: number,
    threshold: number,
    ratio: number,
    attackMs: number,
    releaseMs: number,
    makeupDb: number,
  ): number {
    const a = Math.max(attackMs, 0.1);
    const r = Math.max(releaseMs, 1);
    const attack = Math.exp(-1 / (0.001 * a * sr));
    const release = Math.exp(-1 / (0.001 * r * sr));
    const coeff = detector > this.envelope ? attack : release;
    this.envelope = coeff * this.envelope + (1 - coeff) * detector;
    const levelDb = 20 * Math.log10(Math.max(this.envelope, 1e-8));
    const over = Math.max(0, levelDb - threshold);
    const gr = over * (1 / Math.max(ratio, 1) - 1);
    this.grDb = gr;
    return Math.pow(10, (gr + makeupDb) / 20);
  }
}

interface ChannelState {
  eq: Biquad[];
  cross1: LR4;
  cross2: LR4;
}

export class RafaDspEngine {
  private sampleRate: number;
  private readonly ch: [ChannelState, ChannelState];
  private readonly targetEq = new Float32Array(EQ_BANDS);
  private readonly smoothEq = new Float32Array(EQ_BANDS);
  private readonly comp: [Compressor, Compressor, Compressor] = [
    new Compressor(),
    new Compressor(),
    new Compressor(),
  ];
  private readonly threshold = new Float32Array([-18, -18, -18]);
  private readonly ratio = new Float32Array([2, 2, 2]);
  private readonly attack = new Float32Array([10, 10, 10]);
  private readonly release = new Float32Array([100, 100, 100]);
  private readonly makeup = new Float32Array([0, 0, 0]);
  private ceilingDb = -1;
  private limiterReleaseMs = 100;
  private lookaheadMs = 3;
  private readonly delayL = new Float32Array(DELAY_SIZE);
  private readonly delayR = new Float32Array(DELAY_SIZE);
  private writeFrame = 0;
  private lookaheadFrames = 144;
  private limiterGain = 1;
  private tonePhase = 0;
  private readonly bandL = new Float32Array(3);
  private readonly bandR = new Float32Array(3);
  private lastRmsL = 0;
  private lastRmsR = 0;
  private lastPeakL = 0;
  private lastPeakR = 0;
  private lastLimGrDb = 0;
  private bypassed = false;
  private wetMix = 1;

  constructor(sampleRate = 48000) {
    this.sampleRate = sampleRate;
    this.ch = [
      {
        eq: Array.from({ length: EQ_BANDS }, () => new Biquad()),
        cross1: new LR4(),
        cross2: new LR4(),
      },
      {
        eq: Array.from({ length: EQ_BANDS }, () => new Biquad()),
        cross1: new LR4(),
        cross2: new LR4(),
      },
    ];
    this.configure(sampleRate);
  }

  configure(sr: number): void {
    this.sampleRate = sr;
    for (const channel of this.ch) {
      channel.cross1.configure(sr, 120);
      channel.cross2.configure(sr, Math.min(4000, sr * 0.4));
      for (let b = 0; b < EQ_BANDS; b++) {
        channel.eq[b].peaking(sr, EQ_FREQUENCIES_HZ[b], 1.0, this.smoothEq[b]);
      }
    }
    const ms = clamp(this.lookaheadMs, 1, 5);
    this.lookaheadFrames = clamp(Math.floor((sr * ms) / 1000), 1, MAX_LOOKAHEAD_FRAMES);
  }

  setEq(band: number, db: number): void {
    if (band >= 0 && band < EQ_BANDS) {
      this.targetEq[band] = clamp(db, -15, 15);
    }
  }

  setComp(
    band: number,
    threshold: number,
    ratio: number,
    attackMs: number,
    releaseMs: number,
    makeupDb: number,
  ): void {
    if (band < 0 || band >= 3) return;
    this.threshold[band] = clamp(threshold, -60, 0);
    this.ratio[band] = clamp(ratio, 1, 20);
    this.attack[band] = clamp(attackMs, 0.1, 200);
    this.release[band] = clamp(releaseMs, 5, 2000);
    this.makeup[band] = clamp(makeupDb, -12, 12);
  }

  setLimiter(ceilingDb: number, releaseMs: number, lookaheadMs: number): void {
    this.ceilingDb = clamp(ceilingDb, -6, -0.1);
    this.limiterReleaseMs = clamp(releaseMs, 10, 1000);
    // Lookahead changes take effect after stream restart to avoid changing delay while live.
    this.lookaheadMs = clamp(lookaheadMs, 1, 5);
  }

  setBypass(bypassed: boolean): void {
    this.bypassed = bypassed;
  }

  isBypassed(): boolean {
    return this.bypassed;
  }

  getGr(): [number, number, number] {
    return [this.comp[0].grDb, this.comp[1].grDb, this.comp[2].grDb];
  }

  getOutputLevels(): { rmsL: number; rmsR: number; peakL: number; peakR: number; limGrDb: number } {
    return {
      rmsL: this.lastRmsL,
      rmsR: this.lastRmsR,
      peakL: this.lastPeakL,
      peakR: this.lastPeakR,
      limGrDb: this.lastLimGrDb,
    };
  }

  processBlock(outL: Float32Array, outR: Float32Array): void {
    const frames = outL.length;
    for (let b = 0; b < EQ_BANDS; b++) {
      this.smoothEq[b] += 0.15 * (this.targetEq[b] - this.smoothEq[b]);
      const hz = EQ_FREQUENCIES_HZ[b];
      const db = this.smoothEq[b];
      this.ch[0].eq[b].peaking(this.sampleRate, hz, 1.0, db);
      this.ch[1].eq[b].peaking(this.sampleRate, hz, 1.0, db);
    }

    const toneHz = 1000;
    const phaseStep = (TWO_PI * toneHz) / this.sampleRate;
    const ceiling = Math.pow(10, this.ceilingDb / 20);
    const rel = Math.max(10, this.limiterReleaseMs);
    const relCoeff = Math.exp(-1 / (0.001 * rel * this.sampleRate));
    const mixTarget = this.bypassed ? 0 : 1;
    const mixCoeff = Math.exp(-1 / (0.008 * this.sampleRate));

    let sumSqL = 0;
    let sumSqR = 0;
    let blockPeakL = 0;
    let blockPeakR = 0;

    for (let i = 0; i < frames; i++) {
      const input = 0.2 * Math.sin(this.tonePhase);
      this.tonePhase += phaseStep;
      if (this.tonePhase >= TWO_PI) this.tonePhase -= TWO_PI;

      let xL = input;
      let xR = input;
      for (let b = 0; b < EQ_BANDS; b++) {
        xL = this.ch[0].eq[b].process(xL);
        xR = this.ch[1].eq[b].process(xR);
      }

      this.bandL[0] = this.ch[0].cross1.low(xL);
      const high1L = this.ch[0].cross1.high(xL);
      this.bandL[1] = this.ch[0].cross2.low(high1L);
      this.bandL[2] = this.ch[0].cross2.high(high1L);

      this.bandR[0] = this.ch[1].cross1.low(xR);
      const high1R = this.ch[1].cross1.high(xR);
      this.bandR[1] = this.ch[1].cross2.low(high1R);
      this.bandR[2] = this.ch[1].cross2.high(high1R);

      let sumL = 0;
      let sumR = 0;
      for (let b = 0; b < 3; b++) {
        const detector = Math.max(Math.abs(this.bandL[b]), Math.abs(this.bandR[b]));
        const g = this.comp[b].gain(
          detector,
          this.sampleRate,
          this.threshold[b],
          this.ratio[b],
          this.attack[b],
          this.release[b],
          this.makeup[b],
        );
        sumL += this.bandL[b] * g;
        sumR += this.bandR[b] * g;
      }

      this.delayL[this.writeFrame] = sumL;
      this.delayR[this.writeFrame] = sumR;

      let peak = 0;
      for (let j = 0; j <= this.lookaheadFrames; j++) {
        const idx = (this.writeFrame - j + DELAY_SIZE) % DELAY_SIZE;
        const p = Math.max(Math.abs(this.delayL[idx]), Math.abs(this.delayR[idx]));
        if (p > peak) peak = p;
      }

      const wanted = peak > ceiling ? ceiling / peak : 1;
      if (wanted < this.limiterGain) {
        this.limiterGain = wanted;
      } else {
        this.limiterGain = relCoeff * this.limiterGain + (1 - relCoeff) * wanted;
      }

      const read = (this.writeFrame - this.lookaheadFrames + DELAY_SIZE) % DELAY_SIZE;
      const wetL = this.delayL[read] * this.limiterGain;
      const wetR = this.delayR[read] * this.limiterGain;
      this.wetMix = mixCoeff * this.wetMix + (1 - mixCoeff) * mixTarget;
      const dryMix = 1 - this.wetMix;
      const sampleL = wetL * this.wetMix + input * dryMix;
      const sampleR = wetR * this.wetMix + input * dryMix;
      outL[i] = sampleL;
      outR[i] = sampleR;
      sumSqL += sampleL * sampleL;
      sumSqR += sampleR * sampleR;
      const absL = Math.abs(sampleL);
      const absR = Math.abs(sampleR);
      if (absL > blockPeakL) blockPeakL = absL;
      if (absR > blockPeakR) blockPeakR = absR;
      this.writeFrame = (this.writeFrame + 1) % DELAY_SIZE;
    }

    const safeFrames = Math.max(1, frames);
    this.lastRmsL = Math.sqrt(sumSqL / safeFrames);
    this.lastRmsR = Math.sqrt(sumSqR / safeFrames);
    this.lastPeakL = blockPeakL;
    this.lastPeakR = blockPeakR;
    this.lastLimGrDb = 20 * Math.log10(Math.max(this.limiterGain, 1e-8));
  }
}

export function computeCombinedEqResponseDb(
  gains: readonly number[],
  freqHz: number,
  sampleRate = 48000,
): number {
  const bq = new Biquad();
  let totalDb = 0;
  for (let b = 0; b < EQ_BANDS; b++) {
    const db = gains[b] ?? 0;
    if (Math.abs(db) < 0.001) continue;
    bq.peaking(sampleRate, EQ_FREQUENCIES_HZ[b], 1.0, db);
    totalDb += bq.magnitudeDbAt(sampleRate, freqHz);
  }
  return totalDb;
}
