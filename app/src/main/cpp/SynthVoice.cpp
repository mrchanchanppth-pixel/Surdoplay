#include "SynthVoice.h"

#include <algorithm>
#include <cmath>

namespace surdoplay {

namespace {
constexpr float kTwoPi = 6.28318530717958647692f;
}

void SynthVoice::noteOn(int32_t midiNote, float velocity, InstrumentType instrument, float sampleRate) {
    midiNote_ = midiNote;
    instrument_ = instrument;
    sampleRate_ = sampleRate > 8000.0f ? sampleRate : 48000.0f;
    velocity_ = std::clamp(velocity, 0.1f, 1.0f);

    float semitonesFromA4 = static_cast<float>(midiNote - 69);
    if (instrument_ == InstrumentType::STAGE_BASS && midiNote >= 48) {
        // Shift Stage Bass down one octave in mid/upper register for rich foundation
        semitonesFromA4 -= 12.0f;
    }
    baseFreq_ = 440.0f * std::pow(2.0f, semitonesFromA4 / 12.0f);

    // Subtle acoustic stereo pan from low (slightly left) to high (slightly right)
    float panNorm = std::clamp((static_cast<float>(midiNote) - 60.0f) / 36.0f, -0.55f, 0.55f);
    float angle = (panNorm + 1.0f) * 0.25f * 3.14159265f;
    panLeft_ = std::cos(angle);
    panRight_ = std::sin(angle);

    phase1_ = 0.0f;
    phase2_ = 0.0f;
    phase3_ = 0.0f;
    phase4_ = 0.0f;
    tremoloPhase_ = 0.0f;
    ageSamples_ = 0;
    noiseSeed_ = static_cast<uint32_t>(midiNote * 7919 + 1337);

    active_ = true;
    releasing_ = false;
    env_ = 0.0f;
    brightness_ = 1.0f;

    // Higher piano strings decay faster than bass strings
    float pitchDecayScale = std::clamp(std::pow(2.0f, (static_cast<float>(midiNote) - 60.0f) / 28.0f), 0.45f, 2.8f);

    switch (instrument_) {
        case InstrumentType::GRAND_PIANO: {
            attackRate_ = 1.0f / (0.0034f * sampleRate_);
            // Expressive warm sustain & smooth acoustic damper release tail (longer on bass strings)
            float decayTimeSec = 3.4f / pitchDecayScale;
            decayCoeff_ = std::exp(-1.0f / (decayTimeSec * sampleRate_));
            brightDecayCoeff_ = std::exp(-1.0f / ((0.46f / pitchDecayScale) * sampleRate_));
            float releaseTimeSec = (midiNote < 60) ? 0.42f : 0.30f;
            releaseCoeff_ = std::exp(-1.0f / (releaseTimeSec * sampleRate_));
            hammerEnv_ = 0.24f * velocity_;
            hammerDecayCoeff_ = std::exp(-1.0f / (0.0045f * sampleRate_));
            break;
        }
        case InstrumentType::ELECTRIC_PIANO: {
            attackRate_ = 1.0f / (0.0045f * sampleRate_);
            float decayTimeSec = 3.5f / std::sqrt(pitchDecayScale);
            decayCoeff_ = std::exp(-1.0f / (decayTimeSec * sampleRate_));
            brightDecayCoeff_ = std::exp(-1.0f / (0.28f * sampleRate_));
            float releaseTimeSec = (midiNote < 60) ? 0.36f : 0.28f;
            releaseCoeff_ = std::exp(-1.0f / (releaseTimeSec * sampleRate_));
            hammerEnv_ = 0.14f * velocity_;
            hammerDecayCoeff_ = std::exp(-1.0f / (0.003f * sampleRate_));
            break;
        }
        case InstrumentType::STAGE_BASS: {
            attackRate_ = 1.0f / (0.0035f * sampleRate_);
            decayCoeff_ = std::exp(-1.0f / (2.15f * sampleRate_));
            brightDecayCoeff_ = std::exp(-1.0f / (0.22f * sampleRate_));
            releaseCoeff_ = std::exp(-1.0f / (0.18f * sampleRate_));
            hammerEnv_ = 0.20f * velocity_;
            hammerDecayCoeff_ = std::exp(-1.0f / (0.005f * sampleRate_));
            break;
        }
    }
}

void SynthVoice::noteOff() {
    if (active_) {
        releasing_ = true;
    }
}

float SynthVoice::nextNoise() {
    noiseSeed_ = noiseSeed_ * 1664525u + 1013904223u;
    return (static_cast<float>(noiseSeed_ >> 8) / 8388608.0f) - 1.0f;
}

void SynthVoice::render(float& outLeft, float& outRight) {
    if (!active_) return;

    ageSamples_++;

    // Amplitude envelope
    if (!releasing_) {
        if (env_ < 1.0f && ageSamples_ < static_cast<uint64_t>(0.02f * sampleRate_)) {
            env_ = std::min(1.0f, env_ + attackRate_);
        } else {
            env_ *= decayCoeff_;
        }
    } else {
        env_ *= releaseCoeff_;
    }

    if (env_ < 0.0004f && ageSamples_ > 64) {
        active_ = false;
        return;
    }

    brightness_ *= brightDecayCoeff_;
    hammerEnv_ *= hammerDecayCoeff_;

    const float invSr = 1.0f / sampleRate_;
    const float inc1 = kTwoPi * baseFreq_ * invSr;
    float sample = 0.0f;

    switch (instrument_) {
        case InstrumentType::GRAND_PIANO: {
            // Subtle string inharmonicity (detuned overtones give authentic piano shimmer)
            phase1_ += inc1;
            phase2_ += inc1 * 2.0012f;
            phase3_ += inc1 * 3.0038f;
            phase4_ += inc1 * 4.0092f;

            float s1 = std::sin(phase1_);
            float s2 = std::sin(phase2_) * (0.44f * (0.35f + 0.65f * brightness_));
            float s3 = std::sin(phase3_) * (0.20f * brightness_);
            float s4 = std::sin(phase4_) * (0.10f * brightness_ * brightness_);
            // Felt hammer knock (band-limited via soft sine modulation)
            float hammer = nextNoise() * hammerEnv_ * 0.14f;

            sample = (s1 + s2 + s3 + s4) * 0.56f + hammer;
            break;
        }
        case InstrumentType::ELECTRIC_PIANO: {
            // Warm Rhodes-style fundamental + metallic bell tine + subtle stereo tremolo
            phase1_ += inc1;
            phase2_ += inc1 * 2.0f;
            phase3_ += inc1 * 7.0f; // Bell tine overtone
            tremoloPhase_ += kTwoPi * 4.2f * invSr;

            float fmMod = std::sin(phase3_) * (0.55f * brightness_);
            float body = std::sin(phase1_ + fmMod * 0.35f);
            float warm = std::sin(phase2_) * 0.24f * (0.3f + 0.7f * brightness_);
            float tine = std::sin(phase3_) * 0.14f * brightness_ * brightness_;
            float trem = 0.92f + 0.08f * std::sin(tremoloPhase_);

            sample = (body + warm + tine) * 0.62f * trem;
            break;
        }
        case InstrumentType::STAGE_BASS: {
            // Punchy electric stage bass with warm sub fundamental & fingered pluck
            phase1_ += inc1;
            phase2_ += inc1 * 2.0f;
            phase3_ += inc1 * 3.0f;

            float sub = std::sin(phase1_);
            float harmonic2 = std::sin(phase2_) * (0.48f * (0.4f + 0.6f * brightness_));
            float harmonic3 = std::sin(phase3_) * (0.22f * brightness_);
            float pluck = nextNoise() * hammerEnv_ * 0.08f;

            sample = std::tanh((sub + harmonic2 + harmonic3) * 0.85f) * 0.72f + pluck;
            break;
        }
    }

    // Wrap phases to keep floating-point precision crisp over long sustains
    if (phase1_ > kTwoPi) phase1_ -= kTwoPi;
    if (phase2_ > kTwoPi) phase2_ -= kTwoPi;
    if (phase3_ > kTwoPi) phase3_ -= kTwoPi;
    if (phase4_ > kTwoPi) phase4_ -= kTwoPi;
    if (tremoloPhase_ > kTwoPi) tremoloPhase_ -= kTwoPi;

    float finalGain = env_ * velocity_ * 0.38f;
    outLeft += sample * finalGain * panLeft_;
    outRight += sample * finalGain * panRight_;
}

} // namespace surdoplay
