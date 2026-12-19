import { RafaDspEngine } from './rafaDspCore';
import {
  SILENT_OUTPUT_METERS,
  VU_MAX_DB,
  VU_MIN_DB,
  clamp,
  type DspSnapshot,
  type OutputMeters,
} from '../types/dsp';

function linearToDbfs(linear: number): number {
  if (linear <= 1e-5) return VU_MIN_DB;
  return clamp(20 * Math.log10(linear), VU_MIN_DB, VU_MAX_DB);
}

class DspController {
  private context: AudioContext | null = null;
  private workletNode: AudioWorkletNode | null = null;
  private scriptNode: ScriptProcessorNode | null = null;
  private analyserNode: AnalyserNode | null = null;
  private fallbackEngine: RafaDspEngine | null = null;
  private latestGr: [number, number, number] = [0, 0, 0];
  private latestMeters: OutputMeters = { ...SILENT_OUTPUT_METERS };
  private running = false;
  private activeLookaheadMs = 3;
  private bypassed = false;

  get isRunning(): boolean {
    return this.running;
  }

  get sampleRate(): number | null {
    return this.context ? this.context.sampleRate : null;
  }

  get lookaheadMs(): number {
    return this.activeLookaheadMs;
  }

  async start(initialState: DspSnapshot): Promise<boolean> {
    if (this.running && this.context) {
      if (this.context.state === 'suspended') {
        await this.context.resume();
      }
      return true;
    }

    try {
      const AudioCtx =
        window.AudioContext ||
        (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
      const ctx = new AudioCtx({ latencyHint: 'interactive' });
      this.context = ctx;
      this.activeLookaheadMs = initialState.limiter.lookaheadMs;

      if (ctx.state === 'suspended') {
        await ctx.resume();
      }

      if (ctx.audioWorklet) {
        try {
          await ctx.audioWorklet.addModule('/rafa-dsp-processor.js');
          const node = new AudioWorkletNode(ctx, 'rafa-dsp-processor', {
            numberOfInputs: 0,
            numberOfOutputs: 1,
            outputChannelCount: [2],
          });
          node.port.onmessage = (event) => {
            const msg = event.data as {
              type?: string;
              gr?: number[];
              vu?: {
                rmsL: number;
                rmsR: number;
                peakL: number;
                peakR: number;
                limGrDb: number;
              };
            };
            if (msg?.type === 'gr' && Array.isArray(msg.gr) && msg.gr.length === 3) {
              this.latestGr = [msg.gr[0], msg.gr[1], msg.gr[2]];
              if (msg.vu) {
                this.latestMeters = {
                  rmsDbL: linearToDbfs(msg.vu.rmsL),
                  rmsDbR: linearToDbfs(msg.vu.rmsR),
                  peakDbL: linearToDbfs(msg.vu.peakL),
                  peakDbR: linearToDbfs(msg.vu.peakR),
                  limiterGrDb: Math.min(0, msg.vu.limGrDb),
                };
              }
            }
          };
          node.port.postMessage({
            type: 'init',
            eqGains: initialState.eqGains,
            compBands: initialState.compBands,
            limiter: initialState.limiter,
            bypassed: this.bypassed,
          });
          const analyser = ctx.createAnalyser();
          analyser.fftSize = 1024;
          analyser.smoothingTimeConstant = 0.78;
          analyser.minDecibels = -60;
          analyser.maxDecibels = 0;
          node.connect(analyser);
          node.connect(ctx.destination);
          this.analyserNode = analyser;
          this.workletNode = node;
          this.running = true;
          return true;
        } catch {
          // Fall back to ScriptProcessorNode if AudioWorklet loading is unavailable
        }
      }

      const engine = new RafaDspEngine(ctx.sampleRate);
      initialState.eqGains.forEach((db, idx) => engine.setEq(idx, db));
      initialState.compBands.forEach((cb, idx) =>
        engine.setComp(idx, cb.thresholdDb, cb.ratio, cb.attackMs, cb.releaseMs, cb.makeupDb),
      );
      engine.setLimiter(
        initialState.limiter.ceilingDb,
        initialState.limiter.releaseMs,
        initialState.limiter.lookaheadMs,
      );
      engine.setBypass(this.bypassed);
      engine.configure(ctx.sampleRate);

      const script = ctx.createScriptProcessor(512, 0, 2);
      script.onaudioprocess = (event) => {
        const outL = event.outputBuffer.getChannelData(0);
        const outR = event.outputBuffer.getChannelData(1);
        engine.processBlock(outL, outR);
        this.latestGr = engine.getGr();
        const levels = engine.getOutputLevels();
        this.latestMeters = {
          rmsDbL: linearToDbfs(levels.rmsL),
          rmsDbR: linearToDbfs(levels.rmsR),
          peakDbL: linearToDbfs(levels.peakL),
          peakDbR: linearToDbfs(levels.peakR),
          limiterGrDb: Math.min(0, levels.limGrDb),
        };
      };
      const analyser = ctx.createAnalyser();
      analyser.fftSize = 1024;
      analyser.smoothingTimeConstant = 0.78;
      analyser.minDecibels = -60;
      analyser.maxDecibels = 0;
      script.connect(analyser);
      script.connect(ctx.destination);
      this.analyserNode = analyser;
      this.fallbackEngine = engine;
      this.scriptNode = script;
      this.running = true;
      return true;
    } catch {
      await this.stop();
      return false;
    }
  }

  async stop(): Promise<void> {
    if (this.workletNode) {
      this.workletNode.port.onmessage = null;
      this.workletNode.disconnect();
      this.workletNode = null;
    }
    if (this.scriptNode) {
      this.scriptNode.onaudioprocess = null;
      this.scriptNode.disconnect();
      this.scriptNode = null;
    }
    if (this.analyserNode) {
      this.analyserNode.disconnect();
      this.analyserNode = null;
    }
    this.fallbackEngine = null;
    if (this.context) {
      try {
        await this.context.close();
      } catch {
        // Ignore close errors
      }
      this.context = null;
    }
    this.running = false;
    this.latestGr = [0, 0, 0];
    this.latestMeters = { ...SILENT_OUTPUT_METERS };
  }

  setEqBand(index: number, gainDb: number): void {
    if (this.workletNode) {
      this.workletNode.port.postMessage({ type: 'setEq', band: index, db: gainDb });
    } else if (this.fallbackEngine) {
      this.fallbackEngine.setEq(index, gainDb);
    }
  }

  setComp(
    band: number,
    thresholdDb: number,
    ratio: number,
    attackMs: number,
    releaseMs: number,
    makeupDb: number,
  ): void {
    if (this.workletNode) {
      this.workletNode.port.postMessage({
        type: 'setComp',
        band,
        threshold: thresholdDb,
        ratio,
        attackMs,
        releaseMs,
        makeupDb,
      });
    } else if (this.fallbackEngine) {
      this.fallbackEngine.setComp(band, thresholdDb, ratio, attackMs, releaseMs, makeupDb);
    }
  }

  setLimiter(ceilingDb: number, releaseMs: number, lookaheadMs: number): void {
    if (this.workletNode) {
      this.workletNode.port.postMessage({
        type: 'setLimiter',
        ceilingDb,
        releaseMs,
        lookaheadMs,
      });
    } else if (this.fallbackEngine) {
      this.fallbackEngine.setLimiter(ceilingDb, releaseMs, lookaheadMs);
    }
  }

  setBypass(bypassed: boolean): void {
    this.bypassed = bypassed;
    if (this.workletNode) {
      this.workletNode.port.postMessage({ type: 'setBypass', bypassed });
    } else if (this.fallbackEngine) {
      this.fallbackEngine.setBypass(bypassed);
    }
  }

  isBypassed(): boolean {
    return this.bypassed;
  }

  readGainReduction(): [number, number, number] {
    return this.latestGr;
  }

  readOutputMeters(): OutputMeters {
    return this.latestMeters;
  }

  readSpectrum(target: Uint8Array<ArrayBuffer>): boolean {
    if (!this.running || !this.analyserNode) return false;
    this.analyserNode.getByteFrequencyData(target);
    return true;
  }

  getFrequencyBinCount(): number {
    return this.analyserNode ? this.analyserNode.frequencyBinCount : 512;
  }
}

export const dspController = new DspController();
