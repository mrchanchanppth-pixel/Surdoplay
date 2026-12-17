package com.surdoplay.app.scanner

import android.util.Log
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.ln1p
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class TranscribedNote(
    val midi: Int,
    val startTimeMs: Float,
    val durationMs: Float,
    val confidence: Float
)

data class DetectedChord(
    val startTimeMs: Float,
    val endTimeMs: Float,
    val root: Int,
    val quality: Int,
    val label: String,
    val midiNotes: List<Int>
)

data class ScanAnalysisResult(
    val bpm: Int,
    val keyName: String,
    val keyRoot: Int,
    val keyIsMinor: Boolean,
    val notes: List<TranscribedNote>,
    val chords: List<DetectedChord>
)

object MusicTheoryNaming {
    private val ROOT_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val QUALITY_SUFFIX = arrayOf("", "m", "7", "maj7", "m7")

    fun rootName(root: Int): String = ROOT_NAMES[((root % 12) + 12) % 12]

    fun keyName(root: Int, isMinor: Boolean): String =
        "${rootName(root)} ${if (isMinor) "Minor" else "Major"}"

    fun chordLabel(root: Int, quality: Int): String {
        val q = quality.coerceIn(0, QUALITY_SUFFIX.lastIndex)
        return "${rootName(root)}${QUALITY_SUFFIX[q]}"
    }

    /**
     * Generates a clean, ergonomic piano voicing in the middle register (around C4 = 60).
     */
    fun chordMidiVoicing(root: Int, quality: Int): List<Int> {
        val r = ((root % 12) + 12) % 12
        val base = if (r <= 6) 60 + r else 48 + r // Keep roots comfortably between F#3..F#4
        return when (quality) {
            1 -> listOf(base, base + 3, base + 7)               // Minor
            2 -> listOf(base, base + 4, base + 7, base + 10)    // 7th
            3 -> listOf(base, base + 4, base + 7, base + 11)    // Maj7
            4 -> listOf(base, base + 3, base + 7, base + 10)    // m7
            else -> listOf(base, base + 4, base + 7)            // Major
        }
    }
}

/**
 * JNI bridge to native C++17 AudioScannerDsp (Step A HPF/LPF/Normalization & Step C BPM/Key/Chords),
 * with an identical pure-Kotlin fallback for JVM unit testing.
 */
object ScannerNativeBridge {

    private const val TAG = "ScannerNativeBridge"

    private val nativeLoaded: Boolean = try {
        System.loadLibrary("surdoplay_audio")
        true
    } catch (t: Throwable) {
        Log.w(TAG, "Native scanner DSP unavailable (JVM/test fallback active): ${t.message}")
        false
    }

    fun preprocessAudio(samples: FloatArray, sampleRate: Float = 22050f) {
        if (samples.isEmpty()) return
        if (nativeLoaded) {
            nativePreprocessAudio(samples, sampleRate)
        } else {
            ScannerMathKotlin.preprocessAudio(samples, sampleRate)
        }
    }

    fun postprocessActivations(
        onsets: FloatArray,
        frames: FloatArray,
        numFrames: Int,
        frameDurationMs: Float
    ): ScanAnalysisResult {
        if (numFrames <= 2) {
            return ScanAnalysisResult(100, "C Major", 0, false, emptyList(), emptyList())
        }
        if (nativeLoaded) {
            val packed = nativePostprocessActivations(onsets, frames, numFrames, frameDurationMs)
            if (packed.size >= 5) {
                return unpackNativeResult(packed)
            }
        }
        return ScannerMathKotlin.postprocessActivations(onsets, frames, numFrames, frameDurationMs)
    }

