package com.surdoplay.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surdoplay.app.data.model.AppTab
import com.surdoplay.app.ui.theme.LocalSurdoStrings
import com.surdoplay.app.ui.theme.SurdoColors

/**
 * Top segmented pill navigation bar matching 01_home_sizes.jpg & 05_lessons_roadmap.jpg.
 */
@Composable
fun SegmentedNavBar(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
    highContrastActivePill: Boolean = false
) {
    val strings = LocalSurdoStrings.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(SurdoColors.PillContainer)
            .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(50))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppTab.entries.forEach { tab ->
            val selected = tab == activeTab
            val label = when (tab) {
                AppTab.HOME -> strings.tabHome
                AppTab.PLAY -> strings.tabPlay
                AppTab.LESSONS -> strings.tabLessons
                AppTab.LIBRARY -> strings.tabLibrary
            }
            val bgColor by animateColorAsState(
                targetValue = when {
                    selected && highContrastActivePill -> SurdoColors.PureWhite
                    selected -> SurdoColors.PillActive
                    else -> Color.Transparent
                },
                animationSpec = tween(180),
                label = "navPillBg"
            )
            val textColor by animateColorAsState(
                targetValue = when {
                    selected && highContrastActivePill -> SurdoColors.PureBlack
                    selected -> SurdoColors.PureWhite
                    else -> SurdoColors.TextSecondary
                },
                animationSpec = tween(180),
                label = "navPillText"
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(bgColor)
                    .springClickable(pressedScale = 0.95f) { onSelectTab(tab) }
                    .padding(horizontal = 18.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = textColor,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                )
            }
        }
    }
}

/**
 * Crisp iOS-style switch matching 03_sound_rhythm.jpg & 04_settings.jpg (#30D158 green).
 */
@Composable
fun AppleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) SurdoColors.AppleGreen else Color(0xFF39393D),
        animationSpec = tween(160),
        label = "switchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = tween(160),
        label = "switchThumb"
    )

    Box(
        modifier = modifier
            .width(50.dp)
            .height(30.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(26.dp)
                .clip(CircleShape)
                .background(SurdoColors.PureWhite)
        )
    }
}

/**
 * Crisp Apple iOS-style slider matching 04_settings.jpg (#0A84FF track, white circular thumb).
 */
@Composable
fun AppleSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    thumbSize: Dp = 22.dp
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    val clamped = value.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(32.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onValueChange((offset.x / widthPx).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onValueChange((change.position.x / widthPx).coerceIn(0f, 1f))
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(thumbSize)
        ) {
            val thumbRadius = (thumbSize.toPx() / 2f)
            val trackStart = thumbRadius
            val trackEnd = (size.width - thumbRadius).coerceAtLeast(trackStart + 1f)
            val trackY = size.height / 2f
            val trackHeight = 4.dp.toPx()
            val activeX = trackStart + (trackEnd - trackStart) * clamped

            // Inactive track
            drawRoundRect(
                color = Color(0xFF3A3A3C),
                topLeft = Offset(trackStart, trackY - trackHeight / 2f),
                size = Size(trackEnd - trackStart, trackHeight),
                cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            )
            // Active Apple Blue track
            drawRoundRect(
                color = SurdoColors.AppleBlue,
                topLeft = Offset(trackStart, trackY - trackHeight / 2f),
                size = Size((activeX - trackStart).coerceAtLeast(0f), trackHeight),
                cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            )
            // Subtle thumb border shadow + crisp white thumb
            drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = thumbRadius + 1.dp.toPx(),
                center = Offset(activeX, trackY + 1.dp.toPx())
            )
            drawCircle(
                color = SurdoColors.PureWhite,
                radius = thumbRadius,
                center = Offset(activeX, trackY)
            )
        }
    }
}

/**
 * Minimalist silver/white piano silhouette drawn on the Home screen cards (01_home_sizes.jpg).
 */
@Composable
fun KeyboardSilhouetteCanvas(
    octaves: Int,
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val whiteKeyCount = octaves * 7 + 1
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val keyW = w / whiteKeyCount.toFloat()
        val strokeColor = if (selected) Color(0xFFD1D1D6) else Color(0xFF98989D)
        val whiteFill = if (selected) Color(0xFFE5E5EA).copy(alpha = 0.14f) else Color(0xFFAEAEB2).copy(alpha = 0.08f)

        // Outer rounded frame
        drawRoundRect(
            color = whiteFill,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )
        drawRoundRect(
            color = strokeColor,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            style = Stroke(width = 1.dp.toPx())
        )

        // White key separators
        for (i in 1 until whiteKeyCount) {
            val x = i * keyW
            drawLine(
                color = strokeColor.copy(alpha = 0.7f),
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = 0.8.dp.toPx()
            )
        }

        // Black keys silhouette (pattern in each octave: after white 0,1, 3,4,5)
        val blackPattern = setOf(0, 1, 3, 4, 5)
        val blackW = keyW * 0.62f
        val blackH = h * 0.60f
        for (i in 0 until whiteKeyCount - 1) {
            if ((i % 7) in blackPattern) {
                val bx = (i + 1) * keyW - blackW / 2f
                drawRect(
                    color = Color(0xFF0A0A0C),
                    topLeft = Offset(bx, 0.8.dp.toPx()),
                    size = Size(blackW, blackH)
                )
                drawRect(
                    color = strokeColor.copy(alpha = 0.9f),
                    topLeft = Offset(bx, 0.8.dp.toPx()),
                    size = Size(blackW, blackH),
                    style = Stroke(width = 0.75.dp.toPx())
                )
            }
        }
    }
}
