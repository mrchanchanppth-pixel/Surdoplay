#include <jni.h>
#include <mutex>

#include "OboeAudioEngine.h"

namespace {
std::mutex gLifecycleMutex;
surdoplay::OboeAudioEngine gEngine;
} // namespace

extern "C" {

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

} // extern "C"
