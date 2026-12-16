package com.surdoplay.app.data.content

import android.content.Context
import com.surdoplay.app.BuildConfig
import com.surdoplay.app.data.model.ContentManifest
import com.surdoplay.app.data.model.LessonsBundle
import com.surdoplay.app.data.model.SongsBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

data class LoadedContent(
    val manifest: ContentManifest,
    val lessons: LessonsBundle,
    val songs: SongsBundle,
    val sourceLabel: String
)

data class OtaSyncResult(
    val updated: Boolean,
    val content: LoadedContent,
    val message: String
)

class ContentOtaRepository(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val otaDir: File
        get() = File(context.filesDir, "ota_content").apply { mkdirs() }

    private val rawBaseUrl: String
        get() = "https://raw.githubusercontent.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/${BuildConfig.GITHUB_BRANCH}/content"

    suspend fun loadLocalContent(): LoadedContent = withContext(Dispatchers.IO) {
        val otaManifestFile = File(otaDir, "manifest.json")
        val otaLessonsFile = File(otaDir, "lessons.json")
        val otaSongsFile = File(otaDir, "songs.json")

        if (otaManifestFile.exists() && otaLessonsFile.exists() && otaSongsFile.exists()) {
            runCatching {
                val manifest = json.decodeFromString<ContentManifest>(otaManifestFile.readText())
                val lessons = json.decodeFromString<LessonsBundle>(otaLessonsFile.readText())
                val songs = json.decodeFromString<SongsBundle>(otaSongsFile.readText())
                if (lessons.version >= 3 && lessons.tracks.isNotEmpty()) {
                    return@withContext LoadedContent(
                        manifest = manifest,
                        lessons = lessons,
                        songs = songs,
                        sourceLabel = "GitHub OTA Cache"
                    )
                }
            }
        }

        val bundledManifest = json.decodeFromString<ContentManifest>(readAsset("content/manifest.json"))
        val bundledLessons = json.decodeFromString<LessonsBundle>(readAsset("content/lessons.json"))
        val bundledSongs = json.decodeFromString<SongsBundle>(readAsset("content/songs.json"))

        LoadedContent(
            manifest = bundledManifest,
            lessons = bundledLessons,
            songs = bundledSongs,
            sourceLabel = "Bundled Offline"
        )
    }

    /**
     * Pulls updated lessons, chords, and songs directly from the GitHub repository without requiring an APK reinstall.
     */
    suspend fun syncFromGitHub(forceRefresh: Boolean = true): OtaSyncResult = withContext(Dispatchers.IO) {
        val current = loadLocalContent()
        val manifestRaw = fetchText("$rawBaseUrl/manifest.json")
        val remoteManifest = json.decodeFromString<ContentManifest>(manifestRaw)

        if (!forceRefresh && remoteManifest.contentVersion <= current.manifest.contentVersion) {
            return@withContext OtaSyncResult(
                updated = false,
                content = current,
                message = "Content v${current.manifest.contentVersion} is already up to date."
            )
        }

        val lessonsRaw = fetchText("$rawBaseUrl/${remoteManifest.lessonsFile}")
        val songsRaw = fetchText("$rawBaseUrl/${remoteManifest.songsFile}")

        // Validate JSON before touching cached files (atomic safety)
        val parsedLessons = json.decodeFromString<LessonsBundle>(lessonsRaw)
        if (parsedLessons.version < 3 || parsedLessons.tracks.isEmpty()) {
            throw IOException("Remote lessons curriculum is incompatible (version ${parsedLessons.version})")
        }
        val parsedSongs = json.decodeFromString<SongsBundle>(songsRaw)

        writeAtomically(File(otaDir, "manifest.json"), manifestRaw)
        writeAtomically(File(otaDir, "lessons.json"), lessonsRaw)
        writeAtomically(File(otaDir, "songs.json"), songsRaw)

        val updatedContent = LoadedContent(
            manifest = remoteManifest,
            lessons = parsedLessons,
            songs = parsedSongs,
            sourceLabel = "GitHub OTA Synced"
        )
        val verb = if (remoteManifest.contentVersion > current.manifest.contentVersion) {
            "Updated to Content v${remoteManifest.contentVersion}"
        } else {
            "Refreshed Content v${remoteManifest.contentVersion}"
        }
        OtaSyncResult(
            updated = true,
            content = updatedContent,
            message = "$verb (${parsedSongs.songs.size} songs, ${parsedLessons.totalLessonCount()} lessons)"
        )
    }

    private fun readAsset(path: String): String =
        context.assets.open(path).bufferedReader().use { it.readText() }

    private fun fetchText(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Cache-Control", "no-cache")
            .header("User-Agent", "Surdoplay-Android/${BuildConfig.VERSION_NAME}")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} fetching $url")
            }
            return response.body?.string() ?: throw IOException("Empty response body from $url")
        }
    }

    private fun writeAtomically(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content)
        if (!tmp.renameTo(target)) {
            target.writeText(content)
            tmp.delete()
        }
    }
}
