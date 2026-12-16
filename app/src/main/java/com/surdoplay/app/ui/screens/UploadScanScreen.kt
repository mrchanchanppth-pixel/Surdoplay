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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import com.surdoplay.app.ui.components.SurdoIcons
import com.surdoplay.app.ui.theme.SurdoColors
import kotlin.math.abs
import kotlin.math.sin

/**
 * Screen 08: Upload & Scan + 90Hz VSync Falling-Notes Preview matching 08_upload_scan.jpg.
 * Uses withFrameNanos and draw-phase providers so 90Hz/120Hz falling bars cause zero recomposition jank.
 */
@Composable
fun UploadScanScreen(
    song: SongItem?,
    pressedMidiNotesProvider: () -> Set<Int>,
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

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onUploadAudioUri(uri)
        }
    }

    // Native VSync 90Hz/120Hz animation loop (zero timer jitter!)
    LaunchedEffect(isPlaying, playbackSpeed, activeSong.bpm, loopBeats) {
        if (!isPlaying) {
            onStopAllAudio()
            return@LaunchedEffect
        }
        val beatsPerSecond = (activeSong.bpm / 60f) * playbackSpeed
        var lastNanos = 0L
        var lastTriggeredBeat = -1f
        var activePreviewNotes = emptyList<Int>()
        try {
            while (isPlaying) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dtSec = ((frameNanos - lastNanos).coerceIn(0L, 50_000_000L)) / 1_000_000_000f
                        val prevBeat = currentBeat
                        val nextBeat = (prevBeat + beatsPerSecond * dtSec) % loopBeats
                        currentBeat = nextBeat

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
                    lastNanos = frameNanos
                }
            }
        } finally {
            activePreviewNotes.forEach { oldMidi -> onNoteOff(oldMidi) }
            onStopAllAudio()
        }
    }

    val visibleWhiteNotes = remember { PianoMath.whiteKeysInRange(48, 84) }

    // Derived discrete states only recompose when chord or second actually changes (not 90x/sec!)
    val activeEvent by remember(activeSong.events) {
        derivedStateOf {
            val beat = currentBeat
            activeSong.events.firstOrNull { ev ->
                beat >= ev.beat && beat <= ev.beat + ev.durationBeats
            } ?: activeSong.events.firstOrNull()
        }
    }
    val activeChordName = activeEvent?.chord ?: activeSong.chords.firstOrNull().orEmpty()
    val highlightedKeys = remember(activeEvent) {
        activeEvent?.midiNotes?.associateWith { null } ?: emptyMap()
    }

    val elapsedSec by remember(activeSong.durationSeconds, loopBeats) {
        derivedStateOf {
            ((currentBeat / loopBeats).coerceIn(0f, 1f) * activeSong.durationSeconds).toInt()
        }
    }
    val timeText = "${formatTime(elapsedSec)} / ${formatTime(activeSong.durationSeconds)}"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurdoColors.OledBlack)
            .padding(top = 8.dp, bottom = 6.dp)
    ) {
        // TOP ROW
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
                    imageVector = SurdoIcons.ArrowLeft,
                    contentDescription = "Back to Library",
                    tint = SurdoColors.TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }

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
                    imageVector = SurdoIcons.Upload,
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

            WaveformCanvas(
                progressProvider = { (currentBeat / loopBeats).coerceIn(0f, 1f) },
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
            )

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
                    imageVector = if (isPlaying) SurdoIcons.Pause else SurdoIcons.Play,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = SurdoColors.PureWhite,
                    modifier = Modifier.size(18.dp)
                )
            }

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

        // SUB-HEADER ROW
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

        // MIDDLE FALLING NOTES PIANO ROLL (draw-phase currentBeatProvider = 90Hz silky!)
        FallingNotesCanvas(
            visibleWhiteMidiNotes = visibleWhiteNotes,
            events = activeSong.events,
            currentBeatProvider = { currentBeat },
            loopBeats = loopBeats,
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.56f)
                .padding(horizontal = 24.dp)
        )

        // BOTTOM INTERACTIVE PLAYABLE KEYBOARD
        PianoKeyboardView(
            visibleWhiteMidiNotes = visibleWhiteNotes,
            pressedMidiNotesProvider = pressedMidiNotesProvider,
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
private fun WaveformCanvas(
    progressProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val barAmps = remember {
        FloatArray(68) { i ->
            (0.18f + 0.78f * abs(sin(i * 0.47f) * sin(i * 0.19f + 1.1f))).coerceIn(0.15f, 0.95f)
        }
    }
    Canvas(modifier = modifier) {
        val barCount = barAmps.size
        val step = size.width / barCount.toFloat()
        val barWidth = (step * 0.48f).coerceAtLeast(1.5f)
        val centerY = size.height * 0.5f
        val playheadX = size.width * progressProvider().coerceIn(0f, 1f)
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

        for (i in 0 until barCount) {
            val x = i * step + step * 0.25f
            val barH = size.height * barAmps[i]
            val isPlayed = x <= playheadX
            drawRoundRect(
                color = if (isPlayed) Color(0xFFE5E5EA) else Color(0xFF545458),
                topLeft = Offset(x, centerY - barH * 0.5f),
                size = Size(barWidth, barH),
                cornerRadius = corner
            )
        }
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
    currentBeatProvider: () -> Float,
    loopBeats: Float,
    modifier: Modifier = Modifier
) {
    // Pre-compute MIDI -> normalized X/width fraction once so 90Hz draw has zero lookups!
    val whiteIndexByMidi = remember(visibleWhiteMidiNotes) {
        val map = HashMap<Int, Int>(visibleWhiteMidiNotes.size * 2)
        visibleWhiteMidiNotes.forEachIndexed { idx, midi -> map[midi] = idx }
        map
    }

    Canvas(modifier = modifier.background(SurdoColors.OledBlack)) {
        val w = size.width
        val h = size.height
        val whiteCount = visibleWhiteMidiNotes.size
        if (whiteCount == 0 || w <= 0f || h <= 0f) return@Canvas

        val whiteW = w / whiteCount.toFloat()
        val currentBeat = currentBeatProvider()

        for (idx in 0 until whiteCount) {
            if (visibleWhiteMidiNotes[idx] % 12 == 0) {
                val x = idx * whiteW
                drawLine(
                    color = Color(0xFF1C1C1E),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }

        val visibleBeatsAhead = 6.5f
        val pxPerBeat = h / visibleBeatsAhead
        val minBarH = 18.dp.toPx()
        val corner = CornerRadius(5.dp.toPx(), 5.dp.toPx())

        for (eIdx in events.indices) {
            val ev = events[eIdx]
            var deltaBeat = ev.beat - currentBeat
            if (deltaBeat < -ev.durationBeats) deltaBeat += loopBeats

            val barBottomY = h - (deltaBeat * pxPerBeat)
            val barHeight = (ev.durationBeats * pxPerBeat).coerceAtLeast(minBarH)
            val barTopY = barBottomY - barHeight

            if (barBottomY >= 0f && barTopY <= h + 12f) {
                val isCurrent = deltaBeat <= 0.25f && deltaBeat >= -ev.durationBeats
                val barColor = if (isCurrent) SurdoColors.AppleBlue else Color(0xFF8E8E93)
                val clippedTop = barTopY.coerceAtLeast(0f)
                val clippedBottom = barBottomY.coerceAtMost(h)
                val drawH = (clippedBottom - clippedTop).coerceAtLeast(0f)

                if (drawH > 2f) {
                    val notes = ev.midiNotes
                    for (nIdx in notes.indices) {
                        val midi = notes[nIdx]
                        val whiteIdx = whiteIndexByMidi[midi]
                        var leftX = -1f
                        var barW = 0f
                        if (whiteIdx != null) {
                            leftX = whiteIdx * whiteW + whiteW * 0.12f
                            barW = whiteW * 0.76f
                        } else if (PianoMath.isBlackKey(midi)) {
                            val prevIdx = whiteIndexByMidi[midi - 1]
                            if (prevIdx != null) {
                                barW = whiteW * 0.58f
                                leftX = (prevIdx + 1) * whiteW - barW * 0.5f
                            }
                        }
                        if (leftX >= 0f) {
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(leftX, clippedTop),
                                size = Size(barW, drawH),
                                cornerRadius = corner
                            )
                        }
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
