package com.surdoplay.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surdoplay.app.BuildConfig
import com.surdoplay.app.data.model.AppUpdateState
import com.surdoplay.app.data.model.ContentOtaState
import com.surdoplay.app.data.model.PianoMath
import com.surdoplay.app.data.model.UserSettings
import com.surdoplay.app.ui.components.AppleSlider
import com.surdoplay.app.ui.components.AppleSwitch
import com.surdoplay.app.ui.components.SurdoIcons
import com.surdoplay.app.ui.theme.SurdoColors
import kotlin.math.roundToInt

/**
 * Screen 04: Piano Settings Screen matching 04_settings.jpg
 * All keyboard layout toggles & sliders and C++ Oboe DSP audio controls update live and persist to DataStore.
 */
@Composable
fun SettingsScreen(
    settings: UserSettings,
    appUpdateState: AppUpdateState,
    contentOtaState: ContentOtaState,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    onPlayTestChord: () -> Unit,
    onCheckAppUpdate: () -> Unit,
    onDownloadAppUpdate: () -> Unit,
    onInstallDownloadedApk: () -> Unit,
    onSyncContentOta: () -> Unit,
    onDone: () -> Unit
) {
    val totalWhites = PianoMath.whiteKeysInRange(
        settings.keyboardSize.startMidi,
        settings.keyboardSize.endMidi
    ).size
    val visibleWhites = PianoMath.visibleWhiteKeyCount(
        totalWhiteKeys = totalWhites,
        keySizeZoom = settings.keySizeZoom,
        fitAllKeys = settings.fitAllKeys
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurdoColors.OledBlack)
            .padding(horizontal = 36.dp, vertical = 12.dp)
    ) {
        // Header bar: "< Piano" | "Piano Settings" | "Done"
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDone)
                    .padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = SurdoIcons.ArrowLeft,
                    contentDescription = "Back to Piano",
                    tint = SurdoColors.AppleBlue,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Piano",
                    color = SurdoColors.AppleBlue,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal
                )
            }

            Text(
                text = "Piano Settings",
                color = SurdoColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = "Done",
                color = SurdoColors.AppleBlue,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDone)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.Top
            ) {
                // LEFT COLUMN: KEYBOARD
                Column(modifier = Modifier.weight(1f)) {
                    SectionHeader("KEYBOARD")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurdoColors.CardSurface)
                    ) {
                        // Key Size Zoom slider (automatically turns off Fit All Keys so zoom applies immediately)
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Key Size Zoom",
                                    color = SurdoColors.TextPrimary,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = if (settings.fitAllKeys) "Fit All ($totalWhites)" else "$visibleWhites white keys",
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
                            title = "Fit All Keys (No Scroll)",
                            checked = settings.fitAllKeys,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(fitAllKeys = checked) }
                            }
                        )

                        CardDivider()

                        SettingsToggleRow(
                            title = "2-Row Mode",
                            checked = settings.twoRowMode,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(twoRowMode = checked) }
                            }
                        )

                        CardDivider()

                        SettingsToggleRow(
                            title = "Do Re Mi Labels",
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
                            text = "AUDIO",
                            color = SurdoColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.6.sp
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(SurdoColors.ElevatedSurface)
                                .clickable(onClick = onPlayTestChord)
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = SurdoIcons.Play,
                                contentDescription = "Test DSP sound",
                                tint = SurdoColors.AppleBlue,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Test Sound",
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
                        // Bass Biquad Low-Shelf DSP slider
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Bass", color = SurdoColors.TextPrimary, fontSize = 14.sp)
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
                                    contentDescription = "Bass",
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

                        // Stereo Hall Reverb DSP slider
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Reverb", color = SurdoColors.TextPrimary, fontSize = 14.sp)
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
                                    contentDescription = "Reverb",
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

                        // Master Volume DSP slider
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Volume", color = SurdoColors.TextPrimary, fontSize = 14.sp)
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

            // DUAL UPDATE SYSTEM SECTION
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Core App APK Updater (GitHub Releases)
                Column(modifier = Modifier.weight(1f)) {
                    SectionHeader("APP UPDATES (GITHUB RELEASES)")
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
                                        label = "Check for App Update",
                                        isPrimary = false,
                                        onClick = onCheckAppUpdate
                                    )
                                }
                            }
                        }
                    }
                }

                // Content OTA Updater (GitHub raw JSON lessons & songs)
                Column(modifier = Modifier.weight(1f)) {
                    SectionHeader("CONTENT OTA (LESSONS & SONGS)")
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
                                label = "Sync Lessons & Songs",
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
            .clickable(onClick = onClick)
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
