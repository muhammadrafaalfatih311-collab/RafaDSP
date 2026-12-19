package com.rafa.dsp

object DspController {
    init { System.loadLibrary("rafa_dsp") }

    external fun nativeStart(): Boolean
    external fun nativeStop()
    external fun nativeSetEqBand(index: Int, gainDb: Float)
    external fun nativeSetComp(band: Int, thresholdDb: Float, ratio: Float,
                               attackMs: Float, releaseMs: Float, makeupDb: Float)
    external fun nativeSetLimiter(ceilingDb: Float, releaseMs: Float, lookaheadMs: Float)
    external fun nativeReadGainReduction(): FloatArray
}
