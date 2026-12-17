package com.surdoplay.app.scanner

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

data class DecodedAudioTrack(
    val songId: String,
    val displayTitle: String,
    val metadataArtist: String? = null,
    val localFilePath: String,
    val monoPcm22k: FloatArray,
    val durationSeconds: Int,
    val waveformBars: List<Float>
)

/**
 * Imports audio/video files (.mp3, .wav, .m4a, .aac, .ogg, .flac, .mp4) from Android SAF,
 * copies them cleanly into internal storage (filesDir/imported_media/), and decodes + downmixes
 * + resamples the audio stream to 22050 Hz mono float PCM using MediaExtractor + MediaCodec.
 */
object AudioFileDecoder {

    const val TARGET_SAMPLE_RATE = 22050
    private const val MAX_DURATION_SECONDS = 300 // Safe 5-min cap (~25 MB float PCM) for 4 GB RAM phones
    private const val MAX_TARGET_SAMPLES = TARGET_SAMPLE_RATE * MAX_DURATION_SECONDS
    private const val WAVEFORM_BAR_COUNT = 68

    fun resolveFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                val raw = cursor.getString(idx)
                if (!raw.isNullOrBlank()) return raw
            }
        }
        return "Imported_Song.mp3"
    }

    suspend fun importAndDecode(
        context: Context,
        uri: Uri,
        onProgress: (Float) -> Unit
    ): DecodedAudioTrack {
        val rawName = resolveFileName(context, uri)
        val ext = rawName.substringAfterLast('.', "m4a").lowercase().take(6)
        val songId = "scan_${System.currentTimeMillis()}"

        // 1. Copy media file into app internal storage so saved songs always replay later
        val mediaDir = File(context.filesDir, "imported_media").apply { mkdirs() }
        val localFile = File(mediaDir, "$songId.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(localFile).use { output ->
                input.copyTo(output, bufferSize = 32 * 1024)
            }
        } ?: throw IOException("Unable to read selected file.")

        // Extract clean audio metadata title & artist when available (never show raw long hashes)
        val (metaTitle, metaArtist) = extractMetadataTitleAndArtist(localFile.absolutePath)
        val displayTitle = MediaTitleFormatter.formatDisplayTitle(metaTitle, rawName)

        onProgress(0.15f)

        // 2. Extract & decode audio track (works for audio files AND .mp4 video audio tracks)
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(localFile.absolutePath)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) {
                localFile.delete()
                throw IOException("No audio track found in selected file.")
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = audioFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IOException("Unsupported audio format.")
            val durationUs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                audioFormat.getLong(MediaFormat.KEY_DURATION)
            } else {
                0L
            }

            var inputSampleRate = if (audioFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else {
                44100
            }
            var channelCount = if (audioFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            } else {
                2
            }
            var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(audioFormat, null, null, 0)
            codec.start()

            // Pre-size output PCM list to minimize reallocation churn
            val estDurationSec = if (durationUs > 0L) {
                min(MAX_DURATION_SECONDS, (durationUs / 1_000_000L).toInt() + 2)
            } else {
                120
            }
            var outBuf = FloatArray(max(TARGET_SAMPLE_RATE * 10, estDurationSec * TARGET_SAMPLE_RATE))
            var outCount = 0

            // Linear resampler state across codec output buffers
            var resamplePhase = 0.0
            var prevMonoSample = 0f
            var hasPrevSample = false

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone && outCount < MAX_TARGET_SAMPLES) {
                currentCoroutineContext().ensureActive()

                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuffer = codec.getInputBuffer(inIdx)
                        val sampleSize = if (inBuffer != null) extractor.readSampleData(inBuffer, 0) else -1
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val pts = extractor.sampleTime.coerceAtLeast(0L)
                            codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                            extractor.advance()
                            if (durationUs > 0L) {
                                val frac = (pts.toFloat() / durationUs.toFloat()).coerceIn(0f, 1f)
                                onProgress(0.15f + frac * 0.85f)
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val fmt = codec.outputFormat
                        if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            inputSampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
                        }
                        if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channelCount = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        if (fmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = fmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                    }
                    outIdx >= 0 -> {
                        val decodedBuf = codec.getOutputBuffer(outIdx)
                        if (decodedBuf != null && bufferInfo.size > 0) {
                            decodedBuf.position(bufferInfo.offset)
                            decodedBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val chunkMono = decodeChunkToMono(decodedBuf, channelCount, pcmEncoding)
                            if (chunkMono.isNotEmpty()) {
                                val step = inputSampleRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()
                                // Grow output buffer if needed (capped at MAX_TARGET_SAMPLES)
                                val estNew = (chunkMono.size / step).toInt() + 16
                                if (outCount + estNew > outBuf.size && outBuf.size < MAX_TARGET_SAMPLES) {
                                    val newSize = min(MAX_TARGET_SAMPLES, max(outBuf.size * 2, outCount + estNew))
                                    outBuf = outBuf.copyOf(newSize)
                                }

                                while (resamplePhase < chunkMono.size && outCount < MAX_TARGET_SAMPLES) {
                                    val idx = floor(resamplePhase).toInt()
                                    val frac = (resamplePhase - idx).toFloat()
                                    val s0 = if (idx < 0) prevMonoSample else chunkMono[idx]
                                    val s1 = if (idx + 1 < chunkMono.size) chunkMono[idx + 1] else chunkMono[chunkMono.lastIndex]
                                    outBuf[outCount++] = s0 + (s1 - s0) * frac
                                    resamplePhase += step
                                }
                                resamplePhase -= chunkMono.size.toDouble()
                                prevMonoSample = chunkMono[chunkMono.lastIndex]
                                hasPrevSample = true
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            if (outCount < TARGET_SAMPLE_RATE / 4 && !hasPrevSample) {
                localFile.delete()
                throw IOException("Decoded audio was empty or too short to scan.")
            }

            val finalPcm = outBuf.copyOf(outCount)
            val durationSec = max(1, (finalPcm.size.toFloat() / TARGET_SAMPLE_RATE.toFloat()).toInt())
            val waveform = computeWaveformBars(finalPcm, WAVEFORM_BAR_COUNT)
            onProgress(1f)

            return DecodedAudioTrack(
                songId = songId,
                displayTitle = displayTitle,
                metadataArtist = metaArtist,
                localFilePath = localFile.absolutePath,
                monoPcm22k = finalPcm,
                durationSeconds = durationSec,
                waveformBars = waveform
            )
        } catch (t: Throwable) {
            localFile.delete()
            throw t
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun extractMetadataTitleAndArtist(filePath: String): Pair<String?, String?> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(filePath)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            title to artist
        } catch (_: Throwable) {
            null to null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeChunkToMono(
        buffer: java.nio.ByteBuffer,
        channels: Int,
        pcmEncoding: Int
    ): FloatArray {
        val slice = buffer.slice().order(ByteOrder.LITTLE_ENDIAN)
        if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
            val floatBuf = slice.asFloatBuffer()
            val totalFloats = floatBuf.remaining()
            val frameCount = totalFloats / channels
            val mono = FloatArray(frameCount)
            for (f in 0 until frameCount) {
                var sum = 0f
                for (c in 0 until channels) sum += floatBuf.get()
                mono[f] = (sum / channels).coerceIn(-1f, 1f)
            }
            return mono
        }

        // Standard 16-bit signed PCM
        val shortBuf = slice.asShortBuffer()
        val totalShorts = shortBuf.remaining()
        val frameCount = totalShorts / channels
        val mono = FloatArray(frameCount)
        val invScale = 1f / (32768f * channels)
        for (f in 0 until frameCount) {
            var sum = 0f
            for (c in 0 until channels) sum += shortBuf.get().toFloat()
            mono[f] = (sum * invScale).coerceIn(-1f, 1f)
        }
        return mono
    }

    private fun computeWaveformBars(pcm: FloatArray, barCount: Int): List<Float> {
        if (pcm.isEmpty() || barCount <= 0) return emptyList()
        val samplesPerBar = max(1, pcm.size / barCount)
        val rawPeaks = FloatArray(barCount)
        var maxPeak = 0.001f
        for (b in 0 until barCount) {
            val start = b * samplesPerBar
            val end = min(pcm.size, start + samplesPerBar)
            var peak = 0f
            val step = max(1, (end - start) / 64)
            var i = start
            while (i < end) {
                val a = abs(pcm[i])
                if (a > peak) peak = a
                i += step
            }
            rawPeaks[b] = peak
            if (peak > maxPeak) maxPeak = peak
        }
        return rawPeaks.map { (it / maxPeak).coerceIn(0.14f, 0.96f) }
    }
}
