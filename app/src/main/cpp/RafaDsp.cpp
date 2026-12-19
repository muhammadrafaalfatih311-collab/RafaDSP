#include "RafaDsp.h"
#include <algorithm>
#include <cmath>
#include <jni.h>

namespace rafa {
namespace {
constexpr float kPi = 3.14159265358979323846f;
constexpr int kDelaySize = kMaxLookaheadFrames + 1;
DspEngine gEngine;
}

float Biquad::process(float x) noexcept {
    const float y = b0 * x + z1;
    z1 = b1 * x - a1 * y + z2;
    z2 = b2 * x - a2 * y;
    return y;
}
void Biquad::peaking(float sr, float hz, float q, float db) noexcept {
    hz = std::clamp(hz, 10.f, sr * .49f);
    q = std::max(q, .1f);
    const float A = std::pow(10.f, db / 40.f);
    const float w = 2.f * kPi * hz / sr, c = std::cos(w), s = std::sin(w);
    const float alpha = s / (2.f * q), a0 = 1.f + alpha / A;
    b0 = (1.f + alpha * A) / a0; b1 = (-2.f * c) / a0;
    b2 = (1.f - alpha * A) / a0; a1 = (-2.f * c) / a0;
    a2 = (1.f - alpha / A) / a0;
}
void Biquad::lowpass(float sr, float hz) noexcept {
    hz = std::clamp(hz, 10.f, sr * .49f);
    const float w = 2.f * kPi * hz / sr, c = std::cos(w), s = std::sin(w);
    const float alpha = s * .70710678f, a0 = 1.f + alpha;
    b0 = ((1.f - c) * .5f) / a0; b1 = (1.f - c) / a0; b2 = b0;
    a1 = (-2.f * c) / a0; a2 = (1.f - alpha) / a0;
}
void Biquad::highpass(float sr, float hz) noexcept {
    hz = std::clamp(hz, 10.f, sr * .49f);
    const float w = 2.f * kPi * hz / sr, c = std::cos(w), s = std::sin(w);
    const float alpha = s * .70710678f, a0 = 1.f + alpha;
    b0 = ((1.f + c) * .5f) / a0; b1 = -(1.f + c) / a0; b2 = b0;
    a1 = (-2.f * c) / a0; a2 = (1.f - alpha) / a0;
}
void LR4::configure(float sr, float hz) noexcept {
    lp1.lowpass(sr, hz); lp2.lowpass(sr, hz);
    hp1.highpass(sr, hz); hp2.highpass(sr, hz);
}
float LR4::low(float x) noexcept { return lp2.process(lp1.process(x)); }
float LR4::high(float x) noexcept { return hp2.process(hp1.process(x)); }

float Compressor::gain(float detector, float sr, float threshold, float ratio,
                       float attackMs, float releaseMs, float makeupDb) noexcept {
    const float a = std::max(attackMs, .1f), r = std::max(releaseMs, 1.f);
    const float attack = std::exp(-1.f / (.001f * a * sr));
    const float release = std::exp(-1.f / (.001f * r * sr));
    const float coeff = detector > envelope ? attack : release;
    envelope = coeff * envelope + (1.f - coeff) * detector;
    const float levelDb = 20.f * std::log10(std::max(envelope, 1.e-8f));
    const float over = std::max(0.f, levelDb - threshold);
    const float gr = over * (1.f / std::max(ratio, 1.f) - 1.f);
    grDb.store(gr, std::memory_order_relaxed);
    return std::pow(10.f, (gr + makeupDb) / 20.f);
}

DspEngine& engine() { return gEngine; }
bool DspEngine::start() {
    if (stream_) return true;
    for (int i = 0; i < kBands; ++i) {
        targetEq_[i].store(0.f); smoothEq_[i] = 0.f;
    }
    for (int i = 0; i < 3; ++i) {
        threshold_[i].store(-18.f); ratio_[i].store(2.f);
        attack_[i].store(10.f); release_[i].store(100.f); makeup_[i].store(0.f);
    }
    oboe::AudioStreamBuilder builder;
    builder.setDirection(oboe::Direction::Output)
        ->setFormat(oboe::AudioFormat::Float)
        ->setChannelCount(2)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        ->setSharingMode(oboe::SharingMode::Shared)
        ->setDataCallback(this)
        ->setErrorCallback(this);
    const auto result = builder.openStream(stream_);
    if (result != oboe::Result::OK || !stream_) return false;
    sampleRate_ = static_cast<float>(stream_->getSampleRate());
    configure(sampleRate_);
    const auto startResult = stream_->requestStart();
    if (startResult != oboe::Result::OK) { stream_->close(); stream_.reset(); return false; }
    return true;
}
void DspEngine::stop() {
    if (!stream_) return;
    stream_->requestStop();
    stream_->close();
    stream_.reset();
}
void DspEngine::configure(float sr) noexcept {
    sampleRate_ = sr;
    for (auto& channel : ch_) {
        channel.cross1.configure(sr, 120.f);
        channel.cross2.configure(sr, std::min(4000.f, sr * .4f));
        for (int b = 0; b < kBands; ++b) channel.eq[b].peaking(sr, kEqHz[b], 1.0f, smoothEq_[b]);
    }
    const float ms = std::clamp(lookaheadMs_.load(), 1.f, 5.f);
    lookaheadFrames_ = std::clamp(static_cast<int>(sr * ms / 1000.f), 1, kMaxLookaheadFrames);
}
void DspEngine::setEq(int band, float db) noexcept {
    if (band >= 0 && band < kBands) targetEq_[band].store(std::clamp(db, -15.f, 15.f), std::memory_order_relaxed);
}
void DspEngine::setComp(int band, float threshold, float ratio, float attackMs,
                        float releaseMs, float makeupDb) noexcept {
    if (band < 0 || band >= 3) return;
    threshold_[band].store(std::clamp(threshold, -60.f, 0.f));
    ratio_[band].store(std::clamp(ratio, 1.f, 20.f));
    attack_[band].store(std::clamp(attackMs, .1f, 200.f));
    release_[band].store(std::clamp(releaseMs, 5.f, 2000.f));
    makeup_[band].store(std::clamp(makeupDb, -12.f, 12.f));
}
void DspEngine::setLimiter(float ceiling, float release, float lookahead) noexcept {
    ceilingDb_.store(std::clamp(ceiling, -6.f, -.1f), std::memory_order_relaxed);
    limiterReleaseMs_.store(std::clamp(release, 10.f, 1000.f), std::memory_order_relaxed);
    // Lookahead changes take effect after stream restart to avoid changing delay while audio is live.
    lookaheadMs_.store(std::clamp(lookahead, 1.f, 5.f), std::memory_order_relaxed);
}
std::array<float, 3> DspEngine::getGr() const noexcept {
    return {comp_[0].grDb.load(std::memory_order_relaxed),
            comp_[1].grDb.load(std::memory_order_relaxed),
            comp_[2].grDb.load(std::memory_order_relaxed)};
}
float DspEngine::processFrame(float left, float right, float* outL, float* outR) noexcept {
    float* samples[2] = {&left, &right};
    float bands[3][2]{};
    for (int c = 0; c < 2; ++c) {
        float x = *samples[c];
        for (int b = 0; b < kBands; ++b) x = ch_[c].eq[b].process(x);
        bands[0][c] = ch_[c].cross1.low(x);
        const float high1 = ch_[c].cross1.high(x);
        bands[1][c] = ch_[c].cross2.low(high1);
        bands[2][c] = ch_[c].cross2.high(high1);
    }
    float sum[2]{};
    for (int b = 0; b < 3; ++b) {
        const float detector = std::max(std::fabs(bands[b][0]), std::fabs(bands[b][1]));
        const float g = comp_[b].gain(detector, sampleRate_, threshold_[b].load(), ratio_[b].load(),
                                      attack_[b].load(), release_[b].load(), makeup_[b].load());
        sum[0] += bands[b][0] * g;
        sum[1] += bands[b][1] * g;
    }
    delay_[writeFrame_] = {sum[0], sum[1]};
    float peak = 0.f;
    for (int i = 0; i <= lookaheadFrames_; ++i) {
        const int idx = (writeFrame_ - i + kDelaySize) % kDelaySize;
        peak = std::max(peak, std::max(std::fabs(delay_[idx][0]), std::fabs(delay_[idx][1])));
    }
    const float ceiling = std::pow(10.f, ceilingDb_.load() / 20.f);
    const float wanted = peak > ceiling ? ceiling / peak : 1.f;
    if (wanted < limiterGain_) limiterGain_ = wanted;
    else {
        const float rel = std::max(10.f, limiterReleaseMs_.load());
        const float coeff = std::exp(-1.f / (.001f * rel * sampleRate_));
        limiterGain_ = coeff * limiterGain_ + (1.f - coeff) * wanted;
    }
    const int read = (writeFrame_ - lookaheadFrames_ + kDelaySize) % kDelaySize;
    *outL = delay_[read][0] * limiterGain_;
    *outR = delay_[read][1] * limiterGain_;
    writeFrame_ = (writeFrame_ + 1) % kDelaySize;
    return 0.f;
}
oboe::DataCallbackResult DspEngine::onAudioReady(oboe::AudioStream*, void* audioData, int32_t frames) {
    auto* out = static_cast<float*>(audioData);
    for (int b = 0; b < kBands; ++b) {
        smoothEq_[b] += .15f * (targetEq_[b].load(std::memory_order_relaxed) - smoothEq_[b]);
        for (auto& channel : ch_) channel.eq[b].peaking(sampleRate_, kEqHz[b], 1.f, smoothEq_[b]);
    }
    constexpr float toneHz = 1000.f;
    const float phaseStep = 2.f * kPi * toneHz / sampleRate_;
    for (int i = 0; i < frames; ++i) {
        const float input = .2f * std::sin(tonePhase_);
        tonePhase_ += phaseStep;
        if (tonePhase_ >= 2.f * kPi) tonePhase_ -= 2.f * kPi;
        processFrame(input, input, &out[2 * i], &out[2 * i + 1]);
    }
    return oboe::DataCallbackResult::Continue;
}
void DspEngine::onErrorAfterClose(oboe::AudioStream*, oboe::Result) {
    restartRequested_.store(true, std::memory_order_release);
}
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_rafa_dsp_DspController_nativeStart(JNIEnv*, jobject) {
    return rafa::engine().start() ? JNI_TRUE : JNI_FALSE;
}
extern "C" JNIEXPORT void JNICALL
Java_com_rafa_dsp_DspController_nativeStop(JNIEnv*, jobject) { rafa::engine().stop(); }
extern "C" JNIEXPORT void JNICALL
Java_com_rafa_dsp_DspController_nativeSetEqBand(JNIEnv*, jobject, jint band, jfloat db) {
    rafa::engine().setEq(band, db);
}
extern "C" JNIEXPORT void JNICALL
Java_com_rafa_dsp_DspController_nativeSetComp(JNIEnv*, jobject, jint band, jfloat threshold,
                                               jfloat ratio, jfloat attack, jfloat release, jfloat makeup) {
    rafa::engine().setComp(band, threshold, ratio, attack, release, makeup);
}
extern "C" JNIEXPORT void JNICALL
Java_com_rafa_dsp_DspController_nativeSetLimiter(JNIEnv*, jobject, jfloat ceiling, jfloat release, jfloat lookahead) {
    rafa::engine().setLimiter(ceiling, release, lookahead);
}
extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_rafa_dsp_DspController_nativeReadGainReduction(JNIEnv* env, jobject) {
    const auto gr = rafa::engine().getGr();
    jfloat values[3] = {gr[0], gr[1], gr[2]};
    jfloatArray result = env->NewFloatArray(3);
    if (result) env->SetFloatArrayRegion(result, 0, 3, values);
    return result;
}