    private fun unpackNativeResult(packed: FloatArray): ScanAnalysisResult {
        val bpm = packed[0].roundToInt().coerceIn(60, 180)
        val keyRoot = packed[1].roundToInt().coerceIn(0, 11)
        val keyIsMinor = packed[2].roundToInt() != 0
        val noteCount = packed[3].roundToInt().coerceAtLeast(0)
        val chordCount = packed[4].roundToInt().coerceAtLeast(0)

        var cursor = 5
        val notes = ArrayList<TranscribedNote>(noteCount)
        for (i in 0 until noteCount) {
            if (cursor + 3 >= packed.size) break
            notes += TranscribedNote(
                midi = packed[cursor].roundToInt().coerceIn(21, 108),
                startTimeMs = packed[cursor + 1],
                durationMs = packed[cursor + 2],
                confidence = packed[cursor + 3]
            )
            cursor += 4
        }

        val chords = ArrayList<DetectedChord>(chordCount)
        for (i in 0 until chordCount) {
            if (cursor + 3 >= packed.size) break
            val startMs = packed[cursor]
            val endMs = packed[cursor + 1]
            val root = packed[cursor + 2].roundToInt().coerceIn(0, 11)
            val quality = packed[cursor + 3].roundToInt().coerceIn(0, 4)
            chords += DetectedChord(
                startTimeMs = startMs,
                endTimeMs = endMs,
                root = root,
                quality = quality,
                label = MusicTheoryNaming.chordLabel(root, quality),
                midiNotes = MusicTheoryNaming.chordMidiVoicing(root, quality)
            )
            cursor += 4
        }

        return ScanAnalysisResult(
            bpm = bpm,
            keyName = MusicTheoryNaming.keyName(keyRoot, keyIsMinor),
            keyRoot = keyRoot,
            keyIsMinor = keyIsMinor,
            notes = notes,
            chords = chords
        )
    }

    private external fun nativePreprocessAudio(samples: FloatArray, sampleRate: Float)
    private external fun nativePostprocessActivations(
        onsets: FloatArray,
        frames: FloatArray,
        numFrames: Int,
        frameDurationMs: Float
    ): FloatArray
}

/**
 * Pure-Kotlin mirror of AudioScannerDsp (used in JVM unit tests and as fallback if native lib isn't loaded).
 */
object ScannerMathKotlin {
    private const val NUM_PITCHES = 88
    private const val MIDI_OFFSET = 21

    private val MAJOR_PROFILE = floatArrayOf(
        6.35f, 2.23f, 3.48f, 2.33f, 4.38f, 4.09f, 2.52f, 5.19f, 2.39f, 3.66f, 2.29f, 2.88f
    )
    private val MINOR_PROFILE = floatArrayOf(
        6.33f, 2.68f, 3.52f, 5.38f, 2.60f, 3.53f, 2.54f, 4.75f, 3.98f, 2.69f, 3.34f, 3.17f
    )

    fun preprocessAudio(samples: FloatArray, sampleRate: Float = 22050f) {
        if (samples.isEmpty()) return
        val sr = if (sampleRate < 8000f) 22050f else sampleRate

        // Remove global DC offset first so HPF has zero t=0 step-response spike
        var dcSum = 0.0
        for (i in samples.indices) dcSum += samples[i]
        val dcMean = (dcSum / samples.size).toFloat()

        // Tightened melodic bandpass: 80 Hz HPF + 2800 Hz LPF
        val hpf = makeBiquad(80f, sr, highPass = true)
        val lpf = makeBiquad(2800f, sr, highPass = false)

        // Gentle transient/percussion suppression via fast (4 ms) vs slow (38 ms) envelope followers
        val alphaFast = (1.0 - exp(-1.0 / (0.004 * sr))).toFloat()
        val alphaSlow = (1.0 - exp(-1.0 / (0.038 * sr))).toFloat()
        val alphaAttack = (1.0 - exp(-1.0 / (0.0025 * sr))).toFloat()
        val alphaRelease = (1.0 - exp(-1.0 / (0.025 * sr))).toFloat()
        var fastEnv = 0f
        var slowEnv = 0f
        var transientGain = 1f

        var sumSq = 0.0
        var peak = 0f
        for (i in samples.indices) {
            var y = lpf.process(hpf.process(samples[i] - dcMean))
            val absY = abs(y)

            fastEnv += alphaFast * (absY - fastEnv)
            slowEnv += alphaSlow * (absY - slowEnv)

            val targetGain = if (fastEnv > 0.045f && fastEnv > slowEnv * 2.25f) {
                val excess = fastEnv / (slowEnv * 2.25f + 1e-5f)
                (1f / sqrt(excess)).coerceIn(0.42f, 1f)
            } else {
                1f
            }
            val gainCoeff = if (targetGain < transientGain) alphaAttack else alphaRelease
            transientGain += gainCoeff * (targetGain - transientGain)

            y *= transientGain
            samples[i] = y
            sumSq += y * y
            val a = abs(y)
            if (a > peak) peak = a
        }

        val rms = sqrt(sumSq / samples.size).toFloat()
        if (rms > 1e-5f && peak > 1e-5f) {
            val gain = min(0.18f / rms, 0.95f / peak).coerceIn(0.25f, 12f)
            for (i in samples.indices) {
                samples[i] = (samples[i] * gain).coerceIn(-0.98f, 0.98f)
            }
        }
    }

