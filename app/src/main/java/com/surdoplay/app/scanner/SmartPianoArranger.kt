package com.surdoplay.app.scanner

import com.surdoplay.app.data.model.ArrangementMode
import com.surdoplay.app.data.model.SongItem
import com.surdoplay.app.data.model.SongNoteEvent
import com.surdoplay.app.data.model.TimedChord
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

data class ArrangedSongTracks(
    val defaultMode: ArrangementMode,
    val easyEvents: List<SongNoteEvent>,
    val balladEvents: List<SongNoteEvent>,
    val fullEvents: List<SongNoteEvent>
)

/**
 * Stage 3 Smart Piano Arranger:
 * Converts raw polyphonic Basic Pitch transcription into 3 instant, cached solo-piano modes:
 *  - Easy: Revised Skyline 1-note melody (strictly <= 1 active note, >= 150 ms min duration,
 *          merged duplicate retriggers, >= 180..220 ms onset spacing, gentle beat quantization,
 *          smooth legato sustain extension).
 *  - Ballad: 2-Thumb split — clean single R melody (>= C4 / MIDI 60) + single L sustained root bass
 *            (C3..B3 / MIDI 48..59) anchored to chord changes/bars (strictly <= 2 active notes).
 *  - Full: Complete raw polyphonic transcription for advanced players.
 */
object SmartPianoArranger {

    const val BALLAD_TEMPO_THRESHOLD_BPM = 98
    const val MIN_MELODY_DURATION_MS = 150f
    const val EASY_MIN_MIDI = 55   // G3
    const val EASY_MAX_MIDI = 84   // C6
    const val BALLAD_SPLIT_MIDI = 60 // Middle C (C4): L < 60, R >= 60
    const val BALLAD_BASS_BASE_MIDI = 48 // C3..B3 (48..59)
    const val BALLAD_MELODY_MAX_MIDI = 81 // A5

    private data class DraftNote(
        val midi: Int,
        var startMs: Float,
        var endMs: Float,
        val confidence: Float,
        val salience: Float
    )

    fun selectDefaultMode(bpm: Int): ArrangementMode =
        if (bpm < BALLAD_TEMPO_THRESHOLD_BPM) ArrangementMode.BALLAD else ArrangementMode.EASY

    fun minOnsetSpacingMs(bpm: Int): Float {
        val beatMs = 60000f / bpm.coerceIn(40, 220).toFloat()
        return (beatMs * 0.38f).coerceIn(180f, 220f)
    }

    fun arrange(
        rawNotes: List<TranscribedNote>,
        timedChords: List<TimedChord>,
        summaryChords: List<String>,
        bpm: Int,
        totalDurationMs: Float
    ): ArrangedSongTracks {
        val safeBpm = bpm.coerceIn(40, 220)
        val fullEvents = buildFullEvents(rawNotes, timedChords, summaryChords, safeBpm)
        val easyEvents = buildEasyMelody(
            rawNotes = rawNotes,
            timedChords = timedChords,
            summaryChords = summaryChords,
            bpm = safeBpm,
            minMidi = EASY_MIN_MIDI,
            maxMidi = EASY_MAX_MIDI
        )
        val balladEvents = buildBalladArrangement(
            rawNotes = rawNotes,
            timedChords = timedChords,
            summaryChords = summaryChords,
            bpm = safeBpm,
            totalDurationMs = totalDurationMs
        )
        return ArrangedSongTracks(
            defaultMode = selectDefaultMode(safeBpm),
            easyEvents = easyEvents,
            balladEvents = balladEvents,
            fullEvents = fullEvents
        )
    }

