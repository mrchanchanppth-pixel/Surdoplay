package com.surdoplay.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.surdoplay.app.data.model.AppTab
import com.surdoplay.app.data.model.LessonProgressMath
import com.surdoplay.app.data.model.ScanProgressState
import com.surdoplay.app.ui.components.ScanningProgressSheet
import com.surdoplay.app.ui.screens.HomeScreen
import com.surdoplay.app.ui.screens.LessonPracticeScreen
import com.surdoplay.app.ui.screens.LessonTrackScreen
import com.surdoplay.app.ui.screens.LessonsHubScreen
import com.surdoplay.app.ui.screens.PlayScreen
import com.surdoplay.app.ui.screens.SettingsScreen
import com.surdoplay.app.ui.screens.SongLibraryScreen
import com.surdoplay.app.ui.screens.SplashScreen
import com.surdoplay.app.ui.screens.UploadScanScreen
import com.surdoplay.app.ui.theme.LocalSurdoStrings
import com.surdoplay.app.ui.theme.SurdoColors
import com.surdoplay.app.ui.theme.SurdoLocalization
import com.surdoplay.app.viewmodel.PlaySheet
import com.surdoplay.app.viewmodel.SurdoRoute
import com.surdoplay.app.viewmodel.SurdoplayViewModel

