package com.surdoplay.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surdoplay.app.data.model.FingerGuideStep
import com.surdoplay.app.data.model.FingerNote
import com.surdoplay.app.data.model.LessonProgress
import com.surdoplay.app.data.model.LessonProgressMath
import com.surdoplay.app.data.model.LessonsBundle
import com.surdoplay.app.data.model.PianoMath
import com.surdoplay.app.data.model.RoadmapStep
import com.surdoplay.app.ui.components.HandOverlayCanvas
import com.surdoplay.app.ui.components.PianoKeyboardView
import com.surdoplay.app.ui.components.SurdoIcons
import com.surdoplay.app.ui.components.springClickable
import com.surdoplay.app.ui.theme.LocalSurdoStrings
import com.surdoplay.app.ui.theme.SurdoColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Screen 06: Interactive Finger Placement Guide with Stage 3 Practice Mistake Feedback:
 * - Wrong key presses flash cleanly in Apple Red (#FF3B30) with subtle error helper text.
 * - "Retry" button restarts the active exercise cleanly.
 * - "Watch Demo" button automatically plays & highlights the correct notes/chord via Oboe audio.
 */
@Composable
fun FingerGuideScreen(
    lessons: LessonsBundle,
    roadmapStepId: String,
    lessonProgress: LessonProgress,
    pressedMidiNotesProvider: () -> Set<Int>,
    showHandOverlay: Boolean,
    useDoReMiLabels: Boolean,
    onToggleHandOverlay: () -> Unit,
    onNoteOn: (Int) -> Unit,
    onNoteOff: (Int) -> Unit,
    onStopAllAudio: () -> Unit,
    onExerciseCompleted: (stepId: String, exerciseId: String) -> Unit,
    onOpenNextRoadmapStep: (String) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalSurdoStrings.current
    val scope = rememberCoroutineScope()

    val roadmapSteps = lessons.roadmapSteps
    val currentRoadmapIdx = roadmapSteps.indexOfFirst { it.id == roadmapStepId }.coerceAtLeast(0)
    val roadmapStep = roadmapSteps.getOrNull(currentRoadmapIdx)
        ?: RoadmapStep(roadmapStepId, 1, "Lesson", "CHORDS")
    val nextRoadmapStep = roadmapSteps.getOrNull(currentRoadmapIdx + 1)

    val guideSteps = remember(lessons, roadmapStep.id) {
        LessonProgressMath.exercisesForStep(lessons, roadmapStep).ifEmpty {
            listOf(
                FingerGuideStep(
                    id = "fallback_cmaj",
                    stepNumber = 1,
                    title = "C Major",
                    subtitle = "Root Position • Triad",
                    handLabel = "Right Hand • Fingers 1, 3, 5",
                    instruction = "Press highlighted keys together to play C Major",
                    notes = listOf(FingerNote(60, 1), FingerNote(64, 3), FingerNote(67, 5))
                )
            )
        }
    }

    val initialIndex = remember(roadmapStep.id, guideSteps) {
        val firstIncomplete = guideSteps.indexOfFirst {
            it.resolvedId(roadmapStep.id) !in lessonProgress.completedExerciseIds
        }
        if (firstIncomplete >= 0) firstIncomplete else 0
    }

    var currentIndex by remember(roadmapStep.id) {
        mutableIntStateOf(initialIndex.coerceIn(0, guideSteps.lastIndex))
    }
    var menuExpanded by remember { mutableStateOf(false) }
    var chordMatched by remember { mutableStateOf(false) }
    var showStepCompleteOverlay by remember(roadmapStep.id) { mutableStateOf(false) }

    // Stage 3 Mistake feedback & Watch Demo state
    var errorFlashNotes by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var isDemoPlaying by remember { mutableStateOf(false) }
    var demoHighlightedPressed by remember { mutableStateOf<Set<Int>>(emptySet()) }

    DisposableEffect(Unit) {
        onDispose {
            isDemoPlaying = false
            demoHighlightedPressed = emptySet()
            onStopAllAudio()
        }
    }

    val exercise = guideSteps[currentIndex]
    val targetMidiSet = remember(exercise) { exercise.notes.map { it.midi }.toSet() }
    val highlightedMap = remember(exercise) { exercise.notes.associate { it.midi to it.finger } }

    // Clear mistake flash & demo when switching exercises
    LaunchedEffect(currentIndex, roadmapStep.id) {
        errorFlashNotes = emptySet()
        isDemoPlaying = false
        demoHighlightedPressed = emptySet()
    }

    // Watch Demo auto-play coroutine: plays each note one-by-one, then all notes together as a chord
    LaunchedEffect(isDemoPlaying, exercise) {
        if (!isDemoPlaying) {
            demoHighlightedPressed = emptySet()
            return@LaunchedEffect
        }
        val orderedNotes = exercise.notes.map { it.midi }
        try {
            onStopAllAudio()
            delay(180L)
            // 1. Arpeggiate each note individually so the user sees finger order
            for (midi in orderedNotes) {
                if (!isDemoPlaying) break
                demoHighlightedPressed = setOf(midi)
                onNoteOn(midi)
                delay(420L)
                onNoteOff(midi)
                demoHighlightedPressed = emptySet()
                delay(120L)
            }
            // 2. Play the full target chord together
            if (isDemoPlaying && orderedNotes.size > 1) {
                delay(160L)
                demoHighlightedPressed = orderedNotes.toSet()
                orderedNotes.forEach { onNoteOn(it) }
                delay(900L)
                orderedNotes.forEach { onNoteOff(it) }
                demoHighlightedPressed = emptySet()
            }
        } finally {
            orderedNotes.forEach { onNoteOff(it) }
            demoHighlightedPressed = emptySet()
            isDemoPlaying = false
        }
    }

    val visibleWhiteNotes = remember(exercise) {
        val minTarget = exercise.notes.minOfOrNull { it.midi } ?: 60
        val startMidi = when {
            minTarget < 53 -> 48
            minTarget < 58 -> 50
            else -> 53
        }
        PianoMath.whiteKeysInRange(startMidi, startMidi + 23).take(14)
    }

    // Real-time multi-touch chord verification (ignores demo auto-play so user earns completion)
    val pressedNow = pressedMidiNotesProvider()
    LaunchedEffect(pressedNow, targetMidiSet, currentIndex, showStepCompleteOverlay, isDemoPlaying) {
        if (!isDemoPlaying &&
            !showStepCompleteOverlay &&
            !chordMatched &&
            targetMidiSet.isNotEmpty() &&
            pressedNow.containsAll(targetMidiSet)
        ) {
            errorFlashNotes = emptySet()
            chordMatched = true
            onExerciseCompleted(roadmapStep.id, exercise.resolvedId(roadmapStep.id))
            delay(750L)
            chordMatched = false
            if (currentIndex < guideSteps.lastIndex) {
                currentIndex += 1
            } else {
                showStepCompleteOverlay = true
            }
        }
    }

    val handAnchorX = remember(visibleWhiteNotes, exercise) {
        val indices = exercise.notes.mapNotNull { note ->
            val idx = visibleWhiteNotes.indexOfFirst { it >= note.midi }
            if (idx >= 0) idx else null
        }
        if (indices.isEmpty() || visibleWhiteNotes.isEmpty()) 0.54f
        else ((indices.average().toFloat() + 0.5f) / visibleWhiteNotes.size.toFloat()).coerceIn(0.25f, 0.78f)
    }

    val targetProgress = if (showStepCompleteOverlay) 1f
    else (currentIndex + if (chordMatched) 1 else 0).toFloat() / guideSteps.size.coerceAtLeast(1).toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress.coerceIn(0.06f, 1f),
        animationSpec = tween(240),
        label = "lessonProgress"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SurdoColors.OledBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 10.dp, bottom = 10.dp)
        ) {
            // Top Practice Header Bar with Retry & Watch Demo buttons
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
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .springClickable(pressedScale = 0.92f) {
                                isDemoPlaying = false
                                onStopAllAudio()
                                onBack()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = SurdoIcons.ArrowLeft,
                            contentDescription = strings.back,
                            tint = SurdoColors.PureWhite,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = exercise.title,
                                color = SurdoColors.PureWhite,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (chordMatched) {
                                Icon(
                                    imageVector = SurdoIcons.CheckCircle,
                                    contentDescription = "Matched",
                                    tint = SurdoColors.AppleGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(
                            text = "${roadmapStep.title} • ${exercise.subtitle}",
                            color = SurdoColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                // Center: Animated Progress Bar
                Box(
                    modifier = Modifier
                        .width(150.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(SurdoColors.ElevatedSurface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                when {
                                    errorFlashNotes.isNotEmpty() -> SurdoColors.AppleRed
                                    chordMatched || showStepCompleteOverlay -> SurdoColors.AppleGreen
                                    else -> SurdoColors.AppleBlue
                                }
                            )
                    )
                }

                // Right cluster: Retry + Watch Demo + Step count + Overflow Menu
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 1. Retry button
                    Row(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(RoundedCornerShape(50))
                            .background(SurdoColors.CardSurface)
                            .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(50))
                            .springClickable(pressedScale = 0.93f) {
                                isDemoPlaying = false
                                errorFlashNotes = emptySet()
                                chordMatched = false
                                onStopAllAudio()
                            }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = SurdoIcons.Replay,
                            contentDescription = strings.retry,
                            tint = SurdoColors.TextPrimary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = strings.retry,
                            color = SurdoColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // 2. Watch Demo (Auto-Play) button
                    Row(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (isDemoPlaying) SurdoColors.AppleBlue else SurdoColors.CardSurface)
                            .border(
                                width = 0.75.dp,
                                color = if (isDemoPlaying) SurdoColors.AppleBlue else SurdoColors.SubtleBorder,
                                shape = RoundedCornerShape(50)
                            )
                            .springClickable(pressedScale = 0.93f) {
                                errorFlashNotes = emptySet()
                                isDemoPlaying = !isDemoPlaying
                            }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isDemoPlaying) SurdoIcons.Pause else SurdoIcons.Play,
                            contentDescription = strings.watchDemo,
                            tint = SurdoColors.PureWhite,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isDemoPlaying) strings.stopDemo else strings.watchDemo,
                            color = SurdoColors.PureWhite,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Text(
                        text = "${currentIndex + 1}/${guideSteps.size}",
                        color = SurdoColors.TextSecondary,
                        fontSize = 12.sp
                    )

                    Box {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { menuExpanded = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = SurdoIcons.MoreHoriz,
                                contentDescription = "Lesson Options",
                                tint = SurdoColors.PureWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = SurdoColors.CardSurface
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (showHandOverlay) "Hide Hand Guide" else "Show Hand Guide",
                                        color = SurdoColors.PureWhite,
                                        fontSize = 13.sp
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onToggleHandOverlay()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Previous Exercise", color = SurdoColors.PureWhite, fontSize = 13.sp) },
                                enabled = currentIndex > 0,
                                onClick = {
                                    menuExpanded = false
                                    currentIndex = (currentIndex - 1).coerceAtLeast(0)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Skip Exercise", color = SurdoColors.PureWhite, fontSize = 13.sp) },
                                enabled = currentIndex < guideSteps.lastIndex,
                                onClick = {
                                    menuExpanded = false
                                    currentIndex = (currentIndex + 1).coerceAtMost(guideSteps.lastIndex)
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = SurdoColors.HairlineDivider, thickness = 0.75.dp)

            // Interactive Piano Keyboard with Apple Red (#FF3B30) Mistake Flash + Hand Overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 24.dp)
            ) {
                PianoKeyboardView(
                    visibleWhiteMidiNotes = visibleWhiteNotes,
                    pressedMidiNotesProvider = { pressedMidiNotesProvider() + demoHighlightedPressed },
                    onNoteOn = { midi ->
                        if (isDemoPlaying) isDemoPlaying = false
                        onNoteOn(midi)
                        if (midi !in targetMidiSet && !chordMatched) {
                            errorFlashNotes = errorFlashNotes + midi
                            scope.launch {
                                delay(420L)
                                errorFlashNotes = errorFlashNotes - midi
                            }
                        }
                    },
                    onNoteOff = onNoteOff,
                    showLabels = true,
                    useDoReMiLabels = useDoReMiLabels,
                    highlightedNotes = highlightedMap,
                    errorNotesProvider = { errorFlashNotes },
                    showFeltStrip = false,
                    modifier = Modifier.fillMaxSize()
                )

                if (showHandOverlay) {
                    HandOverlayCanvas(
                        anchorFractionX = handAnchorX,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Bottom Helper Row with Mistake / Demo / Match feedback
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val (statusText, statusColor) = when {
                    isDemoPlaying -> strings.demoPlayingHint to SurdoColors.AppleBlue
                    errorFlashNotes.isNotEmpty() -> strings.wrongKeyHint to SurdoColors.AppleRed
                    chordMatched -> "Clean! ${exercise.title} verified." to SurdoColors.AppleGreen
                    else -> exercise.instruction to SurdoColors.TextSecondary
                }
                Text(
                    text = statusText,
                    color = statusColor,
                    fontSize = 12.sp,
                    fontWeight = if (errorFlashNotes.isNotEmpty() || isDemoPlaying) FontWeight.Medium else FontWeight.Normal
                )
                Text(
                    text = exercise.handLabel,
                    color = SurdoColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        // Minimalist Apple-style Step Completion Modal Overlay
        if (showStepCompleteOverlay) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(360.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(SurdoColors.CardSurface)
                        .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(22.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = SurdoIcons.CheckCircle,
                        contentDescription = null,
                        tint = SurdoColors.AppleGreen,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "${roadmapStep.title} Complete",
                        color = SurdoColors.PureWhite,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Daily Practice Streak: ${lessonProgress.streakDays} ${if (lessonProgress.streakDays == 1) "day" else "days"}",
                        color = SurdoColors.TextSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(50))
                                .background(SurdoColors.ElevatedSurface)
                                .springClickable(pressedScale = 0.95f, onClick = onBack),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(strings.roadmap, color = SurdoColors.PureWhite, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                        if (nextRoadmapStep != null) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(SurdoColors.PureWhite)
                                    .springClickable(pressedScale = 0.95f) {
                                        showStepCompleteOverlay = false
                                        onOpenNextRoadmapStep(nextRoadmapStep.id)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(strings.nextStep, color = SurdoColors.PureBlack, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