    /**
     * Resolves events for [mode], using pre-cached layers when stored on [song] or deriving
     * them instantaneously for built-in / legacy saved songs.
     */
    fun resolveEventsForMode(song: SongItem, mode: ArrangementMode): List<SongNoteEvent> = when (mode) {
        ArrangementMode.EASY -> song.easyEvents.ifEmpty {
            val raw = expandSongEventsToRawNotes(song)
            buildEasyMelody(
                rawNotes = raw,
                timedChords = song.chordTimeline,
                summaryChords = song.chords.ifEmpty { listOf("C") },
                bpm = song.bpm.coerceIn(40, 220),
                minMidi = EASY_MIN_MIDI,
                maxMidi = EASY_MAX_MIDI
            )
        }
        ArrangementMode.BALLAD -> song.balladEvents.ifEmpty {
            val raw = expandSongEventsToRawNotes(song)
            val totalMs = max(
                song.durationSeconds * 1000f,
                raw.maxOfOrNull { it.startTimeMs + it.durationMs } ?: 16000f
            )
            buildBalladArrangement(
                rawNotes = raw,
                timedChords = song.chordTimeline,
                summaryChords = song.chords.ifEmpty { listOf("C") },
                bpm = song.bpm.coerceIn(40, 220),
                totalDurationMs = totalMs
            )
        }
        ArrangementMode.FULL -> song.events
    }

