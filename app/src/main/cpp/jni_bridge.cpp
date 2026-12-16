#include <jni.h>
#include <mutex>
#include <vector>

#include "AudioScannerDsp.h"
#include "OboeAudioEngine.h"

namespace {
std::mutex gLifecycleMutex;
surdoplay::OboeAudioEngine gEngine;
} // namespace

extern "C" {

// --- Real-Time Oboe Synthesizer Bridge ---

JNIEXPORT jboolean JNICALL
Java_com_surdoplay_app_audio_OboeAudioEngineBridge_nativeStart(JNIEnv*, jobject) {
    std::lock_guard<std::mutex> lock(gLifecycleMutex);
    return gEngine.start() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_surdoplay_app_audio_OboeAudioEngineBridge_nativeStop(JNIEnv*, jobject) {
    std::lock_guard<std::mutex> lock(gLifecycleMutex);
    gEngine.stop();
}

JNIEXPORT void JNICALL
Java_com_surdoplay_app_audio_OboeAudioEngineBridge_nativeNoteOn(JNIEnv*, jobject, jint midiNote, jfloat velocity) {
    gEngine.noteOn(midiNote, velocity);
}

JNIEXPORT void JNICALL
Java_com_surdoplay_app_audio_OboeAudioEngineBridge_nativeNoteOff(JNIEnv*, jobject, jint midiNote) {
    gEngine.noteOff(midiNote);
}

JNIEXPORT void JNICALL
Java_com_surdoplay_app_audio_OboeAudioEngineBridge_nativeAllNotesOff(JNIEnv*, jobject) {
    gEngine.allNotesOff();
}

JNIEXPORT void JNICALL
Java_com_surdoplay_app_audio_OboeAudioEngineBridge_nativeSetInstrument(JNIEnv*, jobject, jint instrumentId) {
    gEngine.setInstrument(instrumentId);
}

JNIEXPORT void JNICALL
Java_com_surdoplay_app_audio_OboeAudioEngineBridge_nativeSetRhythmStyle(JNIEnv*, jobject, jint rhythmStyleId) {
    gEngine.setRhythmStyle(rhythmStyleId);
}

JNIEXPORT void JNICALL
Java_com_surdoplay_app_audio_OboeAudioEngineBridge_nativeSetBpm(JNIEnv*, jobject, jint bpm) {
    gEngine.setBpm(bpm);
}

JNIEXPORT void JNICALL
Java_com_surdoplay_app_audio_OboeAudioEngineBridge_nativeSetBass(JNIEnv*, jobject, jfloat bass) {
    gEngine.setBass(bass);
}

JNIEXPORT void JNICALL
Java_com_surdoplay_app_audio_OboeAudioEngineBridge_nativeSetReverb(JNIEnv*, jobject, jfloat reverb) {
    gEngine.setReverb(reverb);
}

JNIEXPORT void JNICALL
Java_com_surdoplay_app_audio_OboeAudioEngineBridge_nativeSetVolume(JNIEnv*, jobject, jfloat volume) {
    gEngine.setVolume(volume);
}

// --- Hybrid Audio Scanner DSP Bridge (Step A & Step C) ---

JNIEXPORT void JNICALL
Java_com_surdoplay_app_scanner_ScannerNativeBridge_nativePreprocessAudio(
    JNIEnv* env,
    jobject,
    jfloatArray samplesArray,
    jfloat sampleRate
) {
    if (!samplesArray) return;
    jsize length = env->GetArrayLength(samplesArray);
    if (length <= 0) return;

    jfloat* data = env->GetFloatArrayElements(samplesArray, nullptr);
    if (!data) return;

    surdoplay::AudioScannerDsp::preprocessAudio(data, static_cast<int32_t>(length), sampleRate);
    env->ReleaseFloatArrayElements(samplesArray, data, 0);
}

JNIEXPORT jfloatArray JNICALL
Java_com_surdoplay_app_scanner_ScannerNativeBridge_nativePostprocessActivations(
    JNIEnv* env,
    jobject,
    jfloatArray onsetsArray,
    jfloatArray framesArray,
    jint numFrames,
    jfloat frameDurationMs
) {
    if (!onsetsArray || !framesArray || numFrames <= 0) {
        return env->NewFloatArray(0);
    }

    jfloat* onsets = env->GetFloatArrayElements(onsetsArray, nullptr);
    jfloat* frames = env->GetFloatArrayElements(framesArray, nullptr);
    if (!onsets || !frames) {
        if (onsets) env->ReleaseFloatArrayElements(onsetsArray, onsets, JNI_ABORT);
        if (frames) env->ReleaseFloatArrayElements(framesArray, frames, JNI_ABORT);
        return env->NewFloatArray(0);
    }

    auto res = surdoplay::AudioScannerDsp::postprocessActivations(
        onsets,
        frames,
        static_cast<int32_t>(numFrames),
        frameDurationMs
    );

    env->ReleaseFloatArrayElements(onsetsArray, onsets, JNI_ABORT);
    env->ReleaseFloatArrayElements(framesArray, frames, JNI_ABORT);

    // Pack flat array: [bpm, keyRoot, keyIsMinor, noteCount, chordCount, notes(4x), chords(4x)]
    const jsize outSize = static_cast<jsize>(5 + res.notes.size() * 4 + res.chords.size() * 4);
    std::vector<float> packed;
    packed.reserve(static_cast<size_t>(outSize));

    packed.push_back(static_cast<float>(res.bpm));
    packed.push_back(static_cast<float>(res.keyRoot));
    packed.push_back(static_cast<float>(res.keyIsMinor));
    packed.push_back(static_cast<float>(res.notes.size()));
    packed.push_back(static_cast<float>(res.chords.size()));

    for (const auto& n : res.notes) {
        packed.push_back(static_cast<float>(n.midi));
        packed.push_back(n.startTimeMs);
        packed.push_back(n.durationMs);
        packed.push_back(n.confidence);
    }
    for (const auto& c : res.chords) {
        packed.push_back(c.startTimeMs);
        packed.push_back(c.endTimeMs);
        packed.push_back(static_cast<float>(c.root));
        packed.push_back(static_cast<float>(c.quality));
    }

    jfloatArray out = env->NewFloatArray(outSize);
    if (out && outSize > 0) {
        env->SetFloatArrayRegion(out, 0, outSize, packed.data());
    }
    return out;
}

} // extern "C"
