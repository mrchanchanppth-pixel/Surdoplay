package com.surdoplay.app.audio

import com.surdoplay.app.data.model.InstrumentSound
import com.surdoplay.app.data.model.RhythmStyle

interface AudioEngine {
    fun start(): Boolean
    fun stop()
    fun noteOn(midiNote: Int, velocity: Float = 0.88f)
    fun noteOff(midiNote: Int)
    fun allNotesOff()
    fun setInstrument(instrument: InstrumentSound)
    fun setRhythmStyle(rhythmStyle: RhythmStyle)
    fun setBpm(bpm: Int)
    fun setBass(bass: Float)
    fun setReverb(reverb: Float)
    fun setVolume(volume: Float)
}