    fun buildEasyMelody(
        rawNotes: List<TranscribedNote>,
        timedChords: List<TimedChord>,
        summaryChords: List<String>,
        bpm: Int,
        minMidi: Int = EASY_MIN_MIDI,
        maxMidi: Int = EASY_MAX_MIDI
    ): List<SongNoteEvent> {
        val beatMs = 60000f / bpm.coerceIn(40, 220).toFloat()
        val fallbackChord = summaryChords.firstOrNull() ?: "C"

        // 1. Drop micro-notes shorter than 150 ms
        val eligible = rawNotes
            .filter { it.durationMs >= MIN_MELODY_DURATION_MS }
            .sortedBy { it.startTimeMs }

        if (eligible.isEmpty()) {
            return buildChordFallbackMelody(timedChords, fallbackChord, beatMs, minMidi, maxMidi)
        }

        // 2. Revised Skyline: cluster near-simultaneous notes (85 ms) and pick strictly 1 clearest/highest melody note
        val clusterWindowMs = 85f
        val skyline = mutableListOf<DraftNote>()
        var prevMidi: Int? = null
        var i = 0
        while (i < eligible.size) {
            val anchorStart = eligible[i].startTimeMs
            var j = i + 1
            while (j < eligible.size && eligible[j].startTimeMs - anchorStart <= clusterWindowMs) {
                j++
            }
            var bestNote: TranscribedNote = eligible[i]
            var bestMidi = foldIntoRange(bestNote.midi, minMidi, maxMidi)
            var bestScore = Float.NEGATIVE_INFINITY
            for (k in i until j) {
                val cand = eligible[k]
                val folded = foldIntoRange(cand.midi, minMidi, maxMidi)
                val pitchNorm = (folded - minMidi).toFloat() / max(1, maxMidi - minMidi).toFloat()
                val registerBonus = if (folded in 60..79) 0.16f else 0.0f
                val confScore = cand.confidence.coerceIn(0f, 1f) * 0.28f
                val durScore = (cand.durationMs / 1000f).coerceIn(0f, 1.2f) * 0.14f
                val continuityPenalty = prevMidi?.let { prev ->
                    (abs(folded - prev) / 24f).coerceAtMost(0.45f) * 0.16f
                } ?: 0f
                val score = pitchNorm * 0.48f + registerBonus + confScore + durScore - continuityPenalty
                if (score > bestScore) {
                    bestScore = score
                    bestNote = cand
                    bestMidi = folded
                }
            }
            skyline += DraftNote(
                midi = bestMidi,
                startMs = bestNote.startTimeMs,
                endMs = bestNote.startTimeMs + bestNote.durationMs,
                confidence = bestNote.confidence,
                salience = bestScore
            )
            prevMidi = bestMidi
            i = j
        }

        // 3. Merge rapid duplicate retriggers of the same pitch
        val samePitchMergeMs = max(240f, beatMs * 0.45f)
        val merged = mutableListOf<DraftNote>()
        for (note in skyline) {
            val prev = merged.lastOrNull()
            if (prev != null && prev.midi == note.midi &&
                ((note.startMs - prev.startMs) < samePitchMergeMs || (note.startMs - prev.endMs) < 120f)
            ) {
                prev.endMs = max(prev.endMs, note.endMs)
            } else {
                merged += note.copy()
            }
        }

        // 4. Enforce minimum note-onset spacing (>= 180..220 ms scaled by BPM)
        val minSpacingMs = minOnsetSpacingMs(bpm)
        val spaced = mutableListOf<DraftNote>()
        for (note in merged) {
            val prev = spaced.lastOrNull()
            if (prev == null || (note.startMs - prev.startMs) >= minSpacingMs) {
                spaced += note
            } else if (note.salience > prev.salience + 0.06f) {
                val prevPrev = spaced.getOrNull(spaced.lastIndex - 1)
                if (prevPrev == null || (note.startMs - prevPrev.startMs) >= minSpacingMs) {
                    spaced[spaced.lastIndex] = note
                }
            }
        }

        // 5. Gently quantize onsets to the song's eighth-note (0.5 beat) grid while strictly preserving minSpacingMs
        val gridMs = beatMs * 0.5f
        val quantized = mutableListOf<DraftNote>()
        for (note in spaced) {
            val nearestGrid = round(note.startMs / gridMs) * gridMs
            val offset = abs(nearestGrid - note.startMs)
            var snappedStart = if (offset <= gridMs * 0.42f) {
                // Smooth 75% gravitational pull toward the beat/eighth grid
                note.startMs + (nearestGrid - note.startMs) * 0.75f
            } else {
                note.startMs
            }.coerceAtLeast(0f)

            val prev = quantized.lastOrNull()
            if (prev != null && snappedStart < prev.startMs + minSpacingMs) {
                snappedStart = max(note.startMs, prev.startMs + minSpacingMs)
            }
            val origDur = max(MIN_MELODY_DURATION_MS, note.endMs - note.startMs)
            quantized += note.copy(startMs = snappedStart, endMs = snappedStart + origDur)
        }

        // 6. Smoothly extend sustain up to next onset (legato solo-piano flow) with STRICT non-overlap
        val maxLegatoGapMs = beatMs * 2.5f
        val maxSustainMs = min(beatMs * 3.5f, 3400f)
        val breathGapMs = 24f

        val events = ArrayList<SongNoteEvent>(quantized.size)
        for (idx in quantized.indices) {
            val curr = quantized[idx]
            val next = quantized.getOrNull(idx + 1)
            val naturalDur = (curr.endMs - curr.startMs).coerceIn(MIN_MELODY_DURATION_MS, maxSustainMs)

            val finalDur = if (next != null) {
                val spanToNext = (next.startMs - curr.startMs).coerceAtLeast(MIN_MELODY_DURATION_MS)
                val maxNonOverlapping = (spanToNext - breathGapMs).coerceAtLeast(MIN_MELODY_DURATION_MS)
                val desiredDur = if (spanToNext <= maxLegatoGapMs) {
                    // Extend smoothly up to the next onset for calm legato phrasing
                    min(maxNonOverlapping, maxSustainMs)
                } else {
                    min(max(naturalDur, beatMs * 1.25f), min(maxNonOverlapping, maxSustainMs))
                }
                min(desiredDur, maxNonOverlapping)
            } else {
                max(naturalDur, min(beatMs * 1.5f, maxSustainMs))
            }

            val startLong = curr.startMs.toLong()
            val durLong = finalDur.toLong().coerceAtLeast(MIN_MELODY_DURATION_MS.toLong())
            val chord = chordLabelAt(curr.startMs, timedChords, fallbackChord)

            events += SongNoteEvent(
                beat = curr.startMs / beatMs,
                durationBeats = max(0.25f, finalDur / beatMs),
                chord = chord,
                midiNotes = listOf(curr.midi),
                startTimeMs = startLong,
                durationMs = durLong,
                leftHandMidiNotes = emptyList(),
                rightHandMidiNotes = listOf(curr.midi)
            )
        }

        return events
    }