    fun postprocessActivations(
        onsets: FloatArray,
        frames: FloatArray,
        numFrames: Int,
        frameDurationMs: Float
    ): ScanAnalysisResult {
        if (numFrames <= 2) {
            return ScanAnalysisResult(100, "C Major", 0, false, emptyList(), emptyList())
        }
        val bpm = estimateBpm(onsets, numFrames, frameDurationMs)

        val rawNotes = mutableListOf<TranscribedNote>()
        for (p in 0 until NUM_PITCHES) {
            var t = 1
            while (t < numFrames - 1) {
                val oPrev = onsets[(t - 1) * NUM_PITCHES + p]
                val oCurr = onsets[t * NUM_PITCHES + p]
                val oNext = onsets[(t + 1) * NUM_PITCHES + p]
                val fPrev = frames[(t - 1) * NUM_PITCHES + p]
                val fCurr = frames[t * NUM_PITCHES + p]
                val effOnset = max(oCurr, max(0f, fCurr - fPrev) * 0.78f)
                val isPeak = effOnset >= 0.54f && oCurr >= oPrev - 0.02f && oCurr >= oNext - 0.02f
                if (!isPeak) {
                    t++
                    continue
                }
                val startFrame = t
                var endFrame = t + 1
                var dipCount = 0
                var confSum = max(oCurr, fCurr)
                var confCount = 1
                while (endFrame < numFrames) {
                    val fVal = frames[endFrame * NUM_PITCHES + p]
                    val oVal = onsets[endFrame * NUM_PITCHES + p]
                    if (endFrame > startFrame + 6 && oVal >= 0.62f &&
                        oVal >= onsets[(endFrame - 1) * NUM_PITCHES + p]
                    ) break
                    if (fVal >= 0.36f) {
                        dipCount = 0
                        confSum += fVal
                        confCount++
                    } else {
                        dipCount++
                        if (dipCount > 2) {
                            endFrame -= (dipCount - 1)
                            break
                        }
                    }
                    endFrame++
                }
                val durationMs = (endFrame - startFrame) * frameDurationMs
                val meanConf = confSum / max(1, confCount)
                if (durationMs >= 100f && meanConf >= 0.38f) {
                    rawNotes += TranscribedNote(
                        midi = p + MIDI_OFFSET,
                        startTimeMs = startFrame * frameDurationMs,
                        durationMs = durationMs,
                        confidence = meanConf.coerceIn(0f, 1f)
                    )
                }
                t = max(t + 1, endFrame)
            }
        }

        rawNotes.sortWith(compareBy<TranscribedNote> { it.startTimeMs }.thenByDescending { it.confidence })
        val notes = mutableListOf<TranscribedNote>()
        for (n in rawNotes) {
            var concurrent = 0
            for (idx in notes.lastIndex downTo 0) {
                if (n.startTimeMs - notes[idx].startTimeMs > 60f) break
                concurrent++
            }
            if (concurrent < 6) notes += n
        }

        val keyHist = FloatArray(12)
        notes.forEach { n ->
            val pc = ((n.midi % 12) + 12) % 12
            keyHist[pc] += (n.durationMs / 1000f) * n.confidence * (if (n.midi < 60) 1.25f else 1f)
        }
        var keyRoot = 0
        var keyIsMinor = false
        var bestKey = -2f
        for (r in 0 until 12) {
            val maj = pearson(keyHist, MAJOR_PROFILE, r)
            if (maj > bestKey) { bestKey = maj; keyRoot = r; keyIsMinor = false }
            val min = pearson(keyHist, MINOR_PROFILE, r)
            if (min > bestKey) { bestKey = min; keyRoot = r; keyIsMinor = true }
        }

        val totalMs = numFrames * frameDurationMs
        val beatMs = 60000f / bpm
        val chordGridMs = if (bpm < 95) beatMs else beatMs * 2f
        val numWindows = max(1, ceil(totalMs / chordGridMs).toInt())
        val templates = buildTemplates()
        val chords = mutableListOf<DetectedChord>()
        var prevIdx = -1

        for (w in 0 until numWindows) {
            val wStart = w * chordGridMs
            val wEnd = min(totalMs, (w + 1) * chordGridMs)
            val chroma = FloatArray(12)
            notes.forEach { n ->
                val overlap = min(wEnd, n.startTimeMs + n.durationMs) - max(wStart, n.startTimeMs)
                if (overlap > 10f) {
                    val pc = ((n.midi % 12) + 12) % 12
                    chroma[pc] += (overlap / chordGridMs) * n.confidence * (if (n.midi < 60) 1.35f else 1f)
                }
            }
            val normSq = chroma.sumOf { (it * it).toDouble() }.toFloat()
            val sum = chroma.sum()
            if (normSq < 1e-4f) {
                if (chords.isNotEmpty()) {
                    val last = chords.removeAt(chords.lastIndex)
                    chords += last.copy(endTimeMs = wEnd)
                }
                continue
            }
            val norm = sqrt(normSq)
            var bestIdx = 0
            var bestScore = -1e9f
            var prevScore = -1e9f
            for (idx in templates.indices) {
                val tmpl = templates[idx]
                var dot = 0f
                var nonChord = 0f
                for (i in 0 until 12) {
                    if (tmpl.weights[i] > 0f) dot += chroma[i] * tmpl.weights[i] else nonChord += chroma[i]
                }
                val cosine = dot / (norm * tmpl.norm)
                val penalty = if (sum > 1e-5f) 0.18f * (nonChord / sum) else 0f
                val diatonic = if (isDiatonic(tmpl.root, tmpl.quality, keyRoot, keyIsMinor)) 0.06f else 0f
                val triadBias = if (tmpl.quality <= 1) 0.03f else 0f
                val score = cosine - penalty + diatonic + triadBias
                if (idx == prevIdx) prevScore = score
                if (score > bestScore) { bestScore = score; bestIdx = idx }
            }
            val chosenIdx = if (prevIdx >= 0 && bestIdx != prevIdx && prevScore > 0.20f && (bestScore - prevScore) < 0.09f) {
                prevIdx
            } else bestIdx
            prevIdx = chosenIdx
            val chosen = templates[chosenIdx]
            if (chords.isNotEmpty() && chords.last().root == chosen.root && chords.last().quality == chosen.quality) {
                val last = chords.removeAt(chords.lastIndex)
                chords += last.copy(endTimeMs = wEnd)
            } else {
                chords += DetectedChord(
                    startTimeMs = wStart,
                    endTimeMs = wEnd,
                    root = chosen.root,
                    quality = chosen.quality,
                    label = MusicTheoryNaming.chordLabel(chosen.root, chosen.quality),
                    midiNotes = MusicTheoryNaming.chordMidiVoicing(chosen.root, chosen.quality)
                )
            }
        }

        return ScanAnalysisResult(
            bpm = bpm,
            keyName = MusicTheoryNaming.keyName(keyRoot, keyIsMinor),
            keyRoot = keyRoot,
            keyIsMinor = keyIsMinor,
            notes = notes,
            chords = chords
        )
    }

