package com.surdoplay.app.ui.screens

import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surdoplay.app.data.model.PianoMath
import com.surdoplay.app.data.model.SongItem
import com.surdoplay.app.data.model.SongNoteEvent
import com.surdoplay.app.ui.components.PianoKeyboardView
import com.surdoplay.app.ui.components.SurdoIcons
import com.surdoplay.app.ui.components.springClickable
import com.surdoplay.app.ui.theme.LocalSurdoStrings
import com.surdoplay.app.ui.theme.SurdoColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

val SUPPORTED_MEDIA_MIME_TYPES = arrayOf(
    "audio/*",
    "video/mp4",
    "audio/mpeg",
    "audio/wav",
    "audio/x-wav",
    "audio/mp4",
    "audio/aac",
    "audio/ogg",
    "audio/flac"
)

/**
 * Screen 08: Stage 4 Hybrid AI Play-Along Screen
 * Supports real imported audio/video playback via MediaPlayer (Original Track vs Piano Guide mode),
 * 4 speed controls (0.5x, 0.75x, 1.0x, 1.25x), real tap-to-seek waveform, detected Key & BPM,
 * beat-smoothed chord pills, 90Hz VSync falling notes, Red mistake flash, Retry, and Watch Demo.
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
    val strings = LocalSurdoStrings.current
    val scope = rememberCoroutineScope()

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

    val hasLocalAudio = remember(activeSong.localAudioPath) {
        val path = activeSong.localAudioPath
        !path.isNullOrBlank() && File(path).exists()
    }

    var isPlaying by remember(activeSong.id) { mutableStateOf(false) }
    var isDemoAutoPlay by remember(activeSong.id) { mutableStateOf(false) }
    var useOriginalTrack by remember(activeSong.id, hasLocalAudio) { mutableStateOf(hasLocalAudio) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var currentBeat by remember(activeSong.id) { mutableFloatStateOf(0f) }
    var errorFlashNotes by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var demoPressedNotes by remember { mutableStateOf<Set<Int>>(emptySet()) }

    val msPerBeat = remember(activeSong.bpm) { 60000f / activeSong.bpm.coerceIn(40, 220).toFloat() }
    val loopBeats = remember(activeSong, msPerBeat) {
        val eventEnd = activeSong.events.maxOfOrNull { it.beat + it.durationBeats } ?: 16f
        val audioEnd = (activeSong.durationSeconds * 1000f) / msPerBeat
        max(16f, if (hasLocalAudio) max(audioEnd, eventEnd) else eventEnd + 2f)
    }

    // Managed MediaPlayer for original imported audio/video track (auto-released on exit!)
    var mediaPlayer by remember(activeSong.id, activeSong.localAudioPath) {
        mutableStateOf<MediaPlayer?>(null)
    }

    DisposableEffect(activeSong.id, activeSong.localAudioPath) {
        val path = activeSong.localAudioPath
        val mp = if (!path.isNullOrBlank() && File(path).exists()) {
            runCatching {
                MediaPlayer().apply {
                    setDataSource(path)
                    prepare()
                    isLooping = false
                    setOnCompletionListener {
                        isPlaying = false
                        isDemoAutoPlay = false
                    }
                }
            }.getOrNull()
        } else {
            null
        }
        mediaPlayer = mp
        onDispose {
            isPlaying = false
            isDemoAutoPlay = false
            demoPressedNotes = emptySet()
            runCatching {
                if (mp?.isPlaying == true) mp.stop()
                mp?.release()
            }
            mediaPlayer = null
            onStopAllAudio()
        }
    }

    fun seekToBeat(targetBeat: Float) {
        val clamped = targetBeat.coerceIn(0f, loopBeats)
        currentBeat = clamped
        val targetMs = (clamped * msPerBeat).toInt()
        runCatching {
            mediaPlayer?.let { mp ->
                val safeMs = targetMs.coerceIn(0, max(0, mp.duration - 50))
                mp.seekTo(safeMs)
            }
        }
    }

    // Keep MediaPlayer play/pause/mute/speed synchronized cleanly
    LaunchedEffect(mediaPlayer, isPlaying, isDemoAutoPlay, useOriginalTrack, playbackSpeed) {
        val mp = mediaPlayer ?: return@LaunchedEffect
        val shouldPlayAudio = (isPlaying || isDemoAutoPlay) && useOriginalTrack
        runCatching {
            mp.setVolume(if (useOriginalTrack) 1f else 0f, if (useOriginalTrack) 1f else 0f)
            if (shouldPlayAudio) {
                val targetMs = (currentBeat * msPerBeat).toInt().coerceIn(0, max(0, mp.duration - 50))
                if (abs(mp.currentPosition - targetMs) > 180) {
                    mp.seekTo(targetMs)
                }
                mp.playbackParams = mp.playbackParams.setSpeed(playbackSpeed)
                if (!mp.isPlaying) mp.start()
            } else {
                if (mp.isPlaying) mp.pause()
            }
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            isPlaying = false
            isDemoAutoPlay = false
            onUploadAudioUri(uri)
        }
    }

    // Native VSync 90Hz/120Hz animation loop synced tightly with MediaPlayer (or internal clock)
    LaunchedEffect(isPlaying, isDemoAutoPlay, useOriginalTrack, playbackSpeed, activeSong.bpm, loopBeats, mediaPlayer) {
        if (!isPlaying && !isDemoAutoPlay) {
            demoPressedNotes = emptySet()
            onStopAllAudio()
            return@LaunchedEffect
        }
        val beatsPerSecond = (activeSong.bpm / 60f) * playbackSpeed
        var lastNanos = 0L
        var lastTriggeredEventIdx = -1
        var activePreviewNotes = emptyList<Int>()
        val shouldTriggerPianoGuide = isDemoAutoPlay || (!useOriginalTrack && isPlaying)

        try {
            while (isPlaying || isDemoAutoPlay) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dtSec = ((frameNanos - lastNanos).coerceIn(0L, 50_000_000L)) / 1_000_000_000f
                        val prevBeat = currentBeat
                        val mp = mediaPlayer
                        val nextBeat = if (useOriginalTrack && mp != null && runCatching { mp.isPlaying }.getOrDefault(false)) {
                            (mp.currentPosition.toFloat() / msPerBeat).coerceIn(0f, loopBeats)
                        } else {
                            (prevBeat + beatsPerSecond * dtSec) % loopBeats
                        }
                        currentBeat = nextBeat

                        if (shouldTriggerPianoGuide) {
                            val events = activeSong.events
                            for (idx in events.indices) {
                                val ev = events[idx]
                                val crossed = (prevBeat <= ev.beat && nextBeat >= ev.beat) ||
                                    (nextBeat < prevBeat && ev.beat <= 0.1f)
                                if (crossed && lastTriggeredEventIdx != idx) {
                                    activePreviewNotes.forEach { oldMidi -> onNoteOff(oldMidi) }
                                    lastTriggeredEventIdx = idx
                                    activePreviewNotes = ev.midiNotes
                                    if (isDemoAutoPlay) demoPressedNotes = ev.midiNotes.toSet()
                                    ev.midiNotes.forEach { midi -> onNoteOn(midi) }
                                    break
                                }
                            }
                        }
                    }
                    lastNanos = frameNanos
                }
            }
        } finally {
            activePreviewNotes.forEach { oldMidi -> onNoteOff(oldMidi) }
            demoPressedNotes = emptySet()
            onStopAllAudio()
        }
    }

    val visibleWhiteNotes = remember { PianoMath.whiteKeysInRange(48, 84) }

    val activeTimedChord by remember(activeSong.chordTimeline, msPerBeat) {
        derivedStateOf {
            val nowMs = (currentBeat * msPerBeat).toLong()
            activeSong.chordTimeline.firstOrNull { nowMs in it.startTimeMs..it.endTimeMs }
                ?: activeSong.chordTimeline.firstOrNull()
        }
    }

    val activeEvent by remember(activeSong.events) {
        derivedStateOf {
            val beat = currentBeat
            activeSong.events.firstOrNull { ev ->
                beat >= ev.beat && beat <= ev.beat + ev.durationBeats
            } ?: activeSong.events.firstOrNull()
        }
    }

    val activeChordName = activeTimedChord?.chord ?: activeEvent?.chord ?: activeSong.chords.firstOrNull().orEmpty()
    val highlightedKeys = remember(activeEvent, activeTimedChord) {
        val notes = activeEvent?.midiNotes?.takeIf { it.isNotEmpty() }
            ?: activeTimedChord?.midiNotes
            ?: emptyList()
        notes.associateWith { null }
    }
    val activePitchClasses = remember(activeEvent, activeTimedChord) {
        val notes = (activeEvent?.midiNotes ?: emptyList()) + (activeTimedChord?.midiNotes ?: emptyList())
        notes.map { ((it % 12) + 12) % 12 }.toSet()
    }

    // Build sliding window of up to 6 chord badges for clean readability on full songs
    val visibleChordBadges = remember(activeSong.chordTimeline, activeSong.chords, activeTimedChord) {
        if (activeSong.chordTimeline.isNotEmpty()) {
            val idx = activeSong.chordTimeline.indexOfFirst { it == activeTimedChord }.coerceAtLeast(0)
            val start = (idx - 1).coerceAtLeast(0)
            val end = (start + 6).coerceAtMost(activeSong.chordTimeline.size)
            activeSong.chordTimeline.subList(start, end).map { it.chord to (it.startTimeMs / msPerBeat) }
        } else {
            activeSong.chords.take(6).map { ch ->
                val beat = activeSong.events.firstOrNull { it.chord == ch }?.beat ?: 0f
                ch to beat
            }
        }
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
        // TOP ROW: < Back | Upload Audio | Tap-to-Seek Waveform | Play/Pause | Track/Guide | 0.5x..1.25x
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .springClickable(pressedScale = 0.92f) {
                        isPlaying = false
                        isDemoAutoPlay = false
                        onStopAllAudio()
                        onBack()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SurdoIcons.ArrowLeft,
                    contentDescription = strings.back,
                    tint = SurdoColors.TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Row(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SurdoColors.CardSurface)
                    .border(0.75.dp, Color(0xFF48484A), RoundedCornerShape(50))
                    .springClickable(pressedScale = 0.95f) {
                        mediaPicker.launch(SUPPORTED_MEDIA_MIME_TYPES)
                    }
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = SurdoIcons.Upload,
                    contentDescription = null,
                    tint = SurdoColors.PureWhite,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = strings.uploadAudio,
                    color = SurdoColors.PureWhite,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            WaveformCanvas(
                waveformBars = activeSong.waveformBars,
                progressProvider = { (currentBeat / loopBeats).coerceIn(0f, 1f) },
                onSeekFraction = { frac -> seekToBeat(frac * loopBeats) },
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp)
            )

            // Play / Pause circle
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(SurdoColors.ElevatedSurface)
                    .border(0.75.dp, Color(0xFF48484A), CircleShape)
                    .springClickable(pressedScale = 0.90f) {
                        if (isDemoAutoPlay) {
                            isDemoAutoPlay = false
                            isPlaying = false
                        } else {
                            isPlaying = !isPlaying
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying || isDemoAutoPlay) SurdoIcons.Pause else SurdoIcons.Play,
                    contentDescription = if (isPlaying || isDemoAutoPlay) "Pause" else "Play",
                    tint = SurdoColors.PureWhite,
                    modifier = Modifier.size(17.dp)
                )
            }

            // Original Track vs Muted Piano Guide toggle (shown when imported audio exists)
            if (hasLocalAudio) {
                Row(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (useOriginalTrack) SurdoColors.CardSurface else SurdoColors.ElevatedSurface)
                        .border(
                            width = 0.75.dp,
                            color = if (useOriginalTrack) SurdoColors.AppleBlue else SurdoColors.SubtleBorder,
                            shape = RoundedCornerShape(50)
                        )
                        .springClickable(pressedScale = 0.94f) {
                            useOriginalTrack = !useOriginalTrack
                        }
                        .padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (useOriginalTrack) SurdoIcons.VolumeUp else SurdoIcons.VolumeOff,
                        contentDescription = null,
                        tint = if (useOriginalTrack) SurdoColors.AppleBlue else SurdoColors.TextSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (useOriginalTrack) strings.originalTrack else strings.pianoGuide,
                        color = SurdoColors.PureWhite,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // 4 Speed Controls: 0.5x | 0.75x | 1.0x | 1.25x
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SurdoColors.CardSurface)
                    .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(50))
                    .padding(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpeedChip("0.5x", selected = playbackSpeed == 0.5f) { playbackSpeed = 0.5f }
                SpeedChip("0.75x", selected = playbackSpeed == 0.75f) { playbackSpeed = 0.75f }
                SpeedChip("1.0x", selected = playbackSpeed == 1.0f) { playbackSpeed = 1.0f }
                SpeedChip("1.25x", selected = playbackSpeed == 1.25f) { playbackSpeed = 1.25f }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // SUB-HEADER ROW: Time & Feedback | Detected Chords | Retry + Watch Demo + Key/BPM
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = timeText,
                    color = SurdoColors.TextSecondary,
                    fontSize = 11.sp
                )
                if (errorFlashNotes.isNotEmpty()) {
                    Text(
                        text = strings.wrongKeyHint,
                        color = SurdoColors.AppleRed,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                } else if (isDemoAutoPlay) {
                    Text(
                        text = strings.demoPlayingHint,
                        color = SurdoColors.AppleBlue,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Smoothed Beat-Synchronous Chord Badges (tap to seek!)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                visibleChordBadges.forEach { (chord, beatTarget) ->
                    val isActive = chord == activeChordName
                    Box(
                        modifier = Modifier
                            .height(26.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (isActive) Color(0xFFD6E6FA) else SurdoColors.CardSurface)
                            .border(
                                width = 0.75.dp,
                                color = if (isActive) SurdoColors.PureWhite else SurdoColors.SubtleBorder,
                                shape = RoundedCornerShape(50)
                            )
                            .springClickable(pressedScale = 0.90f) {
                                seekToBeat(beatTarget)
                            }
                            .padding(horizontal = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = chord,
                            color = if (isActive) SurdoColors.PureBlack else SurdoColors.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Retry + Watch Demo + Key & BPM
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(RoundedCornerShape(50))
                        .background(SurdoColors.CardSurface)
                        .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(50))
                        .springClickable(pressedScale = 0.93f) {
                            isDemoAutoPlay = false
                            errorFlashNotes = emptySet()
                            onStopAllAudio()
                            val phraseBeat = activeTimedChord?.let { it.startTimeMs / msPerBeat }
                                ?: activeEvent?.beat
                                ?: 0f
                            seekToBeat(phraseBeat)
                        }
                        .padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = SurdoIcons.Replay,
                        contentDescription = strings.retry,
                        tint = SurdoColors.TextPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = strings.retry,
                        color = SurdoColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (isDemoAutoPlay) SurdoColors.AppleBlue else SurdoColors.CardSurface)
                        .border(
                            width = 0.75.dp,
                            color = if (isDemoAutoPlay) SurdoColors.AppleBlue else SurdoColors.SubtleBorder,
                            shape = RoundedCornerShape(50)
                        )
                        .springClickable(pressedScale = 0.93f) {
                            errorFlashNotes = emptySet()
                            if (isDemoAutoPlay) {
                                isDemoAutoPlay = false
                                isPlaying = false
                            } else {
                                isPlaying = true
                                isDemoAutoPlay = true
                            }
                        }
                        .padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isDemoAutoPlay) SurdoIcons.Pause else SurdoIcons.Play,
                        contentDescription = strings.watchDemo,
                        tint = SurdoColors.PureWhite,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (isDemoAutoPlay) strings.stopDemo else strings.watchDemo,
                        color = SurdoColors.PureWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                val metaLabel = if (activeSong.detectedKey.isNotBlank()) {
                    "${activeSong.detectedKey} • ${activeSong.bpm} BPM"
                } else {
                    "${activeSong.bpm} BPM"
                }
                Text(
                    text = metaLabel,
                    color = SurdoColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
        }

        if (statusBanner != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 4.dp)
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

        // MIDDLE FALLING NOTES PIANO ROLL
        FallingNotesCanvas(
            visibleWhiteMidiNotes = visibleWhiteNotes,
            events = activeSong.events,
            currentBeatProvider = { currentBeat },
            loopBeats = loopBeats,
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.56f)
                .padding(horizontal = 20.dp)
        )

        // BOTTOM INTERACTIVE PLAYABLE KEYBOARD with Apple Red Mistake Flash
        PianoKeyboardView(
            visibleWhiteMidiNotes = visibleWhiteNotes,
            pressedMidiNotesProvider = { pressedMidiNotesProvider() + demoPressedNotes },
            onNoteOn = { midi ->
                if (isDemoAutoPlay) isDemoAutoPlay = false
                onNoteOn(midi)
                if (activePitchClasses.isNotEmpty() && (midi % 12) !in activePitchClasses) {
                    errorFlashNotes = errorFlashNotes + midi
                    scope.launch {
                        delay(420L)
                        errorFlashNotes = errorFlashNotes - midi
                    }
                }
            },
            onNoteOff = onNoteOff,
            showLabels = false,
            highlightedNotes = highlightedKeys,
            errorNotesProvider = { errorFlashNotes },
            showFeltStrip = false,
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.44f)
                .padding(horizontal = 20.dp)
        )
    }
}

@Composable
private fun SpeedChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) SurdoColors.ElevatedSurface else Color.Transparent)
            .springClickable(pressedScale = 0.92f, onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) SurdoColors.PureWhite else SurdoColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun WaveformCanvas(
    waveformBars: List<Float>,
    progressProvider: () -> Float,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val barAmps = remember(waveformBars) {
        if (waveformBars.size >= 16) {
            waveformBars.toFloatArray()
        } else {
            FloatArray(68) { i ->
                (0.18f + 0.78f * abs(sin(i * 0.47f) * sin(i * 0.19f + 1.1f))).coerceIn(0.15f, 0.95f)
            }
        }
    }
    Canvas(
        modifier = modifier.pointerInput(Unit) {
            detectTapGestures { offset ->
                if (size.width > 0) {
                    onSeekFraction((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                }
            }
        }
    ) {
        val barCount = barAmps.size
        val step = size.width / barCount.toFloat()
        val barWidth = (step * 0.50f).coerceAtLeast(1.5f)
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
        val minBarH = 14.dp.toPx()
        val corner = CornerRadius(5.dp.toPx(), 5.dp.toPx())

        for (eIdx in events.indices) {
            val ev = events[eIdx]
            var deltaBeat = ev.beat - currentBeat
            if (deltaBeat < -ev.durationBeats - 4f) continue
            if (deltaBeat > visibleBeatsAhead + 2f) continue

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