@Composable
fun SurdoplayApp(viewModel: SurdoplayViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showSplash by remember { mutableStateOf(true) }

    val localizedStrings = remember(state.settings.language) {
        SurdoLocalization.forLanguage(state.settings.language)
    }

    val settingsSlideSpring = remember {
        spring<IntOffset>(
            dampingRatio = 0.85f,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    BackHandler(
        enabled = !showSplash && (
            state.scanProgressState !is ScanProgressState.Idle ||
                state.isSettingsOpen ||
                state.activePlaySheet != PlaySheet.NONE ||
                state.route != SurdoRoute.MainTab(AppTab.HOME)
            )
    ) {
        val currentRoute = state.route
        when {
            state.scanProgressState is ScanProgressState.Scanning -> viewModel.cancelActiveScan()
            state.scanProgressState is ScanProgressState.Error -> viewModel.dismissScanError()
            state.isSettingsOpen -> viewModel.closeSettings()
            state.activePlaySheet != PlaySheet.NONE -> viewModel.cancelPlaySheet()
            currentRoute is SurdoRoute.LessonPractice -> viewModel.closeLessonPractice(currentRoute.trackId)
            currentRoute is SurdoRoute.LessonTrack -> viewModel.closeLessonTrack()
            currentRoute is SurdoRoute.UploadScan -> viewModel.closeUploadScan()
            else -> viewModel.selectTab(AppTab.HOME)
        }
    }

    CompositionLocalProvider(LocalSurdoStrings provides localizedStrings) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SurdoColors.OledBlack)
        ) {
            // Main App Routes
            Crossfade(
                targetState = state.route,
                animationSpec = tween(200),
                label = "routeTransition"
            ) { route ->
                when (route) {
                    is SurdoRoute.MainTab -> {
                        when (route.tab) {
                            AppTab.HOME -> HomeScreen(
                                selectedSize = state.settings.keyboardSize,
                                onSelectSize = viewModel::selectKeyboardSize,
                                onStartPlaying = { viewModel.selectTab(AppTab.PLAY) },
                                onOpenSettings = viewModel::openSettings,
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

                            AppTab.LESSONS -> LessonsHubScreen(
                                lessons = state.lessons,
                                progress = state.lessonProgress,
                                language = state.settings.language,
                                onSelectTab = viewModel::selectTab,
                                onOpenTrack = viewModel::openLessonTrack
                            )

                            AppTab.LIBRARY -> SongLibraryScreen(
                                songs = state.songs.songs,
                                favoriteSongIds = state.favoriteSongIds,
                                onSelectTab = viewModel::selectTab,
                                onToggleFavorite = viewModel::toggleFavoriteSong,
                                onPlaySong = { song -> viewModel.openUploadScan(song) },
                                onUploadMediaUri = viewModel::handleUploadedAudioUri,
                                onDeleteUploadedSong = viewModel::deleteUploadedSong
                            )
                        }
                    }

                    is SurdoRoute.Settings -> Unit

                    is SurdoRoute.LessonTrack -> {
                        val track = state.lessons.findTrack(route.trackId)
                            ?: state.lessons.tracks.firstOrNull()
                        if (track != null) {
                            LessonTrackScreen(
                                track = track,
                                progress = state.lessonProgress,
                                language = state.settings.language,
                                onOpenLesson = { lessonId ->
                                    viewModel.openLessonPractice(track.id, lessonId)
                                },
                                onBack = viewModel::closeLessonTrack
                            )
                        }
                    }

                    is SurdoRoute.LessonPractice -> {
                        val track = state.lessons.findTrack(route.trackId)
                            ?: state.lessons.tracks.firstOrNull()
                        val lesson = state.lessons.findLesson(route.trackId, route.lessonId)
                            ?: track?.lessons?.firstOrNull()
                        if (track != null && lesson != null) {
                            val nextLesson = LessonProgressMath.nextLessonAfter(track, lesson.id)
                            LessonPracticeScreen(
                                track = track,
                                lesson = lesson,
                                nextLesson = nextLesson,
                                lessonProgress = state.lessonProgress,
                                language = state.settings.language,
                                keyboardSize = state.settings.keyboardSize,
                                useDoReMiLabels = state.settings.doReMiLabels,
                                pressedMidiNotesProvider = { viewModel.pressedMidiNotesState.value },
                                onNoteOn = viewModel::onKeyPressed,
                                onNoteOff = viewModel::onKeyReleased,
                                onStopAllAudio = viewModel::stopAllAudioAndRhythm,
                                onRoundPassed = viewModel::recordLessonRoundPassed,
                                onOpenNextLesson = { nextId ->
                                    viewModel.openLessonPractice(track.id, nextId)
                                },
                                onBack = { viewModel.closeLessonPractice(track.id) }
                            )
                        }
                    }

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

            // Smooth iOS Slide-Up + Fade Settings Sheet Overlay (accessible from Home & Play)
            AnimatedVisibility(
                visible = state.isSettingsOpen,
                enter = slideInVertically(initialOffsetY = { it }, animationSpec = settingsSlideSpring) +
                    fadeIn(animationSpec = tween(220)),
                exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(220)) +
                    fadeOut(animationSpec = tween(180))
            ) {
                SettingsScreen(
                    settings = state.settings,
                    appUpdateState = state.appUpdateState,
                    contentOtaState = state.contentOtaState,
                    onUpdateSettings = viewModel::updateSettings,
                    onSelectLanguage = viewModel::setLanguage,
                    onToggleDailyReminder = viewModel::setDailyReminderEnabled,
                    onResetKeyboardAndAudio = viewModel::resetKeyboardAndAudioDefaults,
                    onResetLessonProgress = viewModel::resetLessonProgress,
                    onPlayTestChord = viewModel::playTestChord,
                    onCheckAppUpdate = viewModel::checkForAppUpdate,
                    onDownloadAppUpdate = viewModel::downloadAndInstallAppUpdate,
                    onInstallDownloadedApk = viewModel::triggerDownloadedApkInstall,
                    onSyncContentOta = viewModel::syncContentOta,
                    onDone = viewModel::closeSettings
                )
            }

            // Hybrid AI + DSP Scanning Progress Sheet Overlay
            ScanningProgressSheet(
                state = state.scanProgressState,
                onCancel = viewModel::cancelActiveScan,
                onDismissError = viewModel::dismissScanError
            )

            // Animated OLED Launch Splash Screen (logo scale/fade + staggered "Surdoplay" letters)
            AnimatedVisibility(
                visible = showSplash,
                exit = fadeOut(animationSpec = tween(420))
            ) {
                SplashScreen(onFinished = { showSplash = false })
            }
        }
    }
}
