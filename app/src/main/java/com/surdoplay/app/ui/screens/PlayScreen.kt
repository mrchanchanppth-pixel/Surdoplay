package com.surdoplay.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surdoplay.app.data.model.InstrumentSound
import com.surdoplay.app.data.model.PianoMath
import com.surdoplay.app.data.model.RhythmStyle
import com.surdoplay.app.data.model.UserSettings
import com.surdoplay.app.ui.components.MiniOctaveSlider
import com.surdoplay.app.ui.components.PianoKeyboardView
import com.surdoplay.app.ui.theme.SurdoColors
import com.surdoplay.app.viewmodel.PlaySheet

/**
 * Screen 02: Play Screen matching 02_play_piano.jpg
 * Slim top bar (~24-26% height) with separate Instrument Sound pill & Rhythm pill, Settings gear, and Mini-Keyboard Octave Slider.
 * Bottom 74% realistic multi-touch piano keyboard.
 */
@Composable
fun PlayScreen(
    settings: UserSettings,
    scrollFraction: Float,
    pressedMidiNotes: Set<Int>,
    activePlaySheet: PlaySheet,
    onBackHome: () -> Unit,
    onOpenInstrumentSheet: () -> Unit,
    onOpenRhythmSheet: () -> Unit,
    onOpenSettings: () -> Unit,
    onScrollFractionChange: (Float) -> Unit,
    onShiftOctave: (Int) -> Unit,
    onNoteOn: (Int) -> Unit,
    onNoteOff: (Int) -> Unit,
    onStopAllAudio: () -> Unit,
    onSelectInstrument: (InstrumentSound) -> Unit,
    onToggleAutoBySong: (Boolean) -> Unit,
    onSelectRhythm: (RhythmStyle) -> Unit,
    onBpmChange: (Int) -> Unit,
    onCancelSheet: () -> Unit,
    onDoneSheet: () -> Unit
) {
    // Guarantee notes & Auto Rhythm stop immediately whenever PlayScreen leaves composition
    DisposableEffect(Unit) {
        onDispose {
            onStopAllAudio()
        }
    }

    val allWhiteNotes = remember(settings.keyboardSize) {
        PianoMath.whiteKeysInRange(settings.keyboardSize.startMidi, settings.keyboardSize.endMidi)
    }

    val visibleCount = remember(allWhiteNotes.size, settings.keySizeZoom, settings.fitAllKeys) {
        PianoMath.visibleWhiteKeyCount(
            totalWhiteKeys = allWhiteNotes.size,
            keySizeZoom = settings.keySizeZoom,
            fitAllKeys = settings.fitAllKeys
        )
    }

    val startIdx = remember(allWhiteNotes.size, visibleCount, scrollFraction) {
        PianoMath.viewportStartWhiteIndex(
            totalWhiteKeys = allWhiteNotes.size,
            visibleWhiteKeys = visibleCount,
            scrollFraction = scrollFraction
        )
    }

    val visibleWhiteNotes = remember(allWhiteNotes, startIdx, visibleCount) {
        allWhiteNotes.subList(startIdx, (startIdx + visibleCount).coerceAtMost(allWhiteNotes.size))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SurdoColors.OledBlack)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Slim Top Control Bar (~25% height, leaving 75% for the realistic piano keyboard)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.25f)
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left control pills cluster
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Minimalist back button to return to Home cleanly
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurdoColors.CardSurface)
                            .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(10.dp))
                            .clickable(onClick = onBackHome),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Back to Home",
                            tint = SurdoColors.TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Instrument selector pill -> opens dedicated InstrumentSoundSheet
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurdoColors.CardSurface)
                            .border(
                                width = 0.75.dp,
                                color = if (activePlaySheet == PlaySheet.INSTRUMENT) SurdoColors.AppleBlue else SurdoColors.SubtleBorder,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable(onClick = onOpenInstrumentSheet)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Piano,
                            contentDescription = null,
                            tint = SurdoColors.PureWhite,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = settings.instrument.displayName,
                            color = SurdoColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = SurdoColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Rhythm pill -> opens dedicated AutoRhythmSheet
                    val isRhythmOn = settings.rhythmStyle != RhythmStyle.OFF
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurdoColors.CardSurface)
                            .border(
                                width = 0.75.dp,
                                color = if (isRhythmOn || activePlaySheet == PlaySheet.RHYTHM) SurdoColors.AppleBlue else SurdoColors.SubtleBorder,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable(onClick = onOpenRhythmSheet)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = if (isRhythmOn) SurdoColors.AppleBlue else SurdoColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isRhythmOn) "${settings.rhythmStyle.displayName} • ${settings.bpm}" else "Rhythm",
                            color = SurdoColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (isRhythmOn) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(SurdoColors.AppleBlue)
                            )
                        }
                    }

                    // Settings gear icon pill
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurdoColors.CardSurface)
                            .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenSettings),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Piano Settings",
                            tint = SurdoColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Right horizontal mini-keyboard octave slider
                MiniOctaveSlider(
                    totalWhiteKeys = allWhiteNotes.size,
                    visibleWhiteKeys = visibleCount,
                    scrollFraction = scrollFraction,
                    onScrollFractionChange = onScrollFractionChange,
                    onShiftOctave = onShiftOctave,
                    modifier = Modifier.width(290.dp)
                )
            }

            // Bottom ~75% Interactive Realistic Multi-Touch Piano Keyboard
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.75f)
            ) {
                if (!settings.twoRowMode) {
                    PianoKeyboardView(
                        visibleWhiteMidiNotes = visibleWhiteNotes,
                        pressedMidiNotes = pressedMidiNotes,
                        onNoteOn = onNoteOn,
                        onNoteOff = onNoteOff,
                        showLabels = true,
                        useDoReMiLabels = settings.doReMiLabels,
                        showFeltStrip = true,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val midpoint = (allWhiteNotes.size / 2).coerceAtLeast(1)
                    val upperRow = allWhiteNotes.subList(midpoint, allWhiteNotes.size)
                    val lowerRow = allWhiteNotes.subList(0, midpoint)

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PianoKeyboardView(
                            visibleWhiteMidiNotes = upperRow,
                            pressedMidiNotes = pressedMidiNotes,
                            onNoteOn = onNoteOn,
                            onNoteOff = onNoteOff,
                            showLabels = true,
                            useDoReMiLabels = settings.doReMiLabels,
                            showFeltStrip = true,
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        )
                        PianoKeyboardView(
                            visibleWhiteMidiNotes = lowerRow,
                            pressedMidiNotes = pressedMidiNotes,
                            onNoteOn = onNoteOn,
                            onNoteOff = onNoteOff,
                            showLabels = true,
                            useDoReMiLabels = settings.doReMiLabels,
                            showFeltStrip = true,
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Separate Apple-style modal sheets for Instrument Sound vs Auto Rhythm
        when (activePlaySheet) {
            PlaySheet.INSTRUMENT -> InstrumentSoundSheet(
                selectedInstrument = settings.instrument,
                autoBySong = settings.autoBySong,
                onSelectInstrument = onSelectInstrument,
                onToggleAutoBySong = onToggleAutoBySong,
                onCancel = onCancelSheet,
                onDone = onDoneSheet
            )

            PlaySheet.RHYTHM -> AutoRhythmSheet(
                selectedRhythm = settings.rhythmStyle,
                bpm = settings.bpm,
                onSelectRhythm = onSelectRhythm,
                onBpmChange = onBpmChange,
                onCancel = onCancelSheet,
                onDone = onDoneSheet
            )

            PlaySheet.NONE -> Unit
        }
    }
}
