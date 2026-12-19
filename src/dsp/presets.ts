import {
  CROSSOVER_HZ,
  EQ_BANDS,
  EQ_MAX_DB,
  EQ_MIN_DB,
  LIMITER_DEFAULT_CEILING_DB,
  LIMITER_DEFAULT_LOOKAHEAD_MS,
  LIMITER_DEFAULT_RELEASE_MS,
  clamp,
  type DspPreset,
} from '../types/dsp';

const flat: number[] = Array(EQ_BANDS).fill(0);
const bass: number[] = [5, 4, 3, 2, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0];
const vocal: number[] = [0, 0, 0, 0, 0, -1, -1, 0, 2, 3, 2, 1, 0, 0, 0];

function encodePreset(name: string, gains: number[]): string {
  const payload: DspPreset = {
    name,
    eqDb: gains,
    crossoversHz: [CROSSOVER_HZ[0], CROSSOVER_HZ[1]],
    limiterCeilingDb: LIMITER_DEFAULT_CEILING_DB,
    limiterReleaseMs: LIMITER_DEFAULT_RELEASE_MS,
    limiterLookaheadMs: LIMITER_DEFAULT_LOOKAHEAD_MS,
  };
  return JSON.stringify(payload);
}

export const BUILT_IN_PRESET_JSON: Record<string, string> = {
  Flat: encodePreset('Flat', flat),
  'Bass Boost': encodePreset('Bass Boost', bass),
  Vocal: encodePreset('Vocal', vocal),
  'Live PA': encodePreset('Live PA', flat),
  Mastering: encodePreset('Mastering', flat),
};

export const PRESET_NAMES = Object.keys(BUILT_IN_PRESET_JSON);

export function decodePreset(json: string): { name: string; gains: number[]; preset: DspPreset } {
  const obj = JSON.parse(json) as Partial<DspPreset>;
  if (!Array.isArray(obj.eqDb) || obj.eqDb.length !== EQ_BANDS) {
    throw new Error('Preset must contain 15 EQ bands');
  }
  const gains = obj.eqDb.map((v) => clamp(Number(v), EQ_MIN_DB, EQ_MAX_DB));
  const name = typeof obj.name === 'string' ? obj.name : 'Custom';
  const preset: DspPreset = {
    name,
    eqDb: gains,
    crossoversHz:
      Array.isArray(obj.crossoversHz) && obj.crossoversHz.length === 2
        ? [Number(obj.crossoversHz[0]), Number(obj.crossoversHz[1])]
        : [CROSSOVER_HZ[0], CROSSOVER_HZ[1]],
    limiterCeilingDb:
      typeof obj.limiterCeilingDb === 'number'
        ? obj.limiterCeilingDb
        : LIMITER_DEFAULT_CEILING_DB,
    limiterReleaseMs:
      typeof obj.limiterReleaseMs === 'number'
        ? obj.limiterReleaseMs
        : LIMITER_DEFAULT_RELEASE_MS,
    limiterLookaheadMs:
      typeof obj.limiterLookaheadMs === 'number'
        ? obj.limiterLookaheadMs
        : LIMITER_DEFAULT_LOOKAHEAD_MS,
  };
  return { name, gains, preset };
}
