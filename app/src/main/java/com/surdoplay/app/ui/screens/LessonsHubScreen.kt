package com.surdoplay.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surdoplay.app.data.model.AppLanguage
import com.surdoplay.app.data.model.AppTab
import com.surdoplay.app.data.model.LessonProgress
import com.surdoplay.app.data.model.LessonProgressMath
import com.surdoplay.app.data.model.LessonTrack
import com.surdoplay.app.data.model.LessonTrackMode
import com.surdoplay.app.data.model.LessonsBundle
import com.surdoplay.app.ui.components.SegmentedNavBar
import com.surdoplay.app.ui.components.SurdoIcons
import com.surdoplay.app.ui.components.springClickable
import com.surdoplay.app.ui.theme.LocalSurdoStrings
import com.surdoplay.app.ui.theme.SurdoColors

/**
 * Apple Minimalist OLED Black 2x2 Lessons Hub Screen (landscape-optimized).
 * Displays the 4 phone-ergonomic learning tracks with live mastery progress,
 * daily practice streak, and overall mastery badge.
 */
@Composable
fun LessonsHubScreen(
    lessons: LessonsBundle,
    progress: LessonProgress,
    language: AppLanguage,
    onSelectTab: (AppTab) -> Unit,
    onOpenTrack: (String) -> Unit
) {
    val strings = LocalSurdoStrings.current
    val tracks = lessons.tracks.sortedBy { it.order }.take(4)
    val overallPercent = LessonProgressMath.overallMasteryPercent(lessons, progress)
    val streakCount = progress.streakDays
    val trackRows = tracks.chunked(2)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurdoColors.OledBlack)
            .padding(horizontal = 28.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top bar: Centered SegmentedNavBar + right-aligned Overall Mastery % badge & Daily Streak pill
        Box(modifier = Modifier.fillMaxWidth()) {
            SegmentedNavBar(
                activeTab = AppTab.LESSONS,
                onSelectTab = onSelectTab,
                highContrastActivePill = true,
                modifier = Modifier.align(Alignment.Center)
            )

            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OverallMasteryPill(
                    overallPercent = overallPercent,
                    contentDescription = strings.lessonsMasteredSummary
                )

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SurdoColors.CardSurface)
                        .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(50))
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = SurdoIcons.Flame,
                        contentDescription = "Daily Streak",
                        tint = if (streakCount > 0) SurdoColors.AppleOrange else SurdoColors.TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = streakCount.toString(),
                        color = SurdoColors.PureWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // 2x2 Track Hub Grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            trackRows.forEach { rowTracks ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowTracks.forEach { track ->
                        HubTrackCard(
                            track = track,
                            progress = progress,
                            language = language,
                            onClick = { onOpenTrack(track.id) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    if (rowTracks.size < 2) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun OverallMasteryPill(
    overallPercent: Int,
    contentDescription: String
) {
    val fraction = (overallPercent / 100f).coerceIn(0f, 1f)
    val isComplete = overallPercent >= 100
    val accent = if (isComplete) SurdoColors.AppleGreen else SurdoColors.AppleBlue

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(SurdoColors.CardSurface)
            .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(50))
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (isComplete) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(SurdoColors.AppleGreen),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SurdoIcons.Check,
                    contentDescription = contentDescription,
                    tint = SurdoColors.PureBlack,
                    modifier = Modifier.size(10.dp)
                )
            }
        } else {
            Canvas(modifier = Modifier.size(14.dp)) {
                val strokeWidth = 2.dp.toPx()
                val inset = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                drawArc(
                    color = SurdoColors.SubtleBorder,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                if (fraction > 0f) {
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = 360f * fraction,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }
        }

        Text(
            text = "$overallPercent%",
            color = if (isComplete) SurdoColors.AppleGreen else SurdoColors.PureWhite,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun HubTrackCard(
    track: LessonTrack,
    progress: LessonProgress,
    language: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalSurdoStrings.current
    val total = track.lessons.size
    val mastered = LessonProgressMath.trackMasteredCount(track, progress)
    val rawFraction = LessonProgressMath.trackCompletionFraction(track, progress).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = tween(durationMillis = 320),
        label = "trackProgressFraction"
    )
    val isTrackMastered = total > 0 && mastered >= total
    val nextLesson = LessonProgressMath.nextPlayableLesson(track, progress)
    val accentColor = if (isTrackMastered) SurdoColors.AppleGreen else SurdoColors.AppleBlue
    val trackIcon = iconForTrack(track.mode)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(SurdoColors.CardSurface)
            .border(
                width = 0.75.dp,
                color = if (isTrackMastered) {
                    SurdoColors.AppleGreen.copy(alpha = 0.45f)
                } else {
                    SurdoColors.SubtleBorder
                },
                shape = RoundedCornerShape(20.dp)
            )
            .springClickable(pressedScale = 0.97f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top row: Icon badge + Circular progress ring (or Apple Green checkmark)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = trackIcon,
                    contentDescription = track.titleFor(language),
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }

            if (isTrackMastered) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(SurdoColors.AppleGreen),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SurdoIcons.Check,
                        contentDescription = strings.trackCompleteLabel,
                        tint = SurdoColors.PureBlack,
                        modifier = Modifier.size(15.dp)
                    )
                }
            } else {
                TrackProgressRing(
                    fraction = animatedFraction,
                    percent = (rawFraction * 100f).toInt().coerceIn(0, 100)
                )
            }
        }

        // Middle: Crisp white title + concise 1-2 line silver subtitle
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = track.titleFor(language),
                color = SurdoColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.subtitleFor(language),
                color = SurdoColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Bottom: Linear progress bar + mastery count + next lesson / track complete hint
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF2C2C2E))
            ) {
                if (animatedFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedFraction.coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(50))
                            .background(accentColor)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$mastered/$total ${strings.lessonsMasteredSummary}",
                    color = if (isTrackMastered) SurdoColors.AppleGreen else SurdoColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val hintText = when {
                        isTrackMastered -> strings.trackCompleteLabel
                        nextLesson != null -> "${strings.lessonPrefix} ${nextLesson.number}"
                        else -> "$total ${strings.lessonsCountSuffix}"
                    }
                    val hintColor = when {
                        isTrackMastered -> SurdoColors.AppleGreen
                        mastered > 0 -> SurdoColors.AppleBlue
                        else -> SurdoColors.TextSecondary
                    }
                    Text(
                        text = hintText,
                        color = hintColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = SurdoIcons.ChevronRight,
                        contentDescription = null,
                        tint = hintColor.copy(alpha = 0.85f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackProgressRing(
    fraction: Float,
    percent: Int
) {
    Box(
        modifier = Modifier.size(30.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 2.75.dp.toPx()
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
                    sweepAngle = 360f * fraction.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }
        Text(
            text = "$percent%",
            color = if (percent > 0) SurdoColors.TextPrimary else SurdoColors.TextTertiary,
            fontSize = 8.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun iconForTrack(mode: LessonTrackMode): ImageVector = when (mode) {
    LessonTrackMode.ONE_FINGER_MELODY -> SurdoIcons.Piano
    LessonTrackMode.TWO_THUMB_SPLIT -> SurdoIcons.SplitHands
    LessonTrackMode.EASY_POP_CHORDS -> SurdoIcons.Grid
    LessonTrackMode.FULL_SONG_PRACTICE -> SurdoIcons.MusicNote
}
