package com.surdoplay.app.scanner

import android.content.Context
import android.net.Uri
import com.surdoplay.app.data.model.SongItem
import com.surdoplay.app.data.model.SongNoteEvent
import com.surdoplay.app.data.model.TimedChord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Hybrid 3-Stage Audio/Video-to-Notes & Chord Scanner:
 *   Step A: Native C++17 DSP Pre-Processing (65 Hz HPF, 4200 Hz LPF, RMS/Peak Normalization)
 *   Step B: On-Device Spotify Basic Pitch (nmp.tflite) streaming 43844-sample overlapping windows
 *   Step C: Native C++17 Math Post-Processing (Ghost filter, Autocorrelation BPM,
 *           Krumhansl-Schmuckler Key/Scale, Weighted Chromagram + Beat-Smoothed Chords)
 */
class BasicPitchScanner(private val context: Context) {

    companion object {
        private const val MODEL_ASSET_NAME = "nmp.tflite"
        private const val SIGNATURE_KEY = "serving_default"
        private const val INPUT_KEY = "input_2"
        private const val OUTPUT_ONSET_KEY = "onset"
        private const val OUTPUT_NOTE_KEY = "note"
        private const val OUTPUT_CONTOUR_KEY = "contour"

        private const val SAMPLE_RATE = 22050
        private const val FFT_HOP = 256
        private const val WINDOW_SAMPLES = 43844       // 22050 * 2 - 256
        private const val FRAMES_PER_WINDOW = 172      // (22050 / 256) * 2
        private const val NUM_PITCHES = 88             // MIDI 21..108
        private const val NUM_CONTOURS = 264           // 88 * 3
        private const val OVERLAP_FRAMES = 30
        private const val HALF_OVERLAP = 15
        private const val HOP_SAMPLES = WINDOW_SAMPLES - (OVERLAP_FRAMES * FFT_HOP) // 36164
        private const val UNIQUE_FRAMES_PER_WINDOW = FRAMES_PER_WINDOW - OVERLAP_FRAMES // 142
        private const val FRAME_DURATION_MS = (FFT_HOP * 1000f) / SAMPLE_RATE.toFloat() // ~11.61 ms
    }

    suspend fun scanUri(
        uri: Uri,
        onStageProgress: (stageLabel: String, progress: Float) -> Unit
    ): SongItem = withContext(Dispatchers.Default) {
        // Stage 1: Extract & Decode Audio to 22050 Hz Mono PCM
        onStageProgress("Extracting audio...", 0.04f)
        val decoded = AudioFileDecoder.importAndDecode(context, uri) { frac ->
            onStageProgress("Extracting audio...", 0.04f + frac * 0.22f)
        }
        currentCoroutineContext().ensureActive()

        // Step A: Native C++ DSP Pre-Processing (Noise & Drum Cleanup)
        onStageProgress("Cleaning frequencies...", 0.30f)
        val pcm = decoded.monoPcm22k
        ScannerNativeBridge.preprocessAudio(pcm, SAMPLE_RATE.toFloat())
        onStageProgress("Cleaning frequencies...", 0.36f)
        currentCoroutineContext().ensureActive()

        // Step B: Streaming Spotify Basic Pitch TFLite Inference (43844-sample overlapping windows)
        onStageProgress("Transcribing notes...", 0.38f)
        val (allOnsets, allFrames, totalValidFrames) = runBasicPitchStreaming(pcm) { winFrac ->
            onStageProgress("Transcribing notes...", 0.38f + winFrac * 0.48f)
        }
        currentCoroutineContext().ensureActive()

        // Step C: Native C++ Post-Processing (Ghost Filter, BPM, Key/Scale, Smoothed Chord Timeline)
        onStageProgress("Building chord timeline...", 0.90f)
        val analysis = ScannerNativeBridge.postprocessActivations(
            onsets = allOnsets,
            frames = allFrames,
            numFrames = totalValidFrames,
            frameDurationMs = FRAME_DURATION_MS
        )
        onStageProgress("Building chord timeline...", 0.98f)

        buildSongItem(decoded, analysis).also {
            onStageProgress("Building chord timeline...", 1.0f)
        }
    }