    fun buildBalladArrangement(
        rawNotes: List<TranscribedNote>,
        timedChords: List<TimedChord>,
        summaryChords: List<String>,
        bpm: Int,
        totalDurationMs: Float
    ): List<SongNoteEvent> {
        val beatMs = 60000f / bpm.coerceIn(40, 220).toFloat()
        val fallbackChord = summaryChords.firstOrNull() ?: "C"

        // Right-Hand R: Clean single melody line strictly above split (MIDI >= 60)
        val rightMelody = buildEasyMelody(
            rawNotes = rawNotes,
            timedChords = timedChords,
            summaryChords = summaryChords,
            bpm = bpm,
            minMidi = BALLAD_SPLIT_MIDI,
            maxMidi = BALLAD_MELODY_MAX_MIDI
        )

        // Left-Hand L: Single sustained root/bass note anchored to detected chord changes or bar starts
        val leftBass = buildSustainedBassLine(
            timedChords = timedChords,
            summaryChords = summaryChords,
            rightMelody = rightMelody,
            beatMs = beatMs,
            totalDurationMs = totalDurationMs,
            fallbackChord = fallbackChord
        )

        // Merge sorted by time (L bass before R melody on ties for clean bar anchoring)
        return (leftBass + rightMelody).sortedWith(
            compareBy<SongNoteEvent> { it.startTimeMs }
                .thenBy { if (it.leftHandMidiNotes.isNotEmpty()) 0 else 1 }
        )
    }

    private fun buildSustainedBassLine(
        timedChords: List<TimedChord>,
        summaryChords: List<String>,
        rightMelody: List<SongNoteEvent>,
        beatMs: Float,
        totalDurationMs: Float,
        fallbackChord: String
    ): List<SongNoteEvent> {
        data class BassAnchor(var startMs: Float, var endMs: Float, val bassMidi: Int, val chord: String)

        val rawAnchors = mutableListOf<BassAnchor>()
        if (timedChords.isNotEmpty()) {
            for (tc in timedChords.sortedBy { it.startTimeMs }) {
                val pc = parseRootPitchClass(tc.chord)
                    ?: tc.midiNotes.minOrNull()?.let { ((it % 12) + 12) % 12 }
                    ?: 0
                val bassMidi = BALLAD_BASS_BASE_MIDI + pc // Strictly 48..59 (C3..B3 < 60)
                val snappedStart = (round(tc.startTimeMs.toFloat() / beatMs) * beatMs).coerceAtLeast(0f)
                val endMs = max(snappedStart + beatMs * 2f, tc.endTimeMs.toFloat())
                val prev = rawAnchors.lastOrNull()
                if (prev != null && snappedStart - prev.startMs < beatMs * 1.5f) {
                    // Too close to previous bass onset — extend previous instead of cluttered bass hits
                    prev.endMs = max(prev.endMs, endMs)
                } else if (prev != null && prev.bassMidi == bassMidi && (endMs - prev.startMs) <= beatMs * 4.2f) {
                    // Merge consecutive identical chord roots into one calm sustained bar
                    prev.endMs = max(prev.endMs, endMs)
                } else {
                    rawAnchors += BassAnchor(snappedStart, endMs, bassMidi, tc.chord)
                }
            }
        } else {
            // Fallback: anchor one sustained bass note at the start of every 4-beat bar
            val endLimitMs = max(
                totalDurationMs,
                rightMelody.maxOfOrNull { (it.startTimeMs + it.durationMs).toFloat() } ?: (beatMs * 16f)
            )
            val barMs = beatMs * 4f
            val chords = summaryChords.ifEmpty { listOf(fallbackChord) }
            var barIdx = 0
            var t = 0f
            while (t < endLimitMs - beatMs * 0.5f) {
                val chord = chords[barIdx % chords.size]
                val pc = parseRootPitchClass(chord) ?: 0
                val bassMidi = BALLAD_BASS_BASE_MIDI + pc
                rawAnchors += BassAnchor(t, min(endLimitMs, t + barMs), bassMidi, chord)
                t += barMs
                barIdx++
            }
        }

        // Enforce strict non-overlap between consecutive Left-Hand L bass notes with smooth sustain
        val maxBassSustainMs = beatMs * 6f
        val bassGapMs = 35f
        val bassEvents = ArrayList<SongNoteEvent>(rawAnchors.size)
        for (idx in rawAnchors.indices) {
            val curr = rawAnchors[idx]
            val next = rawAnchors.getOrNull(idx + 1)
            val desiredDur = (curr.endMs - curr.startMs).coerceIn(beatMs, maxBassSustainMs)
            val finalDur = if (next != null) {
                val maxNonOverlap = (next.startMs - curr.startMs - bassGapMs).coerceAtLeast(200f)
                min(max(desiredDur, maxNonOverlap), min(maxBassSustainMs, maxNonOverlap))
            } else {
                desiredDur
            }
            if (next != null && next.startMs <= curr.startMs + 200f) continue

            bassEvents += SongNoteEvent(
                beat = curr.startMs / beatMs,
                durationBeats = max(0.5f, finalDur / beatMs),
                chord = curr.chord,
                midiNotes = listOf(curr.bassMidi),
                startTimeMs = curr.startMs.toLong(),
                durationMs = finalDur.toLong().coerceAtLeast(200L),
                leftHandMidiNotes = listOf(curr.bassMidi),
                rightHandMidiNotes = emptyList()
            )
        }
        return bassEvents
    }

