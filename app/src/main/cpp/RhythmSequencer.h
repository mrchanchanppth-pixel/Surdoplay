#pragma once

#include <cstdint>

namespace surdoplay {

enum class RhythmStyle : int32_t {
    OFF = 0,
    SLOW_BALLAD = 1,
    POP = 2,
    ACOUSTIC = 3
};

class RhythmSequencer {
public:
    void setSampleRate(float sampleRate);
    void setStyle(RhythmStyle style);
    void setBpm(int32_t bpm);
    void render(float& outLeft, float& outRight);

private:
    float sampleRate_ = 48000.0f;
    RhythmStyle style_ = RhythmStyle::OFF;
    int32_t bpm_ = 85;

    double samplesPerStep_ = 7058.8;
    double stepCounter_ = 0.0;
    int32_t currentStep_ = 0; // 16 sixteenth-note steps per bar

    // Drum synth states
    float kickEnv_ = 0.0f;
    float kickPhase_ = 0.0f;
    float kickFreq_ = 140.0f;

    float snareEnv_ = 0.0f;
    float snarePhase_ = 0.0f;

    float hatEnv_ = 0.0f;
    float hatGain_ = 0.0f;

    float rimEnv_ = 0.0f;
    float rimPhase_ = 0.0f;

    uint32_t rng_ = 987654321u;

    void updateTiming();
    void triggerStep(int32_t step);
    float nextNoise();
};

} // namespace surdoplay
