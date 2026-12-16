package com.surdoplay.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surdoplay.app.data.model.AppLanguage
import com.surdoplay.app.data.model.CurriculumLesson
import com.surdoplay.app.data.model.LessonProgress
import com.surdoplay.app.data.model.LessonProgressMath
import com.surdoplay.app.data.model.LessonTrack
import com.surdoplay.app.ui.components.SurdoIcons
import com.surdoplay.app.ui.components.springClickable
import com.surdoplay.app.ui.theme.LocalSurdoStrings
import com.surdoplay.app.ui.theme.SurdoColors
import kotlinx.coroutines.delay

/**
 * Dedicated scrollable vertical Track Curriculum screen supporting dozens or hundreds of lessons
 * with mastery-based progressive unlocking, round-mastery indicators, and quick-jump continuation.
 */
@Composable
fun LessonTrackScreen(
    track: LessonTrack,
    progress: LessonProgress,
    language: AppLanguage,
    onOpenLesson: (String) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalSurdoStrings.current
    val totalLessons = track.lessons.size
    val masteredCount = LessonProgressMath.trackMasteredCount(track, progress)
    val isTrackComplete = totalLessons > 0 && masteredCount >= totalLessons
    val nextPlayable = LessonProgressMath.nextPlayableLesson(track, progress)

    var showLockedBanner by remember { mutableStateOf(false) }
    var lockedBannerTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(lockedBannerTrigger) {
        if (lockedBannerTrigger > 0) {
            showLockedBanner = true
            delay(2200L)
            showLockedBanner = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SurdoColors.OledBlack)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // < Back button
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurdoColors.CardSurface)
                        .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(10.dp))
                        .springClickable(pressedScale = 0.94f, onClick = onBack)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = SurdoIcons.ArrowLeft,
                        contentDescription = strings.back,
                        tint = SurdoColors.PureWhite,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = strings.back,
                        color = SurdoColors.PureWhite,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Track Title & Subtitle
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = track.titleFor(language),
                        color = SurdoColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.subtitleFor(language),
                        color = SurdoColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Mastery summary pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SurdoColors.CardSurface)
                        .border(
                            width = 0.75.dp,
                            color = if (isTrackComplete) {
                                SurdoColors.AppleGreen.copy(alpha = 0.45f)
                            } else {
                                SurdoColors.SubtleBorder
                            },
                            shape = RoundedCornerShape(50)
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isTrackComplete) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(SurdoColors.AppleGreen),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = SurdoIcons.Check,
                                contentDescription = strings.trackCompleteLabel,
                                tint = SurdoColors.PureBlack,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(SurdoColors.AppleBlue)
                        )
                    }
                    Text(
                        text = "$masteredCount/$totalLessons ${strings.lessonsMasteredSummary}",
                        color = if (isTrackComplete) SurdoColors.AppleGreen else SurdoColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Apple Blue Quick-Jump CTA Pill
                if (nextPlayable != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(SurdoColors.AppleBlue)
                            .springClickable(pressedScale = 0.95f) {
                                onOpenLesson(nextPlayable.id)
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = SurdoIcons.Play,
                            contentDescription = null,
                            tint = SurdoColors.PureWhite,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${strings.continueLesson} ${nextPlayable.number}",
                            color = SurdoColors.PureWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            HorizontalDivider(
                thickness = 0.75.dp,
                color = SurdoColors.HairlineDivider
            )

            // Scalable vertical curriculum list
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(
                    items = track.lessons,
                    key = { _, lesson -> lesson.id }
                ) { index, lesson ->
                    val isMastered = LessonProgressMath.isLessonMastered(lesson.id, progress)
                    val isUnlocked = LessonProgressMath.isLessonUnlocked(track, index, progress)
                    val passedRounds = LessonProgressMath.passedRoundsFor(lesson.id, progress)
                    val isNextActive = !isMastered && isUnlocked && nextPlayable?.id == lesson.id

                    LessonTrackRowCard(
                        lesson = lesson,
                        language = language,
                        isMastered = isMastered,
                        isUnlocked = isUnlocked,
                        isNextActive = isNextActive,
                        passedRounds = passedRounds,
                        onClick = {
                            if (isUnlocked) {
                                onOpenLesson(lesson.id)
                            } else {
                                lockedBannerTrigger += 1
                            }
                        }
                    )
                }
            }
        }

        // Auto-dismissing OLED locked-lesson banner
        AnimatedVisibility(
            visible = showLockedBanner,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SurdoColors.CardSelectedSurface)
                    .border(0.75.dp, SurdoColors.HairlineDivider, RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = SurdoIcons.Lock,
                    contentDescription = null,
                    tint = SurdoColors.TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = strings.lockedLessonHint,
                    color = SurdoColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun LessonTrackRowCard(
    lesson: CurriculumLesson,
    language: AppLanguage,
    isMastered: Boolean,
    isUnlocked: Boolean,
    isNextActive: Boolean,
    passedRounds: Int,
    onClick: () -> Unit
) {
    val strings = LocalSurdoStrings.current
    val effectiveBpm = (lesson.bpm * lesson.targetTempoRatio).toInt()
    val cardBg = if (isUnlocked) SurdoColors.CardSurface else SurdoColors.SheetBackground
    val cardBorder = when {
        isNextActive -> SurdoColors.AppleBlue.copy(alpha = 0.65f)
        isMastered -> SurdoColors.AppleGreen.copy(alpha = 0.35f)
        isUnlocked -> SurdoColors.SubtleBorder
        else -> SurdoColors.SubtleBorder.copy(alpha = 0.45f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .border(
                width = if (isNextActive) 1.dp else 0.75.dp,
                color = cardBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .springClickable(
                pressedScale = if (isUnlocked) 0.985f else 0.995f,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Left status node (44.dp)
        LessonStatusNode(
            lessonNumber = lesson.number,
            isMastered = isMastered,
            isUnlocked = isUnlocked,
            passedRounds = passedRounds
        )

        // Center info column
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "${strings.lessonPrefix} ${lesson.number} • ${lesson.titleFor(language)}",
                color = if (isUnlocked) SurdoColors.TextPrimary else SurdoColors.TextTertiary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val subtitle = lesson.subtitleFor(language)
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = if (isUnlocked) SurdoColors.TextSecondary else SurdoColors.TextTertiary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Metadata pills + 3 round-mastery dots
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetadataChip(
                    text = lesson.recommendedLayout,
                    isUnlocked = isUnlocked
                )
                MetadataChip(
                    text = "$effectiveBpm BPM",
                    isUnlocked = isUnlocked
                )
                if (lesson.targetTempoRatio < 0.99f) {
                    MetadataChip(
                        text = strings.slowTempoLabel,
                        isUnlocked = isUnlocked
                    )
                }

                // 3 subtle round-mastery dots
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(start = 2.dp)
                ) {
                    repeat(3) { dotIndex ->
                        val filled = dotIndex < passedRounds
                        val dotColor = when {
                            isMastered -> SurdoColors.AppleGreen
                            filled -> SurdoColors.AppleBlue
                            isUnlocked -> Color(0xFF3A3A3C)
                            else -> Color(0xFF28282A)
                        }
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                    Text(
                        text = "$passedRounds/3",
                        color = if (isUnlocked) SurdoColors.TextSecondary else SurdoColors.TextTertiary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = 2.dp)
                    )
                }
            }
        }

        // Right action pill
        when {
            isMastered -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(SurdoColors.AppleGreen.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.masteredBadge,
                            color = SurdoColors.AppleGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Icon(
                        imageVector = SurdoIcons.ChevronRight,
                        contentDescription = null,
                        tint = SurdoColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            isUnlocked -> {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SurdoColors.AppleBlue)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (passedRounds > 0) strings.continueLesson else strings.startLesson,
                        color = SurdoColors.PureWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            else -> {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SurdoColors.CardSelectedSurface)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SurdoIcons.Lock,
                        contentDescription = strings.lockedLessonHint,
                        tint = SurdoColors.TextTertiary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LessonStatusNode(
    lessonNumber: Int,
    isMastered: Boolean,
    isUnlocked: Boolean,
    passedRounds: Int
) {
    when {
        isMastered -> {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(SurdoColors.AppleGreen),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SurdoIcons.Check,
                    contentDescription = null,
                    tint = SurdoColors.PureBlack,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        isUnlocked -> {
            val fraction = (passedRounds / 3f).coerceIn(0f, 1f)
            Box(
                modifier = Modifier.size(44.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 3.dp.toPx()
                    val inset = strokeWidth / 2f
                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                    drawArc(
                        color = Color(0xFF2C2C2E),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    if (fraction > 0f) {
                        drawArc(
                            color = SurdoColors.AppleBlue,
                            startAngle = -90f,
                            sweepAngle = 360f * fraction,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                }
                Text(
                    text = lessonNumber.toString(),
                    color = SurdoColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        else -> {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF222224)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SurdoIcons.Lock,
                    contentDescription = null,
                    tint = SurdoColors.TextTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MetadataChip(
    text: String,
    isUnlocked: Boolean
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (isUnlocked) SurdoColors.ElevatedSurface.copy(alpha = 0.85f)
                else SurdoColors.ElevatedSurface.copy(alpha = 0.35f)
            )
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (isUnlocked) SurdoColors.TextSecondary else SurdoColors.TextTertiary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}
