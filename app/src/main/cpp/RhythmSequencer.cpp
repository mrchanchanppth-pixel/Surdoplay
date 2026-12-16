#include "RhythmSequencer.h"

#include <algorithm>
#include <cmath>

namespace surdoplay {

namespace {
constexpr float kTwoPi = 6.28318530717958647692f;
}

void RhythmSequencer::setSampleRate(float sampleRate) {
    sampleRate_ = sampleRate > 8000.0f ? sampleRate : 48000.0f;
    updateTiming();
}

void RhythmSequencer::setStyle(RhythmStyle style) {
    if (style_ != style) {
        style_ = style;
        stepCounter_ = 0.0;
        currentStep_ = 0;
        if (style_ != RhythmStyle::OFF) {
            triggerStep(0);
        }
    }
}

void RhythmSequencer::setBpm(int32_t bpm) {
    bpm_ = std::clamp(bpm, 40, 200);
    updateTiming();
}

void RhythmSequencer::updateTiming() {
    // 4 sixteenth-note steps per quarter-note beat
    samplesPerStep_ = (60.0 / static_cast<double>(bpm_)) * static_cast<double>(sampleRate_) * 0.25;
}

float RhythmSequencer::nextNoise() {
    rng_ = rng_ * 1664525u + 1013904223u;
    return (static_cast<float>(rng_ >> 8) / 8388608.0f) - 1.0f;
}

void RhythmSequencer::triggerStep(int32_t step) {
    switch (style_) {
        case RhythmStyle::OFF:
            break;

        case RhythmStyle::SLOW_BALLAD:
            // Warm gentle ballad: kick on 0, 10; soft rim/snare on 4, 12; delicate eighth hats
            if (step == 0 || step == 10) {
                kickEnv_ = 0.85f;
                kickFreq_ = 115.0f;
                kickPhase_ = 0.0f;
            }
            if (step == 4 || step == 12) {
                rimEnv_ = 0.55f;
                rimPhase_ = 0.0f;
                snareEnv_ = 0.22f;
            }
            if (step % 2 == 0) {
                hatEnv_ = 1.0f;
                hatGain_ = (step % 4 == 0) ? 0.14f : 0.08f;
            }
            break;

        case RhythmStyle::POP:
            // Modern crisp pop groove
            if (step == 0 || step == 6 || step == 8 || step == 14) {
                kickEnv_ = (step == 0 || step == 8) ? 1.0f : 0.7f;
                kickFreq_ = 145.0f;
                kickPhase_ = 0.0f;
            }
            if (step == 4 || step == 12) {
                snareEnv_ = 0.78f;
                snarePhase_ = 0.0f;
            }
            if (step % 2 == 0) {
                hatEnv_ = 1.0f;
                hatGain_ = (step % 4 == 0) ? 0.18f : 0.11f;
            }
            break;

        case RhythmStyle::ACOUSTIC:
            // Warm acoustic cajon + shaker feel
            if (step == 0 || step == 3 || step == 10) {
                kickEnv_ = (step == 0) ? 0.9f : 0.62f;
                kickFreq_ = 105.0f;
                kickPhase_ = 0.0f;
            }
            if (step == 4 || step == 12 || step == 15) {
                rimEnv_ = (step == 15) ? 0.35f : 0.72f;
                rimPhase_ = 0.0f;
            }
            hatEnv_ = 1.0f;
            hatGain_ = (step % 4 == 0) ? 0.14f : (step % 2 == 0 ? 0.09f : 0.05f);
            break;
    }
}

void RhythmSequencer::render(float& outLeft, float& outRight) {
    if (style_ == RhythmStyle::OFF) return;

    stepCounter_ += 1.0;
    if (stepCounter_ >= samplesPerStep_) {
        stepCounter_ -= samplesPerStep_;
        currentStep_ = (currentStep_ + 1) & 15;
        triggerStep(currentStep_);
    }

    const float invSr = 1.0f / sampleRate_;
    float left = 0.0f;
    float right = 0.0f;

    // Kick synthesis (exponential pitch drop + sine body)
    if (kickEnv_ > 0.001f) {
        kickPhase_ += kTwoPi * kickFreq_ * invSr;
        if (kickPhase_ > kTwoPi) kickPhase_ -= kTwoPi;
        float kSample = std::sin(kickPhase_) * kickEnv_ * 0.28f;
        left += kSample;
        right += kSample;
        kickFreq_ = 46.0f + (kickFreq_ - 46.0f) * 0.9965f;
        kickEnv_ *= 0.9992f;
    }

    // Snare synthesis (body tone + crisp noise)
    if (snareEnv_ > 0.001f) {
        snarePhase_ += kTwoPi * 195.0f * invSr;
        if (snarePhase_ > kTwoPi) snarePhase_ -= kTwoPi;
        float sBody = std::sin(snarePhase_) * 0.35f;
        float sNoise = nextNoise() * 0.65f;
        float sSample = (sBody + sNoise) * snareEnv_ * 0.22f;
        left += sSample * 0.95f;
        right += sSample * 1.05f;
        snareEnv_ *= 0.9983f;
    }

    // Rimshot / cajon slap
    if (rimEnv_ > 0.001f) {
        rimPhase_ += kTwoPi * 420.0f * invSr;
        if (rimPhase_ > kTwoPi) rimPhase_ -= kTwoPi;
        float rSample = (std::sin(rimPhase_) * 0.6f + nextNoise() * 0.4f) * rimEnv_ * 0.20f;
        left += rSample * 1.08f;
        right += rSample * 0.92f;
        rimEnv_ *= 0.9965f;
    }

    // Hi-hat / shaker
    if (hatEnv_ > 0.001f) {
        float hSample = nextNoise() * hatEnv_ * hatGain_ * 0.55f;
        left += hSample * 0.85f;
        right += hSample * 1.15f;
        hatEnv_ *= 0.9950f;
    }

    outLeft += left;
    outRight += right;
}

} // namespace surdoplay
