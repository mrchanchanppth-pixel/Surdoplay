#include "DspEffects.h"

#include <algorithm>
#include <cmath>

namespace surdoplay {

void DspEffects::prepare(float sampleRate) {
    sampleRate_ = sampleRate > 8000.0f ? sampleRate : 48000.0f;
    const float scale = sampleRate_ / 44100.0f;

    shelfL_ = {};
    shelfR_ = {};
    appliedBass_ = -1.0f;
    updateBassBiquad(targetBass_);

    // Freeverb-inspired mutually prime stereo delay lines for smooth hall acoustics
    constexpr std::array<size_t, 4> kCombSizesL = {1116, 1188, 1277, 1356};
    constexpr std::array<size_t, 4> kCombSizesR = {1139, 1211, 1300, 1379};
    constexpr std::array<size_t, 2> kAllPassSizesL = {556, 441};
    constexpr std::array<size_t, 2> kAllPassSizesR = {579, 464};

    for (size_t i = 0; i < 4; ++i) {
        combsL_[i].init(static_cast<size_t>(kCombSizesL[i] * scale), 0.26f);
        combsR_[i].init(static_cast<size_t>(kCombSizesR[i] * scale), 0.26f);
    }
    for (size_t i = 0; i < 2; ++i) {
        allPassL_[i].init(static_cast<size_t>(kAllPassSizesL[i] * scale));
        allPassR_[i].init(static_cast<size_t>(kAllPassSizesR[i] * scale));
    }
}

void DspEffects::updateBassBiquad(float normalizedBass) {
    // -10 dB cut at 0.0, flat 0 dB at 0.5, +10 dB rich warm low-shelf boost at 1.0
    const float gainDb = (std::clamp(normalizedBass, 0.0f, 1.0f) - 0.5f) * 20.0f;
    const float A = std::pow(10.0f, gainDb / 40.0f);
    const float f0 = 210.0f;
    const float w0 = 6.283185307179586f * f0 / sampleRate_;
    const float cosW0 = std::cos(w0);
    const float sinW0 = std::sin(w0);
    const float alpha = sinW0 * 0.70710678f; // Butterworth shelf slope S = 1.0
    const float twoSqrtAAlpha = 2.0f * std::sqrt(A) * alpha;

    const float a0 = (A + 1.0f) + (A - 1.0f) * cosW0 + twoSqrtAAlpha;
    const float invA0 = 1.0f / (a0 > 1e-6f ? a0 : 1.0f);

    b0_ = A * ((A + 1.0f) - (A - 1.0f) * cosW0 + twoSqrtAAlpha) * invA0;
    b1_ = 2.0f * A * ((A - 1.0f) - (A + 1.0f) * cosW0) * invA0;
    b2_ = A * ((A + 1.0f) - (A - 1.0f) * cosW0 - twoSqrtAAlpha) * invA0;
    a1_ = -2.0f * ((A - 1.0f) + (A + 1.0f) * cosW0) * invA0;
    a2_ = ((A + 1.0f) + (A - 1.0f) * cosW0 - twoSqrtAAlpha) * invA0;
    appliedBass_ = normalizedBass;
}

void DspEffects::setBass(float normalized) {
    targetBass_ = std::clamp(normalized, 0.0f, 1.0f);
}

void DspEffects::setReverb(float normalized) {
    targetReverb_ = std::clamp(normalized, 0.0f, 1.0f);
}

void DspEffects::setVolume(float normalized) {
    targetVolume_ = std::clamp(normalized, 0.0f, 1.0f);
}

void DspEffects::process(float& left, float& right) {
    // Update Bass Biquad smoothly when slider changes
    if (std::fabs(targetBass_ - appliedBass_) > 0.002f) {
        float nextBass = appliedBass_ < 0.0f
            ? targetBass_
            : appliedBass_ + 0.08f * (targetBass_ - appliedBass_);
        updateBassBiquad(nextBass);
    }

    // 1. 2nd-Order Low-Shelf Bass EQ (Direct Form I for clean coefficient modulation)
    float eqL = b0_ * left + b1_ * shelfL_.x1 + b2_ * shelfL_.x2 - a1_ * shelfL_.y1 - a2_ * shelfL_.y2;
    shelfL_.x2 = shelfL_.x1;
    shelfL_.x1 = left;
    shelfL_.y2 = shelfL_.y1;
    shelfL_.y1 = eqL;

    float eqR = b0_ * right + b1_ * shelfR_.x1 + b2_ * shelfR_.x2 - a1_ * shelfR_.y1 - a2_ * shelfR_.y2;
    shelfR_.x2 = shelfR_.x1;
    shelfR_.x1 = right;
    shelfR_.y2 = shelfR_.y1;
    shelfR_.y1 = eqR;

    // 2. Variable-Decay Stereo Hall Reverb (scales both room size & wet mix)
    smoothedReverb_ += 0.0015f * (targetReverb_ - smoothedReverb_);
    float wetL = 0.0f;
    float wetR = 0.0f;
    if (smoothedReverb_ > 0.004f) {
        float feedback = 0.56f + smoothedReverb_ * 0.33f; // 0.56 (room) .. 0.89 (concert hall)
        float monoIn = (eqL + eqR) * 0.16f;
        for (size_t i = 0; i < 4; ++i) {
            wetL += combsL_[i].process(monoIn, feedback);
            wetR += combsR_[i].process(monoIn, feedback);
        }
        for (size_t i = 0; i < 2; ++i) {
            wetL = allPassL_[i].process(wetL);
            wetR = allPassR_[i].process(wetR);
        }
    }

    float wetMix = smoothedReverb_ * 0.72f;
    float dryMix = 1.0f - wetMix * 0.30f;
    float outL = eqL * dryMix + wetL * wetMix;
    float outR = eqR * dryMix + wetR * wetMix;

    // 3. Click-free Master Volume ramp + soft saturation limiter
    smoothedVolume_ += 0.002f * (targetVolume_ - smoothedVolume_);
    if (smoothedVolume_ < 0.0005f) {
        left = 0.0f;
        right = 0.0f;
        return;
    }
    float volCurve = smoothedVolume_ * smoothedVolume_ * 1.55f;
    left = std::tanh(outL * volCurve);
    right = std::tanh(outR * volCurve);
}

} // namespace surdoplay
