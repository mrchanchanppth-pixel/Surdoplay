package com.surdoplay.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surdoplay.app.data.model.PianoMath
import com.surdoplay.app.data.model.SongItem
import com.surdoplay.app.data.model.SongNoteEvent
import com.surdoplay.app.ui.components.PianoKeyboardView
import com.surdoplay.app.ui.theme.SurdoColors
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin

/**
 * Screen 08: Upload & Scan + Falling Notes Preview matching 08_upload_scan.jpg
 * Includes Android file picker for uploading local audio (using placeholder chord scan data for Stage 1;
 * heavy on-device FFT scanning reserved for Stage 2), animated waveform, speed toggle (0.75x / 1.0x),
 * chord pill sequence, falling-note piano roll, and live playable piano keyboard.
 */
@Composable
fun UploadScanScreen(
    song: SongItem?,
    pressedMidiNotes: Set<Int>,
    statusBanner: String?,
    onUploadAudioUri: (Uri) -> Unit,
    onDismissBanner: () -> Unit,
    onNoteOn: (Int) -> Unit,
    onNoteOff: (Int) -> Unit,
    onStopAllAudio: () -> Unit,
    onBack: () -> Unit
) {
    val activeSong = song ?: SongItem(
        id = "placeholder_upload",
        title = "Your Song (Uploaded)",
        artist = "Demo Scan",
        chords = listOf("C", "G", "Am", "F"),
        bpm = 72,
        durationSeconds = 225,
        events = listOf(
            SongNoteEvent(0f, 2f, "C", listOf(60, 64, 67)),
            SongNoteEvent(2f, 1.5f, "C", listOf(62, 64)),
            SongNoteEvent(4f, 2f, "G", listOf(59, 62, 67)),
            SongNoteEvent(8f, 2f, "Am", listOf(57, 60, 64)),
            SongNoteEvent(12f, 2f, "F", listOf(60, 65, 69))
        )
    )

    var isPlaying by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var currentBeat by remember(activeSong.id) { mutableFloatStateOf(0.4f) }

    // Immediately pause playback and silence any active notes/rhythm when leaving this screen
    DisposableEffect(Unit) {
        onDispose {
            isPlaying = false
            onStopAllAudio()
        }
    }

    val loopBeats = remember(activeSong) {
        val maxEnd = activeSong.events.maxOfOrNull { it.beat + it.durationBeats } ?: 16f
        maxOf(16f, maxEnd + 2f)
    }

    // System file picker for audio upload
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onUploadAudioUri(uri)
        }
    }

    // Smooth 60fps falling-note animation clock when playing
    LaunchedEffect(isPlaying, playbackSpeed, activeSong.bpm, loopBeats) {
        if (!isPlaying) {
            onStopAllAudio()
            return@LaunchedEffect
        }
        val beatsPerSecond = (activeSong.bpm / 60f) * playbackSpeed
        var lastTriggeredBeat = -1f
        var activePreviewNotes = emptyList<Int>()
        try {
            while (isPlaying) {
                delay(16L)
                val prevBeat = currentBeat
                val nextBeat = (currentBeat + beatsPerSecond * 0.016f) % loopBeats
                currentBeat = nextBeat

                // Trigger chord preview notes cleanly as playhead crosses an event start
                activeSong.events.forEach { ev ->
                    val crossed = (prevBeat <= ev.beat && nextBeat >= ev.beat) ||
                        (nextBeat < prevBeat && ev.beat == 0f)
                    if (crossed && lastTriggeredBeat != ev.beat) {
                        activePreviewNotes.forEach { oldMidi -> onNoteOff(oldMidi) }
                        lastTriggeredBeat = ev.beat
                        activePreviewNotes = ev.midiNotes
                        ev.midiNotes.forEach { midi -> onNoteOn(midi) }
                    }
                }
            }
        } finally {
            activePreviewNotes.forEach { oldMidi -> onNoteOff(oldMidi) }
            onStopAllAudio()
        }
    }

    // 22 white keys (C3 .. C6) matching the sleek wide keyboard in 08_upload_scan.jpg
    val visibleWhiteNotes = remember {
        PianoMath.whiteKeysInRange(48, 84) // C3..C6 (22 white keys)
    }

    // Active chord event right at playhead
    val activeEvent = remember(activeSong.events, currentBeat) {
        activeSong.events.firstOrNull { ev ->
            currentBeat >= ev.beat && currentBeat <= ev.beat + ev.durationBeats
        } ?: activeSong.events.firstOrNull()
    }
    val activeChordName = activeEvent?.chord ?: activeSong.chords.firstOrNull().orEmpty()
    val highlightedKeys = remember(activeEvent) {
        activeEvent?.midiNotes?.associateWith { null } ?: emptyMap()
    }

    // Compute displayed time (e.g. 01:24 / 03:45)
    val progressFraction = (currentBeat / loopBeats).coerceIn(0f, 1f)
    val elapsedSec = (progressFraction * activeSong.durationSeconds).toInt()
    val timeText = "${formatTime(elapsedSec)} / ${formatTime(activeSong.durationSeconds)}"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurdoColors.OledBlack)
            .padding(top = 8.dp, bottom = 6.dp)
    ) {
        // TOP ROW: < Back | Upload Audio button | Waveform | Play/Pause | 0.75x / 1.0x speed
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        isPlaying = false
                        onStopAllAudio()
                        onBack()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Back to Library",
                    tint = SurdoColors.TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Outlined "Upload Audio" pill matching 08_upload_scan.jpg
            Row(
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SurdoColors.CardSurface)
                    .border(0.75.dp, Color(0xFF48484A), RoundedCornerShape(50))
                    .clickable { audioPicker.launch(arrayOf("audio/*")) }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FileUpload,
                    contentDescription = null,
                    tint = SurdoColors.PureWhite,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Upload Audio",
                    color = SurdoColors.PureWhite,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // Waveform visualization
            WaveformCanvas(
                progress = progressFraction,
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
            )

            // Circular Play / Pause button
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(SurdoColors.ElevatedSurface)
                    .border(0.75.dp, Color(0xFF48484A), CircleShape)
                    .clickable { isPlaying = !isPlaying },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = SurdoColors.PureWhite,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Speed segmented pill: 0.75x | 1.0x
            Row(
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SurdoColors.CardSurface)
                    .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(50))
                    .padding(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpeedChip("0.75x", selected = playbackSpeed == 0.75f) { playbackSpeed = 0.75f }
                SpeedChip("1.0x", selected = playbackSpeed == 1.0f) { playbackSpeed = 1.0f }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // SUB-HEADER ROW: Time | Detected Chord Circles (C, G, Am, F) | Song Title • BPM
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = timeText,
                color = SurdoColors.TextSecondary,
                fontSize = 11.sp
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                activeSong.chords.forEach { chord ->
                    val isActive = chord == activeChordName
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (isActive) Color(0xFFD6E6FA) else SurdoColors.CardSurface)
                            .border(
                                width = 0.75.dp,
                                color = if (isActive) SurdoColors.PureWhite else SurdoColors.SubtleBorder,
                                shape = CircleShape
                            )
                            .clickable {
                                // Jump playhead to this chord
                                activeSong.events.firstOrNull { it.chord == chord }?.let {
                                    currentBeat = it.beat
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = chord,
                            color = if (isActive) SurdoColors.PureBlack else SurdoColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Text(
                text = "${activeSong.title} • ${activeSong.bpm} BPM",
                color = SurdoColors.TextSecondary,
                fontSize = 11.sp
            )
        }

        if (statusBanner != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SurdoColors.CardSurface)
                    .clickable(onClick = onDismissBanner)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "$statusBanner (Tap to dismiss)",
                    color = SurdoColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        HorizontalDivider(color = SurdoColors.HairlineDivider, thickness = 0.75.dp)

        // MIDDLE FALLING NOTES PIANO ROLL (matches 08_upload_scan.jpg)
        FallingNotesCanvas(
            visibleWhiteMidiNotes = visibleWhiteNotes,
            events = activeSong.events,
            currentBeat = currentBeat,
            loopBeats = loopBeats,
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.56f)
                .padding(horizontal = 24.dp)
        )

        // BOTTOM INTERACTIVE PLAYABLE KEYBOARD
        PianoKeyboardView(
            visibleWhiteMidiNotes = visibleWhiteNotes,
            pressedMidiNotes = pressedMidiNotes,
            onNoteOn = onNoteOn,
            onNoteOff = onNoteOff,
            showLabels = false,
            highlightedNotes = highlightedKeys,
            showFeltStrip = false,
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.44f)
                .padding(horizontal = 24.dp)
        )
    }
}

