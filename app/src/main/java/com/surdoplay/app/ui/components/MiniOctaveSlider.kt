package com.surdoplay.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surdoplay.app.ui.theme.SurdoColors

/**
 * 90Hz zero-recomposition horizontal mini-keyboard octave slider matching 02_play_piano.jpg.
 * Defers [scrollFractionProvider] reads to the Canvas draw phase so dragging is silky smooth.
 */
@Composable
fun MiniOctaveSlider(
    totalWhiteKeys: Int,
    visibleWhiteKeys: Int,
    scrollFractionProvider: () -> Float,
    onScrollFractionChange: (Float) -> Unit,
    onShiftOctave: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentProvider by rememberUpdatedState(scrollFractionProvider)
    val currentOnChange by rememberUpdatedState(onScrollFractionChange)
    var trackWidthPx by remember { mutableFloatStateOf(1f) }

    val windowRatio = (visibleWhiteKeys.toFloat() / totalWhiteKeys.coerceAtLeast(1).toFloat())
        .coerceIn(0.18f, 1f)
    val isScrollable = windowRatio < 0.999f

    Row(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SurdoColors.CardSurface)
            .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(28.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(7.dp))
                .clickable(enabled = isScrollable) { onShiftOctave(-1) },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "−",
                color = if (isScrollable) SurdoColors.TextSecondary else SurdoColors.TextTertiary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(vertical = 4.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(windowRatio) {
                    detectTapGestures { offset ->
                        if (windowRatio < 0.999f) {
                            val halfWin = (trackWidthPx * windowRatio) * 0.5f
                            val maxLeft = (trackWidthPx * (1f - windowRatio)).coerceAtLeast(1f)
                            val newFraction = ((offset.x - halfWin) / maxLeft).coerceIn(0f, 1f)
                            currentOnChange(newFraction)
                        }
                    }
                }
                .pointerInput(windowRatio) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        if (windowRatio < 0.999f) {
                            val maxLeft = (trackWidthPx * (1f - windowRatio)).coerceAtLeast(1f)
                            val deltaFraction = dragAmount / maxLeft
                            currentOnChange((currentProvider() + deltaFraction).coerceIn(0f, 1f))
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val keyW = w / totalWhiteKeys.coerceAtLeast(1).toFloat()
            val winWidth = w * windowRatio
            val scrollFraction = scrollFractionProvider().coerceIn(0f, 1f)
            val winLeft = (w - winWidth) * scrollFraction
            val winRight = winLeft + winWidth

            val yPad = 1.dp.toPx()
            val keyH = h - 2f * yPad
            val blackW = (keyW * 0.62f).coerceAtLeast(1.2f)
            val blackH = keyH * 0.58f

            for (i in 0 until totalWhiteKeys) {
                val x = i * keyW
                val keyCenter = x + keyW * 0.5f
                val inWindow = keyCenter in winLeft..winRight
                drawRect(
                    color = if (inWindow) Color(0xFFE5E5EA) else Color(0xFF48484A),
                    topLeft = Offset(x + 0.4f, yPad),
                    size = Size((keyW - 0.8f).coerceAtLeast(0.8f), keyH)
                )
            }

            for (i in 0 until totalWhiteKeys - 1) {
                val mod7 = i % 7
                if (mod7 == 0 || mod7 == 1 || mod7 == 3 || mod7 == 4 || mod7 == 5) {
                    val bx = (i + 1) * keyW - blackW * 0.5f
                    drawRect(
                        color = Color(0xFF141416),
                        topLeft = Offset(bx, yPad),
                        size = Size(blackW, blackH)
                    )
                }
            }

            val frameCorner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            drawRoundRect(
                color = SurdoColors.PureWhite.copy(alpha = 0.14f),
                topLeft = Offset(winLeft, 0f),
                size = Size(winWidth, h),
                cornerRadius = frameCorner
            )
            drawRoundRect(
                color = Color(0xFFD1D1D6),
                topLeft = Offset(winLeft, 0f),
                size = Size(winWidth, h),
                cornerRadius = frameCorner,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        Box(
            modifier = Modifier
                .width(28.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(7.dp))
                .clickable(enabled = isScrollable) { onShiftOctave(+1) },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+",
                color = if (isScrollable) SurdoColors.TextSecondary else SurdoColors.TextTertiary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
