package com.surdoplay.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surdoplay.app.data.model.AppLanguage
import com.surdoplay.app.data.model.CoachRound
import com.surdoplay.app.data.model.CurriculumLesson
import com.surdoplay.app.data.model.KeyboardSize
import com.surdoplay.app.data.model.LessonChordPad
import com.surdoplay.app.data.model.LessonProgress
import com.surdoplay.app.data.model.LessonProgressMath
import com.surdoplay.app.data.model.LessonStepEvent
import com.surdoplay.app.data.model.LessonTrack
import com.surdoplay.app.data.model.LessonTrackMode
import com.surdoplay.app.data.model.PianoMath
import com.surdoplay.app.data.model.RoundEvaluation
import com.surdoplay.app.ui.components.PianoKeyboardView
import com.surdoplay.app.ui.components.SurdoIcons
import com.surdoplay.app.ui.components.springClickable
import com.surdoplay.app.ui.theme.LocalSurdoStrings
import com.surdoplay.app.ui.theme.SurdoColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Unified Phone-Ergonomic Coach Practice Screen for all 4 Curriculum Tracks:
 * - Track 1 (ONE_FINGER_MELODY): 1-finger guided keyboard discovery & melodies.
 * - Track 2 (TWO_THUMB_SPLIT): Left Thumb (L • Bass) + Right Thumb (R • Melody) split keyboard.
 * - Track 3 (EASY_POP_CHORDS): 1-tap chord pads + Play Pattern rhythmic beat loop + direct keys.
 * - Track 4 (FULL_SONG_PRACTICE): Song section headers, 70% Slow / 100% Tempo & cue pills.
 *
 * Implements the 3-Round Coach Mastery Loop:
 * - Round 1/3 (Guided Learn): Full blue highlights, circular badges, labels, 75% tempo.
 * - Round 2/3 (Muscle Memory): Subtle 24% blue tint, L/R cue only in Track 2, no labels, 90% tempo.
 * - Round 3/3 (Solo Test): No highlights, no labels, live accuracy badge, 100% tempo (85%+ & steady beat).
 * - Mastery triggers the Coach Check-In Modal ("Practice Again" / "Next Lesson").
 * Pure visual & Oboe audio feedback — zero haptic vibration.
 */