    fun buildFullEvents(
        rawNotes: List<TranscribedNote>,
        timedChords: List<TimedChord>,
        summaryChords: List<String>,
        bpm: Int
    ): List<SongNoteEvent> {
        val msPerBeat = 60000f / bpm.coerceIn(40, 220).toFloat()
        val fallbackChord = summaryChords.firstOrNull() ?: "C"

        val grouped = mutableListOf<SongNoteEvent>()
        val sorted = rawNotes.sortedBy { it.startTimeMs }
        var i = 0
        while (i < sorted.size) {
            val anchor = sorted[i]
            val chordLabel = chordLabelAt(anchor.startTimeMs, timedChords, fallbackChord)
            val clusterMidi = linkedSetOf(anchor.midi)
            var maxDur = anchor.durationMs
            var j = i + 1
            while (j < sorted.size && sorted[j].startTimeMs - anchor.startTimeMs <= 45f) {
                clusterMidi += sorted[j].midi
                if (sorted[j].durationMs > maxDur) maxDur = sorted[j].durationMs
                j++
            }
            val midiList = clusterMidi.toList()
            grouped += SongNoteEvent(
                beat = anchor.startTimeMs / msPerBeat,
                durationBeats = max(0.25f, maxDur / msPerBeat),
                chord = chordLabel,
                midiNotes = midiList,
                startTimeMs = anchor.startTimeMs.toLong(),
                durationMs = maxDur.toLong().coerceAtLeast(100L),
                leftHandMidiNotes = midiList.filter { it < BALLAD_SPLIT_MIDI },
                rightHandMidiNotes = midiList.filter { it >= BALLAD_SPLIT_MIDI }
            )
            i = j
        }

        return grouped.ifEmpty {
            timedChords.map { tc ->
                SongNoteEvent(
                    beat = tc.startTimeMs / msPerBeat,
                    durationBeats = max(1f, (tc.endTimeMs - tc.startTimeMs) / msPerBeat),
                    chord = tc.chord,
                    midiNotes = tc.midiNotes,
                    startTimeMs = tc.startTimeMs,
                    durationMs = max(250L, tc.endTimeMs - tc.startTimeMs),
                    leftHandMidiNotes = tc.midiNotes.filter { it < BALLAD_SPLIT_MIDI },
                    rightHandMidiNotes = tc.midiNotes.filter { it >= BALLAD_SPLIT_MIDI }
                )
            }
        }
    }

