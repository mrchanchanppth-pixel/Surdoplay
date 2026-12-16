package com.surdoplay.app.data.content

import android.content.Context
import com.surdoplay.app.data.model.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Local persistence for user-imported & AI-scanned songs (JSON metadata + note events + chords + BPM + audio path).
 * Enables instant replay under Library -> Uploaded without re-scanning, plus clean deletion.
 */
class ScannedSongsRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        prettyPrint = false
    }

    private val storageFile: File
        get() = File(File(context.filesDir, "scanned_songs").apply { mkdirs() }, "scanned_songs.json")

    suspend fun loadAll(): List<SongItem> = withContext(Dispatchers.IO) {
        val file = storageFile
        if (!file.exists()) return@withContext emptyList()
        runCatching {
            json.decodeFromString<List<SongItem>>(file.readText())
        }.getOrDefault(emptyList())
    }

    suspend fun saveSong(song: SongItem): List<SongItem> = withContext(Dispatchers.IO) {
        val current = loadAll().filterNot { it.id == song.id }
        val updated = listOf(song) + current
        writeAtomically(storageFile, json.encodeToString(updated))
        updated
    }

    suspend fun deleteSong(songId: String): List<SongItem> = withContext(Dispatchers.IO) {
        val all = loadAll()
        val target = all.firstOrNull { it.id == songId }
        target?.localAudioPath?.let { path ->
            runCatching {
                val f = File(path)
                if (f.exists()) f.delete()
            }
        }
        val remaining = all.filterNot { it.id == songId }
        writeAtomically(storageFile, json.encodeToString(remaining))
        remaining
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
