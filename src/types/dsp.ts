export const EQ_BANDS = 15;
export const MAX_LOOKAHEAD_FRAMES = 512;

export const EQ_FREQUENCIES_HZ: readonly number[] = [
  25, 40, 63, 100, 160, 250, 400, 630, 1000, 1600, 2500, 4000, 6300, 10000, 16000,
];

export const EQ_LABELS: readonly string[] = [
  '25', '40', '63', '100', '160', '250', '400', '630',
  '1k', '1.6k', '2.5k', '4k', '6.3k', '10k', '16k',
];

export const EQ_BAND_COLORS: readonly string[] = [
  '#ff4d6d', // 25 Hz
  '#ff6b4a', // 40 Hz
  '#ff8c3b', // 63 Hz
  '#ffb020', // 100 Hz
  '#facc15', // 160 Hz
  '#a3e635', // 250 Hz
  '#4ade80', // 400 Hz
  '#10b981', // 630 Hz
  '#2dd4bf', // 1k Hz
  '#22d3ee', // 1.6k Hz
  '#38bdf8', // 2.5k Hz
  '#60a5fa', // 4k Hz
  '#818cf8', // 6.3k Hz
  '#a855f7', // 10k Hz
  '#f472b6', // 16k Hz
];

export const COMP_BAND_LABELS = ['Low', 'Mid', 'High'] as const;
export const COMP_BAND_COLORS = ['#ff6b4a', '#2dd4bf', '#a855f7'] as const;
export type CompBandIndex = 0 | 1 | 2;

export const CROSSOVER_HZ: readonly [number, number] = [120, 4000];

export const EQ_MIN_DB = -15;
export const EQ_MAX_DB = 15;

export const COMP_MIN_THRESHOLD_DB = -48;
export const COMP_MAX_THRESHOLD_DB = 0;
export const COMP_MIN_RATIO = 1;
export const COMP_MAX_RATIO = 10;
export const COMP_DEFAULT_ATTACK_MS = 10;
export const COMP_DEFAULT_RELEASE_MS = 100;
export const COMP_DEFAULT_MAKEUP_DB = 0;

export const LIMITER_MIN_CEILING_DB = -6;
export const LIMITER_MAX_CEILING_DB = -0.1;
export const LIMITER_DEFAULT_CEILING_DB = -1;
export const LIMITER_DEFAULT_RELEASE_MS = 100;
export const LIMITER_DEFAULT_LOOKAHEAD_MS = 3;

export const GR_METER_MAX_DB = 24;
export const VU_MIN_DB = -48;
export const VU_MAX_DB = 0;

export interface OutputMeters {
  rmsDbL: number;
  rmsDbR: number;
  peakDbL: number;
  peakDbR: number;
  limiterGrDb: number;
}

export const SILENT_OUTPUT_METERS: OutputMeters = {
  rmsDbL: VU_MIN_DB,
  rmsDbR: VU_MIN_DB,
  peakDbL: VU_MIN_DB,
  peakDbR: VU_MIN_DB,
  limiterGrDb: 0,
};

export interface CompBandParams {
  thresholdDb: number;
  ratio: number;
  attackMs: number;
  releaseMs: number;
  makeupDb: number;
}

export interface LimiterParams {
  ceilingDb: number;
  releaseMs: number;
  lookaheadMs: number;
}

export interface DspPreset {
  name: string;
  eqDb: number[];
  crossoversHz: [number, number];
  limiterCeilingDb: number;
  limiterReleaseMs: number;
  limiterLookaheadMs: number;
}

export interface DspSnapshot {
  eqGains: number[];
  compBands: [CompBandParams, CompBandParams, CompBandParams];
  limiter: LimiterParams;
}

export const DEFAULT_COMP_BAND: CompBandParams = {
  thresholdDb: -18,
  ratio: 2,
  attackMs: COMP_DEFAULT_ATTACK_MS,
  releaseMs: COMP_DEFAULT_RELEASE_MS,
  makeupDb: COMP_DEFAULT_MAKEUP_DB,
};

export function createInitialCompBands(): [CompBandParams, CompBandParams, CompBandParams] {
  return [
    { ...DEFAULT_COMP_BAND },
    { ...DEFAULT_COMP_BAND },
    { ...DEFAULT_COMP_BAND },
  ];
}

export function clamp(value: number, min: number, max: number): number {
  return Math.min(max, Math.max(min, value));
}
