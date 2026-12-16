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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Piano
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
import com.surdoplay.app.data.model.LessonsBundle
import com.surdoplay.app.data.model.RoadmapStep
import com.surdoplay.app.ui.components.SegmentedNavBar
import com.surdoplay.app.ui.theme.SurdoColors

/**
 * Screen 05: Lessons Roadmap Screen matching 05_lessons_roadmap.jpg
 * Top segmented pill nav + streak pill, 4 horizontal connected step cards, progress summary & white CTA button.
 */
@Composable
fun LessonsRoadmapScreen(
    lessons: LessonsBundle,
    onSelectTab: (AppTab) -> Unit,
    onContinueStep: (Int) -> Unit
) {
    val steps = lessons.roadmapSteps.ifEmpty {
        listOf(
            RoadmapStep("1", 1, "1. Keys", "KEYS", "COMPLETED"),
            RoadmapStep("2", 2, "2. Fingers 1-5", "FINGERS", "CURRENT"),
            RoadmapStep("3", 3, "3. Chords", "CHORDS", "LOCKED"),
            RoadmapStep("4", 4, "4. Songs", "SONGS", "LOCKED")
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurdoColors.OledBlack)
            .padding(horizontal = 32.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top bar: Centered segmented pill nav + right-aligned streak pill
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
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = "Streak",
                    tint = SurdoColors.PureWhite,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = lessons.streakDays.toString(),
                    color = SurdoColors.PureWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Center 4-step connected roadmap
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            // Subtle horizontal timeline connector line behind cards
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
                // Brighter line up to current step
                drawLine(
                    color = Color(0xFFAEAEB2),
                    start = Offset(size.width * 0.14f, y),
                    end = Offset(size.width * 0.42f, y),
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
                    RoadmapStepCard(
                        step = step,
                        onClick = {
                            if (step.status != "LOCKED") {
                                onContinueStep(if (index == 1) 1 else 0)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(148.dp)
                    )
                }
            }
        }

        // Bottom progress caption + solid white pill button
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Step ${lessons.currentStepIndex + 1} of ${steps.size} • ${lessons.completionPercent}% Complete",
                color = SurdoColors.TextSecondary,
                fontSize = 13.sp
            )

            Button(
                onClick = { onContinueStep(1) }, // Opens Step 2: C Major matching 06_finger_guide.jpg
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SurdoColors.PureWhite,
                    contentColor = SurdoColors.PureBlack
                ),
                modifier = Modifier
                    .width(190.dp)
                    .height(42.dp)
            ) {
                Text(
                    text = "Continue Step ${lessons.currentStepIndex + 1}",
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCurrent = step.status == "CURRENT"
    val isCompleted = step.status == "COMPLETED"
    val isLocked = step.status == "LOCKED"

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (isCurrent) SurdoColors.CardSelectedSurface else SurdoColors.CardSurface)
            .border(
                width = if (isCurrent) 1.5.dp else 0.75.dp,
                color = if (isCurrent) SurdoColors.PureWhite else SurdoColors.SubtleBorder,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(enabled = !isLocked, onClick = onClick)
            .padding(12.dp)
    ) {
        // Top-right status badge (check for completed, lock for locked)
        if (isCompleted) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF5A5A5E)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Completed",
                    tint = SurdoColors.OledBlack,
                    modifier = Modifier.size(13.dp)
                )
            }
        } else if (isLocked) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Locked",
                tint = SurdoColors.TextTertiary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(16.dp)
            )
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (step.iconType == "FINGERS") {
                // Hand icon with subtle 1 2 3 4 5 finger numerals above it matching 05_lessons_roadmap.jpg
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "1 2 3 4 5",
                        color = if (isCurrent) SurdoColors.PureWhite else SurdoColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.sp
                    )
                    Icon(
                        imageVector = Icons.Rounded.PanTool,
                        contentDescription = null,
                        tint = if (isCurrent) SurdoColors.PureWhite else SurdoColors.TextSecondary,
                        modifier = Modifier.size(34.dp)
                    )
                }
            } else {
                val icon = when (step.iconType) {
                    "KEYS" -> Icons.Rounded.Piano
                    "CHORDS" -> Icons.Rounded.GridOn
                    else -> Icons.Rounded.MusicNote
                }
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isCurrent) SurdoColors.PureWhite else SurdoColors.TextSecondary,
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = step.title,
                color = if (isCurrent) SurdoColors.PureWhite else SurdoColors.TextSecondary,
                fontSize = 14.sp,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium
            )

            if (isCurrent) {
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SurdoColors.ElevatedSurface)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "CURRENT STEP",
                        color = SurdoColors.PureWhite,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp
                    )
                }
            }
        }
    }
}
