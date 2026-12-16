package com.surdoplay.app.audio

import android.util.Log
import com.surdoplay.app.data.model.InstrumentSound
import com.surdoplay.app.data.model.RhythmStyle

class OboeAudioEngineBridge : AudioEngine {

    private var libraryLoaded = false

    init {
        libraryLoaded = try {
            System.loadLibrary("surdoplay_audio")
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to load native surdoplay_audio library", t)
            false
        }
    }

    override fun start(): Boolean = if (libraryLoaded) nativeStart() else false

    override fun stop() {
        if (libraryLoaded) nativeStop()
    }

    override fun noteOn(midiNote: Int, velocity: Float) {
        if (libraryLoaded) nativeNoteOn(midiNote, velocity)
    }

    override fun noteOff(midiNote: Int) {
        if (libraryLoaded) nativeNoteOff(midiNote)
    }

    override fun allNotesOff() {
        if (libraryLoaded) nativeAllNotesOff()
    }

    override fun setInstrument(instrument: InstrumentSound) {
        if (libraryLoaded) nativeSetInstrument(instrument.nativeId)
    }

    override fun setRhythmStyle(rhythmStyle: RhythmStyle) {
        if (libraryLoaded) nativeSetRhythmStyle(rhythmStyle.nativeId)
    }

    override fun setBpm(bpm: Int) {
        if (libraryLoaded) nativeSetBpm(bpm.coerceIn(40, 200))
    }

    override fun setBass(bass: Float) {
        if (libraryLoaded) nativeSetBass(bass.coerceIn(0f, 1f))
    }

    override fun setReverb(reverb: Float) {
        if (libraryLoaded) nativeSetReverb(reverb.coerceIn(0f, 1f))
    }

    override fun setVolume(volume: Float) {
        if (libraryLoaded) nativeSetVolume(volume.coerceIn(0f, 1f))
    }

    private external fun nativeStart(): Boolean
    private external fun nativeStop()
    private external fun nativeNoteOn(midiNote: Int, velocity: Float)
    private external fun nativeNoteOff(midiNote: Int)
    private external fun nativeAllNotesOff()
    private external fun nativeSetInstrument(instrumentId: Int)
    private external fun nativeSetRhythmStyle(rhythmStyleId: Int)
    private external fun nativeSetBpm(bpm: Int)
    private external fun nativeSetBass(bass: Float)
    private external fun nativeSetReverb(reverb: Float)
    private external fun nativeSetVolume(volume: Float)

    companion object {
        private const val TAG = "OboeAudioEngineBridge"
    }
}
