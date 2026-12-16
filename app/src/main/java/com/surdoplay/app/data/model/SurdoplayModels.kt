package com.surdoplay.app.data.model

import kotlinx.serialization.Serializable

enum class AppTab(val label: String) {
    HOME("Home"),
    PLAY("Play"),
    LESSONS("Lessons"),
    LIBRARY("Library")
}

enum class KeyboardSize(
    val keyCount: Int,
    val title: String,
    val subtitle: String,
    val startMidi: Int, // Lowest note (inclusive)
    val endMidi: Int    // Highest note (inclusive)
) {
    KEYS_25(25, "25 Keys", "2 Octaves", 48, 72),   // C3 .. C5
    KEYS_49(49, "49 Keys", "4 Octaves", 36, 84),   // C2 .. C6
    KEYS_61(61, "61 Keys", "5 Octaves", 36, 96);   // C2 .. C7

    companion object {
        fun fromKeyCount(count: Int): KeyboardSize =
            entries.firstOrNull { it.keyCount == count } ?: KEYS_49
    }
}

enum class InstrumentSound(val displayName: String, val nativeId: Int) {
    GRAND_PIANO("Grand Piano", 0),
    ELECTRIC_PIANO("Electric Piano", 1),
    STAGE_BASS("Stage Bass", 2);

    companion object {
        fun fromName(name: String): InstrumentSound =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: GRAND_PIANO
    }
}

enum class RhythmStyle(val displayName: String, val nativeId: Int) {
    OFF("Off", 0),
    SLOW_BALLAD("Slow Ballad", 1),
    POP("Pop", 2),
    ACOUSTIC("Acoustic", 3);

    companion object {
        fun fromName(name: String): RhythmStyle =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: OFF
    }
}

data class UserSettings(
    val keyboardSize: KeyboardSize = KeyboardSize.KEYS_49,
    val instrument: InstrumentSound = InstrumentSound.GRAND_PIANO,
    val autoBySong: Boolean = true,
    val rhythmStyle: RhythmStyle = RhythmStyle.OFF,
    val bpm: Int = 85,
    val keySizeZoom: Float = 0.52f,      // 0.0 (narrower, more keys) .. 1.0 (wider keys)
    val fitAllKeys: Boolean = false,
    val twoRowMode: Boolean = false,
    val doReMiLabels: Boolean = false,   // false = C3/D3/E3, true = Do/Re/Mi
    val bass: Float = 0.62f,
    val reverb: Float = 0.45f,
    val volume: Float = 0.78f,
    val showHandOverlay: Boolean = true
)

@Serializable
data class ContentManifest(
    val contentVersion: Int = 1,
    val updatedAt: String = "",
    val releaseNotes: String = "",
    val lessonsFile: String = "lessons.json",
    val songsFile: String = "songs.json"
)

@Serializable
data class RoadmapStep(
    val id: String,
    val number: Int,
    val title: String,
    val iconType: String,
    val status: String, // COMPLETED, CURRENT, LOCKED
    val description: String = ""
)

@Serializable
data class FingerNote(
    val midi: Int,
    val finger: Int
)

@Serializable
data class FingerGuideStep(
    val stepNumber: Int,
    val title: String,
    val subtitle: String,
    val handLabel: String,
    val instruction: String,
    val notes: List<FingerNote>
)

@Serializable
data class LessonsBundle(
    val version: Int = 1,
    val streakDays: Int = 14,
    val currentStepIndex: Int = 1,
    val completionPercent: Int = 25,
    val roadmapSteps: List<RoadmapStep> = emptyList(),
    val fingerGuideSteps: List<FingerGuideStep> = emptyList()
)

@Serializable
data class SongNoteEvent(
    val beat: Float,
    val durationBeats: Float,
    val chord: String,
    val midiNotes: List<Int>
)

@Serializable
data class SongItem(
    val id: String,
    val title: String,
    val artist: String,
    val chords: List<String>,
    val bpm: Int,
    val durationSeconds: Int = 180,
    val artworkStyle: String = "MOONLIGHT",
    val recommendedInstrument: String = "GRAND_PIANO",
    val recommendedRhythm: String = "SLOW_BALLAD",
    val isUploaded: Boolean = false,
    val isFavorite: Boolean = false,
    val events: List<SongNoteEvent> = emptyList()
)

@Serializable
data class SongsBundle(
    val version: Int = 1,
    val songs: List<SongItem> = emptyList()
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(val currentVersion: String) : AppUpdateState
    data class UpdateAvailable(
        val latestVersion: String,
        val releaseNotes: String,
        val downloadUrl: String,
        val assetName: String,
        val assetSizeBytes: Long
    ) : AppUpdateState
    data class Downloading(val progressPercent: Int) : AppUpdateState
    data class ReadyToInstall(val apkPath: String, val version: String) : AppUpdateState
    data class Error(val message: String) : AppUpdateState
}

sealed interface ContentOtaState {
    data class Idle(val version: Int, val source: String, val updatedAt: String) : ContentOtaState
    data object Syncing : ContentOtaState
    data class Synced(val version: Int, val message: String, val updatedAt: String) : ContentOtaState
    data class Error(val message: String) : ContentOtaState
}
