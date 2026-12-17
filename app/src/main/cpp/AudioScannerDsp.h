#pragma once

#include <cstdint>
#include <vector>

namespace surdoplay {

struct TranscribedNote {
    int32_t midi = 60;
    float startTimeMs = 0.0f;
    float durationMs = 0.0f;
    float confidence = 0.0f;
};

struct DetectedChordSegment {
    float startTimeMs = 0.0f;
    float endTimeMs = 0.0f;
    int32_t root = 0;    // 0=C .. 11=B
    int32_t quality = 0; // 0=Major, 1=Minor, 2=7th, 3=Maj7, 4=m7
};

struct ScanPostProcessResult {
    int32_t bpm = 100;
    int32_t keyRoot = 0;
    int32_t keyIsMinor = 0;
    std::vector<TranscribedNote> notes;
    std::vector<DetectedChordSegment> chords;
};

class AudioScannerDsp {
public:
    /**
     * Step A: Native C++ DSP Pre-Processing (Melodic Bandpass + Percussion Cleanup)
     * - Global DC-offset removal
     * - 2nd-order Butterworth HPF at ~80 Hz (attenuates kick sub-bass thumps)
     * - 2nd-order Butterworth LPF at ~2800 Hz (attenuates hi-hat/cymbal/noise hiss)
     * - Gentle fast/slow envelope transient suppressor for drum hits & echoes
     * - RMS + Peak normalization for consistent AI input level
     */
    static void preprocessAudio(float* samples, int32_t length, float sampleRate = 22050.0f);

    /**
     * Step C: Native C++ Math Post-Processing
     * - Raised-threshold polyphonic onset+frame decoding (filters faint reverb bleed & vibrato ghosts)
     * - Onset-energy autocorrelation BPM estimation
     * - Krumhansl-Schmuckler musical key/scale detection
     * - Beat-synchronous weighted chromagram + Major/Minor/7/Maj7/m7 chord templates + hysteresis smoothing
     */
    static ScanPostProcessResult postprocessActivations(
        const float* onsets,
        const float* frames,
        int32_t numFrames,
        float frameDurationMs
    );
};

} // namespace surdoplay
