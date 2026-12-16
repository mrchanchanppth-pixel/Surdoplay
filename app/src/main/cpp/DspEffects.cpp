#include "DspEffects.h"

#include <algorithm>
#include <cmath>

namespace surdoplay {

void DspEffects::prepare(float sampleRate) {
    sampleRate_ = sampleRate > 8000.0f ? sampleRate : 48000.0f;
    const float scale = sampleRate_ / 44100.0f;

    // 145 Hz low-pass pole for smooth bass shelf control
    const float cutoffHz = 145.0f;
    bassLpAlpha_ = 1.0f - std::exp(-6.2831853f * cutoffHz / sampleRate_);
    bassStateL_ = 0.0f;
    bassStateR_ = 0.0f;

    // Freeverb-inspired prime delay lengths for lush, metallic-free stereo hall
    constexpr std::array<size_t, 4> kCombSizesL = {1116, 1188, 1277, 1356};
    constexpr std::array<size_t, 4> kCombSizesR = {1139, 1211, 1300, 1379};
    constexpr std::array<size_t, 2> kAllPassSizesL = {556, 441};
    constexpr std::array<size_t, 2> kAllPassSizesR = {579, 464};

    for (size_t i = 0; i < 4; ++i) {
        combsL_[i].init(static_cast<size_t>(kCombSizesL[i] * scale), 0.78f, 0.28f);
        combsR_[i].init(static_cast<size_t>(kCombSizesR[i] * scale), 0.78f, 0.28f);
    }
    for (size_t i = 0; i < 2; ++i) {
        allPassL_[i].init(static_cast<size_t>(kAllPassSizesL[i] * scale));
        allPassR_[i].init(static_cast<size_t>(kAllPassSizesR[i] * scale));
    }
}

void DspEffects::setBass(float normalized) {
    bassAmount_ = std::clamp(normalized, 0.0f, 1.0f);
}

void DspEffects::setReverb(float normalized) {
    reverbWet_ = std::clamp(normalized, 0.0f, 1.0f);
}

void DspEffects::setVolume(float normalized) {
    targetVolume_ = std::clamp(normalized, 0.0f, 1.0f);
}

void DspEffects::process(float& left, float& right) {
    // 1. Musical Low-Shelf Bass EQ (-0.35 cut at 0.0, neutral at 0.5, +1.15 boost at 1.0)
    bassStateL_ += bassLpAlpha_ * (left - bassStateL_);
    bassStateR_ += bassLpAlpha_ * (right - bassStateR_);
    float bassGain = (bassAmount_ - 0.5f) * 1.5f;
    float eqL = left + bassStateL_ * bassGain;
    float eqR = right + bassStateR_ * bassGain;

    // 2. Stereo Reverb Tank
    float wetL = 0.0f;
    float wetR = 0.0f;
    if (reverbWet_ > 0.005f) {
        float monoIn = (eqL + eqR) * 0.14f;
        for (size_t i = 0; i < 4; ++i) {
            wetL += combsL_[i].process(monoIn);
            wetR += combsR_[i].process(monoIn);
        }
        for (size_t i = 0; i < 2; ++i) {
            wetL = allPassL_[i].process(wetL);
            wetR = allPassR_[i].process(wetR);
        }
    }

    float mix = reverbWet_ * 0.55f;
    float outL = eqL * (1.0f - mix * 0.35f) + wetL * mix;
    float outR = eqR * (1.0f - mix * 0.35f) + wetR * mix;

    // 3. Click-free volume smoothing + soft saturation limiter
    smoothedVolume_ += 0.002f * (targetVolume_ - smoothedVolume_);
    float volCurve = smoothedVolume_ * smoothedVolume_ * 1.45f;

    left = std::tanh(outL * volCurve);
    right = std::tanh(outR * volCurve);
}

} // namespace surdoplay
