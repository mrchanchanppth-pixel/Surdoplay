package com.surdoplay.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.surdoplay.app.data.model.AppTab
import com.surdoplay.app.ui.screens.FingerGuideScreen
import com.surdoplay.app.ui.screens.HomeScreen
import com.surdoplay.app.ui.screens.LessonsRoadmapScreen
import com.surdoplay.app.ui.screens.PlayScreen
import com.surdoplay.app.ui.screens.SettingsScreen
import com.surdoplay.app.ui.screens.SongLibraryScreen
import com.surdoplay.app.ui.screens.UploadScanScreen
import com.surdoplay.app.ui.theme.SurdoColors
import com.surdoplay.app.viewmodel.PlaySheet
import com.surdoplay.app.viewmodel.SurdoRoute
import com.surdoplay.app.viewmodel.SurdoplayViewModel

@Composable
fun SurdoplayApp(viewModel: SurdoplayViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BackHandler(enabled = state.activePlaySheet != PlaySheet.NONE || state.route != SurdoRoute.MainTab(AppTab.HOME)) {
        when {
            state.activePlaySheet != PlaySheet.NONE -> viewModel.cancelPlaySheet()
            state.route is SurdoRoute.Settings -> viewModel.closeSettingsToPlay()
            state.route is SurdoRoute.FingerGuide -> viewModel.closeFingerGuide()
            state.route is SurdoRoute.UploadScan -> viewModel.closeUploadScan()
            else -> viewModel.selectTab(AppTab.HOME)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SurdoColors.OledBlack)
    ) {
        Crossfade(
            targetState = state.route,
            animationSpec = tween(180),
            label = "routeTransition"
        ) { route ->
            when (route) {
                is SurdoRoute.MainTab -> {
                    when (route.tab) {
                        AppTab.HOME -> HomeScreen(
                            selectedSize = state.settings.keyboardSize,
                            onSelectSize = viewModel::selectKeyboardSize,
                            onStartPlaying = { viewModel.selectTab(AppTab.PLAY) },
                            onSelectTab = viewModel::selectTab
                        )

                        AppTab.PLAY -> PlayScreen(
                            settings = state.settings,
                            scrollFraction = state.scrollFraction,
                            pressedMidiNotesProvider = { viewModel.pressedMidiNotesState.value },
                            activePlaySheet = state.activePlaySheet,
                            onBackHome = { viewModel.selectTab(AppTab.HOME) },
                            onOpenInstrumentSheet = { viewModel.openPlaySheet(PlaySheet.INSTRUMENT) },
                            onOpenRhythmSheet = { viewModel.openPlaySheet(PlaySheet.RHYTHM) },
                            onOpenSettings = viewModel::openSettings,
                            onScrollFractionChange = viewModel::updateScrollFraction,
                            onShiftOctave = viewModel::shiftOctave,
                            onNoteOn = viewModel::onKeyPressed,
                            onNoteOff = viewModel::onKeyReleased,
                            onStopAllAudio = viewModel::stopAllAudioAndRhythm,
                            onSelectInstrument = viewModel::selectInstrumentManually,
                            onToggleAutoBySong = viewModel::setAutoBySong,
                            onSelectRhythm = viewModel::selectRhythmStyle,
                            onBpmChange = viewModel::setBpm,
                            onCancelSheet = viewModel::cancelPlaySheet,
                            onDoneSheet = viewModel::dismissPlaySheetKeepChanges
                        )

                        AppTab.LESSONS -> LessonsRoadmapScreen(
                            lessons = state.lessons,
                            progress = state.lessonProgress,
                            onSelectTab = viewModel::selectTab,
                            onOpenStep = viewModel::openLessonStep
                        )

                        AppTab.LIBRARY -> SongLibraryScreen(
                            songs = state.songs.songs,
                            favoriteSongIds = state.favoriteSongIds,
                            onSelectTab = viewModel::selectTab,
                            onToggleFavorite = viewModel::toggleFavoriteSong,
                            onPlaySong = { song -> viewModel.openUploadScan(song) },
                            onOpenUploadScan = { viewModel.openUploadScan(null) }
                        )
                    }
                }

                is SurdoRoute.Settings -> SettingsScreen(
                    settings = state.settings,
                    appUpdateState = state.appUpdateState,
                    contentOtaState = state.contentOtaState,
                    onUpdateSettings = viewModel::updateSettings,
                    onPlayTestChord = viewModel::playTestChord,
                    onCheckAppUpdate = viewModel::checkForAppUpdate,
                    onDownloadAppUpdate = viewModel::downloadAndInstallAppUpdate,
                    onInstallDownloadedApk = viewModel::triggerDownloadedApkInstall,
                    onSyncContentOta = viewModel::syncContentOta,
                    onDone = viewModel::closeSettingsToPlay
                )

                is SurdoRoute.FingerGuide -> FingerGuideScreen(
                    lessons = state.lessons,
                    roadmapStepId = route.roadmapStepId,
                    lessonProgress = state.lessonProgress,
                    pressedMidiNotesProvider = { viewModel.pressedMidiNotesState.value },
                    showHandOverlay = state.settings.showHandOverlay,
                    useDoReMiLabels = state.settings.doReMiLabels,
                    onToggleHandOverlay = {
                        viewModel.updateSettings { it.copy(showHandOverlay = !it.showHandOverlay) }
                    },
                    onNoteOn = viewModel::onKeyPressed,
                    onNoteOff = viewModel::onKeyReleased,
                    onExerciseCompleted = viewModel::recordExerciseCompleted,
                    onOpenNextRoadmapStep = viewModel::openLessonStep,
                    onBack = viewModel::closeFingerGuide
                )

                is SurdoRoute.UploadScan -> UploadScanScreen(
                    song = state.activeScanSong,
                    pressedMidiNotesProvider = { viewModel.pressedMidiNotesState.value },
                    statusBanner = state.statusBanner,
                    onUploadAudioUri = viewModel::handleUploadedAudioUri,
                    onDismissBanner = viewModel::clearStatusBanner,
                    onNoteOn = viewModel::onKeyPressed,
                    onNoteOff = viewModel::onKeyReleased,
                    onStopAllAudio = viewModel::stopAllAudioAndRhythm,
                    onBack = viewModel::closeUploadScan
                )
            }
        }
    }
}