@Composable
private fun SpeedChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) SurdoColors.ElevatedSurface else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) SurdoColors.PureWhite else SurdoColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun WaveformCanvas(progress: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val barCount = 68
        val step = size.width / barCount.toFloat()
        val barWidth = (step * 0.48f).coerceAtLeast(1.5f)
        val centerY = size.height * 0.5f
        val playheadX = size.width * progress.coerceIn(0f, 1f)

        for (i in 0 until barCount) {
            val x = i * step + step * 0.25f
            val amp = (0.18f + 0.78f * abs(sin(i * 0.47f) * sin(i * 0.19f + 1.1f))).coerceIn(0.15f, 0.95f)
            val barH = size.height * amp
            val isPlayed = x <= playheadX
            drawRoundRect(
                color = if (isPlayed) Color(0xFFE5E5EA) else Color(0xFF545458),
                topLeft = Offset(x, centerY - barH * 0.5f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
        // Subtle playhead cursor line
        drawLine(
            color = SurdoColors.PureWhite,
            start = Offset(playheadX, 0f),
            end = Offset(playheadX, size.height),
            strokeWidth = 1.5.dp.toPx()
        )
    }
}

@Composable
private fun FallingNotesCanvas(
    visibleWhiteMidiNotes: List<Int>,
    events: List<SongNoteEvent>,
    currentBeat: Float,
    loopBeats: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.background(SurdoColors.OledBlack)) {
        val w = size.width
        val h = size.height
        if (visibleWhiteMidiNotes.isEmpty() || w <= 0f || h <= 0f) return@Canvas

        val whiteW = w / visibleWhiteMidiNotes.size.toFloat()

        // Faint vertical octave guide lines (at C keys)
        visibleWhiteMidiNotes.forEachIndexed { idx, midi ->
            if (midi % 12 == 0) {
                val x = idx * whiteW
                drawLine(
                    color = Color(0xFF1C1C1E),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }

        // Map MIDI note to horizontal X & width matching PianoKeyboardView below
        fun noteSpan(midi: Int): Pair<Float, Float>? {
            val whiteIdx = visibleWhiteMidiNotes.indexOf(midi)
            if (whiteIdx >= 0) {
                return (whiteIdx * whiteW + whiteW * 0.12f) to (whiteW * 0.76f)
            }
            if (PianoMath.isBlackKey(midi)) {
                val prevWhiteIdx = visibleWhiteMidiNotes.indexOf(midi - 1)
                if (prevWhiteIdx >= 0) {
                    val bw = whiteW * 0.58f
                    return ((prevWhiteIdx + 1) * whiteW - bw * 0.5f) to bw
                }
            }
            return null
        }

        val visibleBeatsAhead = 6.5f
        val pxPerBeat = h / visibleBeatsAhead
        val radius = 5.dp.toPx()

        events.forEach { ev ->
            var deltaBeat = ev.beat - currentBeat
            if (deltaBeat < -ev.durationBeats) deltaBeat += loopBeats

            val barBottomY = h - (deltaBeat * pxPerBeat)
            val barHeight = (ev.durationBeats * pxPerBeat).coerceAtLeast(18.dp.toPx())
            val barTopY = barBottomY - barHeight

            if (barBottomY >= 0f && barTopY <= h + 12f) {
                val isCurrent = deltaBeat <= 0.25f && deltaBeat >= -ev.durationBeats
                val barColor = if (isCurrent) SurdoColors.AppleBlue else Color(0xFF8E8E93)

                ev.midiNotes.forEach { midi ->
                    val span = noteSpan(midi) ?: return@forEach
                    val clippedTop = barTopY.coerceAtLeast(0f)
                    val clippedBottom = barBottomY.coerceAtMost(h)
                    val drawH = (clippedBottom - clippedTop).coerceAtLeast(0f)
                    if (drawH > 2f) {
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(span.first, clippedTop),
                            size = Size(span.second, drawH),
                            cornerRadius = CornerRadius(radius, radius)
                        )
                    }
                }
            }
        }
    }
}

private fun formatTime(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%02d:%02d".format(mins, secs)
}
