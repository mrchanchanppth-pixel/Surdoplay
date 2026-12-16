#include "OboeAudioEngine.h"

#include <android/log.h>
#include <algorithm>

#define LOG_TAG "SurdoplayAudio"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace surdoplay {

OboeAudioEngine::OboeAudioEngine() = default;

OboeAudioEngine::~OboeAudioEngine() {
    stop();
}

bool OboeAudioEngine::start() {
    stop();

    oboe::AudioStreamBuilder builder;
    builder.setDirection(oboe::Direction::Output)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        ->setSharingMode(oboe::SharingMode::Exclusive)
        ->setFormat(oboe::AudioFormat::Float)
        ->setChannelCount(oboe::ChannelCount::Stereo)
        ->setUsage(oboe::Usage::Game)
        ->setContentType(oboe::ContentType::Music)
        ->setDataCallback(this)
        ->setErrorCallback(this);

    oboe::Result result = builder.openStream(stream_);
    if (result != oboe::Result::OK) {
        LOGI("Exclusive stream unavailable (%s), falling back to Shared low-latency", oboe::convertToText(result));
        builder.setSharingMode(oboe::SharingMode::Shared);
        result = builder.openStream(stream_);
        if (result != oboe::Result::OK) {
            LOGE("Failed to open Oboe stream: %s", oboe::convertToText(result));
            return false;
        }
    }

    sampleRate_ = static_cast<float>(stream_->getSampleRate());
    if (sampleRate_ < 8000.0f) sampleRate_ = 48000.0f;

    // Set optimal low-latency burst size (2x framesPerBurst)
    int32_t framesPerBurst = stream_->getFramesPerBurst();
    if (framesPerBurst > 0) {
        stream_->setBufferSizeInFrames(framesPerBurst * 2);
    }

    rhythm_.setSampleRate(sampleRate_);
    dsp_.prepare(sampleRate_);

    result = stream_->requestStart();
    if (result != oboe::Result::OK) {
        LOGE("Failed to start Oboe stream: %s", oboe::convertToText(result));
        stream_->close();
        stream_.reset();
        return false;
    }

    LOGI("Oboe stream started: SR=%.0f Hz, burst=%d, api=%d",
         sampleRate_, framesPerBurst, static_cast<int>(stream_->getAudioApi()));
    return true;
}

void OboeAudioEngine::stop() {
    if (stream_) {
        stream_->stop();
        stream_->close();
        stream_.reset();
    }
}

void OboeAudioEngine::enqueueCommand(const AudioCommand& cmd) {
    uint32_t currentWrite = writeIdx_.load(std::memory_order_relaxed);
    uint32_t nextWrite = (currentWrite + 1) % kCommandQueueCapacity;
    if (nextWrite == readIdx_.load(std::memory_order_acquire)) {
        // Queue full, drop oldest safeguard
        return;
    }
    commandQueue_[currentWrite] = cmd;
    writeIdx_.store(nextWrite, std::memory_order_release);
}

void OboeAudioEngine::noteOn(int32_t midiNote, float velocity) {
    enqueueCommand({CommandType::NOTE_ON, midiNote, velocity});
}

void OboeAudioEngine::noteOff(int32_t midiNote) {
    enqueueCommand({CommandType::NOTE_OFF, midiNote, 0.0f});
}

void OboeAudioEngine::allNotesOff() {
    enqueueCommand({CommandType::ALL_NOTES_OFF, 0, 0.0f});
}

void OboeAudioEngine::setInstrument(int32_t instrumentId) {
    instrumentId_.store(std::clamp(instrumentId, 0, 2), std::memory_order_relaxed);
}

void OboeAudioEngine::setRhythmStyle(int32_t rhythmStyleId) {
    rhythmStyleId_.store(std::clamp(rhythmStyleId, 0, 3), std::memory_order_relaxed);
}

void OboeAudioEngine::setBpm(int32_t bpm) {
    bpm_.store(std::clamp(bpm, 40, 200), std::memory_order_relaxed);
}

void OboeAudioEngine::setBass(float bass) {
    bass_.store(std::clamp(bass, 0.0f, 1.0f), std::memory_order_relaxed);
}

