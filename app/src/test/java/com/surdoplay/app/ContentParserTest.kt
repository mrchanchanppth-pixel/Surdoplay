package com.surdoplay.app

import com.surdoplay.app.data.model.ContentManifest
import com.surdoplay.app.data.model.LessonsBundle
import com.surdoplay.app.data.model.SongsBundle
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ContentParserTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun bundledJsonAssetsParseCleanlyAndIncludeAll4InteractiveSteps() {
        val assetDir = File("src/main/assets/content")
        assertTrue("Expected assets/content directory to exist", assetDir.exists())

        val manifest = json.decodeFromString<ContentManifest>(File(assetDir, "manifest.json").readText())
        val lessons = json.decodeFromString<LessonsBundle>(File(assetDir, "lessons.json").readText())
        val songs = json.decodeFromString<SongsBundle>(File(assetDir, "songs.json").readText())

        assertTrue(manifest.contentVersion >= 2)
        assertEquals(4, lessons.roadmapSteps.size)
        lessons.roadmapSteps.forEach { step ->
            assertTrue("Step ${step.id} should have interactive exercises", step.exercises.isNotEmpty())
        }

        val chordTitles = lessons.roadmapSteps
            .first { it.id == "step_chords" }
            .exercises
            .map { it.title }
        assertTrue(chordTitles.contains("C Major"))
        assertTrue(chordTitles.contains("G Major"))
        assertTrue(chordTitles.contains("A Minor"))
        assertTrue(chordTitles.contains("F Major"))
        assertTrue(chordTitles.contains("D Minor"))

        assertTrue(songs.songs.size >= 4)
        assertEquals("Clair de Lune", songs.songs.first().title)
    }
}
