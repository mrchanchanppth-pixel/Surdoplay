#pragma once

#include <array>
#include <vector>

namespace surdoplay {

class DspEffects {
public:
    void prepare(float sampleRate);
    void setBass(float normalized);   // 0.0 .. 1.0 (0.5 = neutral)
    void setReverb(float normalized); // 0.0 .. 1.0
    void setVolume(float normalized); // 0.0 .. 1.0

    void process(float& left, float& right);

private:
    struct CombFilter {
        std::vector<float> buffer;
        size_t idx = 0;
        float filterStore = 0.0f;
        float feedback = 0.78f;
        float damp = 0.25f;

        void init(size_t size, float fb, float d) {
            buffer.assign(size > 16 ? size : 16, 0.0f);
            idx = 0;
            filterStore = 0.0f;
            feedback = fb;
            damp = d;
        }

        float process(float input) {
            float output = buffer[idx];
            filterStore = output * (1.0f - damp) + filterStore * damp;
            buffer[idx] = input + filterStore * feedback;
            if (++idx >= buffer.size()) idx = 0;
            return output;
        }
    };

    struct AllPassFilter {
        std::vector<float> buffer;
        size_t idx = 0;
        float feedback = 0.5f;

        void init(size_t size) {
            buffer.assign(size > 8 ? size : 8, 0.0f);
            idx = 0;
        }

        float process(float input) {
            float bufOut = buffer[idx];
            float output = -input + bufOut;
            buffer[idx] = input + bufOut * feedback;
            if (++idx >= buffer.size()) idx = 0;
            return output;
        }
    };

    float sampleRate_ = 48000.0f;
    float bassAmount_ = 0.65f;
    float reverbWet_ = 0.35f;
    float targetVolume_ = 0.80f;
    float smoothedVolume_ = 0.80f;

    // One-pole low-pass extractor for zero-artifact musical bass shelf boost/cut
    float bassLpAlpha_ = 0.02f;
    float bassStateL_ = 0.0f;
    float bassStateR_ = 0.0f;

    // Stereo Schroeder Reverb (4 parallel combs + 2 series all-pass per channel)
    std::array<CombFilter, 4> combsL_;
    std::array<CombFilter, 4> combsR_;
    std::array<AllPassFilter, 2> allPassL_;
    std::array<AllPassFilter, 2> allPassR_;
};

} // namespace surdoplay
