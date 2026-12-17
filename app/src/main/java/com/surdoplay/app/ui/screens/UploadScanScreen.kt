package com.surdoplay.app.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surdoplay.app.data.model.ArrangementMode
import com.surdoplay.app.data.model.PianoMath
import com.surdoplay.app.data.model.SongItem
import com.surdoplay.app.data.model.SongNoteEvent
import com.surdoplay.app.scanner.SmartPianoArranger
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

private val BalladBassColor = Color(0xFF6B7F99)
private val BalladBassActiveColor = Color(0xFF849BB8)
private val BalladMelodyColor = SurdoColors.AppleBlue
private val BalladMelodyActiveColor = Color(0xFF339BFF)
private val EasyUpcomingColor = Color(0xFF2F7FD4)
private val BalladSplitLineColor = Color(0xFF2C2C2E)

/**
 * Screen 08: Upgraded Solo-Piano Play-Along Screen
 * - Instant zero-rescan switching between Easy (1-Note Melody), Ballad (2-Thumb R Melody + L Sustained Bass), and Full.
 * - Defaults to Piano Only (muted imported audio) with warm per-note C++ Oboe sustain, plus subtle Original Audio toggle.
 * - Apple Minimalist OLED Black (#000000) floating #1C1C1E pill bar, #6B7F99 L bass bars + #0A84FF R melody bars.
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
        defaultArrangement = ArrangementMode.BALLAD,
        events = listOf(
            SongNoteEvent(0f, 2f, "C", listOf(48, 64), leftHandMidiNotes = listOf(48), rightHandMidiNotes = listOf(64)),
            SongNoteEvent(2f, 2f, "C", listOf(67), rightHandMidiNotes = listOf(67)),
            SongNoteEvent(4f, 4f, "G", listOf(55, 62), leftHandMidiNotes = listOf(55), rightHandMidiNotes = listOf(62)),
            SongNoteEvent(8f, 4f, "Am", listOf(57, 60), leftHandMidiNotes = listOf(57), rightHandMidiNotes = listOf(60)),
            SongNoteEvent(12f, 4f, "F", listOf(53, 65), leftHandMidiNotes = listOf(53), rightHandMidiNotes = listOf(65))
        )
    )

    val hasLocalAudio = remember(activeSong.localAudioPath) {
        val path = activeSong.localAudioPath
        !path.isNullOrBlank() && File(path).exists()
    }

    // Auto-select Ballad (< 98 BPM) or Easy (>= 98 BPM) on song load/upload
    val defaultMode = remember(activeSong.id, activeSong.bpm, activeSong.defaultArrangement) {
        if (activeSong.easyEvents.isNotEmpty() || activeSong.balladEvents.isNotEmpty()) {
            activeSong.defaultArrangement
        } else {
            SmartPianoArranger.selectDefaultMode(activeSong.bpm)
        }
    }

    var selectedMode by remember(activeSong.id) { mutableStateOf(defaultMode) }
    var isPlaying by remember(activeSong.id) { mutableStateOf(false) }
    var isDemoAutoPlay by remember(activeSong.id) { mutableStateOf(false) }
    // Default to Piano Only (false = pure warm C++ Oboe piano notes, original MP3/video muted)
    var useOriginalAudio by remember(activeSong.id) { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var currentBeat by remember(activeSong.id) { mutableFloatStateOf(0f) }
    var errorFlashNotes by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var demoPressedNotes by remember { mutableStateOf<Set<Int>>(emptySet()) }

    val activeEvents = remember(activeSong, selectedMode) {
        SmartPianoArranger.resolveEventsForMode(activeSong, selectedMode)
    }

    val msPerBeat = remember(activeSong.bpm) { 60000f / activeSong.bpm.coerceIn(40, 220).toFloat() }
    val loopBeats = remember(activeSong, activeEvents, msPerBeat, hasLocalAudio) {
        val eventEnd = activeEvents.maxOfOrNull { it.beat + it.durationBeats } ?: 16f
        val audioEnd = (activeSong.durationSeconds * 1000f) / msPerBeat
        max(16f, if (hasLocalAudio) max(audioEnd, eventEnd) else eventEnd + 2f)
    }

    // Managed MediaPlayer for optional Original Audio mode (always muted/paused in Piano Only mode & auto-released on exit)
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

    // Synchronize MediaPlayer ONLY when Original Audio mode is toggled on (Demo always plays pure Piano Only)
    LaunchedEffect(mediaPlayer, isPlaying, isDemoAutoPlay, useOriginalAudio, playbackSpeed) {
        val mp = mediaPlayer ?: return@LaunchedEffect
        val shouldPlayOriginal = isPlaying && !isDemoAutoPlay && useOriginalAudio
        runCatching {
            mp.setVolume(if (shouldPlayOriginal) 1f else 0f, if (shouldPlayOriginal) 1f else 0f)
            if (shouldPlayOriginal) {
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

    // Native 90Hz VSync play-along engine with independent per-note sustain tracking
    // (lets Left-Hand L bass notes sustain warmly across bars while Right-Hand R melody notes move!)
    LaunchedEffect(
        isPlaying,
        isDemoAutoPlay,
        useOriginalAudio,
        playbackSpeed,
        activeSong.bpm,
        loopBeats,
        mediaPlayer,
        activeEvents
    ) {
        if (!isPlaying && !isDemoAutoPlay) {
            demoPressedNotes = emptySet()
            onStopAllAudio()
            return@LaunchedEffect
        }
        val beatsPerSecond = (activeSong.bpm / 60f) * playbackSpeed
        var lastNanos = 0L
        val activeNoteReleases = mutableMapOf<Int, Float>() // midi -> releaseBeat
        var triggeredWindowStart = currentBeat - 0.002f
        val shouldTriggerOboePiano = !useOriginalAudio || isDemoAutoPlay

        try {
            while (isPlaying || isDemoAutoPlay) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dtSec = ((frameNanos - lastNanos).coerceIn(0L, 50_000_000L)) / 1_000_000_000f
                        val prevBeat = currentBeat
                        val mp = mediaPlayer
                        val nextBeat = if (useOriginalAudio && !isDemoAutoPlay && mp != null && runCatching { mp.isPlaying }.getOrDefault(false)) {
                            (mp.currentPosition.toFloat() / msPerBeat).coerceIn(0f, loopBeats)
                        } else {
                            (prevBeat + beatsPerSecond * dtSec) % loopBeats
                        }
                        currentBeat = nextBeat

                        if (shouldTriggerOboePiano) {
                            val soughtOrWrapped = nextBeat < prevBeat - 0.05f || abs(nextBeat - prevBeat) > 2.5f
                            if (soughtOrWrapped) {
                                activeNoteReleases.keys.forEach { midi -> onNoteOff(midi) }
                                activeNoteReleases.clear()
                                triggeredWindowStart = nextBeat - 0.002f
                            }

                            // 1. Release any sustained notes whose duration has elapsed
                            var demoChanged = false
                            val iter = activeNoteReleases.entries.iterator()
                            while (iter.hasNext()) {
                                val entry = iter.next()
                                if (nextBeat >= entry.value) {
                                    onNoteOff(entry.key)
                                    iter.remove()
                                    demoChanged = true
                                }
                            }

                            // 2. Trigger any note events whose onset crossed (triggeredWindowStart, nextBeat]
                            for (idx in activeEvents.indices) {
                                val ev = activeEvents[idx]
                                if (ev.beat > nextBeat) break
                                if (ev.beat > triggeredWindowStart && ev.beat <= nextBeat) {
                                    val releaseAt = (ev.beat + ev.durationBeats).coerceAtMost(loopBeats)
                                    for (midi in ev.midiNotes) {
                                        if (midi in activeNoteReleases) {
                                            onNoteOff(midi)
                                        }
                                        onNoteOn(midi)
                                        activeNoteReleases[midi] = releaseAt
                                        demoChanged = true
                                    }
                                }
                            }
                            triggeredWindowStart = nextBeat

                            if (isDemoAutoPlay && demoChanged) {
                                demoPressedNotes = activeNoteReleases.keys.toSet()
                            }
                        }
                    }
                    lastNanos = frameNanos
                }
            }
        } finally {
            activeNoteReleases.keys.forEach { oldMidi -> onNoteOff(oldMidi) }
            activeNoteReleases.clear()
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

    // Collect all currently sounding events (at most 1 in Easy, at most 1 L + 1 R in Ballad)
    val currentActiveEvents by remember(activeEvents) {
        derivedStateOf {
            val beat = currentBeat
            val active = activeEvents.filter { ev ->
                beat >= ev.beat - 0.05f && beat <= ev.beat + ev.durationBeats
            }
            if (active.isNotEmpty()) active
            else activeEvents.firstOrNull { it.beat >= beat }?.let { listOf(it) } ?: emptyList()
        }
    }

    val activeRightNotes = remember(currentActiveEvents, selectedMode) {
        buildSet {
            for (ev in currentActiveEvents) {
                if (selectedMode == ArrangementMode.BALLAD) {
                    val rNotes = ev.rightHandMidiNotes.ifEmpty {
                        if (ev.leftHandMidiNotes.isEmpty()) ev.midiNotes.filter { it >= SmartPianoArranger.BALLAD_SPLIT_MIDI }
                        else emptyList()
                    }
                    addAll(rNotes)
                } else {
                    addAll(ev.midiNotes)
                }
            }
        }
    }

    val activeLeftNotes = remember(currentActiveEvents, selectedMode) {
        if (selectedMode != ArrangementMode.BALLAD) emptySet()
        else buildSet {
            for (ev in currentActiveEvents) {
                val lNotes = ev.leftHandMidiNotes.ifEmpty {
                    if (ev.rightHandMidiNotes.isEmpty()) ev.midiNotes.filter { it < SmartPianoArranger.BALLAD_SPLIT_MIDI }
                    else emptyList()
                }
                addAll(lNotes)
            }
        }
    }

    val highlightedRightKeys = remember(activeRightNotes) {
        activeRightNotes.associateWith { null as Int? }
    }

    val balladKeyBadges = remember(selectedMode, activeLeftNotes, activeRightNotes) {
        if (selectedMode != ArrangementMode.BALLAD) emptyMap()
        else buildMap {
            activeLeftNotes.forEach { put(it, "L") }
            activeRightNotes.forEach { put(it, "R") }
        }
    }

    val activePitchClasses = remember(activeRightNotes, activeLeftNotes, activeTimedChord) {
        val notes = activeRightNotes + activeLeftNotes + (activeTimedChord?.midiNotes ?: emptyList())
        notes.map { ((it % 12) + 12) % 12 }.toSet()
    }

    val activeChordName = activeTimedChord?.chord
        ?: currentActiveEvents.firstOrNull()?.chord
        ?: activeSong.chords.firstOrNull().orEmpty()

    // Sliding window of up to 5 chord badges for clean readability on full songs
    val visibleChordBadges = remember(activeSong.chordTimeline, activeSong.chords, activeTimedChord, activeEvents) {
        if (activeSong.chordTimeline.isNotEmpty()) {
            val idx = activeSong.chordTimeline.indexOfFirst { it == activeTimedChord }.coerceAtLeast(0)
            val start = (idx - 1).coerceAtLeast(0)
            val end = (start + 5).coerceAtMost(activeSong.chordTimeline.size)
            activeSong.chordTimeline.subList(start, end).map { it.chord to (it.startTimeMs / msPerBeat) }
        } else {
            activeSong.chords.take(5).map { ch ->
                val beat = activeEvents.firstOrNull { it.chord == ch }?.beat ?: 0f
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
        // TOP FLOATING PILL BAR (#1C1C1E pills):
        // < Back | Upload | [Easy | Ballad | Full] | [Piano Only / Original Audio] | Play/Pause | [0.5x..1.25x]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Back button
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(SurdoColors.CardSurface)
                    .border(0.75.dp, SurdoColors.SubtleBorder, CircleShape)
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
                    tint = SurdoColors.PureWhite,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Compact Upload Audio pill
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SurdoColors.CardSurface)
                    .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(50))
                    .springClickable(pressedScale = 0.95f) {
                        mediaPicker.launch(SUPPORTED_MEDIA_MIME_TYPES)
                    }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = SurdoIcons.Upload,
                    contentDescription = strings.uploadAudio,
                    tint = SurdoColors.PureWhite,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = strings.uploadAudio,
                    color = SurdoColors.PureWhite,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // Segmented Arrangement Selector: Easy | Ballad | Full (instant zero-rescan switch)
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SurdoColors.CardSurface)
                    .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(50))
                    .padding(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArrangementChip(
                    label = strings.arrangementEasy,
                    selected = selectedMode == ArrangementMode.EASY
                ) {
                    if (selectedMode != ArrangementMode.EASY) {
                        onStopAllAudio()
                        demoPressedNotes = emptySet()
                        selectedMode = ArrangementMode.EASY
                    }
                }
                ArrangementChip(
                    label = strings.arrangementBallad,
                    selected = selectedMode == ArrangementMode.BALLAD
                ) {
                    if (selectedMode != ArrangementMode.BALLAD) {
                        onStopAllAudio()
                        demoPressedNotes = emptySet()
                        selectedMode = ArrangementMode.BALLAD
                    }
                }
                ArrangementChip(
                    label = strings.arrangementFull,
                    selected = selectedMode == ArrangementMode.FULL
                ) {
                    if (selectedMode != ArrangementMode.FULL) {
                        onStopAllAudio()
                        demoPressedNotes = emptySet()
                        selectedMode = ArrangementMode.FULL
                    }
                }
            }

            // Subtle Audio Source Toggle Pill: Piano Only (default) vs Original Audio
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SurdoColors.CardSurface)
                    .border(
                        width = 0.75.dp,
                        color = if (!useOriginalAudio) SurdoColors.AppleBlue.copy(alpha = 0.75f) else SurdoColors.SubtleBorder,
                        shape = RoundedCornerShape(50)
                    )
                    .springClickable(pressedScale = 0.94f) {
                        if (hasLocalAudio) {
                            onStopAllAudio()
                            useOriginalAudio = !useOriginalAudio
                        }
                    }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (useOriginalAudio) SurdoIcons.VolumeUp else SurdoIcons.Piano,
                    contentDescription = null,
                    tint = if (!useOriginalAudio) SurdoColors.AppleBlue else SurdoColors.PureWhite,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (useOriginalAudio && hasLocalAudio) strings.originalAudio else strings.pianoOnlyAudio,
                    color = SurdoColors.PureWhite,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Play / Pause circle
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (isPlaying || isDemoAutoPlay) SurdoColors.AppleBlue else SurdoColors.ElevatedSurface)
                    .border(
                        width = 0.75.dp,
                        color = if (isPlaying || isDemoAutoPlay) SurdoColors.AppleBlue else Color(0xFF48484A),
                        shape = CircleShape
                    )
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

        // SUB-HEADER ROW: Time + Tap-to-Seek Waveform | Detected Chords | Retry + Watch Demo + Key/BPM
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = timeText,
                    color = SurdoColors.TextSecondary,
                    fontSize = 10.5.sp
                )
                WaveformCanvas(
                    waveformBars = activeSong.waveformBars,
                    progressProvider = { (currentBeat / loopBeats).coerceIn(0f, 1f) },
                    onSeekFraction = { frac -> seekToBeat(frac * loopBeats) },
                    modifier = Modifier
                        .weight(1f)
                        .height(22.dp)
                )
                if (errorFlashNotes.isNotEmpty()) {
                    Text(
                        text = strings.wrongKeyHint,
                        color = SurdoColors.AppleRed,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                } else if (isDemoAutoPlay) {
                    Text(
                        text = strings.demoPlayingHint,
                        color = SurdoColors.AppleBlue,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }

            // Smoothed Beat-Synchronous Chord Badges (tap to seek!)
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                visibleChordBadges.forEach { (chord, beatTarget) ->
                    val isActive = chord == activeChordName
                    Box(
                        modifier = Modifier
                            .height(24.dp)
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
                            .padding(horizontal = 8.dp),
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
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .height(24.dp)
                        .clip(RoundedCornerShape(50))
                        .background(SurdoColors.CardSurface)
                        .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(50))
                        .springClickable(pressedScale = 0.93f) {
                            isDemoAutoPlay = false
                            errorFlashNotes = emptySet()
                            onStopAllAudio()
                            val phraseBeat = activeTimedChord?.let { it.startTimeMs / msPerBeat }
                                ?: currentActiveEvents.firstOrNull()?.beat
                                ?: 0f
                            seekToBeat(phraseBeat)
                        }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = SurdoIcons.Replay,
                        contentDescription = strings.retry,
                        tint = SurdoColors.TextPrimary,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = strings.retry,
                        color = SurdoColors.TextPrimary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    modifier = Modifier
                        .height(24.dp)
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
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isDemoAutoPlay) SurdoIcons.Pause else SurdoIcons.Play,
                        contentDescription = strings.watchDemo,
                        tint = SurdoColors.PureWhite,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = if (isDemoAutoPlay) strings.stopDemo else strings.watchDemo,
                        color = SurdoColors.PureWhite,
                        fontSize = 10.5.sp,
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
                    fontSize = 10.5.sp
                )
            }
        }

        if (statusBanner != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SurdoColors.CardSurface)
                    .clickable(onClick = onDismissBanner)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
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

        // MIDDLE FALLING NOTES PIANO ROLL (Ballad: #6B7F99 L Bass + #0A84FF R Melody with L/R labels)
        FallingNotesCanvas(
            visibleWhiteMidiNotes = visibleWhiteNotes,
            events = activeEvents,
            arrangementMode = selectedMode,
            currentBeatProvider = { currentBeat },
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.56f)
                .padding(horizontal = 20.dp)
        )

        // BOTTOM INTERACTIVE PLAYABLE KEYBOARD with Ballad L/R color separation & Apple Red Mistake Flash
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
            highlightedNotes = highlightedRightKeys,
            secondaryHighlightedNotes = activeLeftNotes,
            keyBadges = balladKeyBadges,
            splitAfterMidi = if (selectedMode == ArrangementMode.BALLAD) 59 else null,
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
private fun ArrangementChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) SurdoColors.AppleBlue else Color.Transparent)
            .springClickable(pressedScale = 0.93f, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) SurdoColors.PureWhite else SurdoColors.TextSecondary,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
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
            .padding(horizontal = 6.dp, vertical = 4.dp),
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
    arrangementMode: ArrangementMode,
    currentBeatProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val whiteIndexByMidi = remember(visibleWhiteMidiNotes) {
        val map = HashMap<Int, Int>(visibleWhiteMidiNotes.size * 2)
        visibleWhiteMidiNotes.forEachIndexed { idx, midi -> map[midi] = idx }
        map
    }

    val handLabelPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = android.graphics.Color.WHITE
        }
    }

    Canvas(modifier = modifier.background(SurdoColors.OledBlack)) {
        val w = size.width
        val h = size.height
        val whiteCount = visibleWhiteMidiNotes.size
        if (whiteCount == 0 || w <= 0f || h <= 0f) return@Canvas

        val whiteW = w / whiteCount.toFloat()
        val currentBeat = currentBeatProvider()

        // Octave vertical guide lines (+ subtle split hairline at C4 in Ballad mode)
        for (idx in 0 until whiteCount) {
            val midi = visibleWhiteMidiNotes[idx]
            if (midi % 12 == 0) {
                val x = idx * whiteW
                val isBalladSplit = arrangementMode == ArrangementMode.BALLAD &&
                    midi == SmartPianoArranger.BALLAD_SPLIT_MIDI
                drawLine(
                    color = if (isBalladSplit) BalladSplitLineColor else Color(0xFF141416),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = if (isBalladSplit) 1.5.dp.toPx() else 1.dp.toPx()
                )
            }
        }

        val visibleBeatsAhead = 6.5f
        val pxPerBeat = h / visibleBeatsAhead
        val minBarH = 14.dp.toPx()
        val corner = CornerRadius(5.dp.toPx(), 5.dp.toPx())
        val minLabelBarH = 16.dp.toPx()
        val labelBottomPad = 5.dp.toPx()

        for (eIdx in events.indices) {
            val ev = events[eIdx]
            val deltaBeat = ev.beat - currentBeat
            if (deltaBeat < -ev.durationBeats - 4f) continue
            if (deltaBeat > visibleBeatsAhead + 2f) continue

            val barBottomY = h - (deltaBeat * pxPerBeat)
            val barHeight = (ev.durationBeats * pxPerBeat).coerceAtLeast(minBarH)
            val barTopY = barBottomY - barHeight

            if (barBottomY >= 0f && barTopY <= h + 12f) {
                val isCurrent = deltaBeat <= 0.25f && deltaBeat >= -ev.durationBeats
                val clippedTop = barTopY.coerceAtLeast(0f)
                val clippedBottom = barBottomY.coerceAtMost(h)
                val drawH = (clippedBottom - clippedTop).coerceAtLeast(0f)

                if (drawH > 2f) {
                    val notes = ev.midiNotes
                    for (nIdx in notes.indices) {
                        val midi = notes[nIdx]
                        val isLeftHand = arrangementMode == ArrangementMode.BALLAD && (
                            midi in ev.leftHandMidiNotes ||
                                (ev.leftHandMidiNotes.isEmpty() && ev.rightHandMidiNotes.isEmpty() && midi < SmartPianoArranger.BALLAD_SPLIT_MIDI)
                            )

                        val barColor = when (arrangementMode) {
                            ArrangementMode.BALLAD -> when {
                                isLeftHand && isCurrent -> BalladBassActiveColor
                                isLeftHand -> BalladBassColor
                                isCurrent -> BalladMelodyActiveColor
                                else -> BalladMelodyColor
                            }
                            ArrangementMode.EASY -> if (isCurrent) SurdoColors.AppleBlue else EasyUpcomingColor
                            ArrangementMode.FULL -> if (isCurrent) SurdoColors.AppleBlue else Color(0xFF8E8E93)
                        }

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
                            // Subtle L / R label near bottom of Ballad falling bars
                            if (arrangementMode == ArrangementMode.BALLAD && drawH >= minLabelBarH) {
                                val handTag = if (isLeftHand) "L" else "R"
                                drawIntoCanvas { canvas ->
                                    handLabelPaint.textSize = (barW * 0.48f).coerceIn(8.dp.toPx(), 11.dp.toPx())
                                    handLabelPaint.alpha = if (isCurrent) 245 else 210
                                    canvas.nativeCanvas.drawText(
                                        handTag,
                                        leftX + barW * 0.5f,
                                        clippedBottom - labelBottomPad,
                                        handLabelPaint
                                    )
                                }
                            }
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