    private suspend fun runBasicPitchStreaming(
        pcm: FloatArray,
        onWindowProgress: (Float) -> Unit
    ): Triple<FloatArray, FloatArray, Int> {
        val modelBuffer = loadMappedModel(MODEL_ASSET_NAME)
        val options = Interpreter.Options().apply {
            setNumThreads(min(4, max(2, Runtime.getRuntime().availableProcessors() / 2)))
        }

        val totalWindows = max(1, ceil(max(1, pcm.size - (OVERLAP_FRAMES * FFT_HOP)).toDouble() / HOP_SAMPLES).toInt())
        val expectedFrames = totalWindows * UNIQUE_FRAMES_PER_WINDOW + OVERLAP_FRAMES
        val allOnsets = FloatArray(expectedFrames * NUM_PITCHES)
        val allFrames = FloatArray(expectedFrames * NUM_PITCHES)

        // Reusable pre-allocated direct ByteBuffers (~480 KB total — zero OOM on 4 GB RAM devices!)
        val inputByteBuf = ByteBuffer.allocateDirect(WINDOW_SAMPLES * 4).order(ByteOrder.nativeOrder())
        val inputFloatBuf = inputByteBuf.asFloatBuffer()
        val onsetByteBuf = ByteBuffer.allocateDirect(FRAMES_PER_WINDOW * NUM_PITCHES * 4).order(ByteOrder.nativeOrder())
        val noteByteBuf = ByteBuffer.allocateDirect(FRAMES_PER_WINDOW * NUM_PITCHES * 4).order(ByteOrder.nativeOrder())
        val contourByteBuf = ByteBuffer.allocateDirect(FRAMES_PER_WINDOW * NUM_CONTOURS * 4).order(ByteOrder.nativeOrder())

        val windowOnsets = FloatArray(FRAMES_PER_WINDOW * NUM_PITCHES)
        val windowNotes = FloatArray(FRAMES_PER_WINDOW * NUM_PITCHES)
        val windowPcm = FloatArray(WINDOW_SAMPLES)

        val interpreter = Interpreter(modelBuffer, options)
        var writtenFrames = 0
        try {
            val inputs = hashMapOf<String, Any>(INPUT_KEY to inputByteBuf)
            val outputs = hashMapOf<String, Any>(
                OUTPUT_ONSET_KEY to onsetByteBuf,
                OUTPUT_NOTE_KEY to noteByteBuf,
                OUTPUT_CONTOUR_KEY to contourByteBuf
            )

            val padStart = HALF_OVERLAP * FFT_HOP // Leading silence pad matching Basic Pitch alignment
            for (w in 0 until totalWindows) {
                currentCoroutineContext().ensureActive()

                val audioStart = w * HOP_SAMPLES - padStart
                windowPcm.fill(0f)
                val copySrcStart = max(0, audioStart)
                val copyDstStart = max(0, -audioStart)
                val copyLen = min(WINDOW_SAMPLES - copyDstStart, pcm.size - copySrcStart)
                if (copyLen > 0) {
                    System.arraycopy(pcm, copySrcStart, windowPcm, copyDstStart, copyLen)
                }

                inputByteBuf.rewind()
                inputFloatBuf.rewind()
                inputFloatBuf.put(windowPcm)
                onsetByteBuf.rewind()
                noteByteBuf.rewind()
                contourByteBuf.rewind()

                interpreter.runSignature(inputs, outputs, SIGNATURE_KEY)

                onsetByteBuf.rewind()
                onsetByteBuf.asFloatBuffer().get(windowOnsets)
                noteByteBuf.rewind()
                noteByteBuf.asFloatBuffer().get(windowNotes)

                // Trim 15 overlapping frames from start and end of each window cleanly
                val srcStartFrame = HALF_OVERLAP
                val srcEndFrame = FRAMES_PER_WINDOW - HALF_OVERLAP
                val framesToCopy = min(srcEndFrame - srcStartFrame, expectedFrames - writtenFrames)
                if (framesToCopy > 0) {
                    System.arraycopy(
                        windowOnsets,
                        srcStartFrame * NUM_PITCHES,
                        allOnsets,
                        writtenFrames * NUM_PITCHES,
                        framesToCopy * NUM_PITCHES
                    )
                    System.arraycopy(
                        windowNotes,
                        srcStartFrame * NUM_PITCHES,
                        allFrames,
                        writtenFrames * NUM_PITCHES,
                        framesToCopy * NUM_PITCHES
                    )
                    writtenFrames += framesToCopy
                }

                onWindowProgress((w + 1).toFloat() / totalWindows.toFloat())
            }
        } finally {
            interpreter.close()
        }

        // Trim trailing frames beyond actual audio duration
        val exactAudioFrames = min(
            writtenFrames,
            max(1, ceil(pcm.size.toDouble() / FFT_HOP.toDouble()).toInt())
        )
        return Triple(allOnsets, allFrames, exactAudioFrames)
    }

