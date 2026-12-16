#pragma once

#include <array>
#include <atomic>
#include <cstdint>
#include <memory>
#include <oboe/Oboe.h>

#include "DspEffects.h"
#include "RhythmSequencer.h"
#include "SynthVoice.h"

namespace surdoplay {

class OboeAudioEngine : public oboe::AudioStreamDataCallback,
                        public oboe::AudioStreamErrorCallback {
public:
    OboeAudioEngine();
    ~OboeAudioEngine() override;

    bool start();
    void stop();

    void noteOn(int32_t midiNote, float velocity);
    void noteOff(int32_t midiNote);
    void allNotesOff();

    void setInstrument(int32_t instrumentId);
    void setRhythmStyle(int32_t rhythmStyleId);
    void setBpm(int32_t bpm);
    void setBass(float bass);
    void setReverb(float reverb);
    void setVolume(float volume);

    oboe::DataCallbackResult onAudioReady(
        oboe::AudioStream* audioStream,
        void* audioData,
        int32_t numFrames
    ) override;

    void onErrorAfterClose(oboe::AudioStream* audioStream, oboe::Result error) override;

private:
    static constexpr size_t kMaxVoices = 32;
    static constexpr size_t kCommandQueueCapacity = 256;

    enum class CommandType : uint8_t {
        NOTE_ON = 0,
        NOTE_OFF = 1,
        ALL_NOTES_OFF = 2
    };

    struct AudioCommand {
        CommandType type = CommandType::ALL_NOTES_OFF;
        int32_t midiNote = 0;
        float velocity = 1.0f;
    };

    std::shared_ptr<oboe::AudioStream> stream_;
    float sampleRate_ = 48000.0f;

    std::array<SynthVoice, kMaxVoices> voices_;
    RhythmSequencer rhythm_;
    DspEffects dsp_;

    // Lock-free command ring buffer (UI thread produces, Oboe audio callback consumes)
    std::array<AudioCommand, kCommandQueueCapacity> commandQueue_;
    std::atomic<uint32_t> writeIdx_{0};
    std::atomic<uint32_t> readIdx_{0};

    // Real-time atomic parameters
    std::atomic<int32_t> instrumentId_{0};
    std::atomic<int32_t> rhythmStyleId_{0};
    std::atomic<int32_t> bpm_{85};
    std::atomic<float> bass_{0.65f};
    std::atomic<float> reverb_{0.35f};
    std::atomic<float> volume_{0.80f};

    void enqueueCommand(const AudioCommand& cmd);
    void processCommands();
    SynthVoice* allocateVoice(int32_t midiNote);
};

} // namespace surdoplay