    private class Biquad(val b0: Float, val b1: Float, val b2: Float, val a1: Float, val a2: Float) {
        private var x1 = 0f; private var x2 = 0f; private var y1 = 0f; private var y2 = 0f
        fun process(x: Float): Float {
            val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x; y2 = y1; y1 = y
            return y
        }
    }

    private fun makeBiquad(cutoffHz: Float, sr: Float, highPass: Boolean): Biquad {
        val w0 = (2.0 * PI * cutoffHz / sr).toFloat()
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2f * 0.70710678f)
        val invA0 = 1f / (1f + alpha)
        return if (highPass) {
            Biquad(
                ((1f + cosW0) * 0.5f) * invA0,
                (-(1f + cosW0)) * invA0,
                ((1f + cosW0) * 0.5f) * invA0,
                (-2f * cosW0) * invA0,
                (1f - alpha) * invA0
            )
        } else {
            Biquad(
                ((1f - cosW0) * 0.5f) * invA0,
                (1f - cosW0) * invA0,
                ((1f - cosW0) * 0.5f) * invA0,
                (-2f * cosW0) * invA0,
                (1f - alpha) * invA0
            )
        }
    }

    private fun estimateBpm(onsets: FloatArray, numFrames: Int, frameDurationMs: Float): Int {
        if (numFrames < 64) return 100
        val flux = FloatArray(numFrames)
        var sum = 0.0
        for (t in 0 until numFrames) {
            var e = 0f
            val base = t * NUM_PITCHES
            for (p in 0 until NUM_PITCHES) {
                val v = onsets[base + p]
                if (v > 0.15f) e += v
            }
            val compressed = ln1p((e * 3f).toDouble()).toFloat()
            flux[t] = compressed
            sum += compressed
        }
        val mean = (sum / numFrames).toFloat()
        for (t in flux.indices) flux[t] -= mean

        fun acf(lag: Int): Double {
            if (lag <= 0 || lag >= numFrames - 8) return 0.0
            var corr = 0.0
            val count = numFrames - lag
            for (t in 0 until count) corr += flux[t] * flux[t + lag]
            return corr / count
        }

        val minLag = max(1, (60000f / (180f * frameDurationMs)).roundToInt())
        val maxLag = min(numFrames / 2, (60000f / (60f * frameDurationMs)).roundToInt())
        if (maxLag <= minLag) return 100

        var bestLag = (minLag + maxLag) / 2
        var bestScore = -1e18
        for (lag in minLag..maxLag) {
            val comb = acf(lag) + 0.50 * acf(lag * 2) + 0.25 * acf(lag * 3)
            val candBpm = 60000f / (lag * frameDurationMs)
            val logDist = ln((candBpm / 112f).toDouble()) / ln(2.0)
            val prior = exp(-0.5 * logDist * logDist / (0.55 * 0.55))
            val score = comb * (0.45 + 0.55 * prior)
            if (score > bestScore) { bestScore = score; bestLag = lag }
        }
        return (60000f / (bestLag * frameDurationMs)).roundToInt().coerceIn(60, 180)
    }

    private fun pearson(hist: FloatArray, profile: FloatArray, root: Int): Float {
        var meanH = 0f; var meanP = 0f
        for (i in 0 until 12) { meanH += hist[(i + root) % 12]; meanP += profile[i] }
        meanH /= 12f; meanP /= 12f
        var num = 0f; var denH = 0f; var denP = 0f
        for (i in 0 until 12) {
            val dh = hist[(i + root) % 12] - meanH
            val dp = profile[i] - meanP
            num += dh * dp; denH += dh * dh; denP += dp * dp
        }
        val den = sqrt(denH * denP)
        return if (den > 1e-6f) num / den else 0f
    }

    private data class Tmpl(val root: Int, val quality: Int, val weights: FloatArray, val norm: Float)

    private fun buildTemplates(): List<Tmpl> {
        val qualities = listOf(
            listOf(0 to 1.0f, 4 to 0.88f, 7 to 0.85f),
            listOf(0 to 1.0f, 3 to 0.88f, 7 to 0.85f),
            listOf(0 to 1.0f, 4 to 0.82f, 7 to 0.78f, 10 to 0.72f),
            listOf(0 to 1.0f, 4 to 0.82f, 7 to 0.78f, 11 to 0.72f),
            listOf(0 to 1.0f, 3 to 0.82f, 7 to 0.78f, 10 to 0.72f)
        )
        return buildList(60) {
            for (r in 0 until 12) {
                for (q in 0 until 5) {
                    val w = FloatArray(12)
                    var sq = 0f
                    for ((iv, wt) in qualities[q]) {
                        w[(r + iv) % 12] = wt
                        sq += wt * wt
                    }
                    add(Tmpl(r, q, w, sqrt(sq)))
                }
            }
        }
    }

    private fun isDiatonic(root: Int, quality: Int, keyRoot: Int, keyIsMinor: Boolean): Boolean {
        val scale = if (keyIsMinor) intArrayOf(0, 2, 3, 5, 7, 8, 10) else intArrayOf(0, 2, 4, 5, 7, 9, 11)
        fun inScale(pc: Int) = ((pc - keyRoot + 12) % 12) in scale
        val third = if (quality == 1 || quality == 4) 3 else 4
        return inScale(root) && inScale((root + third) % 12) && inScale((root + 7) % 12)
    }
}
