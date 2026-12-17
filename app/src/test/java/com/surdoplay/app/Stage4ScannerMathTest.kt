package com.surdoplay.app

import com.surdoplay.app.scanner.MusicTheoryNaming
import com.surdoplay.app.scanner.ScannerMathKotlin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class Stage4ScannerMathTest {

    @Test
    fun bundledBasicPitchTfliteModelExistsWithValidHeader() {
        val modelFile = File("src/main/assets/nmp.tflite")
        assertTrue("Expected bundled Spotify Basic Pitch nmp.tflite", modelFile.exists())
        assertTrue("Expected ~204KB model file", modelFile.length() > 150_000L)
        val header = modelFile.readBytes().copyOfRange(4, 8).toString(Charsets.US_ASCII)
        assertEquals("TFL3", header)
    }

    @Test
    fun stepAPreprocessAttenuatesRumbleAndNormalizesQuietAudio() {
        val sr = 22050f
        val len = 22050
        // Quiet 440 Hz piano tone + heavy DC offset (0.4f)
        val samples = FloatArray(len) { i ->
            0.4f + 0.02f * sin(2.0 * PI * 440.0 * i / sr).toFloat()
        }

        ScannerMathKotlin.preprocessAudio(samples, sr)

        // DC offset removed in steady state (second half average near 0)
        val tailMean = samples.slice(len / 2 until len).average().toFloat()
        assertTrue("Expected HPF to strip DC offset, got $tailMean", abs(tailMean) < 0.02f)

        // Normalized peak safely below 1.0 and boosted significantly above 0.02
        val peak = samples.maxOf { abs(it) }
        val rms = sqrt(samples.slice(len / 2 until len).sumOf { (it * it).toDouble() } / (len / 2)).toFloat()
        assertTrue("Expected peak <= 0.98, got $peak", peak <= 0.985f)
        assertTrue("Expected RMS boost > 0.08, got $rms", rms > 0.08f)
    }

    @Test
    fun stepATightBandpassAttenuatesSubBassAndHiHatWhilePreservingMelody() {
        val sr = 22050f
        val len = 22050
        // Mix 440 Hz melody + 40 Hz sub-bass kick + 5500 Hz hi-hat hiss, measure Goertzel magnitudes before & after
        val samples = FloatArray(len) { i ->
            (0.25 * sin(2.0 * PI * 440.0 * i / sr) +
                0.25 * sin(2.0 * PI * 40.0 * i / sr) +
                0.25 * sin(2.0 * PI * 5500.0 * i / sr)).toFloat()
        }

        fun magAt(buf: FloatArray, freqHz: Double): Double {
            var re = 0.0
            var im = 0.0
            val start = buf.size / 2
            val n = buf.size - start
            for (i in start until buf.size) {
                val angle = 2.0 * PI * freqHz * i / sr
                re += buf[i] * kotlin.math.cos(angle)
                im += buf[i] * sin(angle)
            }
            return sqrt(re * re + im * im) / n
        }

        ScannerMathKotlin.preprocessAudio(samples, sr)
        val mag440 = magAt(samples, 440.0)
        val mag40 = magAt(samples, 40.0)
        val mag5500 = magAt(samples, 5500.0)

        assertTrue("Expected 40 Hz kick attenuated strongly vs 440 Hz (40=$mag40, 440=$mag440)", mag40 < mag440 * 0.40)
        assertTrue("Expected 5500 Hz hi-hat attenuated strongly vs 440 Hz (5500=$mag5500, 440=$mag440)", mag5500 < mag440 * 0.40)
    }

    @Test
    fun stepCRaisedThresholdsRejectFaintReverbBleed() {
        val frameMs = (256f * 1000f) / 22050f
        val numFrames = 200
        val pitches = 88
        val onsets = FloatArray(numFrames * pitches)
        val frames = FloatArray(numFrames * pitches)

        // Faint reverb bleed (onset 0.46 < 0.54, frame 0.30 < 0.36) -> must be rejected
        val bleedPitch = 72 - 21
        onsets[20 * pitches + bleedPitch] = 0.46f
        for (t in 20 until 45) frames[t * pitches + bleedPitch] = 0.30f

        // Clear sustained melodic note (onset 0.85, frame 0.80, ~350 ms) -> must be kept
        val clearPitch = 64 - 21
        onsets[60 * pitches + clearPitch] = 0.85f
        for (t in 60 until 92) frames[t * pitches + clearPitch] = 0.80f

        val result = ScannerMathKotlin.postprocessActivations(onsets, frames, numFrames, frameMs)
        assertTrue("Faint reverb bleed MIDI 72 must be filtered out", result.notes.none { it.midi == 72 })
        assertTrue("Clear melodic note MIDI 64 must be preserved", result.notes.any { it.midi == 64 })
    }

    @Test
    fun stepCPostprocessFiltersGhostsDetectsKeyBpmAndSmoothChords() {
        val frameMs = (256f * 1000f) / 22050f // ~11.61 ms
        val numFrames = 700 // ~8.1 seconds
        val pitches = 88
        val onsets = FloatArray(numFrames * pitches)
        val frames = FloatArray(numFrames * pitches)

        fun addNote(midi: Int, startFrame: Int, lengthFrames: Int, strength: Float = 0.85f) {
            val p = midi - 21
            if (p !in 0 until pitches) return
            onsets[startFrame * pitches + p] = strength
            for (t in startFrame until minOf(numFrames, startFrame + lengthFrames)) {
                frames[t * pitches + p] = strength
            }
        }

        // Inject 120 BPM beats (every 43 frames ≈ 500 ms) cycling C Major -> G Major -> Am -> F Major
        val beatFrames = 43
        val progression = listOf(
            listOf(48, 60, 64, 67), // C Major
            listOf(43, 55, 59, 62), // G Major
            listOf(45, 57, 60, 64), // A Minor
            listOf(41, 53, 57, 60)  // F Major
        )
        for (bar in 0 until 8) {
            val chordNotes = progression[bar % progression.size]
            val startF = 10 + bar * (beatFrames * 2)
            if (startF + beatFrames >= numFrames) break
            chordNotes.forEach { midi -> addNote(midi, startF, beatFrames * 2 - 4, 0.85f) }
            // Secondary rhythmic pulse on beat 2 so autocorrelation locks onto 120 BPM
            addNote(chordNotes.first(), startF + beatFrames, beatFrames - 4, 0.80f)
        }

        // Inject short 3-frame (~35 ms) ghost bleed artifact that MUST be filtered out (< 80 ms)
        addNote(95, 25, 3, 0.70f)

        val result = ScannerMathKotlin.postprocessActivations(onsets, frames, numFrames, frameMs)

        // Ghost note at MIDI 95 (< 80 ms) must be rejected
        assertTrue("Ghost note < 80ms should be filtered out", result.notes.none { it.midi == 95 })
        assertTrue("Expected real transcribed notes", result.notes.size >= 16)

        // Key should be C Major (or relative A Minor)
        assertTrue(
            "Expected C Major or A Minor, got ${result.keyName}",
            result.keyName == "C Major" || result.keyName == "A Minor"
        )

        // BPM accurately locks onto ~120 BPM via harmonic comb autocorrelation
        assertTrue("Expected BPM near 120, got ${result.bpm}", result.bpm in 115..125)

        // Chord timeline should contain C, G, Am, F cleanly
        val labels = result.chords.map { it.label }.toSet()
        assertTrue("Expected C chord in $labels", "C" in labels)
        assertTrue("Expected G chord in $labels", "G" in labels)
        assertTrue("Expected Am chord in $labels", "Am" in labels)
        assertTrue("Expected F chord in $labels", "F" in labels)
    }

    @Test
    fun chordVoicingAndNamingCoversAllFiveTemplates() {
        assertEquals("C", MusicTheoryNaming.chordLabel(0, 0))
        assertEquals("Am", MusicTheoryNaming.chordLabel(9, 1))
        assertEquals("G7", MusicTheoryNaming.chordLabel(7, 2))
        assertEquals("Fmaj7", MusicTheoryNaming.chordLabel(5, 3))
        assertEquals("Dm7", MusicTheoryNaming.chordLabel(2, 4))
        assertEquals(listOf(60, 64, 67), MusicTheoryNaming.chordMidiVoicing(0, 0))
        assertEquals(listOf(60, 64, 67, 71), MusicTheoryNaming.chordMidiVoicing(0, 3))
    }
}