void OboeAudioEngine::setReverb(float reverb) {
    reverb_.store(std::clamp(reverb, 0.0f, 1.0f), std::memory_order_relaxed);
}

void OboeAudioEngine::setVolume(float volume) {
    volume_.store(std::clamp(volume, 0.0f, 1.0f), std::memory_order_relaxed);
}

SynthVoice* OboeAudioEngine::allocateVoice(int32_t midiNote) {
    // 1. Prefer an idle voice
    for (auto& voice : voices_) {
        if (!voice.isActive()) {
            return &voice;
        }
    }
    // 2. Steal oldest releasing voice (or same MIDI note)
    SynthVoice* candidate = nullptr;
    for (auto& voice : voices_) {
        if (voice.getMidiNote() == midiNote) {
            return &voice;
        }
        if (voice.isReleasing()) {
            if (!candidate || voice.getAge() > candidate->getAge()) {
                candidate = &voice;
            }
        }
    }
    if (candidate) return candidate;

    // 3. Fallback: steal oldest active voice
    SynthVoice* oldest = &voices_[0];
    for (auto& voice : voices_) {
        if (voice.getAge() > oldest->getAge()) {
            oldest = &voice;
        }
    }
    return oldest;
}

void OboeAudioEngine::processCommands() {
    uint32_t currentRead = readIdx_.load(std::memory_order_relaxed);
    uint32_t currentWrite = writeIdx_.load(std::memory_order_acquire);
    auto currentInstrument = static_cast<InstrumentType>(instrumentId_.load(std::memory_order_relaxed));

    while (currentRead != currentWrite) {
        const AudioCommand& cmd = commandQueue_[currentRead];
        switch (cmd.type) {
            case CommandType::NOTE_ON: {
                // Softly release any identical active note before re-striking
                for (auto& voice : voices_) {
                    if (voice.isActive() && !voice.isReleasing() && voice.getMidiNote() == cmd.midiNote) {
                        voice.noteOff();
                    }
                }
                SynthVoice* v = allocateVoice(cmd.midiNote);
                if (v) {
                    v->noteOn(cmd.midiNote, cmd.velocity, currentInstrument, sampleRate_);
                }
                break;
            }
            case CommandType::NOTE_OFF: {
                for (auto& voice : voices_) {
                    if (voice.isActive() && voice.getMidiNote() == cmd.midiNote) {
                        voice.noteOff();
                    }
                }
                break;
            }
            case CommandType::ALL_NOTES_OFF: {
                for (auto& voice : voices_) {
                    voice.noteOff();
                }
                break;
            }
        }
        currentRead = (currentRead + 1) % kCommandQueueCapacity;
    }
    readIdx_.store(currentRead, std::memory_order_release);
}

oboe::DataCallbackResult OboeAudioEngine::onAudioReady(
    oboe::AudioStream* /*audioStream*/,
    void* audioData,
    int32_t numFrames
) {
    auto* out = static_cast<float*>(audioData);

    processCommands();

    rhythm_.setStyle(static_cast<RhythmStyle>(rhythmStyleId_.load(std::memory_order_relaxed)));
    rhythm_.setBpm(bpm_.load(std::memory_order_relaxed));
    dsp_.setBass(bass_.load(std::memory_order_relaxed));
    dsp_.setReverb(reverb_.load(std::memory_order_relaxed));
    dsp_.setVolume(volume_.load(std::memory_order_relaxed));

    for (int32_t frame = 0; frame < numFrames; ++frame) {
        float left = 0.0f;
        float right = 0.0f;

        for (auto& voice : voices_) {
            if (voice.isActive()) {
                voice.render(left, right);
            }
        }

        rhythm_.render(left, right);
        dsp_.process(left, right);

        out[frame * 2] = left;
        out[frame * 2 + 1] = right;
    }

    return oboe::DataCallbackResult::Continue;
}

void OboeAudioEngine::onErrorAfterClose(oboe::AudioStream* /*audioStream*/, oboe::Result error) {
    if (error == oboe::Result::ErrorDisconnected) {
        LOGI("Audio device disconnected; restarting Oboe stream...");
        start();
    }
}

} // namespace surdoplay