    private fun buildChordFallbackMelody(
        timedChords: List<TimedChord>,
        fallbackChord: String,
        beatMs: Float,
        minMidi: Int,
        maxMidi: Int
    ): List<SongNoteEvent> {
        if (timedChords.isEmpty()) return emptyList()
        return timedChords.mapIndexed { idx, tc ->
            val topMidi = foldIntoRange(tc.midiNotes.maxOrNull() ?: 64, minMidi, maxMidi)
            val nextStart = timedChords.getOrNull(idx + 1)?.startTimeMs?.toFloat()
            val rawDur = max(beatMs, (tc.endTimeMs - tc.startTimeMs).toFloat())
            val safeDur = if (nextStart != null) {
                min(rawDur, max(MIN_MELODY_DURATION_MS, nextStart - tc.startTimeMs - 24f))
            } else {
                rawDur
            }
            SongNoteEvent(
                beat = tc.startTimeMs / beatMs,
                durationBeats = max(0.5f, safeDur / beatMs),
                chord = tc.chord.ifBlank { fallbackChord },
                midiNotes = listOf(topMidi),
                startTimeMs = tc.startTimeMs,
                durationMs = safeDur.toLong().coerceAtLeast(MIN_MELODY_DURATION_MS.toLong()),
                leftHandMidiNotes = emptyList(),
                rightHandMidiNotes = listOf(topMidi)
            )
        }
    }

    private fun expandSongEventsToRawNotes(song: SongItem): List<TranscribedNote> {
        val beatMs = 60000f / song.bpm.coerceIn(40, 220).toFloat()
        val notes = mutableListOf<TranscribedNote>()
        for (ev in song.events) {
            val startMs = if (ev.startTimeMs > 0L || ev.beat == 0f) ev.startTimeMs.toFloat() else ev.beat * beatMs
            val durMs = if (ev.durationMs > 0L) ev.durationMs.toFloat() else max(MIN_MELODY_DURATION_MS, ev.durationBeats * beatMs)
            for (midi in ev.midiNotes) {
                notes += TranscribedNote(midi = midi, startTimeMs = startMs, durationMs = durMs, confidence = 0.85f)
            }
        }
        return notes
    }

    private fun foldIntoRange(midi: Int, minMidi: Int, maxMidi: Int): Int {
        var m = midi
        while (m < minMidi) m += 12
        while (m > maxMidi) m -= 12
        return m.coerceIn(minMidi, maxMidi)
    }

    private fun chordLabelAt(timeMs: Float, timedChords: List<TimedChord>, fallback: String): String {
        val t = timeMs.toLong()
        return timedChords.firstOrNull { t in it.startTimeMs..it.endTimeMs }?.chord ?: fallback
    }

    internal fun parseRootPitchClass(chordLabel: String): Int? {
        if (chordLabel.isBlank()) return null
        val c0 = chordLabel[0].uppercaseChar()
        val base = when (c0) {
            'C' -> 0
            'D' -> 2
            'E' -> 4
            'F' -> 5
            'G' -> 7
            'A' -> 9
            'B' -> 11
            else -> return null
        }
        val accidental = if (chordLabel.length >= 2) {
            when (chordLabel[1]) {
                '#' -> 1
                'b' -> -1
                else -> 0
            }
        } else 0
        return ((base + accidental) % 12 + 12) % 12
    }
}
