package com.surdoplay.app.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.surdoplay.app.BuildConfig
import com.surdoplay.app.audio.AudioEngine
import com.surdoplay.app.audio.OboeAudioEngineBridge
import com.surdoplay.app.data.content.ContentOtaRepository
import com.surdoplay.app.data.model.AppTab
import com.surdoplay.app.data.model.AppUpdateState
import com.surdoplay.app.data.model.ContentOtaState
import com.surdoplay.app.data.model.InstrumentSound
import com.surdoplay.app.data.model.KeyboardSize
import com.surdoplay.app.data.model.LessonsBundle
import com.surdoplay.app.data.model.PianoMath
import com.surdoplay.app.data.model.RhythmStyle
import com.surdoplay.app.data.model.SongItem
import com.surdoplay.app.data.model.SongsBundle
import com.surdoplay.app.data.model.UserSettings
import com.surdoplay.app.data.prefs.UserPreferencesRepository
import com.surdoplay.app.data.update.GitHubAppUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class PlaySheet {
    NONE,
    INSTRUMENT,
    RHYTHM
}

sealed interface SurdoRoute {
    data class MainTab(val tab: AppTab) : SurdoRoute
    data object Settings : SurdoRoute
    data class FingerGuide(val stepIndex: Int = 1) : SurdoRoute
    data class UploadScan(val songId: String? = null) : SurdoRoute
}

data class SurdoUiState(
    val route: SurdoRoute = SurdoRoute.MainTab(AppTab.HOME),
    val settings: UserSettings = UserSettings(),
    val scrollFraction: Float = 0.38f,
    val activePlaySheet: PlaySheet = PlaySheet.NONE,
    val pressedMidiNotes: Set<Int> = emptySet(),
    val lessons: LessonsBundle = LessonsBundle(),
    val songs: SongsBundle = SongsBundle(),
    val favoriteSongIds: Set<String> = emptySet(),
    val activeScanSong: SongItem? = null,
    val uploadedAudioLabel: String? = null,
    val appUpdateState: AppUpdateState = AppUpdateState.Idle,
    val contentOtaState: ContentOtaState = ContentOtaState.Idle(1, "Bundled Offline", ""),
    val statusBanner: String? = null
)

class SurdoplayViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = UserPreferencesRepository(application)
    private val contentRepo = ContentOtaRepository(application)
    private val appUpdater = GitHubAppUpdater(application)
    val audioEngine: AudioEngine = OboeAudioEngineBridge()

    private val _uiState = MutableStateFlow(SurdoUiState())
    val uiState: StateFlow<SurdoUiState> = _uiState.asStateFlow()

    // Snapshot captured when opening a Play modal sheet so Cancel cleanly reverts
    private var sheetSnapshotSettings: UserSettings? = null

    init {
        observeSettings()
        loadInitialContent()
    }

    private fun observeSettings() {
        viewModelScope.launch {
            prefsRepo.settingsFlow.collect { persisted ->
                // Guard: never let persisted rhythm auto-play when outside the Play screen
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
            runCatching { contentRepo.loadLocalContent() }
                .onSuccess { loaded ->
                    val defaultFavs = loaded.songs.songs.filter { it.isFavorite }.map { it.id }.toSet()
                    val defaultUpload = loaded.songs.songs.firstOrNull { it.isUploaded }
                        ?: loaded.songs.songs.firstOrNull()
                    _uiState.update { state ->
                        state.copy(
                            lessons = loaded.lessons,
                            songs = loaded.songs,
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
        audioEngine.allNotesOff()
        audioEngine.setRhythmStyle(RhythmStyle.OFF)
        audioEngine.stop()
        _uiState.update { it.copy(pressedMidiNotes = emptySet()) }
    }

    // --- Piano Key Interaction ---
    fun onKeyPressed(midiNote: Int, velocity: Float = 0.88f) {
        audioEngine.noteOn(midiNote, velocity)
        _uiState.update { it.copy(pressedMidiNotes = it.pressedMidiNotes + midiNote) }
    }

    fun onKeyReleased(midiNote: Int) {
        audioEngine.noteOff(midiNote)
        _uiState.update { it.copy(pressedMidiNotes = it.pressedMidiNotes - midiNote) }
    }

    fun releaseAllKeys() {
        audioEngine.allNotesOff()
        _uiState.update { it.copy(pressedMidiNotes = emptySet()) }
    }

    /**
     * Immediately stops all active notes AND Auto Rhythm so audio never keeps playing
     * when navigating back or switching away from Play / Upload & Scan screens.
     */
    fun stopAllAudioAndRhythm() {
        audioEngine.allNotesOff()
        audioEngine.setRhythmStyle(RhythmStyle.OFF)
        val wasRhythmOn = _uiState.value.settings.rhythmStyle != RhythmStyle.OFF
        _uiState.update { state ->
            state.copy(
                pressedMidiNotes = emptySet(),
                settings = state.settings.copy(rhythmStyle = RhythmStyle.OFF)
            )
        }
        if (wasRhythmOn) {
            viewModelScope.launch {
                prefsRepo.updateSettings { it.copy(rhythmStyle = RhythmStyle.OFF) }
            }
        }
    }

    // --- Navigation ---
    fun selectTab(tab: AppTab) {
        stopAllAudioAndRhythm()
        sheetSnapshotSettings = null
        _uiState.update { it.copy(route = SurdoRoute.MainTab(tab), activePlaySheet = PlaySheet.NONE) }
    }

    fun openSettings() {
        stopAllAudioAndRhythm()
        sheetSnapshotSettings = null
        _uiState.update { it.copy(route = SurdoRoute.Settings, activePlaySheet = PlaySheet.NONE) }
    }

    fun closeSettingsToPlay() {
        _uiState.update { it.copy(route = SurdoRoute.MainTab(AppTab.PLAY)) }
    }

    fun openFingerGuide(stepIndex: Int = 1) {
        stopAllAudioAndRhythm()
        val maxIdx = (_uiState.value.lessons.fingerGuideSteps.size - 1).coerceAtLeast(0)
        _uiState.update { it.copy(route = SurdoRoute.FingerGuide(stepIndex.coerceIn(0, maxIdx))) }
    }

    fun closeFingerGuide() {
        stopAllAudioAndRhythm()
        _uiState.update { it.copy(route = SurdoRoute.MainTab(AppTab.LESSONS)) }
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
        val resolver = getApplication<Application>().contentResolver
        var fileName = "Your Song (Uploaded)"
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                fileName = cursor.getString(idx)?.substringBeforeLast('.') ?: fileName
            }
        }
        val baseDemo = _uiState.value.songs.songs.firstOrNull { it.isUploaded }
            ?: _uiState.value.songs.songs.firstOrNull()
        val placeholderSong = (baseDemo ?: SongItem(
            id = "custom_upload",
            title = fileName,
            artist = "Uploaded Audio • Placeholder Chords",
            chords = listOf("C", "G", "Am", "F"),
            bpm = 72
        )).copy(
            id = "uploaded_${System.currentTimeMillis()}",
            title = fileName,
            artist = "Uploaded • Demo Chords (FFT in Stage 2)",
            isUploaded = true
        )
        _uiState.update { state ->
            val updatedSongs = state.songs.copy(
                songs = listOf(placeholderSong) + state.songs.songs.filterNot { it.id == placeholderSong.id }
            )
            state.copy(
                songs = updatedSongs,
                activeScanSong = placeholderSong,
                uploadedAudioLabel = fileName,
                statusBanner = "Loaded \"$fileName\" with placeholder chord map (on-device FFT scanning arrives in Stage 2)."
            )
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

    // --- Separate Play Modal Sheets (Instrument Sound vs Auto Rhythm) ---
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

    /**
     * Immediately applies manual instrument selection to UI state, C++ Oboe engine,
     * and DataStore, disabling Auto by Song so it never snaps back to Grand Piano.
     */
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
        // Update instrument & BPM only (never auto-start background drum rhythm)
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

    // --- Settings Screen Controls ---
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

    // --- Dual Update System: 1) Content OTA (GitHub raw JSON) ---
    fun syncContentOta() {
        if (_uiState.value.contentOtaState is ContentOtaState.Syncing) return
        viewModelScope.launch {
            _uiState.update { it.copy(contentOtaState = ContentOtaState.Syncing) }
            runCatching { contentRepo.syncFromGitHub(forceRefresh = true) }
                .onSuccess { result ->
                    _uiState.update { state ->
                        state.copy(
                            lessons = result.content.lessons,
                            songs = result.content.songs,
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

    // --- Dual Update System: 2) Core App APK Updater (GitHub Releases) ---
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
        audioEngine.stop()
    }
}
