package com.surdoplay.app.viewmodel

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.surdoplay.app.BuildConfig
import com.surdoplay.app.audio.AudioEngine
import com.surdoplay.app.audio.OboeAudioEngineBridge
import com.surdoplay.app.data.content.ContentOtaRepository
import com.surdoplay.app.data.content.ScannedSongsRepository
import com.surdoplay.app.data.model.AppLanguage
import com.surdoplay.app.data.model.AppTab
import com.surdoplay.app.data.model.AppUpdateState
import com.surdoplay.app.data.model.ContentOtaState
import com.surdoplay.app.data.model.InstrumentSound
import com.surdoplay.app.data.model.KeyboardSize
import com.surdoplay.app.data.model.LessonProgress
import com.surdoplay.app.data.model.LessonProgressMath
import com.surdoplay.app.data.model.LessonsBundle
import com.surdoplay.app.data.model.PianoMath
import com.surdoplay.app.data.model.RhythmStyle
import com.surdoplay.app.data.model.ScanProgressState
import com.surdoplay.app.data.model.SongItem
import com.surdoplay.app.data.model.SongsBundle
import com.surdoplay.app.data.model.UserSettings
import com.surdoplay.app.data.prefs.UserPreferencesRepository
import com.surdoplay.app.data.reminder.DailyReminderScheduler
import com.surdoplay.app.data.update.GitHubAppUpdater
import com.surdoplay.app.scanner.AudioFileDecoder
import com.surdoplay.app.scanner.BasicPitchScanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

enum class PlaySheet {
    NONE,
    INSTRUMENT,
    RHYTHM
}

sealed interface SurdoRoute {
    data class MainTab(val tab: AppTab) : SurdoRoute
    data object Settings : SurdoRoute
    data class LessonTrack(val trackId: String) : SurdoRoute
    data class LessonPractice(val trackId: String, val lessonId: String) : SurdoRoute
    data class UploadScan(val songId: String? = null) : SurdoRoute
}

data class SurdoUiState(
    val route: SurdoRoute = SurdoRoute.MainTab(AppTab.HOME),
    val settings: UserSettings = UserSettings(),
    val lessonProgress: LessonProgress = LessonProgress(),
    val scrollFraction: Float = 0.38f,
    val activePlaySheet: PlaySheet = PlaySheet.NONE,
    val isSettingsOpen: Boolean = false,
    val lessons: LessonsBundle = LessonsBundle(),
    val songs: SongsBundle = SongsBundle(),
    val favoriteSongIds: Set<String> = emptySet(),
    val activeScanSong: SongItem? = null,
    val uploadedAudioLabel: String? = null,
    val scanProgressState: ScanProgressState = ScanProgressState.Idle,
    val appUpdateState: AppUpdateState = AppUpdateState.Idle,
    val contentOtaState: ContentOtaState = ContentOtaState.Idle(3, "Bundled Offline", ""),
    val statusBanner: String? = null
)

class SurdoplayViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = UserPreferencesRepository(application)
    private val contentRepo = ContentOtaRepository(application)
    private val scannedSongsRepo = ScannedSongsRepository(application)
    private val basicPitchScanner = BasicPitchScanner(application)
    private val appUpdater = GitHubAppUpdater(application)
    val audioEngine: AudioEngine = OboeAudioEngineBridge()

    private val _uiState = MutableStateFlow(SurdoUiState())
    val uiState: StateFlow<SurdoUiState> = _uiState.asStateFlow()

    /**
     * Dedicated Compose SnapshotState for currently pressed MIDI notes.
     * Reading [pressedMidiNotesState.value] inside Canvas draw scopes avoids recomposing
     * parent screens at 90Hz/120Hz during fast multi-touch chords!
     */
    private val _pressedMidiNotesState = mutableStateOf<Set<Int>>(emptySet())
    val pressedMidiNotesState: State<Set<Int>> get() = _pressedMidiNotesState

    private var sheetSnapshotSettings: UserSettings? = null
    private var testChordJob: Job? = null
    private var scanJob: Job? = null
    private var catalogSongs: List<SongItem> = emptyList()
    private var savedUploadedSongs: List<SongItem> = emptyList()

    init {
        observeSettings()
        observeLessonProgress()
        loadInitialContent()
    }

    private fun observeSettings() {
        viewModelScope.launch {
            prefsRepo.settingsFlow.collect { persisted ->
                val route = _uiState.value.route
                val effectiveSettings = if (route != SurdoRoute.MainTab(AppTab.PLAY)) {
                    persisted.copy(rhythmStyle = RhythmStyle.OFF)
                } else {
                    persisted
                }
                _uiState.update { it.copy(settings = effectiveSettings) }
                applyAudioSettings(effectiveSettings)
            }
        }
    }

    private fun observeLessonProgress() {
        viewModelScope.launch {
            prefsRepo.lessonProgressFlow.collect { progress ->
                _uiState.update { it.copy(lessonProgress = progress) }
            }
        }
    }

    private fun applyAudioSettings(settings: UserSettings) {
        audioEngine.setInstrument(settings.instrument)
        audioEngine.setRhythmStyle(settings.rhythmStyle)
        audioEngine.setBpm(settings.bpm)
        audioEngine.setBass(settings.bass)
        audioEngine.setReverb(settings.reverb)
        audioEngine.setVolume(settings.volume)
    }

    private fun loadInitialContent() {
        viewModelScope.launch {
            savedUploadedSongs = runCatching { scannedSongsRepo.loadAll() }.getOrDefault(emptyList())
            runCatching { contentRepo.loadLocalContent() }
                .onSuccess { loaded ->
                    catalogSongs = loaded.songs.songs
                    val mergedSongs = mergeSongs(savedUploadedSongs, catalogSongs)
                    val defaultFavs = mergedSongs.filter { it.isFavorite }.map { it.id }.toSet()
                    val defaultUpload = savedUploadedSongs.firstOrNull()
                        ?: mergedSongs.firstOrNull { it.isUploaded }
                        ?: mergedSongs.firstOrNull()
                    _uiState.update { state ->
                        state.copy(
                            lessons = loaded.lessons,
                            songs = loaded.songs.copy(songs = mergedSongs),
                            favoriteSongIds = state.favoriteSongIds.ifEmpty { defaultFavs },
                            activeScanSong = state.activeScanSong ?: defaultUpload,
                            contentOtaState = ContentOtaState.Idle(
                                version = loaded.manifest.contentVersion,
                                source = loaded.sourceLabel,
                                updatedAt = loaded.manifest.updatedAt
                            )
                        )
                    }
                }
        }
    }

    private fun mergeSongs(uploaded: List<SongItem>, catalog: List<SongItem>): List<SongItem> {
        val uploadedIds = uploaded.map { it.id }.toSet()
        return uploaded + catalog.filterNot { it.id in uploadedIds }
    }

    fun startAudioEngine() {
        audioEngine.start()
        val current = _uiState.value.settings
        val safeSettings = if (_uiState.value.route != SurdoRoute.MainTab(AppTab.PLAY)) {
            current.copy(rhythmStyle = RhythmStyle.OFF)
        } else {
            current
        }
        applyAudioSettings(safeSettings)
    }

    fun stopAudioEngine() {
        testChordJob?.cancel()
        audioEngine.allNotesOff()
        audioEngine.setRhythmStyle(RhythmStyle.OFF)
        audioEngine.stop()
        _pressedMidiNotesState.value = emptySet()
    }

    // --- Piano Key Interaction (90Hz hot path, zero parent recomposition) ---
    fun onKeyPressed(midiNote: Int, velocity: Float = 0.88f) {
        audioEngine.noteOn(midiNote, velocity)
        val current = _pressedMidiNotesState.value
        if (midiNote !in current) {
            _pressedMidiNotesState.value = current + midiNote
        }
    }

    fun onKeyReleased(midiNote: Int) {
        audioEngine.noteOff(midiNote)
        val current = _pressedMidiNotesState.value
        if (midiNote in current) {
            _pressedMidiNotesState.value = current - midiNote
        }
    }

    fun stopAllAudioAndRhythm() {
        testChordJob?.cancel()
        audioEngine.allNotesOff()
        audioEngine.setRhythmStyle(RhythmStyle.OFF)
        _pressedMidiNotesState.value = emptySet()
        val wasRhythmOn = _uiState.value.settings.rhythmStyle != RhythmStyle.OFF
        _uiState.update { state ->
            state.copy(settings = state.settings.copy(rhythmStyle = RhythmStyle.OFF))
        }
        if (wasRhythmOn) {
            viewModelScope.launch {
                prefsRepo.updateSettings { it.copy(rhythmStyle = RhythmStyle.OFF) }
            }
        }
    }

    /**
     * Plays a brief C Major preview chord in Settings so the user immediately hears
     * live Bass, Reverb, and Volume DSP changes in the native C++ Oboe engine.
     */
    fun playTestChord() {
        testChordJob?.cancel()
        testChordJob = viewModelScope.launch {
            val chord = listOf(48, 60, 64, 67) // C3 + C4 + E4 + G4 (showcases Bass & Reverb clearly!)
            audioEngine.allNotesOff()
            chord.forEach { midi ->
                audioEngine.noteOn(midi, 0.88f)
                delay(45L)
            }
            delay(850L)
            chord.forEach { midi -> audioEngine.noteOff(midi) }
        }
    }

    // --- Navigation ---
    fun selectTab(tab: AppTab) {
        stopAllAudioAndRhythm()
        sheetSnapshotSettings = null
        _uiState.update {
            it.copy(
                route = SurdoRoute.MainTab(tab),
                activePlaySheet = PlaySheet.NONE,
                isSettingsOpen = false
            )
        }
    }

    fun openSettings() {
        stopAllAudioAndRhythm()
        sheetSnapshotSettings = null
        _uiState.update { it.copy(isSettingsOpen = true, activePlaySheet = PlaySheet.NONE) }
    }

    fun closeSettings() {
        testChordJob?.cancel()
        audioEngine.allNotesOff()
        _uiState.update { it.copy(isSettingsOpen = false) }
    }

    fun setLanguage(language: AppLanguage) {
        updateSettings { it.copy(language = language) }
    }

    fun setDailyReminderEnabled(enabled: Boolean) {
        DailyReminderScheduler.setEnabled(getApplication(), enabled)
        updateSettings { it.copy(dailyReminderEnabled = enabled) }
    }

    fun resetKeyboardAndAudioDefaults() {
        updateSettings { it.withDefaultKeyboardAndAudio() }
    }

    fun resetLessonProgress() {
        _uiState.update { it.copy(lessonProgress = LessonProgress()) }
        viewModelScope.launch {
            prefsRepo.resetLessonProgress()
        }
    }

    fun openLessonTrack(trackId: String) {
        stopAllAudioAndRhythm()
        _uiState.update { it.copy(route = SurdoRoute.LessonTrack(trackId)) }
    }

    fun closeLessonTrack() {
        stopAllAudioAndRhythm()
        _uiState.update { it.copy(route = SurdoRoute.MainTab(AppTab.LESSONS)) }
    }

    fun openLessonPractice(trackId: String, lessonId: String) {
        stopAllAudioAndRhythm()
        _uiState.update { it.copy(route = SurdoRoute.LessonPractice(trackId, lessonId)) }
    }

    fun closeLessonPractice(trackId: String) {
        stopAllAudioAndRhythm()
        _uiState.update { it.copy(route = SurdoRoute.LessonTrack(trackId)) }
    }

    fun recordLessonRoundPassed(lessonId: String, roundNumber: Int) {
        val clampedRound = roundNumber.coerceIn(1, 3)
        val today = LocalDate.now().toEpochDay()

        // Immediate optimistic UI update so mastery rings & streak update without frame delay
        _uiState.update { state ->
            val current = state.lessonProgress
            val existingRound = current.lessonRounds[lessonId] ?: 0
            val nextRound = maxOf(existingRound, clampedRound)
            val nextRounds = current.lessonRounds + (lessonId to nextRound)
            val nextMastered = if (nextRound >= 3) {
                current.masteredLessonIds + lessonId
            } else {
                current.masteredLessonIds
            }
            val (nextStreak, nextDay) = LessonProgressMath.updateDailyStreak(
                currentStreak = current.streakDays,
                lastPracticeEpochDay = current.lastPracticeEpochDay,
                todayEpochDay = today
            )
            state.copy(
                lessonProgress = LessonProgress(
                    masteredLessonIds = nextMastered,
                    lessonRounds = nextRounds,
                    streakDays = nextStreak,
                    lastPracticeEpochDay = nextDay
                )
            )
        }

        viewModelScope.launch {
            prefsRepo.recordLessonRoundPassed(lessonId, clampedRound, today)
        }
    }

    fun openUploadScan(song: SongItem? = null) {
        stopAllAudioAndRhythm()
        val chosen = song ?: _uiState.value.songs.songs.firstOrNull { it.isUploaded }
            ?: _uiState.value.songs.songs.firstOrNull()
        if (song != null && _uiState.value.settings.autoBySong) {
            applyAutoSongSettings(song)
        }
        _uiState.update {
            it.copy(
                activeScanSong = chosen,
                route = SurdoRoute.UploadScan(chosen?.id)
            )
        }
    }

    fun closeUploadScan() {
        stopAllAudioAndRhythm()
        _uiState.update { it.copy(route = SurdoRoute.MainTab(AppTab.LIBRARY)) }
    }

    fun handleUploadedAudioUri(uri: Uri) {
        if (_uiState.value.scanProgressState is ScanProgressState.Scanning) return
        stopAllAudioAndRhythm()
        val fileName = AudioFileDecoder.resolveFileName(getApplication(), uri)
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    scanProgressState = ScanProgressState.Scanning(
                        fileName = fileName,
                        stageLabel = "Extracting audio...",
                        progress = 0.03f
                    )
                )
            }
            runCatching {
                basicPitchScanner.scanUri(uri) { stage, progress ->
                    _uiState.update {
                        it.copy(
                            scanProgressState = ScanProgressState.Scanning(
                                fileName = fileName,
                                stageLabel = stage,
                                progress = progress
                            )
                        )
                    }
                }
            }.onSuccess { scannedSong ->
                savedUploadedSongs = scannedSongsRepo.saveSong(scannedSong)
                val merged = mergeSongs(savedUploadedSongs, catalogSongs)
                _uiState.update { state ->
                    state.copy(
                        songs = state.songs.copy(songs = merged),
                        activeScanSong = scannedSong,
                        uploadedAudioLabel = scannedSong.title,
                        scanProgressState = ScanProgressState.Idle,
                        route = SurdoRoute.UploadScan(scannedSong.id),
                        statusBanner = "Scanned \"${scannedSong.title}\" • ${scannedSong.detectedKey} • ${scannedSong.bpm} BPM (${scannedSong.events.size} note events)"
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) {
                    _uiState.update { it.copy(scanProgressState = ScanProgressState.Idle) }
                } else {
                    _uiState.update {
                        it.copy(
                            scanProgressState = ScanProgressState.Error(
                                err.message ?: "Unable to decode or transcribe selected media file."
                            )
                        )
                    }
                }
            }
        }
    }

    fun cancelActiveScan() {
        scanJob?.cancel()
        scanJob = null
        _uiState.update { it.copy(scanProgressState = ScanProgressState.Idle) }
    }

    fun dismissScanError() {
        _uiState.update { it.copy(scanProgressState = ScanProgressState.Idle) }
    }

    fun deleteUploadedSong(songId: String) {
        viewModelScope.launch {
            savedUploadedSongs = scannedSongsRepo.deleteSong(songId)
            val merged = mergeSongs(savedUploadedSongs, catalogSongs)
            _uiState.update { state ->
                val nextActive = if (state.activeScanSong?.id == songId) {
                    savedUploadedSongs.firstOrNull() ?: merged.firstOrNull()
                } else {
                    state.activeScanSong
                }
                state.copy(
                    songs = state.songs.copy(songs = merged),
                    activeScanSong = nextActive,
                    favoriteSongIds = state.favoriteSongIds - songId
                )
            }
        }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    // --- Keyboard Size & Octave Viewport ---
    fun selectKeyboardSize(size: KeyboardSize) {
        val defaultFraction = when (size) {
            KeyboardSize.KEYS_25 -> 0.0f
            KeyboardSize.KEYS_49 -> 0.42f
            KeyboardSize.KEYS_61 -> 0.32f
        }
        _uiState.update {
            it.copy(
                settings = it.settings.copy(keyboardSize = size),
                scrollFraction = defaultFraction
            )
        }
        viewModelScope.launch {
            prefsRepo.updateSettings { it.copy(keyboardSize = size) }
        }
    }

    fun updateScrollFraction(fraction: Float) {
        _uiState.update { it.copy(scrollFraction = fraction.coerceIn(0f, 1f)) }
    }

    fun shiftOctave(direction: Int) {
        val state = _uiState.value
        val totalWhites = PianoMath.whiteKeysInRange(
            state.settings.keyboardSize.startMidi,
            state.settings.keyboardSize.endMidi
        ).size
        val visibleWhites = PianoMath.visibleWhiteKeyCount(
            totalWhites,
            state.settings.keySizeZoom,
            state.settings.fitAllKeys
        )
        val maxShift = (totalWhites - visibleWhites).coerceAtLeast(1)
        val step = (7f / maxShift.toFloat()).coerceAtMost(1f)
        updateScrollFraction(state.scrollFraction + direction * step)
    }

    // --- Separate Play Modal Sheets ---
    fun openPlaySheet(sheet: PlaySheet) {
        sheetSnapshotSettings = _uiState.value.settings
        _uiState.update { it.copy(activePlaySheet = sheet) }
    }

    fun dismissPlaySheetKeepChanges() {
        sheetSnapshotSettings = null
        _uiState.update { it.copy(activePlaySheet = PlaySheet.NONE) }
    }

    fun cancelPlaySheet() {
        val snapshot = sheetSnapshotSettings
        sheetSnapshotSettings = null
        if (snapshot != null) {
            _uiState.update {
                it.copy(
                    settings = snapshot,
                    activePlaySheet = PlaySheet.NONE
                )
            }
            applyAudioSettings(snapshot)
            viewModelScope.launch {
                prefsRepo.updateSettings {
                    it.copy(
                        instrument = snapshot.instrument,
                        autoBySong = snapshot.autoBySong,
                        rhythmStyle = snapshot.rhythmStyle,
                        bpm = snapshot.bpm
                    )
                }
            }
        } else {
            _uiState.update { it.copy(activePlaySheet = PlaySheet.NONE) }
        }
    }

    fun selectInstrumentManually(instrument: InstrumentSound) {
        audioEngine.setInstrument(instrument)
        _uiState.update { state ->
            state.copy(
                settings = state.settings.copy(
                    instrument = instrument,
                    autoBySong = false
                )
            )
        }
        viewModelScope.launch {
            prefsRepo.updateSettings {
                it.copy(
                    instrument = instrument,
                    autoBySong = false
                )
            }
        }
    }

    fun setAutoBySong(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(settings = state.settings.copy(autoBySong = enabled))
        }
        viewModelScope.launch {
            prefsRepo.updateSettings { it.copy(autoBySong = enabled) }
        }
    }

    fun selectRhythmStyle(rhythmStyle: RhythmStyle) {
        audioEngine.setRhythmStyle(rhythmStyle)
        _uiState.update { state ->
            state.copy(settings = state.settings.copy(rhythmStyle = rhythmStyle))
        }
        viewModelScope.launch {
            prefsRepo.updateSettings { it.copy(rhythmStyle = rhythmStyle) }
        }
    }

    fun setBpm(bpm: Int) {
        val clamped = bpm.coerceIn(40, 200)
        audioEngine.setBpm(clamped)
        _uiState.update { state ->
            state.copy(settings = state.settings.copy(bpm = clamped))
        }
        viewModelScope.launch {
            prefsRepo.updateSettings { it.copy(bpm = clamped) }
        }
    }

    private fun applyAutoSongSettings(song: SongItem) {
        val instrument = InstrumentSound.fromName(song.recommendedInstrument)
        val songBpm = song.bpm.coerceIn(40, 200)
        audioEngine.setInstrument(instrument)
        audioEngine.setBpm(songBpm)
        _uiState.update { state ->
            state.copy(
                settings = state.settings.copy(
                    instrument = instrument,
                    bpm = songBpm
                )
            )
        }
        viewModelScope.launch {
            prefsRepo.updateSettings {
                it.copy(
                    instrument = instrument,
                    bpm = songBpm
                )
            }
        }
    }

    // --- Settings Screen Controls (Live + Persisted) ---
    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        val next = transform(_uiState.value.settings)
        _uiState.update { it.copy(settings = next) }
        applyAudioSettings(next)
        viewModelScope.launch {
            prefsRepo.updateSettings(transform)
        }
    }

    fun toggleFavoriteSong(songId: String) {
        _uiState.update { state ->
            val updated = if (songId in state.favoriteSongIds) {
                state.favoriteSongIds - songId
            } else {
                state.favoriteSongIds + songId
            }
            state.copy(favoriteSongIds = updated)
        }
    }

    // --- Dual Update System: 1) Content OTA ---
    fun syncContentOta() {
        if (_uiState.value.contentOtaState is ContentOtaState.Syncing) return
        viewModelScope.launch {
            _uiState.update { it.copy(contentOtaState = ContentOtaState.Syncing) }
            runCatching { contentRepo.syncFromGitHub(forceRefresh = true) }
                .onSuccess { result ->
                    catalogSongs = result.content.songs.songs
                    val merged = mergeSongs(savedUploadedSongs, catalogSongs)
                    _uiState.update { state ->
                        state.copy(
                            lessons = result.content.lessons,
                            songs = result.content.songs.copy(songs = merged),
                            contentOtaState = ContentOtaState.Synced(
                                version = result.content.manifest.contentVersion,
                                message = result.message,
                                updatedAt = result.content.manifest.updatedAt
                            )
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            contentOtaState = ContentOtaState.Error(
                                err.message ?: "Unable to reach GitHub content repository."
                            )
                        )
                    }
                }
        }
    }

    // --- Dual Update System: 2) Core App APK Updater ---
    fun checkForAppUpdate() {
        if (_uiState.value.appUpdateState is AppUpdateState.Checking ||
            _uiState.value.appUpdateState is AppUpdateState.Downloading
        ) return
        viewModelScope.launch {
            _uiState.update { it.copy(appUpdateState = AppUpdateState.Checking) }
            runCatching { appUpdater.checkForUpdate() }
                .onSuccess { result ->
                    if (result.hasUpdate && result.downloadUrl != null && result.assetName != null) {
                        _uiState.update {
                            it.copy(
                                appUpdateState = AppUpdateState.UpdateAvailable(
                                    latestVersion = result.latestVersion,
                                    releaseNotes = result.releaseNotes,
                                    downloadUrl = result.downloadUrl,
                                    assetName = result.assetName,
                                    assetSizeBytes = result.assetSizeBytes
                                )
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(appUpdateState = AppUpdateState.UpToDate(BuildConfig.VERSION_NAME))
                        }
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            appUpdateState = AppUpdateState.Error(
                                err.message ?: "Failed to check GitHub Releases."
                            )
                        )
                    }
                }
        }
    }

    fun downloadAndInstallAppUpdate() {
        val available = _uiState.value.appUpdateState as? AppUpdateState.UpdateAvailable ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(appUpdateState = AppUpdateState.Downloading(0)) }
            runCatching {
                appUpdater.downloadApk(available.downloadUrl) { pct ->
                    _uiState.update { it.copy(appUpdateState = AppUpdateState.Downloading(pct)) }
                }
            }.onSuccess { apkFile ->
                _uiState.update {
                    it.copy(
                        appUpdateState = AppUpdateState.ReadyToInstall(
                            apkPath = apkFile.absolutePath,
                            version = available.latestVersion
                        )
                    )
                }
                appUpdater.triggerApkInstall(apkFile)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        appUpdateState = AppUpdateState.Error(
                            err.message ?: "APK download failed."
                        )
                    )
                }
            }
        }
    }

    fun triggerDownloadedApkInstall() {
        val ready = _uiState.value.appUpdateState as? AppUpdateState.ReadyToInstall ?: return
        val file = File(ready.apkPath)
        if (file.exists()) {
            appUpdater.triggerApkInstall(file)
        } else {
            _uiState.update {
                it.copy(appUpdateState = AppUpdateState.Error("Downloaded APK not found; check again."))
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        testChordJob?.cancel()
        scanJob?.cancel()
        audioEngine.stop()
    }
}
