package com.surdoplay.app

import com.surdoplay.app.data.model.ContentManifest
import com.surdoplay.app.data.model.LessonTrackMode
import com.surdoplay.app.data.model.LessonsBundle
import com.surdoplay.app.data.model.SongsBundle
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ContentParserTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun bundledJsonAssetsParseCleanlyAndMatchV3CurriculumContract() {
        val assetDir = File("src/main/assets/content")
        assertTrue("Expected assets/content directory to exist", assetDir.exists())

        val manifestRaw = File(assetDir, "manifest.json").readText()
        val lessonsRaw = File(assetDir, "lessons.json").readText()
        val songsRaw = File(assetDir, "songs.json").readText()

        assertFalse(
            "lessons.json must contain zero legacy '5-Finger' references",
            lessonsRaw.contains("5-Finger", ignoreCase = true)
        )
        assertFalse(
            "lessons.json must contain zero legacy 'Hand Placement' references",
            lessonsRaw.contains("Hand Placement", ignoreCase = true)
        )

        val manifest = json.decodeFromString<ContentManifest>(manifestRaw)
        val lessons = json.decodeFromString<LessonsBundle>(lessonsRaw)
        val songs = json.decodeFromString<SongsBundle>(songsRaw)

        assertTrue("Expected manifest contentVersion >= 3", manifest.contentVersion >= 3)
        assertTrue("Expected lessons version >= 3", lessons.version >= 3)
        assertEquals(4, lessons.tracks.size)
        assertEquals(
            setOf(
                LessonTrackMode.ONE_FINGER_MELODY,
                LessonTrackMode.TWO_THUMB_SPLIT,
                LessonTrackMode.EASY_POP_CHORDS,
                LessonTrackMode.FULL_SONG_PRACTICE
            ),
            lessons.tracks.map { it.mode }.toSet()
        )
        assertTrue("Expected >= 32 total lessons", lessons.totalLessonCount() >= 32)

        lessons.tracks.forEach { track ->
            assertTrue("Track ${track.id} should have non-blank English title", track.titleEn.isNotBlank())
            assertTrue("Track ${track.id} should have non-blank Khmer title", track.titleKm.isNotBlank())
            assertTrue("Track ${track.id} should have >= 8 lessons", track.lessons.size >= 8)

            track.lessons.forEach { lesson ->
                assertTrue("Lesson ${lesson.id} should have non-blank English title", lesson.titleEn.isNotBlank())
                assertTrue("Lesson ${lesson.id} should have non-blank Khmer title", lesson.titleKm.isNotBlank())
                assertTrue("Lesson ${lesson.id} should have non-empty steps", lesson.steps.isNotEmpty())
                lesson.steps.forEach { step ->
                    assertTrue("Lesson ${lesson.id} step should have non-empty midiNotes", step.midiNotes.isNotEmpty())
                    step.midiNotes.forEach { midi ->
                        assertTrue(
                            "MIDI note $midi in lesson ${lesson.id} must be within 21..108",
                            midi in 21..108
                        )
                    }
                }
            }
        }

        val track2 = lessons.tracks.first { it.mode == LessonTrackMode.TWO_THUMB_SPLIT }
        val track2AllBadges = mutableSetOf<String>()
        track2.lessons.forEach { lesson ->
            val lessonBadges = lesson.steps.flatMap { it.badges.values }.toSet()
            assertTrue(
                "Track 2 lesson ${lesson.id} must include L or R thumb badges",
                lessonBadges.any { it == "L" || it == "R" }
            )
            track2AllBadges += lessonBadges
        }
        assertTrue("Track 2 must include L badges", "L" in track2AllBadges)
        assertTrue("Track 2 must include R badges", "R" in track2AllBadges)

        val track3 = lessons.tracks.first { it.mode == LessonTrackMode.EASY_POP_CHORDS }
        track3.lessons.forEach { lesson ->
            assertTrue(
                "Track 3 lesson ${lesson.id} must have non-empty chordPads",
                lesson.chordPads.isNotEmpty()
            )
            lesson.chordPads.forEach { pad ->
                assertTrue("Chord pad in ${lesson.id} must have non-blank label", pad.label.isNotBlank())
                assertTrue("Chord pad ${pad.label} must have midiNotes", pad.midiNotes.isNotEmpty())
                pad.midiNotes.forEach { midi ->
                    assertTrue("Chord pad MIDI note $midi must be within 21..108", midi in 21..108)
                }
            }
        }

        assertTrue(songs.songs.size >= 4)
        assertEquals("Clair de Lune", songs.songs.first().title)

        val repoLessonsFile = File("../content/lessons.json")
        if (repoLessonsFile.exists()) {
            assertEquals(
                "../content/lessons.json must match src/main/assets/content/lessons.json",
                lessonsRaw,
                repoLessonsFile.readText()
            )
        }
    }
}
