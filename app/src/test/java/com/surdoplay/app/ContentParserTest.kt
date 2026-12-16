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
    fun bundledJsonAssetsParseCleanly() {
        val assetDir = File("src/main/assets/content")
        assertTrue("Expected assets/content directory to exist", assetDir.exists())

        val manifest = json.decodeFromString<ContentManifest>(File(assetDir, "manifest.json").readText())
        val lessons = json.decodeFromString<LessonsBundle>(File(assetDir, "lessons.json").readText())
        val songs = json.decodeFromString<SongsBundle>(File(assetDir, "songs.json").readText())

        assertTrue(manifest.contentVersion >= 1)
        assertEquals(4, lessons.roadmapSteps.size)
        assertEquals(12, lessons.fingerGuideSteps.size)
        assertEquals("C Major", lessons.fingerGuideSteps[1].title)
        assertTrue(songs.songs.size >= 4)
        assertEquals("Clair de Lune", songs.songs.first().title)
    }
}
