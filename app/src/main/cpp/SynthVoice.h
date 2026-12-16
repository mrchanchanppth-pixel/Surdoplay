#pragma once

#include <cstdint>

namespace surdoplay {

enum class InstrumentType : int32_t {
    GRAND_PIANO = 0,
    ELECTRIC_PIANO = 1,
    STAGE_BASS = 2
};

class SynthVoice {
public:
    void noteOn(int32_t midiNote, float velocity, InstrumentType instrument, float sampleRate);
    void noteOff();
    void render(float& outLeft, float& outRight);

    bool isActive() const { return active_; }
    bool isReleasing() const { return releasing_; }
    int32_t getMidiNote() const { return midiNote_; }
    uint64_t getAge() const { return ageSamples_; }

private:
    bool active_ = false;
    bool releasing_ = false;
    int32_t midiNote_ = -1;
    InstrumentType instrument_ = InstrumentType::GRAND_PIANO;

    float sampleRate_ = 48000.0f;
    float baseFreq_ = 440.0f;
    float velocity_ = 1.0f;
    float panLeft_ = 0.707f;
    float panRight_ = 0.707f;

    // Oscillator phases
    float phase1_ = 0.0f;
    float phase2_ = 0.0f;
    float phase3_ = 0.0f;
    float phase4_ = 0.0f;
    float tremoloPhase_ = 0.0f;

    // Envelope state
    float env_ = 0.0f;
    float attackRate_ = 0.0f;
    float decayCoeff_ = 0.9999f;
    float releaseCoeff_ = 0.998f;
    float brightness_ = 1.0f;
    float brightDecayCoeff_ = 0.9995f;
    float hammerEnv_ = 0.0f;
    float hammerDecayCoeff_ = 0.96f;

    // Simple PRNG for felt hammer transient
    uint32_t noiseSeed_ = 22222u;
    uint64_t ageSamples_ = 0;

    float nextNoise();
};

} // namespace surdoplay