    private fun loadMappedModel(assetName: String): MappedByteBuffer {
        context.assets.openFd(assetName).use { afd ->
            FileInputStream(afd.fileDescriptor).use { fis ->
                return fis.channel.map(
                    FileChannel.MapMode.READ_ONLY,
                    afd.startOffset,
                    afd.declaredLength
                )
            }
        }
    }

    private fun buildSongItem(
        decoded: DecodedAudioTrack,
        analysis: ScanAnalysisResult
    ): SongItem {
        val bpm = analysis.bpm.coerceIn(60, 180)
        val msPerBeat = 60000f / bpm.toFloat()

        val timedChords = analysis.chords.map { seg ->
            TimedChord(
                startTimeMs = seg.startTimeMs.toLong(),
                endTimeMs = seg.endTimeMs.toLong(),
                chord = seg.label,
                midiNotes = seg.midiNotes
            )
        }

        // Build clean summary progression badges (up to 8 distinct consecutive chord changes)
        val summaryChords = timedChords
            .map { it.chord }
            .distinct()
            .take(8)
            .ifEmpty { listOf("C", "G", "Am", "F") }

        // Group closely-aligned transcribed notes (within 45 ms) into falling-note events
        val groupedEvents = mutableListOf<SongNoteEvent>()
        val sortedNotes = analysis.notes.sortedBy { it.startTimeMs }
        var i = 0
        while (i < sortedNotes.size) {
            val anchor = sortedNotes[i]
            val chordLabel = timedChords.firstOrNull {
                anchor.startTimeMs >= it.startTimeMs && anchor.startTimeMs <= it.endTimeMs
            }?.chord ?: summaryChords.first()

            val clusterMidi = linkedSetOf(anchor.midi)
            var maxDur = anchor.durationMs
            var j = i + 1
            while (j < sortedNotes.size && sortedNotes[j].startTimeMs - anchor.startTimeMs <= 45f) {
                clusterMidi += sortedNotes[j].midi
                if (sortedNotes[j].durationMs > maxDur) maxDur = sortedNotes[j].durationMs
                j++
            }

            groupedEvents += SongNoteEvent(
                beat = anchor.startTimeMs / msPerBeat,
                durationBeats = max(0.25f, maxDur / msPerBeat),
                chord = chordLabel,
                midiNotes = clusterMidi.toList(),
                startTimeMs = anchor.startTimeMs.toLong(),
                durationMs = maxDur.toLong().coerceAtLeast(80L)
            )
            i = j
        }

        // Fallback to chord voicing events if audio had very sparse melodic notes
        val finalEvents = groupedEvents.ifEmpty {
            timedChords.map { tc ->
                SongNoteEvent(
                    beat = tc.startTimeMs / msPerBeat,
                    durationBeats = max(1f, (tc.endTimeMs - tc.startTimeMs) / msPerBeat),
                    chord = tc.chord,
                    midiNotes = tc.midiNotes,
                    startTimeMs = tc.startTimeMs,
                    durationMs = max(250L, tc.endTimeMs - tc.startTimeMs)
                )
            }
        }

        return SongItem(
            id = decoded.songId,
            title = decoded.displayTitle,
            artist = "AI Scanned • ${analysis.keyName}",
            chords = summaryChords,
            bpm = bpm,
            durationSeconds = decoded.durationSeconds,
            artworkStyle = "WAVEFORM",
            recommendedInstrument = "GRAND_PIANO",
            recommendedRhythm = "OFF",
            isUploaded = true,
            isFavorite = false,
            detectedKey = analysis.keyName,
            localAudioPath = decoded.localFilePath,
            waveformBars = decoded.waveformBars,
            chordTimeline = timedChords,
            events = finalEvents
        )
    }
}
