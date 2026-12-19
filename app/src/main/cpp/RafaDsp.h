#pragma once
#include <array>
#include <atomic>
#include <cstdint>
#include <memory>
#include <oboe/Oboe.h>

namespace rafa {
constexpr int kBands = 15;
constexpr int kMaxLookaheadFrames = 512;
constexpr float kEqHz[kBands] = {25, 40, 63, 100, 160, 250, 400, 630, 1000, 1600, 2500, 4000, 6300, 10000, 16000};

struct Biquad {
    float b0=1, b1=0, b2=0, a1=0, a2=0, z1=0, z2=0;
    float process(float x) noexcept;
    void peaking(float sr, float hz, float q, float db) noexcept;
    void lowpass(float sr, float hz) noexcept;
    void highpass(float sr, float hz) noexcept;
};
struct LR4 {
    Biquad lp1, lp2, hp1, hp2;
    void configure(float sr, float hz) noexcept;
    float low(float x) noexcept;
    float high(float x) noexcept;
};
struct Compressor {
    float envelope = 0;
    std::atomic<float> grDb{0};
    float gain(float detector, float sr, float threshold, float ratio,
                float attackMs, float releaseMs, float makeupDb) noexcept;
};

class DspEngine final : public oboe::AudioStreamDataCallback,
                        public oboe::AudioStreamErrorCallback {
public:
    bool start();
    void stop();
    void setEq(int band, float db) noexcept;
    void setComp(int band, float threshold, float ratio, float attackMs,
                 float releaseMs, float makeupDb) noexcept;
    void setLimiter(float ceilingDb, float releaseMs, float lookaheadMs) noexcept;
    std::array<float, 3> getGr() const noexcept;
    oboe::DataCallbackResult onAudioReady(oboe::AudioStream*, void*, int32_t) override;
    void onErrorAfterClose(oboe::AudioStream*, oboe::Result) override;
private:
    struct Channel {
        std::array<Biquad, kBands> eq{};
        LR4 cross1, cross2;
    };
    float processFrame(float left, float right, float* outL, float* outR) noexcept;
    void configure(float sr) noexcept;
    std::shared_ptr<oboe::AudioStream> stream_;
    std::array<Channel, 2> ch_{};
    std::array<std::atomic<float>, kBands> targetEq_{};
    std::array<float, kBands> smoothEq_{};
    std::array<Compressor, 3> comp_{};
    std::array<std::atomic<float>, 3> threshold_{};
    std::array<std::atomic<float>, 3> ratio_{};
    std::array<std::atomic<float>, 3> attack_{};
    std::array<std::atomic<float>, 3> release_{};
    std::array<std::atomic<float>, 3> makeup_{};
    std::atomic<float> ceilingDb_{-1.f}, limiterReleaseMs_{100.f}, lookaheadMs_{3.f};
    std::array<std::array<float, 2>, kMaxLookaheadFrames + 1> delay_{};
    int writeFrame_ = 0, lookaheadFrames_ = 144;
    float limiterGain_ = 1.f, sampleRate_ = 48000.f, tonePhase_ = 0.f;
    std::atomic<bool> restartRequested_{false};
};
DspEngine& engine();
}
