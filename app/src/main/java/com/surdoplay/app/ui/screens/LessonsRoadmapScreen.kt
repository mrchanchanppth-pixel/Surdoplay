package com.surdoplay.app.ui.screens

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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surdoplay.app.data.model.AppTab
import com.surdoplay.app.data.model.LessonProgress
import com.surdoplay.app.data.model.LessonProgressMath
import com.surdoplay.app.data.model.LessonsBundle
import com.surdoplay.app.data.model.RoadmapStep
import com.surdoplay.app.ui.components.SegmentedNavBar
import com.surdoplay.app.ui.components.SurdoIcons
import com.surdoplay.app.ui.components.springClickable
import com.surdoplay.app.ui.theme.LocalSurdoStrings
import com.surdoplay.app.ui.theme.SurdoColors

/**
 * Screen 05: Interactive 4-Step Duolingo-Style Lessons Roadmap matching 05_lessons_roadmap.jpg.
 * All 4 steps (1. Keys, 2. Fingers 1-5, 3. Chords, 4. Songs) are unlocked and interactive,
 * backed by live persisted completion & daily practice streak.
 */
@Composable
fun LessonsRoadmapScreen(
    lessons: LessonsBundle,
    progress: LessonProgress,
    onSelectTab: (AppTab) -> Unit,
    onOpenStep: (String) -> Unit
) {
    val steps = lessons.roadmapSteps.ifEmpty {
        listOf(
            RoadmapStep("step_keys", 1, "1. Keys", "KEYS"),
            RoadmapStep("step_fingers", 2, "2. Fingers 1-5", "FINGERS"),
            RoadmapStep("step_chords", 3, "3. Chords", "CHORDS"),
            RoadmapStep("step_songs", 4, "4. Songs", "SONGS")
        )
    }

    val strings = LocalSurdoStrings.current
    val activeStepIdx = LessonProgressMath.currentActiveStepIndex(lessons, progress)
        .coerceIn(0, steps.lastIndex)
    val activeStep = steps[activeStepIdx]
    val overallPercent = LessonProgressMath.overallCompletionPercent(lessons, progress)
    val streakCount = progress.streakDays

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurdoColors.OledBlack)
            .padding(horizontal = 32.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top bar: Centered segmented pill nav + right-aligned live daily streak pill
        Box(modifier = Modifier.fillMaxWidth()) {
            SegmentedNavBar(
                activeTab = AppTab.LESSONS,
                onSelectTab = onSelectTab,
                highContrastActivePill = true,
                modifier = Modifier.align(Alignment.Center)
            )

            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clip(RoundedCornerShape(50))
                    .background(SurdoColors.CardSurface)
                    .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = SurdoIcons.Flame,
                    contentDescription = "Daily Streak",
                    tint = if (streakCount > 0) SurdoColors.AppleOrange else SurdoColors.PureWhite,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = streakCount.toString(),
                    color = SurdoColors.PureWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Center 4-step connected roadmap (all 4 steps unlocked & playable!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            // Dynamic timeline connector bar reflecting live progress across the 4 steps
            val progressEndFrac = ((activeStepIdx + 0.5f) / steps.size.toFloat()).coerceIn(0.12f, 0.92f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            ) {
                val y = size.height / 2f
                drawLine(
                    color = Color(0xFF2C2C2E),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 2.dp.toPx()
                )
                drawLine(
                    color = if (overallPercent == 100) SurdoColors.AppleGreen else Color(0xFFAEAEB2),
                    start = Offset(size.width * 0.12f, y),
                    end = Offset(size.width * (if (overallPercent == 100) 0.90f else progressEndFrac), y),
                    strokeWidth = 2.dp.toPx()
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                steps.forEachIndexed { index, step ->
                    val exercises = LessonProgressMath.exercisesForStep(lessons, step)
                    val completedCount = exercises.count { it.resolvedId(step.id) in progress.completedExerciseIds }
                    val isCompleted = LessonProgressMath.isStepCompleted(lessons, step, progress)
                    val isCurrent = index == activeStepIdx && !isCompleted

                    RoadmapStepCard(
                        step = step,
                        completedCount = completedCount,
                        totalCount = exercises.size,
                        isCompleted = isCompleted,
                        isCurrent = isCurrent,
                        onClick = { onOpenStep(step.id) },
                        modifier = Modifier
                            .weight(1f)
                            .height(152.dp)
                    )
                }
            }
        }

        // Bottom live progress summary + CTA button
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (overallPercent == 100) {
                    "All ${steps.size} Steps Mastered • 100% Complete"
                } else {
                    "Step ${activeStep.number} of ${steps.size} • $overallPercent% Complete"
                },
                color = if (overallPercent == 100) SurdoColors.AppleGreen else SurdoColors.TextSecondary,
                fontSize = 13.sp
            )

            Box(
                modifier = Modifier
                    .width(214.dp)
                    .height(42.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SurdoColors.PureWhite)
                    .springClickable(pressedScale = 0.96f) { onOpenStep(activeStep.id) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (overallPercent == 100) "${strings.practiceStepPrefix} ${activeStep.number}" else "${strings.continueStepPrefix} ${activeStep.number}",
                    color = SurdoColors.PureBlack,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun RoadmapStepCard(
    step: RoadmapStep,
    completedCount: Int,
    totalCount: Int,
    isCompleted: Boolean,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (isCurrent) SurdoColors.CardSelectedSurface else SurdoColors.CardSurface)
            .border(
                width = if (isCurrent) 1.5.dp else 0.75.dp,
                color = when {
                    isCurrent -> SurdoColors.PureWhite
                    isCompleted -> SurdoColors.AppleGreen.copy(alpha = 0.65f)
                    else -> SurdoColors.SubtleBorder
                },
                shape = RoundedCornerShape(18.dp)
            )
            .springClickable(pressedScale = 0.96f, onClick = onClick)
            .padding(12.dp)
    ) {
        // Top-right status badge: Apple Green check when completed, or subtle exercise count pill
        if (isCompleted) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(SurdoColors.AppleGreen),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SurdoIcons.Check,
                    contentDescription = "Completed",
                    tint = SurdoColors.OledBlack,
                    modifier = Modifier.size(13.dp)
                )
            }
        } else if (totalCount > 0) {
            Text(
                text = "$completedCount/$totalCount",
                color = SurdoColors.TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (step.iconType == "FINGERS") {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "1 2 3 4 5",
                        color = if (isCurrent || isCompleted) SurdoColors.PureWhite else SurdoColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.sp
                    )
                    Icon(
                        imageVector = SurdoIcons.Hand,
                        contentDescription = null,
                        tint = if (isCurrent || isCompleted) SurdoColors.PureWhite else SurdoColors.TextSecondary,
                        modifier = Modifier.size(34.dp)
                    )
                }
            } else {
                val icon = when (step.iconType) {
                    "KEYS" -> SurdoIcons.Piano
                    "CHORDS" -> SurdoIcons.Grid
                    else -> SurdoIcons.MusicNote
                }
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isCurrent || isCompleted) SurdoColors.PureWhite else SurdoColors.TextSecondary,
                    modifier = Modifier.size(34.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = step.title,
                color = if (isCurrent || isCompleted) SurdoColors.PureWhite else SurdoColors.TextSecondary,
                fontSize = 14.sp,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        when {
                            isCurrent -> SurdoColors.ElevatedSurface
                            isCompleted -> SurdoColors.AppleGreen.copy(alpha = 0.16f)
                            else -> Color.Transparent
                        }
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = when {
                        isCurrent -> "CURRENT STEP"
                        isCompleted -> "COMPLETED"
                        else -> "TAP TO START"
                    },
                    color = when {
                        isCurrent -> SurdoColors.PureWhite
                        isCompleted -> SurdoColors.AppleGreen
                        else -> SurdoColors.TextTertiary
                    },
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp
                )
            }
        }
    }
}
