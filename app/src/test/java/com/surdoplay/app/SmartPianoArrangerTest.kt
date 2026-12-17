package com.surdoplay.app

import com.surdoplay.app.data.model.ArrangementMode
import com.surdoplay.app.data.model.SongNoteEvent
import com.surdoplay.app.data.model.TimedChord
import com.surdoplay.app.scanner.MediaTitleFormatter
import com.surdoplay.app.scanner.SmartPianoArranger
import com.surdoplay.app.scanner.TranscribedNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartPianoArrangerTest {

    private fun maxSimultaneousActiveNotes(events: List<SongNoteEvent>): Int {
        // Sweep-line check at every note start & midpoint timestamp (half-open intervals [start, end))
        val sampleTimes = events.flatMap { listOf(it.startTimeMs, it.startTimeMs + 1L) }.distinct()
        var maxActive = 0
        for (t in sampleTimes) {
            var count = 0
            for (ev in events) {
                if (t >= ev.startTimeMs && t < ev.startTimeMs + ev.durationMs) {
                    count += ev.midiNotes.size
                }
            }
            if (count > maxActive) maxActive = count
        }
        return maxActive
    }

    @Test
    fun easyModeNeverExceedsOneSimultaneousNoteAndFiltersMicroNotesAndSpacing() {
        val bpm = 120 // beat = 500 ms, min spacing = 190 ms
        val chords = listOf(
            TimedChord(0L, 2000L, "C", listOf(60, 64, 67)),
            TimedChord(2000L, 4000L, "G", listOf(55, 59, 62))
        )

        // Cluttered 5-note vertical chord stacks + micro-notes (<150 ms) + rapid duplicate retriggers + dense <180ms bursts
        val clutteredRaw = listOf(
            // Vertical 5-note stack at t=0ms
            TranscribedNote(48, 0f, 700f, 0.85f),
            TranscribedNote(55, 10f, 700f, 0.80f),
            TranscribedNote(60, 15f, 700f, 0.88f),
            TranscribedNote(64, 20f, 700f, 0.90f),
            TranscribedNote(67, 25f, 700f, 0.92f),
            // Micro-note < 150ms (must be dropped)
            TranscribedNote(79, 300f, 110f, 0.95f),
            // Rapid duplicate retrigger of same pitch G4 (67) at 180ms (must merge)
            TranscribedNote(67, 180f, 400f, 0.85f),
            // Too-close onset at 520ms vs 620ms (only 100ms apart -> must enforce >= 180ms spacing)
            TranscribedNote(69, 520f, 420f, 0.88f),
            TranscribedNote(71, 610f, 420f, 0.82f),
            // Clean chord stack at t=1000ms
            TranscribedNote(55, 1000f, 600f, 0.80f),
            TranscribedNote(62, 1005f, 600f, 0.84f),
            TranscribedNote(67, 1010f, 600f, 0.91f),
            TranscribedNote(71, 1020f, 600f, 0.90f),
            // Clean note at t=2000ms
            TranscribedNote(74, 2000f, 650f, 0.89f),
            // Another micro-note at t=2400ms (90 ms -> must be dropped)
            TranscribedNote(84, 2400f, 90f, 0.95f),
            // Final melody note at t=2750ms
            TranscribedNote(72, 2750f, 700f, 0.90f)
        )

        val arranged = SmartPianoArranger.arrange(
            rawNotes = clutteredRaw,
            timedChords = chords,
            summaryChords = listOf("C", "G"),
            bpm = bpm,
            totalDurationMs = 4000f
        )

        val easy = arranged.easyEvents
        assertTrue("Expected Easy melody notes to be generated", easy.size >= 3)

        // 1. Strictly 1 note per event and NEVER >1 simultaneous active note at any instant
        assertTrue("Every Easy event must have exactly 1 MIDI note", easy.all { it.midiNotes.size == 1 })
        assertTrue("Easy mode must never have >1 simultaneous note", maxSimultaneousActiveNotes(easy) <= 1)

        // 2. Micro-notes (79 at 110ms and 84 at 90ms) must be removed
        assertTrue("Micro-note MIDI 79 (<150ms) must be dropped", easy.none { 79 in it.midiNotes })
        assertTrue("Micro-note MIDI 84 (<150ms) must be dropped", easy.none { 84 in it.midiNotes })

        // 3. Enforce minimum onset spacing (>= 180ms) and zero overlap
        val minSpacing = SmartPianoArranger.minOnsetSpacingMs(bpm).toLong()
        assertTrue("Expected BPM-scaled min spacing in 180..220ms, got $minSpacing", minSpacing in 180L..220L)
        for (i in 0 until easy.lastIndex) {
            val spacing = easy[i + 1].startTimeMs - easy[i].startTimeMs
            assertTrue("Expected onset spacing >= $minSpacing ms, got $spacing ms", spacing >= minSpacing - 1L)
            assertTrue(
                "Easy notes must never overlap (${easy[i].startTimeMs + easy[i].durationMs} > ${easy[i + 1].startTimeMs})",
                easy[i].startTimeMs + easy[i].durationMs <= easy[i + 1].startTimeMs
            )
            assertTrue("Easy note duration must be >= 150ms", easy[i].durationMs >= 150L)
        }

        // Full mode preserves polyphonic stacks
        assertTrue("Full mode should preserve multi-note chords", arranged.fullEvents.any { it.midiNotes.size >= 3 })
    }

    @Test
    fun balladModeNeverExceedsTwoSimultaneousNotesAndSplitsLeftBassFromRightMelody() {
        val bpm = 76 // slow ballad (< 98 BPM)
        val chords = listOf(
            TimedChord(0L, 2400L, "C", listOf(48, 60, 64, 67)),
            TimedChord(2400L, 4800L, "Am", listOf(45, 57, 60, 64)),
            TimedChord(4800L, 7200L, "F", listOf(41, 53, 57, 60)),
            TimedChord(7200L, 9600L, "G", listOf(43, 55, 59, 62))
        )

        // Dense 4-note chords every beat
        val raw = mutableListOf<TranscribedNote>()
        val melodies = listOf(64, 67, 69, 67, 64, 60, 62, 65, 64, 62, 60, 59)
        for (idx in melodies.indices) {
            val t = idx * 790f
            raw += TranscribedNote(48, t, 600f, 0.85f)
            raw += TranscribedNote(55, t + 10f, 600f, 0.82f)
            raw += TranscribedNote(60, t + 15f, 600f, 0.84f)
            raw += TranscribedNote(melodies[idx], t + 20f, 620f, 0.92f)
        }

        val arranged = SmartPianoArranger.arrange(
            rawNotes = raw,
            timedChords = chords,
            summaryChords = listOf("C", "Am", "F", "G"),
            bpm = bpm,
            totalDurationMs = 9600f
        )

        val ballad = arranged.balladEvents
        assertTrue("Expected Ballad arrangement events", ballad.isNotEmpty())

        // Strictly NEVER > 2 simultaneous active notes at any instant
        val maxSimultaneous = maxSimultaneousActiveNotes(ballad)
        assertTrue("Ballad mode must NEVER exceed 2 simultaneous notes, got $maxSimultaneous", maxSimultaneous <= 2)

        val leftEvents = ballad.filter { it.leftHandMidiNotes.isNotEmpty() }
        val rightEvents = ballad.filter { it.rightHandMidiNotes.isNotEmpty() }

        assertTrue("Ballad must include Left-hand sustained bass notes", leftEvents.size >= 3)
        assertTrue("Ballad must include Right-hand clean melody notes", rightEvents.size >= 6)

        // Every L bass note is single-note, strictly in bass register 48..59 (< 60), with long smooth sustain
        assertTrue("Every L bass event must be a single sustained note", leftEvents.all { it.midiNotes.size == 1 && it.leftHandMidiNotes.size == 1 })
        assertTrue("All L bass notes must sit in 48..59 (<60 split)", leftEvents.all { it.leftHandMidiNotes.first() in 48..59 })
        assertTrue("L bass notes should sustain smoothly (>= 700ms)", leftEvents.all { it.durationMs >= 700L })

        // Every R melody note is single-note and strictly >= 60 (above split)
        assertTrue("Every R melody event must be single-note", rightEvents.all { it.midiNotes.size == 1 && it.rightHandMidiNotes.size == 1 })
        assertTrue("All R melody notes must sit >= 60 split", rightEvents.all { it.rightHandMidiNotes.first() >= 60 })
        assertTrue("R melody line must never overlap itself", maxSimultaneousActiveNotes(rightEvents) <= 1)
        assertTrue("L bass line must never overlap itself", maxSimultaneousActiveNotes(leftEvents) <= 1)
    }

    @Test
    fun autoSelectDefaultModeMatchesTempoThreshold() {
        assertEquals(ArrangementMode.BALLAD, SmartPianoArranger.selectDefaultMode(72))
        assertEquals(ArrangementMode.BALLAD, SmartPianoArranger.selectDefaultMode(97))
        assertEquals(ArrangementMode.EASY, SmartPianoArranger.selectDefaultMode(98))
        assertEquals(ArrangementMode.EASY, SmartPianoArranger.selectDefaultMode(128))
    }

    @Test
    fun mediaTitleFormatterPrefersMetadataAndReplacesRawHashes() {
        assertEquals(
            "River Flows in You",
            MediaTitleFormatter.formatDisplayTitle("River Flows in You", "a8f93c1e74b29d0481e6f2a9.mp3")
        )
        assertEquals(
            "Kiss The Rain",
            MediaTitleFormatter.formatDisplayTitle(null, "y2mate.com - Kiss_The_Rain_(Official Audio)_9823748192.mp3")
        )
        val hashed = MediaTitleFormatter.formatDisplayTitle(null, "8f3c2a1e9b4d7c6a0e5f1b2d9a8c7e6f.m4a")
        assertFalse("Should not display raw long hash string: $hashed", hashed.contains("8f3c2a1e9b4d"))
        assertTrue("Should produce clean readable title, got: $hashed", hashed.startsWith("Uploaded Song"))

        val cameraVid = MediaTitleFormatter.formatDisplayTitle(null, "VID_20261217_143022.mp4")
        assertTrue("Should replace raw VID_ timestamp name cleanly, got: $cameraVid", cameraVid.startsWith("Uploaded Song"))
    }
}
