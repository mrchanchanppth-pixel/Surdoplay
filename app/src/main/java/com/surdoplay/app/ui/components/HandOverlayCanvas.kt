package com.surdoplay.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Clean translucent frosted right-hand silhouette overlay matching 06_finger_guide.jpg.
 * Positioned proportionally over the keyboard's highlighted chord keys with zero neon glow.
 */
@Composable
fun HandOverlayCanvas(
    anchorFractionX: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = (w * anchorFractionX).coerceIn(w * 0.25f, w * 0.78f)
        val handW = (w * 0.27f).coerceAtMost(h * 1.15f)
        val handH = h * 0.84f
        val left = cx - handW * 0.36f
        val bottom = h + 8.dp.toPx()
        val top = bottom - handH

        val handPath = Path().apply {
            // Wrist left
            moveTo(left + handW * 0.24f, bottom)
            lineTo(left + handW * 0.19f, top + handH * 0.78f)

            // Thumb (Finger 1) curving left toward root key
            cubicTo(
                left + handW * 0.08f, top + handH * 0.70f,
                left - handW * 0.02f, top + handH * 0.60f,
                left + handW * 0.03f, top + handH * 0.50f
            )
            cubicTo(
                left + handW * 0.08f, top + handH * 0.44f,
                left + handW * 0.18f, top + handH * 0.50f,
                left + handW * 0.27f, top + handH * 0.58f
            )

            // Index finger (Finger 2)
            lineTo(left + handW * 0.24f, top + handH * 0.14f)
            cubicTo(
                left + handW * 0.24f, top + handH * 0.05f,
                left + handW * 0.36f, top + handH * 0.05f,
                left + handW * 0.38f, top + handH * 0.15f
            )
            lineTo(left + handW * 0.43f, top + handH * 0.42f)

            // Middle finger (Finger 3) - tallest
            lineTo(left + handW * 0.46f, top + handH * 0.04f)
            cubicTo(
                left + handW * 0.47f, top - handH * 0.03f,
                left + handW * 0.59f, top - handH * 0.02f,
                left + handW * 0.60f, top + handH * 0.06f
            )
            lineTo(left + handW * 0.63f, top + handH * 0.40f)

            // Ring finger (Finger 4)
            lineTo(left + handW * 0.68f, top + handH * 0.12f)
            cubicTo(
                left + handW * 0.70f, top + handH * 0.04f,
                left + handW * 0.80f, top + handH * 0.06f,
                left + handW * 0.80f, top + handH * 0.15f
            )
            lineTo(left + handW * 0.79f, top + handH * 0.46f)

            // Pinky finger (Finger 5)
            lineTo(left + handW * 0.86f, top + handH * 0.25f)
            cubicTo(
                left + handW * 0.89f, top + handH * 0.18f,
                left + handW * 0.98f, top + handH * 0.21f,
                left + handW * 0.96f, top + handH * 0.31f
            )
            // Outer palm & wrist right
            cubicTo(
                left + handW * 0.95f, top + handH * 0.56f,
                left + handW * 0.89f, top + handH * 0.76f,
                left + handW * 0.82f, bottom
            )
            close()
        }

        // Soft frosted translucent fill matching 06_finger_guide.jpg
        drawPath(
            path = handPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.26f),
                    Color(0xFFB4C6DC).copy(alpha = 0.22f),
                    Color(0xFF4A5568).copy(alpha = 0.32f)
                ),
                startY = top,
                endY = bottom
            )
        )

        // Crisp translucent silver-white hand contour
        drawPath(
            path = handPath,
            color = Color.White.copy(alpha = 0.72f),
            style = Stroke(
                width = 1.6.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        // Delicate knuckle / fingertip hints
        val nailCenters = listOf(
            Offset(left + handW * 0.31f, top + handH * 0.13f),
            Offset(left + handW * 0.53f, top + handH * 0.05f),
            Offset(left + handW * 0.74f, top + handH * 0.13f),
            Offset(left + handW * 0.91f, top + handH * 0.26f)
        )
        nailCenters.forEach { center ->
            drawCircle(
                color = Color.White.copy(alpha = 0.28f),
                radius = 4.dp.toPx(),
                center = center,
                style = Stroke(width = 0.8.dp.toPx())
            )
        }
    }
}
