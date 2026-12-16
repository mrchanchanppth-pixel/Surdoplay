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
        float damp = 0.26f;

        void init(size_t size, float d) {
            buffer.assign(size > 16 ? size : 16, 0.0f);
            idx = 0;
            filterStore = 0.0f;
            damp = d;
        }

        float process(float input, float feedback) {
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

    struct BiquadState {
        float x1 = 0.0f, x2 = 0.0f;
        float y1 = 0.0f, y2 = 0.0f;
    };

    void updateBassBiquad(float normalizedBass);

    float sampleRate_ = 48000.0f;
    float targetBass_ = 0.62f;
    float appliedBass_ = -1.0f;
    float targetReverb_ = 0.45f;
    float smoothedReverb_ = 0.45f;
    float targetVolume_ = 0.78f;
    float smoothedVolume_ = 0.78f;

    // 2nd-order Butterworth Low-Shelf Biquad coefficients (210 Hz)
    float b0_ = 1.0f, b1_ = 0.0f, b2_ = 0.0f;
    float a1_ = 0.0f, a2_ = 0.0f;
    BiquadState shelfL_;
    BiquadState shelfR_;

    // Stereo Schroeder/Freeverb Hall Tank
    std::array<CombFilter, 4> combsL_;
    std::array<CombFilter, 4> combsR_;
    std::array<AllPassFilter, 2> allPassL_;
    std::array<AllPassFilter, 2> allPassR_;
};

} // namespace surdoplay
