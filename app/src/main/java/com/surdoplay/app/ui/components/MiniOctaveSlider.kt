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
 * Horizontal mini-keyboard octave slider matching the right side of the top bar in 02_play_piano.jpg.
 */
@Composable
fun MiniOctaveSlider(
    totalWhiteKeys: Int,
    visibleWhiteKeys: Int,
    scrollFraction: Float,
    onScrollFractionChange: (Float) -> Unit,
    onShiftOctave: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentScroll by rememberUpdatedState(scrollFraction)
    val currentOnChange by rememberUpdatedState(onScrollFractionChange)
    var trackWidthPx by remember { mutableFloatStateOf(1f) }

    val windowRatio = (visibleWhiteKeys.toFloat() / totalWhiteKeys.coerceAtLeast(1).toFloat())
        .coerceIn(0.18f, 1f)

    Row(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SurdoColors.CardSurface)
            .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Minus octave shift button
        Box(
            modifier = Modifier
                .width(28.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(7.dp))
                .clickable { onShiftOctave(-1) },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "−",
                color = SurdoColors.TextSecondary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium
            )
        }

        // Miniature keyboard graphic + draggable viewport highlight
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
                            currentOnChange((currentScroll + deltaFraction).coerceIn(0f, 1f))
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val keyW = w / totalWhiteKeys.coerceAtLeast(1).toFloat()
            val winWidth = w * windowRatio
            val winLeft = (w - winWidth) * scrollFraction.coerceIn(0f, 1f)
            val winRight = winLeft + winWidth

            val blackPattern = setOf(0, 1, 3, 4, 5)

            // Draw mini white keys (brighter inside viewport, muted outside)
            for (i in 0 until totalWhiteKeys) {
                val x = i * keyW
                val keyCenter = x + keyW * 0.5f
                val inWindow = keyCenter in winLeft..winRight
                drawRect(
                    color = if (inWindow) Color(0xFFE5E5EA) else Color(0xFF48484A),
                    topLeft = Offset(x + 0.4f, 1.dp.toPx()),
                    size = Size((keyW - 0.8f).coerceAtLeast(0.8f), h - 2.dp.toPx())
                )
            }

            // Draw mini black keys
            val blackW = (keyW * 0.62f).coerceAtLeast(1.2f)
            val blackH = (h - 2.dp.toPx()) * 0.58f
            for (i in 0 until totalWhiteKeys - 1) {
                if ((i % 7) in blackPattern) {
                    val bx = (i + 1) * keyW - blackW * 0.5f
                    drawRect(
                        color = Color(0xFF141416),
                        topLeft = Offset(bx, 1.dp.toPx()),
                        size = Size(blackW, blackH)
                    )
                }
            }

            // Highlighted translucent viewport frame matching 02_play_piano.jpg
            drawRoundRect(
                color = SurdoColors.PureWhite.copy(alpha = 0.14f),
                topLeft = Offset(winLeft, 0f),
                size = Size(winWidth, h),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            drawRoundRect(
                color = Color(0xFFD1D1D6),
                topLeft = Offset(winLeft, 0f),
                size = Size(winWidth, h),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        // Plus octave shift button
        Box(
            modifier = Modifier
                .width(28.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(7.dp))
                .clickable { onShiftOctave(+1) },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+",
                color = SurdoColors.TextSecondary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
