package com.surdoplay.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.surdoplay.app.data.model.LessonsBundle
import com.surdoplay.app.data.model.PianoMath
import com.surdoplay.app.ui.components.HandOverlayCanvas
import com.surdoplay.app.ui.components.PianoKeyboardView
import com.surdoplay.app.ui.theme.SurdoColors
import kotlinx.coroutines.delay

/**
 * Screen 06: Finger Placement Guide matching 06_finger_guide.jpg
 * Interactive playable keyboard with Apple Blue highlighted chord keys, numbered finger badges (1, 3, 5),
 * and translucent frosted hand silhouette overlay.
 */
@Composable
fun FingerGuideScreen(
    lessons: LessonsBundle,
    initialStepIndex: Int,
    pressedMidiNotes: Set<Int>,
    showHandOverlay: Boolean,
    useDoReMiLabels: Boolean,
    onToggleHandOverlay: () -> Unit,
    onNoteOn: (Int) -> Unit,
    onNoteOff: (Int) -> Unit,
    onBack: () -> Unit
) {
    val guideSteps = remember(lessons) {
        lessons.fingerGuideSteps.ifEmpty {
            listOf(
                FingerGuideStep(
                    stepNumber = 2,
                    title = "C Major",
                    subtitle = "Root Position • Triad",
                    handLabel = "Right Hand • Fingers 1, 3, 5",
                    instruction = "Press highlighted keys together to play C Major",
                    notes = listOf(FingerNote(60, 1), FingerNote(64, 3), FingerNote(67, 5))
                )
            )
        }
    }

    var currentIndex by remember(initialStepIndex) {
        mutableIntStateOf(initialStepIndex.coerceIn(0, guideSteps.lastIndex))
    }
    var menuExpanded by remember { mutableStateOf(false) }
    var chordMatched by remember { mutableStateOf(false) }

    val step = guideSteps[currentIndex]
    val targetMidiSet = remember(step) { step.notes.map { it.midi }.toSet() }
    val highlightedMap = remember(step) { step.notes.associate { it.midi to it.finger } }

    // 14 white keys centered around middle C (C3 .. B4 -> matches 06_finger_guide.jpg proportions)
    val visibleWhiteNotes = remember(step) {
        val minTarget = step.notes.minOfOrNull { it.midi } ?: 60
        val startMidi = if (minTarget < 55) 48 else 53 // F3..E5 (14 white keys)
        PianoMath.whiteKeysInRange(startMidi, startMidi + 23).take(14)
    }

    // Detect when user plays all highlighted chord keys simultaneously
    LaunchedEffect(pressedMidiNotes, targetMidiSet) {
        if (targetMidiSet.isNotEmpty() && pressedMidiNotes.containsAll(targetMidiSet) && !chordMatched) {
            chordMatched = true
            delay(850)
            chordMatched = false
            if (currentIndex < guideSteps.lastIndex) {
                currentIndex += 1
            }
        }
    }

    // Calculate hand anchor X based on highlighted notes' white-key positions
    val handAnchorX = remember(visibleWhiteNotes, step) {
        val indices = step.notes.mapNotNull { note ->
            val idx = visibleWhiteNotes.indexOfFirst { it >= note.midi }
            if (idx >= 0) idx else null
        }
        if (indices.isEmpty() || visibleWhiteNotes.isEmpty()) 0.54f
        else ((indices.average().toFloat() + 0.5f) / visibleWhiteNotes.size.toFloat()).coerceIn(0.25f, 0.78f)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurdoColors.OledBlack)
            .padding(top = 10.dp, bottom = 10.dp)
    ) {
        // Top Header Bar matching 06_finger_guide.jpg
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: < back + Chord Title + Subtitle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Back to Lessons",
                        tint = SurdoColors.PureWhite,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = step.title,
                            color = SurdoColors.PureWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (chordMatched) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Matched",
                                tint = SurdoColors.AppleGreen,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = step.subtitle,
                        color = SurdoColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            // Center: Slim Apple Blue Progress Bar
            val progress = (currentIndex + 1).toFloat() / guideSteps.size.coerceAtLeast(1).toFloat()
            Box(
                modifier = Modifier
                    .width(240.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SurdoColors.ElevatedSurface)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0.05f, 1f))
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(SurdoColors.AppleBlue)
                )
            }

            // Right: Step X of 12 + overflow (...) menu
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Step ${step.stepNumber} of ${guideSteps.size}",
                    color = SurdoColors.TextSecondary,
                    fontSize = 13.sp
                )

                Box {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { menuExpanded = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "Lesson Options",
                            tint = SurdoColors.PureWhite,
                            modifier = Modifier.size(22.dp)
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
                            text = { Text("Previous Step", color = SurdoColors.PureWhite, fontSize = 13.sp) },
                            enabled = currentIndex > 0,
                            onClick = {
                                menuExpanded = false
                                currentIndex = (currentIndex - 1).coerceAtLeast(0)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Next Step", color = SurdoColors.PureWhite, fontSize = 13.sp) },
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

        // Interactive Piano Keyboard + Optional Frosted Hand Silhouette Overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 24.dp)
        ) {
            PianoKeyboardView(
                visibleWhiteMidiNotes = visibleWhiteNotes,
                pressedMidiNotes = pressedMidiNotes,
                onNoteOn = onNoteOn,
                onNoteOff = onNoteOff,
                showLabels = false,
                useDoReMiLabels = useDoReMiLabels,
                highlightedNotes = highlightedMap,
                showFeltStrip = false,
                modifier = Modifier.fillMaxSize()
            )

            // Non-blocking translucent hand overlay positioned naturally over the chord keys
            if (showHandOverlay) {
                HandOverlayCanvas(
                    anchorFractionX = handAnchorX,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Bottom Helper Row matching 06_finger_guide.jpg
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (chordMatched) "Nice! ${step.title} played cleanly." else step.instruction,
                color = if (chordMatched) SurdoColors.AppleGreen else SurdoColors.TextSecondary,
                fontSize = 12.sp
            )
            Text(
                text = step.handLabel,
                color = SurdoColors.TextSecondary,
                fontSize = 12.sp
            )
        }
    }
}
