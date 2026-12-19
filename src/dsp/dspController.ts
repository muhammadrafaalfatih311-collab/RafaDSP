import { RafaDspEngine } from './rafaDspCore';
import type { DspSnapshot } from '../types/dsp';

class DspController {
  private context: AudioContext | null = null;
  private workletNode: AudioWorkletNode | null = null;
  private scriptNode: ScriptProcessorNode | null = null;
  private fallbackEngine: RafaDspEngine | null = null;
  private latestGr: [number, number, number] = [0, 0, 0];
  private running = false;
  private activeLookaheadMs = 3;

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
            const msg = event.data as { type?: string; gr?: number[] };
            if (msg?.type === 'gr' && Array.isArray(msg.gr) && msg.gr.length === 3) {
              this.latestGr = [msg.gr[0], msg.gr[1], msg.gr[2]];
            }
          };
          node.port.postMessage({
            type: 'init',
            eqGains: initialState.eqGains,
            compBands: initialState.compBands,
            limiter: initialState.limiter,
          });
          node.connect(ctx.destination);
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
      engine.configure(ctx.sampleRate);

      const script = ctx.createScriptProcessor(512, 0, 2);
      script.onaudioprocess = (event) => {
        const outL = event.outputBuffer.getChannelData(0);
        const outR = event.outputBuffer.getChannelData(1);
        engine.processBlock(outL, outR);
        this.latestGr = engine.getGr();
      };
      script.connect(ctx.destination);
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

  readGainReduction(): [number, number, number] {
    return this.latestGr;
  }
}

export const dspController = new DspController();
