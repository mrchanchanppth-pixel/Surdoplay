package com.surdoplay.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.surdoplay.app.BuildConfig
import com.surdoplay.app.data.model.AppLanguage
import com.surdoplay.app.data.model.AppUpdateState
import com.surdoplay.app.data.model.ContentOtaState
import com.surdoplay.app.data.model.PianoMath
import com.surdoplay.app.data.model.UserSettings
import com.surdoplay.app.ui.components.AppleSlider
import com.surdoplay.app.ui.components.AppleSwitch
import com.surdoplay.app.ui.components.SurdoIcons
import com.surdoplay.app.ui.components.springClickable
import com.surdoplay.app.ui.theme.LocalSurdoStrings
import com.surdoplay.app.ui.theme.SurdoColors
import kotlin.math.roundToInt

/**
 * Screen 04: Settings Screen matching 04_settings.jpg
 * Includes KEYBOARD, AUDIO (live C++ Oboe DSP + Test Sound), GENERAL (App Language English/Khmer,
 * Keep Screen Awake, Daily Practice Reminder, Reset Lesson Progress), top-right Reset button,
 * and Dual Update System (GitHub Releases APK + Content OTA). Zero haptics.
 */
@Composable
fun SettingsScreen(
    settings: UserSettings,
    appUpdateState: AppUpdateState,
    contentOtaState: ContentOtaState,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDailyReminder: (Boolean) -> Unit,
    onResetKeyboardAndAudio: () -> Unit,
    onResetLessonProgress: () -> Unit,
    onPlayTestChord: () -> Unit,
    onCheckAppUpdate: () -> Unit,
    onDownloadAppUpdate: () -> Unit,
    onInstallDownloadedApk: () -> Unit,
    onSyncContentOta: () -> Unit,
    onDone: () -> Unit
) {
    val strings = LocalSurdoStrings.current
    val context = LocalContext.current
    var showResetProgressConfirm by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onToggleDailyReminder(granted)
    }

    val totalWhites = PianoMath.whiteKeysInRange(
        settings.keyboardSize.startMidi,
        settings.keyboardSize.endMidi
    ).size
    val visibleWhites = PianoMath.visibleWhiteKeyCount(
        totalWhiteKeys = totalWhites,
        keySizeZoom = settings.keySizeZoom,
        fitAllKeys = settings.fitAllKeys
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SurdoColors.OledBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 36.dp, vertical = 12.dp)
        ) {
            // Header bar: < Back | Settings | Reset + Done
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .springClickable(pressedScale = 0.94f, onClick = onDone)
                        .padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = SurdoIcons.ArrowLeft,
                        contentDescription = strings.back,
                        tint = SurdoColors.AppleBlue,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = strings.back,
                        color = SurdoColors.AppleBlue,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal
                    )
                }

                Text(
                    text = strings.pianoSettings,
                    color = SurdoColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1-tap Reset button for all Keyboard & Audio sliders/toggles
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(SurdoColors.ElevatedSurface)
                            .springClickable(pressedScale = 0.93f, onClick = onResetKeyboardAndAudio)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = SurdoIcons.Replay,
                            contentDescription = strings.reset,
                            tint = SurdoColors.TextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = strings.reset,
                            color = SurdoColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Text(
                        text = strings.done,
                        color = SurdoColors.AppleBlue,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .springClickable(pressedScale = 0.94f, onClick = onDone)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // ROW 1: KEYBOARD + AUDIO
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // LEFT COLUMN: KEYBOARD
                    Column(modifier = Modifier.weight(1f)) {
                        SectionHeader(strings.sectionKeyboard)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SurdoColors.CardSurface)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = strings.keySizeZoom,
                                        color = SurdoColors.TextPrimary,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = if (settings.fitAllKeys) "Fit ($totalWhites)" else "$visibleWhites keys",
                                        color = SurdoColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = SurdoIcons.Piano,
                                        contentDescription = "Smaller keys",
                                        tint = SurdoColors.TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    AppleSlider(
                                        value = settings.keySizeZoom,
                                        onValueChange = { z ->
                                            onUpdateSettings {
                                                it.copy(keySizeZoom = z, fitAllKeys = false)
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = SurdoIcons.Piano,
                                        contentDescription = "Larger keys",
                                        tint = SurdoColors.TextSecondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            CardDivider()

                            SettingsToggleRow(
                                title = strings.fitAllKeys,
                                checked = settings.fitAllKeys,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(fitAllKeys = checked) }
                                }
                            )

                            CardDivider()

                            SettingsToggleRow(
                                title = strings.twoRowMode,
                                checked = settings.twoRowMode,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(twoRowMode = checked) }
                                }
                            )

                            CardDivider()

                            SettingsToggleRow(
                                title = strings.doReMiLabels,
                                checked = settings.doReMiLabels,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(doReMiLabels = checked) }
                                }
                            )
                        }
                    }

                    // RIGHT COLUMN: AUDIO (Live C++ Oboe DSP)
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 4.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.sectionAudio,
                                color = SurdoColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.6.sp
                            )
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(SurdoColors.ElevatedSurface)
                                    .springClickable(pressedScale = 0.93f, onClick = onPlayTestChord)
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = SurdoIcons.Play,
                                    contentDescription = strings.testSound,
                                    tint = SurdoColors.AppleBlue,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = strings.testSound,
                                    color = SurdoColors.AppleBlue,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SurdoColors.CardSurface)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(strings.bass, color = SurdoColors.TextPrimary, fontSize = 14.sp)
                                    Text(
                                        text = "${(settings.bass * 100).roundToInt()}%",
                                        color = SurdoColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = SurdoIcons.GraphicEq,
                                        contentDescription = strings.bass,
                                        tint = SurdoColors.TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    AppleSlider(
                                        value = settings.bass,
                                        onValueChange = { b -> onUpdateSettings { it.copy(bass = b) } },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            CardDivider()

                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(strings.reverb, color = SurdoColors.TextPrimary, fontSize = 14.sp)
                                    Text(
                                        text = "${(settings.reverb * 100).roundToInt()}%",
                                        color = SurdoColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = SurdoIcons.Waves,
                                        contentDescription = strings.reverb,
                                        tint = SurdoColors.TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    AppleSlider(
                                        value = settings.reverb,
                                        onValueChange = { r -> onUpdateSettings { it.copy(reverb = r) } },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            CardDivider()

                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(strings.volume, color = SurdoColors.TextPrimary, fontSize = 14.sp)
                                    Text(
                                        text = "${(settings.volume * 100).roundToInt()}%",
                                        color = SurdoColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = SurdoIcons.VolumeDown,
                                        contentDescription = "Low Volume",
                                        tint = SurdoColors.TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    AppleSlider(
                                        value = settings.volume,
                                        onValueChange = { v -> onUpdateSettings { it.copy(volume = v) } },
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = SurdoIcons.VolumeUp,
                                        contentDescription = "High Volume",
                                        tint = SurdoColors.TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // ROW 2: STANDARD GENERAL APP SETTINGS (Language, Keep Awake, Daily Reminder, Reset Progress)
                Column(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(strings.sectionGeneral)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SurdoColors.CardSurface)
                        ) {
                            // App Language (English / ភាសាខ្មែរ)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.appLanguage,
                                    color = SurdoColors.TextPrimary,
                                    fontSize = 14.sp
                                )
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(SurdoColors.ElevatedSurface)
                                        .padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    AppLanguage.entries.forEach { lang ->
                                        val selected = settings.language == lang
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(if (selected) SurdoColors.AppleBlue else Color.Transparent)
                                                .springClickable(pressedScale = 0.94f) {
                                                    onSelectLanguage(lang)
                                                }
                                                .padding(horizontal = 12.dp, vertical = 5.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = lang.displayName,
                                                color = if (selected) SurdoColors.PureWhite else SurdoColors.TextSecondary,
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }

                            CardDivider()

                            // Keep Screen Awake (FLAG_KEEP_SCREEN_ON)
                            SettingsToggleRow(
                                title = strings.keepScreenAwake,
                                checked = settings.keepScreenAwake,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(keepScreenAwake = checked) }
                                }
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SurdoColors.CardSurface)
                        ) {
                            // Daily Practice Reminder notification toggle
                            SettingsToggleRow(
                                title = strings.dailyPracticeReminder,
                                checked = settings.dailyReminderEnabled,
                                onCheckedChange = { wantEnable ->
                                    if (!wantEnable) {
                                        onToggleDailyReminder(false)
                                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS
                                        ) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        onToggleDailyReminder(true)
                                    }
                                }
                            )

                            CardDivider()

                            // Reset Lesson Progress (with confirmation modal)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .springClickable(pressedScale = 0.98f) {
                                        showResetProgressConfirm = true
                                    }
                                    .padding(horizontal = 14.dp, vertical = 13.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.resetLessonProgress,
                                    color = SurdoColors.AppleRed,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Icon(
                                    imageVector = SurdoIcons.Replay,
                                    contentDescription = null,
                                    tint = SurdoColors.AppleRed,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // ROW 3: DUAL UPDATE SYSTEM SECTION
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // Core App APK Updater
                    Column(modifier = Modifier.weight(1f)) {
                        SectionHeader(strings.sectionAppUpdates)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SurdoColors.CardSurface)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = SurdoIcons.SystemUpdate,
                                    contentDescription = null,
                                    tint = SurdoColors.AppleBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Surdoplay v${BuildConfig.VERSION_NAME}",
                                        color = SurdoColors.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = when (appUpdateState) {
                                            is AppUpdateState.Idle -> "Check mrchanchanppth-pixel/Surdoplay releases"
                                            is AppUpdateState.Checking -> "Checking GitHub Releases..."
                                            is AppUpdateState.UpToDate -> "You are on the latest version (v${appUpdateState.currentVersion})."
                                            is AppUpdateState.UpdateAvailable -> "v${appUpdateState.latestVersion} available (${appUpdateState.assetName})"
                                            is AppUpdateState.Downloading -> "Downloading APK... ${appUpdateState.progressPercent}%"
                                            is AppUpdateState.ReadyToInstall -> "v${appUpdateState.version} ready to install"
                                            is AppUpdateState.Error -> appUpdateState.message
                                        },
                                        color = if (appUpdateState is AppUpdateState.Error) SurdoColors.AppleRed else SurdoColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            if (appUpdateState is AppUpdateState.Downloading) {
                                LinearProgressIndicator(
                                    progress = { appUpdateState.progressPercent / 100f },
                                    color = SurdoColors.AppleBlue,
                                    trackColor = SurdoColors.ElevatedSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                when (appUpdateState) {
                                    is AppUpdateState.Checking -> {
                                        CircularProgressIndicator(
                                            color = SurdoColors.AppleBlue,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    is AppUpdateState.UpdateAvailable -> {
                                        ActionPillButton(
                                            label = "Download & Install v${appUpdateState.latestVersion}",
                                            isPrimary = true,
                                            onClick = onDownloadAppUpdate
                                        )
                                    }
                                    is AppUpdateState.ReadyToInstall -> {
                                        ActionPillButton(
                                            label = "Install APK Now",
                                            isPrimary = true,
                                            onClick = onInstallDownloadedApk
                                        )
                                    }
                                    is AppUpdateState.Downloading -> Unit
                                    else -> {
                                        ActionPillButton(
                                            label = strings.checkAppUpdate,
                                            isPrimary = false,
                                            onClick = onCheckAppUpdate
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Content OTA Updater
                    Column(modifier = Modifier.weight(1f)) {
                        SectionHeader(strings.sectionContentOta)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SurdoColors.CardSurface)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = SurdoIcons.CloudDownload,
                                    contentDescription = null,
                                    tint = SurdoColors.AppleGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    val title = when (contentOtaState) {
                                        is ContentOtaState.Idle -> "Content v${contentOtaState.version} • ${contentOtaState.source}"
                                        is ContentOtaState.Syncing -> "Syncing remote JSON..."
                                        is ContentOtaState.Synced -> "Content v${contentOtaState.version} • Synced"
                                        is ContentOtaState.Error -> "Sync Failed"
                                    }
                                    val subtitle = when (contentOtaState) {
                                        is ContentOtaState.Idle -> "Updates songs & lessons without reinstalling APK"
                                        is ContentOtaState.Syncing -> "Fetching latest content from GitHub..."
                                        is ContentOtaState.Synced -> contentOtaState.message
                                        is ContentOtaState.Error -> contentOtaState.message
                                    }
                                    Text(
                                        text = title,
                                        color = SurdoColors.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = subtitle,
                                        color = if (contentOtaState is ContentOtaState.Error) SurdoColors.AppleRed else SurdoColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            if (contentOtaState is ContentOtaState.Syncing) {
                                CircularProgressIndicator(
                                    color = SurdoColors.AppleBlue,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                ActionPillButton(
                                    label = strings.syncLessonsSongs,
                                    isPrimary = false,
                                    icon = SurdoIcons.Refresh,
                                    onClick = onSyncContentOta
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        // Apple-style OLED Confirmation Modal for Reset Lesson Progress
        if (showResetProgressConfirm) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.75f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(340.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(SurdoColors.CardSurface)
                        .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(20.dp))
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.resetProgressTitle,
                        color = SurdoColors.PureWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = strings.resetProgressBody,
                        color = SurdoColors.TextSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(50))
                                .background(SurdoColors.ElevatedSurface)
                                .springClickable(pressedScale = 0.95f) {
                                    showResetProgressConfirm = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.cancel,
                                color = SurdoColors.PureWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(50))
                                .background(SurdoColors.AppleRed)
                                .springClickable(pressedScale = 0.95f) {
                                    showResetProgressConfirm = false
                                    onResetLessonProgress()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.confirmReset,
                                color = SurdoColors.PureWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        color = SurdoColors.TextSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.6.sp,
        modifier = Modifier.padding(start = 10.dp, bottom = 6.dp)
    )
}

@Composable
private fun CardDivider() {
    HorizontalDivider(
        color = SurdoColors.HairlineDivider,
        thickness = 0.5.dp,
        modifier = Modifier.padding(start = 14.dp)
    )
}

@Composable
private fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = SurdoColors.TextPrimary,
            fontSize = 14.sp
        )
        AppleSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ActionPillButton(
    label: String,
    isPrimary: Boolean,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (isPrimary) SurdoColors.AppleBlue else SurdoColors.ElevatedSurface)
            .springClickable(pressedScale = 0.95f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SurdoColors.PureWhite,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = label,
            color = SurdoColors.PureWhite,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
