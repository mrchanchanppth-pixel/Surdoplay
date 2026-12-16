cmake_minimum_required(VERSION 3.22.1)
project(surdoplay_audio LANGUAGES CXX)

find_package(oboe REQUIRED CONFIG)

add_library(surdoplay_audio SHARED
    SynthVoice.cpp
    RhythmSequencer.cpp
    DspEffects.cpp
    OboeAudioEngine.cpp
    jni_bridge.cpp
)

target_compile_features(surdoplay_audio PRIVATE cxx_std_17)

target_link_libraries(surdoplay_audio
    PRIVATE
    oboe::oboe
    log
    android
)