@Composable
fun LessonPracticeScreen(
    track: LessonTrack,
    lesson: CurriculumLesson,
    nextLesson: CurriculumLesson?,
    lessonProgress: LessonProgress,
    language: AppLanguage,
    keyboardSize: KeyboardSize,
    useDoReMiLabels: Boolean,
    pressedMidiNotesProvider: () -> Set<Int>,
    onNoteOn: (Int) -> Unit,
    onNoteOff: (Int) -> Unit,
    onStopAllAudio: () -> Unit,
    onRoundPassed: (lessonId: String, roundNumber: Int) -> Unit,
    onOpenNextLesson: (String) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalSurdoStrings.current
    val scope = rememberCoroutineScope()

    val steps = remember(lesson.id, lesson.steps) {
        lesson.steps.ifEmpty {
            listOf(
                LessonStepEvent(
                    midiNotes = listOf(60),
                    promptEn = lesson.instructionEn,
                    promptKm = lesson.instructionKm
                )
            )
        }
    }

    val chordPads = remember(lesson.id, lesson.chordPads, steps) {
        if (lesson.chordPads.isNotEmpty()) {
            lesson.chordPads
        } else {
            val seen = LinkedHashMap<String, List<Int>>()
            steps.forEach { step ->
                val label = step.chordLabel
                if (!label.isNullOrBlank() && label !in seen && step.midiNotes.isNotEmpty()) {
                    seen[label] = step.midiNotes
                }
            }
            seen.map { (label, notes) -> LessonChordPad(label = label, midiNotes = notes) }
        }
    }

    val hasTwoThumbSplit = remember(track.mode, steps) {
        track.mode == LessonTrackMode.TWO_THUMB_SPLIT ||
            (track.mode == LessonTrackMode.FULL_SONG_PRACTICE &&
                steps.any { step -> step.badges.values.any { it == "L" || it == "R" } })
    }

    // 3-Round Coach Loop State (cleanly reset per lesson.id)
    var coachRound by remember(lesson.id) { mutableStateOf(CoachRound.ROUND_1_LEARN) }
    var stepIndex by remember(lesson.id) { mutableIntStateOf(0) }
    var mistakes by remember(lesson.id) { mutableIntStateOf(0) }
    var onTimeSteps by remember(lesson.id) { mutableIntStateOf(0) }
    var lastStepTimestampMs by remember(lesson.id) { mutableLongStateOf(0L) }
    var stepMatched by remember(lesson.id) { mutableStateOf(false) }
    var roundFailedBanner by remember(lesson.id) { mutableStateOf<String?>(null) }
    var roundPassedBanner by remember(lesson.id) { mutableStateOf(false) }
    var showCheckInModal by remember(lesson.id) { mutableStateOf(false) }
    var errorFlashNotes by remember(lesson.id) { mutableStateOf<Set<Int>>(emptySet()) }
    var mistakeHintActive by remember(lesson.id) { mutableStateOf(false) }
    var isDemoPlaying by remember(lesson.id) { mutableStateOf(false) }
    var demoStepIndex by remember(lesson.id) { mutableIntStateOf(-1) }
    var demoPressedNotes by remember(lesson.id) { mutableStateOf<Set<Int>>(emptySet()) }
    var isPatternPlaying by remember(lesson.id) { mutableStateOf(false) }
    var beatPulseIndex by remember(lesson.id) { mutableIntStateOf(0) }
    var patternPulseNotes by remember(lesson.id) { mutableStateOf<Set<Int>>(emptySet()) }
    var padPressedNotes by remember(lesson.id) { mutableStateOf<Set<Int>>(emptySet()) }
    var lastActivePadNotes by remember(lesson.id) { mutableStateOf<List<Int>>(emptyList()) }
    var errorPadLabel by remember(lesson.id) { mutableStateOf<String?>(null) }
    var lastEvaluation by remember(lesson.id) { mutableStateOf<RoundEvaluation?>(null) }
    var userPressedKeys by remember(lesson.id) { mutableStateOf<Set<Int>>(emptySet()) }
    var attemptGeneration by remember(lesson.id) { mutableIntStateOf(0) }
    var padPlaybackGeneration by remember(lesson.id) { mutableIntStateOf(0) }

    // Mandatory Audio & Loop Cleanup on exit or lesson change
    DisposableEffect(lesson.id) {
        onDispose {
            isDemoPlaying = false
            isPatternPlaying = false
            demoPressedNotes = emptySet()
            padPressedNotes = emptySet()
            patternPulseNotes = emptySet()
            userPressedKeys = emptySet()
            onStopAllAudio()
        }
    }

    val safeStepIndex = stepIndex.coerceIn(0, steps.lastIndex)
    val currentStep = steps[safeStepIndex]
    val targetMidiSet = remember(currentStep) { currentStep.midiNotes.toSet() }

    val effectiveBpm = remember(lesson.bpm, lesson.targetTempoRatio, coachRound) {
        (lesson.bpm * lesson.targetTempoRatio * coachRound.tempoMultiplier)
            .toInt()
            .coerceIn(36, 200)
    }

    val visibleWhiteNotes = remember(lesson.id, lesson.keyboardStartMidi, lesson.keyboardEndMidi, steps, chordPads, keyboardSize) {
        computeErgonomicWhiteNotes(
            lesson = lesson,
            steps = steps,
            chordPads = chordPads,
            keyboardSize = keyboardSize
        )
    }

    // Watch Demo auto-play coroutine: plays all lesson steps sequentially with Oboe sound & blue highlights
    LaunchedEffect(isDemoPlaying, lesson.id, effectiveBpm) {
        if (!isDemoPlaying) {
            demoPressedNotes = emptySet()
            demoStepIndex = -1
            return@LaunchedEffect
        }
        isPatternPlaying = false
        var activeDemoNotes = emptyList<Int>()
        try {
            onStopAllAudio()
            delay(180L)
            val msPerBeat = 60_000f / effectiveBpm.toFloat()
            for (idx in steps.indices) {
                if (!isDemoPlaying) break
                val step = steps[idx]
                demoStepIndex = idx
                val notes = step.midiNotes
                activeDemoNotes = notes
                demoPressedNotes = notes.toSet()
                notes.forEach { onNoteOn(it) }

                val totalStepMs = (step.beatDuration.coerceAtLeast(0.5f) * msPerBeat).toLong()
                val holdMs = (totalStepMs * 0.80f).toLong().coerceIn(220L, 1600L)
                val gapMs = (totalStepMs * 0.20f).toLong().coerceIn(70L, 280L)
                delay(holdMs)

                notes.forEach { onNoteOff(it) }
                activeDemoNotes = emptyList()
                demoPressedNotes = emptySet()
                delay(gapMs)
            }
        } finally {
            activeDemoNotes.forEach { onNoteOff(it) }
            demoPressedNotes = emptySet()
            demoStepIndex = -1
            isDemoPlaying = false
        }
    }

    // Track 3 "Play Pattern" rhythmic Oboe beat cue loop (4-beat pulse at effectiveBpm)
    LaunchedEffect(isPatternPlaying, effectiveBpm, lesson.id) {
        if (!isPatternPlaying) {
            patternPulseNotes = emptySet()
            beatPulseIndex = 0
            return@LaunchedEffect
        }
        val beatMs = (60_000f / effectiveBpm.coerceIn(40, 200).toFloat())
            .toLong()
            .coerceIn(280L, 1500L)
        var beat = 0
        var activeBeatMidi: Int? = null
        try {
            while (isPatternPlaying) {
                beatPulseIndex = beat
                // Soft low bass pulse on beats 1 & 3 (C2=36 downbeat, G2=43 midpoint)
                val pulseMidi = when (beat) {
                    0 -> 36
                    2 -> 43
                    else -> null
                }
                if (pulseMidi != null) {
                    activeBeatMidi = pulseMidi
                    patternPulseNotes = setOf(pulseMidi)
                    onNoteOn(pulseMidi)
                    val tapMs = if (beat == 0) 90L else 55L
                    delay(tapMs)
                    onNoteOff(pulseMidi)
                    activeBeatMidi = null
                    patternPulseNotes = emptySet()
                    delay((beatMs - tapMs).coerceAtLeast(60L))
                } else {
                    delay(beatMs)
                }
                beat = (beat + 1) % 4
            }
        } finally {
            activeBeatMidi?.let { onNoteOff(it) }
            patternPulseNotes = emptySet()
            beatPulseIndex = 0
        }
    }

    fun resetRoundAttempt(targetRound: CoachRound = coachRound, stopPattern: Boolean = false) {
        attemptGeneration += 1
        padPlaybackGeneration += 1
        isDemoPlaying = false
        if (stopPattern) isPatternPlaying = false
        coachRound = targetRound
        stepIndex = 0
        mistakes = 0
        onTimeSteps = 0
        lastStepTimestampMs = 0L
        stepMatched = false
        roundFailedBanner = null
        roundPassedBanner = false
        mistakeHintActive = false
        errorFlashNotes = emptySet()
        errorPadLabel = null
        padPressedNotes = emptySet()
        lastActivePadNotes = emptyList()
        userPressedKeys = emptySet()
        onStopAllAudio()
    }

    fun isInputActive(): Boolean =
        !isDemoPlaying && !showCheckInModal && !roundPassedBanner && roundFailedBanner == null

    fun triggerMistakeFeedback(wrongNotes: Collection<Int>, wrongPad: String? = null) {
        mistakes += 1
        mistakeHintActive = true
        if (wrongPad != null) errorPadLabel = wrongPad
        val wrongSet = wrongNotes.toSet()
        if (wrongSet.isNotEmpty()) {
            errorFlashNotes = errorFlashNotes + wrongSet
        }
        val errGen = attemptGeneration
        scope.launch {
            delay(420L)
            if (wrongSet.isNotEmpty()) {
                errorFlashNotes = errorFlashNotes - wrongSet
            }
            if (wrongPad != null && errorPadLabel == wrongPad) {
                errorPadLabel = null
            }
        }
        scope.launch {
            delay(1800L)
            if (attemptGeneration == errGen) {
                mistakeHintActive = false
            }
        }
    }

    fun completeCurrentStep() {
        val liveIdx = stepIndex.coerceIn(0, steps.lastIndex)
        val liveRound = coachRound
        val liveEffectiveBpm = (lesson.bpm * lesson.targetTempoRatio * liveRound.tempoMultiplier)
            .toInt()
            .coerceIn(36, 200)
        val nowMs = System.currentTimeMillis()
        val isOnTime = if (liveIdx == 0 || lastStepTimestampMs == 0L) {
            true
        } else {
            val prevStep = steps.getOrNull(liveIdx - 1) ?: steps[liveIdx]
            LessonProgressMath.isStepTimingAcceptable(
                elapsedMs = (nowMs - lastStepTimestampMs).coerceAtLeast(0L),
                expectedBeatDuration = prevStep.beatDuration,
                effectiveBpm = liveEffectiveBpm
            )
        }
        val updatedOnTime = onTimeSteps + if (isOnTime) 1 else 0
        onTimeSteps = updatedOnTime
        lastStepTimestampMs = nowMs
        mistakeHintActive = false
        errorFlashNotes = emptySet()
        errorPadLabel = null

        val gen = attemptGeneration
        stepMatched = true
        scope.launch {
            delay(220L)
            if (attemptGeneration == gen && !roundPassedBanner && roundFailedBanner == null) {
                stepMatched = false
            }
        }

        if (liveIdx < steps.lastIndex) {
            stepIndex = liveIdx + 1
        } else {
            val eval = LessonProgressMath.evaluateRound(
                round = liveRound,
                totalSteps = steps.size,
                mistakes = mistakes,
                onTimeSteps = updatedOnTime
            )
            lastEvaluation = eval
            if (!eval.passed) {
                roundFailedBanner = if (eval.failedTiming && !eval.failedAccuracy) {
                    strings.coachTimingRetry
                } else {
                    strings.coachMistakeRetry
                }
                scope.launch {
                    delay(900L)
                    if (attemptGeneration == gen) {
                        stepIndex = 0
                        mistakes = 0
                        onTimeSteps = 0
                        lastStepTimestampMs = 0L
                        stepMatched = false
                        roundFailedBanner = null
                        mistakeHintActive = false
                        errorFlashNotes = emptySet()
                        errorPadLabel = null
                        userPressedKeys = emptySet()
                    }
                }
            } else {
                onRoundPassed(lesson.id, liveRound.number)
                val nextRound = liveRound.nextOrNull()
                if (nextRound != null) {
                    roundPassedBanner = true
                    scope.launch {
                        delay(950L)
                        if (attemptGeneration == gen) {
                            coachRound = nextRound
                            stepIndex = 0
                            mistakes = 0
                            onTimeSteps = 0
                            lastStepTimestampMs = 0L
                            stepMatched = false
                            roundPassedBanner = false
                            roundFailedBanner = null
                            mistakeHintActive = false
                            errorFlashNotes = emptySet()
                            errorPadLabel = null
                            userPressedKeys = emptySet()
                        }
                    }
                } else {
                    // Round 3/3 Solo Test Passed -> Show Coach Check-In Modal
                    isPatternPlaying = false
                    isDemoPlaying = false
                    stepMatched = false
                    roundPassedBanner = false
                    showCheckInModal = true
                }
            }
        }
    }

    fun handlePianoKeyDown(midi: Int) {
        if (isDemoPlaying) isDemoPlaying = false
        onNoteOn(midi)
        val nextPressed = userPressedKeys + midi
        userPressedKeys = nextPressed
        if (!isInputActive()) return

        val liveIdx = stepIndex.coerceIn(0, steps.lastIndex)
        val liveTargets = steps[liveIdx].midiNotes.toSet()
        if (midi !in liveTargets) {
            triggerMistakeFeedback(listOf(midi))
        } else if (liveTargets.isNotEmpty() && nextPressed.containsAll(liveTargets)) {
            completeCurrentStep()
        }
    }

    fun handlePianoKeyUp(midi: Int) {
        userPressedKeys = userPressedKeys - midi
        onNoteOff(midi)
    }

    fun handleChordPadTap(pad: LessonChordPad) {
        if (isDemoPlaying) isDemoPlaying = false
        val notes = pad.midiNotes
        if (notes.isNotEmpty()) {
            lastActivePadNotes.forEach { onNoteOff(it) }
            lastActivePadNotes = notes
            padPressedNotes = notes.toSet()
            notes.forEach { onNoteOn(it) }
            val padGen = ++padPlaybackGeneration
            scope.launch {
                delay(450L)
                if (padPlaybackGeneration == padGen) {
                    notes.forEach { onNoteOff(it) }
                    lastActivePadNotes = emptyList()
                    padPressedNotes = emptySet()
                }
            }
        }
        if (!isInputActive()) return

        val liveIdx = stepIndex.coerceIn(0, steps.lastIndex)
        val liveStep = steps[liveIdx]
        val liveTargets = liveStep.midiNotes.toSet()
        val matchesChord = (liveStep.chordLabel != null &&
            pad.label.equals(liveStep.chordLabel, ignoreCase = true)) ||
            (liveTargets.isNotEmpty() && notes.toSet().containsAll(liveTargets))

        if (matchesChord) {
            completeCurrentStep()
        } else {
            triggerMistakeFeedback(notes, wrongPad = pad.label)
        }
    }

    // Keyboard Hint Mapping strictly per active CoachRound (or Watch Demo)
    val activeDemoStep = if (isDemoPlaying) steps.getOrNull(demoStepIndex) else null
    val highlightedMap: Map<Int, Int?> = remember(isDemoPlaying, activeDemoStep, coachRound, targetMidiSet) {
        when {
            isDemoPlaying && activeDemoStep != null -> activeDemoStep.midiNotes.associateWith { null }
            coachRound == CoachRound.ROUND_1_LEARN -> targetMidiSet.associateWith { null }
            else -> emptyMap()
        }
    }
    val subtleHighlightSet: Set<Int> = remember(isDemoPlaying, coachRound, targetMidiSet) {
        when {
            isDemoPlaying -> emptySet()
            coachRound == CoachRound.ROUND_2_MEMORY -> targetMidiSet
            else -> emptySet()
        }
    }
    val activeKeyBadges: Map<Int, String> = remember(isDemoPlaying, activeDemoStep, coachRound, track.mode, currentStep) {
        when {
            isDemoPlaying && activeDemoStep != null -> activeDemoStep.badges
            coachRound == CoachRound.ROUND_1_LEARN -> currentStep.badges
            coachRound == CoachRound.ROUND_2_MEMORY -> {
                if (track.mode == LessonTrackMode.TWO_THUMB_SPLIT) {
                    currentStep.badges.filterValues { it == "L" || it == "R" }
                } else {
                    emptyMap()
                }
            }
            else -> emptyMap()
        }
    }
    val showKeyLabels = coachRound.showNoteLabels

    val liveAccuracy = remember(safeStepIndex, mistakes) {
        if (safeStepIndex == 0 && mistakes == 0) {
            100
        } else {
            LessonProgressMath.computeAccuracyPercent(
                correctSteps = safeStepIndex,
                mistakes = mistakes
            )
        }
    }

    val progressFraction = if (showCheckInModal || roundPassedBanner) {
        1f
    } else {
        (safeStepIndex.toFloat() / steps.size.coerceAtLeast(1).toFloat()).coerceIn(0.05f, 1f)
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction,
        animationSpec = tween(220),
        label = "practiceStepProgress"
    )

    val soloCueText = remember(currentStep, useDoReMiLabels) {
        formatStepCue(currentStep, useDoReMiLabels)
    }

    val (coachDotColor, coachBannerText, coachTextColor) = when {
        roundFailedBanner != null -> Triple(
            SurdoColors.AppleRed,
            roundFailedBanner ?: strings.coachMistakeRetry,
            SurdoColors.AppleRed
        )
        roundPassedBanner -> Triple(
            SurdoColors.AppleGreen,
            strings.coachRoundPassed,
            SurdoColors.AppleGreen
        )
        isDemoPlaying -> Triple(
            SurdoColors.AppleBlue,
            strings.demoPlayingHint,
            SurdoColors.AppleBlue
        )
        mistakeHintActive || errorFlashNotes.isNotEmpty() -> Triple(
            SurdoColors.AppleRed,
            strings.coachMistakeRetry,
            SurdoColors.AppleRed
        )
        coachRound == CoachRound.ROUND_2_MEMORY -> Triple(
            SurdoColors.AppleOrange,
            strings.coachRound2Prompt,
            SurdoColors.PureWhite
        )
        coachRound == CoachRound.ROUND_3_TEST -> Triple(
            SurdoColors.AppleGreen,
            strings.coachRound3Prompt,
            SurdoColors.PureWhite
        )
        else -> {
            val stepPrompt = currentStep.promptFor(language)
                .ifBlank { lesson.instructionFor(language) }
                .ifBlank { strings.coachRound1Prompt }
            Triple(
                if (stepMatched) SurdoColors.AppleGreen else SurdoColors.AppleBlue,
                stepPrompt,
                SurdoColors.PureWhite
            )
        }
    }

    val roundPillColor = when (coachRound) {
        CoachRound.ROUND_1_LEARN -> SurdoColors.AppleBlue
        CoachRound.ROUND_2_MEMORY -> SurdoColors.AppleOrange
        CoachRound.ROUND_3_TEST -> SurdoColors.AppleGreen
    }
    val roundTitle = when (coachRound) {
        CoachRound.ROUND_1_LEARN -> strings.round1Title
        CoachRound.ROUND_2_MEMORY -> strings.round2Title
        CoachRound.ROUND_3_TEST -> strings.round3Title
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SurdoColors.OledBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 6.dp, bottom = 6.dp)
        ) {
            // 1. TOP PRACTICE BAR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left: < Back | Lesson Title + Active Section Pill (Track 4)
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(SurdoColors.CardSurface)
                            .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(9.dp))
                            .springClickable(pressedScale = 0.92f) {
                                isDemoPlaying = false
                                isPatternPlaying = false
                                onStopAllAudio()
                                onBack()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = SurdoIcons.ArrowLeft,
                            contentDescription = strings.back,
                            tint = SurdoColors.PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${strings.lessonPrefix} ${lesson.number} • ${lesson.titleFor(language)}",
                                color = SurdoColors.PureWhite,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            val activeSection = currentStep.sectionLabel
                            if (track.mode == LessonTrackMode.FULL_SONG_PRACTICE && !activeSection.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(SurdoColors.AppleBlue.copy(alpha = 0.18f))
                                        .border(0.75.dp, SurdoColors.AppleBlue.copy(alpha = 0.45f), RoundedCornerShape(50))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = activeSection,
                                        color = SurdoColors.AppleBlue,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            } else if (stepMatched || LessonProgressMath.isLessonMastered(lesson.id, lessonProgress)) {
                                Icon(
                                    imageVector = SurdoIcons.CheckCircle,
                                    contentDescription = strings.masteredBadge,
                                    tint = SurdoColors.AppleGreen,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        Text(
                            text = "${track.titleFor(language)} • $roundTitle • $effectiveBpm BPM",
                            color = SurdoColors.TextSecondary,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Center: Round Pill + Step Progress Bar + Live Accuracy % Chip (Round 2/3)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .height(26.dp)
                            .clip(RoundedCornerShape(50))
                            .background(roundPillColor.copy(alpha = 0.16f))
                            .border(0.75.dp, roundPillColor.copy(alpha = 0.55f), RoundedCornerShape(50))
                            .padding(horizontal = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${strings.roundPrefix} ${coachRound.number}/3",
                            color = roundPillColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(88.dp)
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
                                        roundFailedBanner != null || errorFlashNotes.isNotEmpty() -> SurdoColors.AppleRed
                                        roundPassedBanner || showCheckInModal -> SurdoColors.AppleGreen
                                        else -> roundPillColor
                                    }
                                )
                        )
                    }

                    if (coachRound != CoachRound.ROUND_1_LEARN) {
                        val accColor = when {
                            liveAccuracy >= coachRound.minAccuracyPercent -> SurdoColors.AppleGreen
                            liveAccuracy >= 60 -> SurdoColors.AppleOrange
                            else -> SurdoColors.AppleRed
                        }
                        Box(
                            modifier = Modifier
                                .height(26.dp)
                                .clip(RoundedCornerShape(50))
                                .background(SurdoColors.CardSurface)
                                .border(0.75.dp, accColor.copy(alpha = 0.50f), RoundedCornerShape(50))
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${strings.accuracyLabel} $liveAccuracy%",
                                color = accColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Right: Retry + Watch Demo
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(50))
                            .background(SurdoColors.CardSurface)
                            .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(50))
                            .springClickable(pressedScale = 0.93f) {
                                resetRoundAttempt(targetRound = coachRound, stopPattern = false)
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
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }

                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (isDemoPlaying) SurdoColors.AppleBlue else SurdoColors.CardSurface)
                            .border(
                                width = 0.75.dp,
                                color = if (isDemoPlaying) SurdoColors.AppleBlue else SurdoColors.SubtleBorder,
                                shape = RoundedCornerShape(50)
                            )
                            .springClickable(pressedScale = 0.93f) {
                                errorFlashNotes = emptySet()
                                mistakeHintActive = false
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
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(5.dp))
            HorizontalDivider(color = SurdoColors.HairlineDivider, thickness = 0.75.dp)
            Spacer(modifier = Modifier.height(5.dp))

            // 2. COACH BANNER BAR (status dot + live coach prompt + solo cue + step dots ribbon)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurdoColors.CardSurface)
                    .border(
                        width = 0.75.dp,
                        color = when {
                            roundFailedBanner != null || errorFlashNotes.isNotEmpty() -> SurdoColors.AppleRed.copy(alpha = 0.55f)
                            roundPassedBanner -> SurdoColors.AppleGreen.copy(alpha = 0.55f)
                            else -> SurdoColors.SubtleBorder
                        },
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(coachDotColor)
                    )
                    Text(
                        text = coachBannerText,
                        color = coachTextColor,
                        fontSize = 12.sp,
                        fontWeight = if (coachTextColor != SurdoColors.PureWhite) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    // In Round 3 Solo Test (no keyboard labels/highlights), show ONLY the target note/chord/L-R symbol cue
                    if (coachRound == CoachRound.ROUND_3_TEST && !isDemoPlaying && soloCueText.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(SurdoColors.ElevatedSurface)
                                .border(0.75.dp, SurdoColors.AppleGreen.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = soloCueText,
                                color = SurdoColors.PureWhite,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                // Step dots ribbon (● ● ○ ○)
                val activeDotIdx = if (isDemoPlaying && demoStepIndex >= 0) demoStepIndex else safeStepIndex
                StepDotsRibbon(
                    totalSteps = steps.size,
                    activeIndex = activeDotIdx,
                    allCompleted = showCheckInModal || roundPassedBanner
                )
            }

            // 3. TRACK-SPECIFIC ERGONOMIC STRIP
            when (track.mode) {
                LessonTrackMode.TWO_THUMB_SPLIT -> {
                    Spacer(modifier = Modifier.height(5.dp))
                    TwoThumbSplitHeader(
                        leftLabel = strings.leftThumbLabel,
                        rightLabel = strings.rightThumbLabel,
                        leftActive = currentStep.badges.values.any { it == "L" },
                        rightActive = currentStep.badges.values.any { it == "R" },
                        showActiveGlow = coachRound != CoachRound.ROUND_3_TEST
                    )
                }

                LessonTrackMode.EASY_POP_CHORDS -> {
                    Spacer(modifier = Modifier.height(5.dp))
                    PopChordPadBar(
                        chordPads = chordPads,
                        coachRound = coachRound,
                        targetChordLabel = if (isDemoPlaying) activeDemoStep?.chordLabel else currentStep.chordLabel,
                        targetMidiSet = if (isDemoPlaying && activeDemoStep != null) activeDemoStep.midiNotes.toSet() else targetMidiSet,
                        errorPadLabel = errorPadLabel,
                        isDemoPlaying = isDemoPlaying,
                        isPatternPlaying = isPatternPlaying,
                        beatPulseIndex = beatPulseIndex,
                        playPatternLabel = strings.playPattern,
                        stopPatternLabel = strings.stopPattern,
                        onTapPad = { pad -> handleChordPadTap(pad) },
                        onTogglePattern = {
                            if (isDemoPlaying) isDemoPlaying = false
                            isPatternPlaying = !isPatternPlaying
                        }
                    )
                }

                LessonTrackMode.FULL_SONG_PRACTICE -> {
                    Spacer(modifier = Modifier.height(5.dp))
                    FullSongPracticeStrip(
                        sectionLabel = currentStep.sectionLabel,
                        tempoChipLabel = if (lesson.targetTempoRatio < 0.9f) strings.slowTempoLabel else strings.normalTempoLabel,
                        isSlowTempo = lesson.targetTempoRatio < 0.9f,
                        steps = steps,
                        currentIndex = if (isDemoPlaying && demoStepIndex >= 0) demoStepIndex else safeStepIndex,
                        useDoReMiLabels = useDoReMiLabels,
                        hideHints = coachRound == CoachRound.ROUND_3_TEST && !isDemoPlaying
                    )
                }

                LessonTrackMode.ONE_FINGER_MELODY -> {
                    // Clean, uncluttered phone space for Track 1 keyboard discovery
                }
            }

            Spacer(modifier = Modifier.height(5.dp))

            // 4. INTERACTIVE MULTI-TOUCH PIANO KEYBOARD
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 20.dp)
            ) {
                PianoKeyboardView(
                    visibleWhiteMidiNotes = visibleWhiteNotes,
                    pressedMidiNotesProvider = {
                        val backgroundFiltered = pressedMidiNotesProvider() - (patternPulseNotes - userPressedKeys)
                        backgroundFiltered + demoPressedNotes + padPressedNotes
                    },
                    onNoteOn = { midi -> handlePianoKeyDown(midi) },
                    onNoteOff = { midi -> handlePianoKeyUp(midi) },
                    showLabels = showKeyLabels,
                    useDoReMiLabels = useDoReMiLabels,
                    highlightedNotes = highlightedMap,
                    errorNotesProvider = { errorFlashNotes },
                    showFeltStrip = false,
                    keyBadges = activeKeyBadges,
                    subtleHighlightedNotes = subtleHighlightSet,
                    splitAfterMidi = if (hasTwoThumbSplit) 59 else null,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // 5. COACH CHECK-IN MODAL ON MASTERY (Round 3/3 Passed)
        if (showCheckInModal) {
            val modalBlockerSource = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f))
                    .clickable(
                        interactionSource = modalBlockerSource,
                        indication = null,
                        onClick = {}
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(390.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(SurdoColors.CardSurface)
                        .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(22.dp))
                        .padding(horizontal = 24.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = SurdoIcons.CheckCircle,
                        contentDescription = strings.masteredBadge,
                        tint = SurdoColors.AppleGreen,
                        modifier = Modifier.size(42.dp)
                    )

                    Text(
                        text = strings.checkInTitle,
                        color = SurdoColors.PureWhite,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = strings.checkInSubtitle,
                        color = SurdoColors.TextSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )

                    val accuracyVal = lastEvaluation?.accuracyPercent ?: 100
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(SurdoColors.AppleGreen.copy(alpha = 0.15f))
                                .border(0.75.dp, SurdoColors.AppleGreen.copy(alpha = 0.40f), RoundedCornerShape(50))
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "$accuracyVal% ${strings.accuracyLabel} • ${strings.roundPrefix} 3/3",
                                color = SurdoColors.AppleGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (lessonProgress.streakDays > 0) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(SurdoColors.ElevatedSurface)
                                    .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = SurdoIcons.Flame,
                                    contentDescription = null,
                                    tint = SurdoColors.AppleOrange,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "${lessonProgress.streakDays}",
                                    color = SurdoColors.PureWhite,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Left Pill: Practice Again (#2C2C2E ElevatedSurface, white text)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(50))
                                .background(SurdoColors.ElevatedSurface)
                                .springClickable(pressedScale = 0.95f) {
                                    showCheckInModal = false
                                    lastEvaluation = null
                                    resetRoundAttempt(targetRound = CoachRound.ROUND_1_LEARN, stopPattern = true)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.practiceAgain,
                                color = SurdoColors.PureWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Right Pill: Next Lesson / Back to Track (#0A84FF Apple Blue, white text)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(50))
                                .background(SurdoColors.AppleBlue)
                                .springClickable(pressedScale = 0.95f) {
                                    showCheckInModal = false
                                    isPatternPlaying = false
                                    isDemoPlaying = false
                                    onStopAllAudio()
                                    if (nextLesson != null) {
                                        onOpenNextLesson(nextLesson.id)
                                    } else {
                                        onBack()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (nextLesson != null) strings.nextLesson else strings.backToTrack,
                                color = SurdoColors.PureWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepDotsRibbon(
    totalSteps: Int,
    activeIndex: Int,
    allCompleted: Boolean
) {
    val maxDots = 10
    val safeTotal = totalSteps.coerceAtLeast(1)
    val startIdx = if (safeTotal <= maxDots) {
        0
    } else {
        (activeIndex - maxDots / 2).coerceIn(0, safeTotal - maxDots)
    }
    val endIdx = (startIdx + maxDots).coerceAtMost(safeTotal)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        for (idx in startIdx until endIdx) {
            val dotColor = when {
                allCompleted || idx < activeIndex -> SurdoColors.AppleGreen
                idx == activeIndex -> SurdoColors.AppleBlue
                else -> SurdoColors.PillActive
            }
            val dotSize = if (!allCompleted && idx == activeIndex) 7.dp else 5.5.dp
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = "${(activeIndex + 1).coerceAtMost(safeTotal)}/$safeTotal",
            color = SurdoColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun TwoThumbSplitHeader(
    leftLabel: String,
    rightLabel: String,
    leftActive: Boolean,
    rightActive: Boolean,
    showActiveGlow: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val leftHighlight = showActiveGlow && leftActive
        val rightHighlight = showActiveGlow && rightActive

        Box(
            modifier = Modifier
                .weight(1f)
                .height(24.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (leftHighlight) SurdoColors.AppleBlue.copy(alpha = 0.18f) else SurdoColors.CardSurface)
                .border(
                    width = 0.75.dp,
                    color = if (leftHighlight) SurdoColors.AppleBlue else SurdoColors.SubtleBorder,
                    shape = RoundedCornerShape(8.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = leftLabel,
                color = if (leftHighlight) SurdoColors.AppleBlue else SurdoColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }

        Box(
            modifier = Modifier
                .width(2.dp)
                .height(16.dp)
                .background(Color(0xFF48484A))
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .height(24.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (rightHighlight) SurdoColors.AppleBlue.copy(alpha = 0.18f) else SurdoColors.CardSurface)
                .border(
                    width = 0.75.dp,
                    color = if (rightHighlight) SurdoColors.AppleBlue else SurdoColors.SubtleBorder,
                    shape = RoundedCornerShape(8.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = rightLabel,
                color = if (rightHighlight) SurdoColors.AppleBlue else SurdoColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PopChordPadBar(
    chordPads: List<LessonChordPad>,
    coachRound: CoachRound,
    targetChordLabel: String?,
    targetMidiSet: Set<Int>,
    errorPadLabel: String?,
    isDemoPlaying: Boolean,
    isPatternPlaying: Boolean,
    beatPulseIndex: Int,
    playPatternLabel: String,
    stopPatternLabel: String,
    onTapPad: (LessonChordPad) -> Unit,
    onTogglePattern: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            chordPads.forEach { pad ->
                val isTarget = (targetChordLabel != null && pad.label.equals(targetChordLabel, ignoreCase = true)) ||
                    (targetMidiSet.isNotEmpty() && pad.midiNotes.toSet() == targetMidiSet)
                val isError = errorPadLabel == pad.label

                val bgColor = when {
                    isError -> SurdoColors.AppleRed
                    isDemoPlaying && isTarget -> SurdoColors.AppleBlue
                    coachRound == CoachRound.ROUND_1_LEARN && isTarget -> SurdoColors.AppleBlue
                    coachRound == CoachRound.ROUND_2_MEMORY && isTarget -> SurdoColors.AppleBlue.copy(alpha = 0.18f)
                    else -> SurdoColors.CardSurface
                }
                val borderColor = when {
                    isError -> SurdoColors.AppleRed
                    isDemoPlaying && isTarget -> SurdoColors.AppleBlue
                    coachRound == CoachRound.ROUND_1_LEARN && isTarget -> SurdoColors.AppleBlue
                    coachRound == CoachRound.ROUND_2_MEMORY && isTarget -> SurdoColors.AppleBlue.copy(alpha = 0.55f)
                    else -> SurdoColors.SubtleBorder
                }
                val labelColor = when {
                    isError -> SurdoColors.PureWhite
                    (isDemoPlaying || coachRound == CoachRound.ROUND_1_LEARN) && isTarget -> SurdoColors.PureWhite
                    coachRound == CoachRound.ROUND_2_MEMORY && isTarget -> SurdoColors.AppleBlue
                    else -> SurdoColors.PureWhite
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bgColor)
                        .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                        .springClickable(pressedScale = 0.94f) {
                            onTapPad(pad)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = pad.label,
                        color = labelColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        // Play Pattern toggle + 4-beat visual pulse dots (1 2 3 4)
        Row(
            modifier = Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (isPatternPlaying) SurdoColors.AppleBlue.copy(alpha = 0.18f) else SurdoColors.CardSurface)
                .border(
                    width = 0.75.dp,
                    color = if (isPatternPlaying) SurdoColors.AppleBlue else SurdoColors.SubtleBorder,
                    shape = RoundedCornerShape(12.dp)
                )
                .springClickable(pressedScale = 0.94f, onClick = onTogglePattern)
                .padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = if (isPatternPlaying) SurdoIcons.Pause else SurdoIcons.GraphicEq,
                contentDescription = if (isPatternPlaying) stopPatternLabel else playPatternLabel,
                tint = if (isPatternPlaying) SurdoColors.AppleBlue else SurdoColors.PureWhite,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = if (isPatternPlaying) stopPatternLabel else playPatternLabel,
                color = if (isPatternPlaying) SurdoColors.AppleBlue else SurdoColors.PureWhite,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (beat in 0..3) {
                    val active = isPatternPlaying && beatPulseIndex == beat
                    Box(
                        modifier = Modifier
                            .size(if (active) 7.dp else 5.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    active && beat == 0 -> SurdoColors.AppleBlue
                                    active -> SurdoColors.PureWhite
                                    else -> SurdoColors.PillActive
                                }
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun FullSongPracticeStrip(
    sectionLabel: String?,
    tempoChipLabel: String,
    isSlowTempo: Boolean,
    steps: List<LessonStepEvent>,
    currentIndex: Int,
    useDoReMiLabels: Boolean,
    hideHints: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .height(22.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (isSlowTempo) SurdoColors.AppleOrange.copy(alpha = 0.16f) else SurdoColors.AppleGreen.copy(alpha = 0.16f))
                    .border(
                        width = 0.75.dp,
                        color = if (isSlowTempo) SurdoColors.AppleOrange.copy(alpha = 0.50f) else SurdoColors.AppleGreen.copy(alpha = 0.50f),
                        shape = RoundedCornerShape(50)
                    )
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tempoChipLabel,
                    color = if (isSlowTempo) SurdoColors.AppleOrange else SurdoColors.AppleGreen,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            if (!sectionLabel.isNullOrBlank()) {
                Text(
                    text = sectionLabel,
                    color = SurdoColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }

        // Upcoming note/chord cue pills (next 4 events)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val end = (currentIndex + 4).coerceAtMost(steps.size)
            for (idx in currentIndex until end) {
                val isCurrent = idx == currentIndex
                val cue = formatStepCue(steps[idx], useDoReMiLabels)
                Box(
                    modifier = Modifier
                        .height(22.dp)
                        .widthIn(min = 34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            when {
                                isCurrent && !hideHints -> SurdoColors.AppleBlue
                                isCurrent -> SurdoColors.ElevatedSurface
                                else -> SurdoColors.CardSurface
                            }
                        )
                        .border(
                            width = 0.75.dp,
                            color = if (isCurrent && !hideHints) SurdoColors.AppleBlue else SurdoColors.SubtleBorder,
                            shape = RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cue,
                        color = if (isCurrent) SurdoColors.PureWhite else SurdoColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun formatStepCue(step: LessonStepEvent, useDoReMiLabels: Boolean): String {
    if (!step.chordLabel.isNullOrBlank()) {
        return step.chordLabel
    }
    if (step.midiNotes.isEmpty()) return ""
    val sorted = step.midiNotes.sorted()
    val hasLeftRight = step.badges.values.any { it == "L" || it == "R" }
    return if (hasLeftRight) {
        sorted.joinToString(" + ") { midi ->
            val side = step.badges[midi]
            val note = PianoMath.labelFor(midi, useDoReMiLabels)
            if (side != null) "$side $note" else note
        }
    } else {
        sorted.joinToString(" + ") { midi -> PianoMath.labelFor(midi, useDoReMiLabels) }
    }
}

/**
 * Computes an ergonomic phone-friendly white-key range from the lesson's MIDI bounds adapted
 * to [keyboardSize], guaranteeing every single lesson note (including black keys at edges)
 * stays visible and comfortably wide for thumb play.
 */
private fun computeErgonomicWhiteNotes(
    lesson: CurriculumLesson,
    steps: List<LessonStepEvent>,
    chordPads: List<LessonChordPad>,
    keyboardSize: KeyboardSize
): List<Int> {
    val allMidis = buildList {
        steps.forEach { addAll(it.midiNotes) }
        chordPads.forEach { addAll(it.midiNotes) }
    }
    val rawMinNote = allMidis.minOrNull() ?: lesson.keyboardStartMidi
    val rawMaxNote = allMidis.maxOrNull() ?: lesson.keyboardEndMidi
    // Ensure edge black keys always have bordering white keys on both sides so PianoKeyboardView draws them
    val requiredMin = if (PianoMath.isBlackKey(rawMinNote)) rawMinNote - 1 else rawMinNote
    val requiredMax = if (PianoMath.isBlackKey(rawMaxNote)) rawMaxNote + 1 else rawMaxNote

    var startMidi = minOf(lesson.keyboardStartMidi, requiredMin).coerceIn(21, 108)
    var endMidi = maxOf(lesson.keyboardEndMidi, requiredMax).coerceIn(startMidi, 108)

    if (keyboardSize == KeyboardSize.KEYS_61) {
        val currentWhites = PianoMath.whiteKeysInRange(startMidi, endMidi).size
        if (currentWhites < 21) {
            startMidi = (startMidi - 5).coerceAtLeast(36)
            endMidi = (endMidi + 5).coerceAtMost(96)
        }
    }

    if (PianoMath.isBlackKey(startMidi)) startMidi = (startMidi - 1).coerceAtLeast(21)
    if (PianoMath.isBlackKey(endMidi)) endMidi = (endMidi + 1).coerceAtMost(108)

    val whites = PianoMath.whiteKeysInRange(startMidi, endMidi)
    return if (whites.isNotEmpty()) whites else PianoMath.whiteKeysInRange(48, 72)
}
