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
    val startMidi: Int,
    val endMidi: Int
) {
    KEYS_25(25, "25 Keys", "2 Octaves", 48, 72),
    KEYS_49(49, "49 Keys", "4 Octaves", 36, 84),
    KEYS_61(61, "61 Keys", "5 Octaves", 36, 96);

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

enum class AppLanguage(val displayName: String) {
    ENGLISH("English"),
    KHMER("ភាសាខ្មែរ");

    companion object {
        fun fromName(name: String): AppLanguage =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: ENGLISH
    }
}

data class UserSettings(
    val keyboardSize: KeyboardSize = KeyboardSize.KEYS_49,
    val instrument: InstrumentSound = InstrumentSound.GRAND_PIANO,
    val autoBySong: Boolean = true,
    val rhythmStyle: RhythmStyle = RhythmStyle.OFF,
    val bpm: Int = 85,
    val keySizeZoom: Float = 0.52f,
    val fitAllKeys: Boolean = false,
    val twoRowMode: Boolean = false,
    val doReMiLabels: Boolean = false,
    val bass: Float = 0.62f,
    val reverb: Float = 0.45f,
    val volume: Float = 0.78f,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val keepScreenAwake: Boolean = true,
    val dailyReminderEnabled: Boolean = false
) {
    fun withDefaultKeyboardAndAudio(): UserSettings = copy(
        keySizeZoom = 0.52f,
        fitAllKeys = false,
        twoRowMode = false,
        doReMiLabels = false,
        bass = 0.62f,
        reverb = 0.45f,
        volume = 0.78f
    )
}

data class LessonProgress(
    val masteredLessonIds: Set<String> = emptySet(),
    val lessonRounds: Map<String, Int> = emptyMap(),
    val streakDays: Int = 0,
    val lastPracticeEpochDay: Long = 0L
)

@Serializable
data class ContentManifest(
    val contentVersion: Int = 3,
    val updatedAt: String = "",
    val releaseNotes: String = "",
    val lessonsFile: String = "lessons.json",
    val songsFile: String = "songs.json"
)

@Serializable
enum class LessonTrackMode {
    ONE_FINGER_MELODY,
    TWO_THUMB_SPLIT,
    EASY_POP_CHORDS,
    FULL_SONG_PRACTICE
}

@Serializable
data class LessonChordPad(
    val label: String,
    val midiNotes: List<Int>
)

@Serializable
data class LessonStepEvent(
    val midiNotes: List<Int>,
    val badges: Map<Int, String> = emptyMap(),
    val chordLabel: String? = null,
    val beatDuration: Float = 1f,
    val sectionLabel: String? = null,
    val promptEn: String = "",
    val promptKm: String = ""
) {
    fun promptFor(language: AppLanguage): String =
        if (language == AppLanguage.KHMER && promptKm.isNotBlank()) promptKm else promptEn
}

@Serializable
data class CurriculumLesson(
    val id: String,
    val number: Int,
    val titleEn: String,
    val titleKm: String = "",
    val subtitleEn: String = "",
    val subtitleKm: String = "",
    val instructionEn: String = "",
    val instructionKm: String = "",
    val bpm: Int = 72,
    val targetTempoRatio: Float = 1.0f,
    val keyboardStartMidi: Int = 48,
    val keyboardEndMidi: Int = 72,
    val recommendedLayout: String = "25 / 49 Keys",
    val chordPads: List<LessonChordPad> = emptyList(),
    val steps: List<LessonStepEvent> = emptyList()
) {
    fun titleFor(language: AppLanguage): String =
        if (language == AppLanguage.KHMER && titleKm.isNotBlank()) titleKm else titleEn

    fun subtitleFor(language: AppLanguage): String =
        if (language == AppLanguage.KHMER && subtitleKm.isNotBlank()) subtitleKm else subtitleEn

    fun instructionFor(language: AppLanguage): String =
        if (language == AppLanguage.KHMER && instructionKm.isNotBlank()) instructionKm else instructionEn
}

@Serializable
data class LessonTrack(
    val id: String,
    val order: Int,
    val mode: LessonTrackMode,
    val iconType: String = "MELODY",
    val titleEn: String,
    val titleKm: String = "",
    val subtitleEn: String = "",
    val subtitleKm: String = "",
    val lessons: List<CurriculumLesson> = emptyList()
) {
    fun titleFor(language: AppLanguage): String =
        if (language == AppLanguage.KHMER && titleKm.isNotBlank()) titleKm else titleEn

    fun subtitleFor(language: AppLanguage): String =
        if (language == AppLanguage.KHMER && subtitleKm.isNotBlank()) subtitleKm else subtitleEn
}

@Serializable
data class LessonsBundle(
    val version: Int = 3,
    val tracks: List<LessonTrack> = emptyList()
) {
    fun totalLessonCount(): Int = tracks.sumOf { it.lessons.size }

    fun findTrack(trackId: String): LessonTrack? =
        tracks.firstOrNull { it.id == trackId }

    fun findLesson(trackId: String, lessonId: String): CurriculumLesson? =
        findTrack(trackId)?.lessons?.firstOrNull { it.id == lessonId }
}

@Serializable
enum class ArrangementMode {
    EASY,
    BALLAD,
    FULL
}

@Serializable
data class TimedChord(
    val startTimeMs: Long,
    val endTimeMs: Long,
    val chord: String,
    val midiNotes: List<Int>
)

@Serializable
data class SongNoteEvent(
    val beat: Float,
    val durationBeats: Float,
    val chord: String,
    val midiNotes: List<Int>,
    val startTimeMs: Long = 0L,
    val durationMs: Long = 0L,
    val leftHandMidiNotes: List<Int> = emptyList(),
    val rightHandMidiNotes: List<Int> = emptyList()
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
    val detectedKey: String = "",
    val localAudioPath: String? = null,
    val waveformBars: List<Float> = emptyList(),
    val chordTimeline: List<TimedChord> = emptyList(),
    val events: List<SongNoteEvent> = emptyList(),
    val defaultArrangement: ArrangementMode = ArrangementMode.EASY,
    val easyEvents: List<SongNoteEvent> = emptyList(),
    val balladEvents: List<SongNoteEvent> = emptyList()
)

sealed interface ScanProgressState {
    data object Idle : ScanProgressState
    data class Scanning(
        val fileName: String,
        val stageLabel: String,
        val progress: Float
    ) : ScanProgressState
    data class Error(val message: String) : ScanProgressState
}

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
