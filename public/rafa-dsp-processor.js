const EQ_BANDS = 15;
const MAX_LOOKAHEAD_FRAMES = 512;
const DELAY_SIZE = MAX_LOOKAHEAD_FRAMES + 1;
const TWO_PI = 2 * Math.PI;
const SQRT1_2 = 0.70710678;
const EQ_HZ = [
  25, 40, 63, 100, 160, 250, 400, 630, 1000, 1600, 2500, 4000, 6300, 10000, 16000,
];

function clamp(v, min, max) {
  return v < min ? min : v > max ? max : v;
}

class Biquad {
  constructor() {
    this.b0 = 1;
    this.b1 = 0;
    this.b2 = 0;
    this.a1 = 0;
    this.a2 = 0;
    this.z1 = 0;
    this.z2 = 0;
  }

  process(x) {
    const y = this.b0 * x + this.z1;
    this.z1 = this.b1 * x - this.a1 * y + this.z2;
    this.z2 = this.b2 * x - this.a2 * y;
    return y;
  }

  peaking(sr, hz, q, db) {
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

  lowpass(sr, hz) {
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

  highpass(sr, hz) {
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
}

class LR4 {
  constructor() {
    this.lp1 = new Biquad();
    this.lp2 = new Biquad();
    this.hp1 = new Biquad();
    this.hp2 = new Biquad();
  }

  configure(sr, hz) {
    this.lp1.lowpass(sr, hz);
    this.lp2.lowpass(sr, hz);
    this.hp1.highpass(sr, hz);
    this.hp2.highpass(sr, hz);
  }

  low(x) {
    return this.lp2.process(this.lp1.process(x));
  }

  high(x) {
    return this.hp2.process(this.hp1.process(x));
  }
}

class Compressor {
  constructor() {
    this.envelope = 0;
    this.grDb = 0;
  }

  gain(detector, sr, threshold, ratio, attackMs, releaseMs, makeupDb) {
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

class RafaDspProcessor extends AudioWorkletProcessor {
  constructor() {
    super();
    this.sr = sampleRate;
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
    this.targetEq = new Float32Array(EQ_BANDS);
    this.smoothEq = new Float32Array(EQ_BANDS);
    this.comp = [new Compressor(), new Compressor(), new Compressor()];
    this.threshold = new Float32Array([-18, -18, -18]);
    this.ratio = new Float32Array([2, 2, 2]);
    this.attack = new Float32Array([10, 10, 10]);
    this.release = new Float32Array([100, 100, 100]);
    this.makeup = new Float32Array([0, 0, 0]);
    this.ceilingDb = -1;
    this.limiterReleaseMs = 100;
    this.lookaheadMs = 3;
    this.delayL = new Float32Array(DELAY_SIZE);
    this.delayR = new Float32Array(DELAY_SIZE);
    this.writeFrame = 0;
    this.lookaheadFrames = clamp(Math.floor((this.sr * 3) / 1000), 1, MAX_LOOKAHEAD_FRAMES);
    this.limiterGain = 1;
    this.tonePhase = 0;
    this.bandL = new Float32Array(3);
    this.bandR = new Float32Array(3);
    this.framesSinceReport = 0;
    this.grReport = [0, 0, 0];
    this.vuSumSqL = 0;
    this.vuSumSqR = 0;
    this.vuPeakL = 0;
    this.vuPeakR = 0;
    this.vuReport = { rmsL: 0, rmsR: 0, peakL: 0, peakR: 0, limGrDb: 0 };
    this.bypassed = false;
    this.wetMix = 1;

    this.configure(this.sr);

    this.port.onmessage = (event) => {
      const msg = event.data;
      if (!msg || typeof msg !== 'object') return;
      if (msg.type === 'setEq') {
        if (msg.band >= 0 && msg.band < EQ_BANDS) {
          this.targetEq[msg.band] = clamp(msg.db, -15, 15);
        }
      } else if (msg.type === 'setComp') {
        if (msg.band >= 0 && msg.band < 3) {
          this.threshold[msg.band] = clamp(msg.threshold, -60, 0);
          this.ratio[msg.band] = clamp(msg.ratio, 1, 20);
          this.attack[msg.band] = clamp(msg.attackMs, 0.1, 200);
          this.release[msg.band] = clamp(msg.releaseMs, 5, 2000);
          this.makeup[msg.band] = clamp(msg.makeupDb, -12, 12);
        }
      } else if (msg.type === 'setLimiter') {
        this.ceilingDb = clamp(msg.ceilingDb, -6, -0.1);
        this.limiterReleaseMs = clamp(msg.releaseMs, 10, 1000);
        this.lookaheadMs = clamp(msg.lookaheadMs, 1, 5);
      } else if (msg.type === 'setBypass') {
        this.bypassed = Boolean(msg.bypassed);
      } else if (msg.type === 'init') {
        if (typeof msg.bypassed === 'boolean') {
          this.bypassed = msg.bypassed;
          this.wetMix = msg.bypassed ? 0 : 1;
        }
        if (Array.isArray(msg.eqGains)) {
          for (let b = 0; b < EQ_BANDS; b++) {
            const val = clamp(Number(msg.eqGains[b] ?? 0), -15, 15);
            this.targetEq[b] = val;
            this.smoothEq[b] = val;
          }
        }
        if (Array.isArray(msg.compBands)) {
          for (let b = 0; b < 3; b++) {
            const cb = msg.compBands[b];
            if (!cb) continue;
            this.threshold[b] = clamp(cb.thresholdDb, -60, 0);
            this.ratio[b] = clamp(cb.ratio, 1, 20);
            this.attack[b] = clamp(cb.attackMs, 0.1, 200);
            this.release[b] = clamp(cb.releaseMs, 5, 2000);
            this.makeup[b] = clamp(cb.makeupDb, -12, 12);
          }
        }
        if (msg.limiter) {
          this.ceilingDb = clamp(msg.limiter.ceilingDb, -6, -0.1);
          this.limiterReleaseMs = clamp(msg.limiter.releaseMs, 10, 1000);
          this.lookaheadMs = clamp(msg.limiter.lookaheadMs, 1, 5);
        }
        this.configure(this.sr);
      }
    };
  }

  configure(sr) {
    this.sr = sr;
    for (let c = 0; c < 2; c++) {
      this.ch[c].cross1.configure(sr, 120);
      this.ch[c].cross2.configure(sr, Math.min(4000, sr * 0.4));
      for (let b = 0; b < EQ_BANDS; b++) {
        this.ch[c].eq[b].peaking(sr, EQ_HZ[b], 1.0, this.smoothEq[b]);
      }
    }
    const ms = clamp(this.lookaheadMs, 1, 5);
    this.lookaheadFrames = clamp(Math.floor((sr * ms) / 1000), 1, MAX_LOOKAHEAD_FRAMES);
  }

  process(_inputs, outputs) {
    const output = outputs[0];
    if (!output || output.length === 0) return true;
    const outL = output[0];
    const outR = output[1] || output[0];
    const frames = outL.length;

    for (let b = 0; b < EQ_BANDS; b++) {
      this.smoothEq[b] += 0.15 * (this.targetEq[b] - this.smoothEq[b]);
      const hz = EQ_HZ[b];
      const db = this.smoothEq[b];
      this.ch[0].eq[b].peaking(this.sr, hz, 1.0, db);
      this.ch[1].eq[b].peaking(this.sr, hz, 1.0, db);
    }

    const phaseStep = (TWO_PI * 1000) / this.sr;
    const ceiling = Math.pow(10, this.ceilingDb / 20);
    const rel = Math.max(10, this.limiterReleaseMs);
    const relCoeff = Math.exp(-1 / (0.001 * rel * this.sr));
    const mixTarget = this.bypassed ? 0 : 1;
    const mixCoeff = Math.exp(-1 / (0.008 * this.sr));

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
          this.sr,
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
      this.vuSumSqL += sampleL * sampleL;
      this.vuSumSqR += sampleR * sampleR;
      const absL = Math.abs(sampleL);
      const absR = Math.abs(sampleR);
      if (absL > this.vuPeakL) this.vuPeakL = absL;
      if (absR > this.vuPeakR) this.vuPeakR = absR;
      this.writeFrame = (this.writeFrame + 1) % DELAY_SIZE;
    }

    this.framesSinceReport += frames;
    if (this.framesSinceReport >= Math.floor(this.sr / 30)) {
      const count = Math.max(1, this.framesSinceReport);
      this.vuReport.rmsL = Math.sqrt(this.vuSumSqL / count);
      this.vuReport.rmsR = Math.sqrt(this.vuSumSqR / count);
      this.vuReport.peakL = this.vuPeakL;
      this.vuReport.peakR = this.vuPeakR;
      this.vuReport.limGrDb = 20 * Math.log10(Math.max(this.limiterGain, 1e-8));
      this.framesSinceReport = 0;
      this.vuSumSqL = 0;
      this.vuSumSqR = 0;
      this.vuPeakL = 0;
      this.vuPeakR = 0;
      this.grReport[0] = this.comp[0].grDb;
      this.grReport[1] = this.comp[1].grDb;
      this.grReport[2] = this.comp[2].grDb;
      this.port.postMessage({ type: 'gr', gr: this.grReport, vu: this.vuReport });
    }

    return true;
  }
}

registerProcessor('rafa-dsp-processor', RafaDspProcessor);
