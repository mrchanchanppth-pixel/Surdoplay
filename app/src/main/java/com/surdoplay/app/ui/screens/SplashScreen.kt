package com.surdoplay.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surdoplay.app.ui.theme.SurdoColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Apple-minimalist OLED black (#000000) animated launch splash screen:
 * 1. Minimalist Surdoplay piano logo icon smoothly fades and scales in with spring physics.
 * 2. Letters "S u r d o p l a y" stagger-reveal cleanly one by one (fade + subtle upward slide).
 * 3. Smoothly finishes so the parent transitions gracefully into HomeScreen.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.76f) }
    val letters = remember { "Surdoplay".toCharArray().toList() }
    val letterAlphas = remember { letters.map { Animatable(0f) } }
    val letterOffsets = remember { letters.map { Animatable(14f) } }

    LaunchedEffect(Unit) {
        // Phase 1: Logo icon fades & springs in
        launch {
            logoAlpha.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(
                1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }

        // Phase 2: Staggered letter-by-letter reveal for "Surdoplay"
        delay(260L)
        letters.indices.forEach { idx ->
            launch {
                letterAlphas[idx].animateTo(1f, animationSpec = tween(260, easing = FastOutSlowInEasing))
            }
            launch {
                letterOffsets[idx].animateTo(
                    0f,
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessLow
                    )
                )
            }
            delay(52L)
        }

        // Brief hold before transitioning smoothly to HomeScreen
        delay(620L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SurdoColors.OledBlack),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Minimalist rounded Surdoplay piano logo glyph
            Canvas(
                modifier = Modifier
                    .size(78.dp)
                    .graphicsLayer {
                        alpha = logoAlpha.value
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                    }
            ) {
                val w = size.width
                val h = size.height
                val cardCorner = CornerRadius(18.dp.toPx(), 18.dp.toPx())

                // Subtle charcoal rounded app tile
                drawRoundRect(
                    color = SurdoColors.CardSurface,
                    topLeft = Offset.Zero,
                    size = Size(w, h),
                    cornerRadius = cardCorner
                )

                // White keyboard silhouette inset
                val padX = w * 0.17f
                val padY = h * 0.26f
                val kbW = w - padX * 2f
                val kbH = h - padY * 2f
                drawRoundRect(
                    color = SurdoColors.PureWhite,
                    topLeft = Offset(padX, padY),
                    size = Size(kbW, kbH),
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                )

                // Key separators
                val whiteW = kbW / 4f
                for (i in 1..3) {
                    drawLine(
                        color = SurdoColors.CardSurface,
                        start = Offset(padX + whiteW * i, padY),
                        end = Offset(padX + whiteW * i, padY + kbH),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }

                // 3 crisp black keys (last key accented in signature Apple Blue #0A84FF)
                val bkW = whiteW * 0.62f
                val bkH = kbH * 0.60f
                val bkCorner = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
                for (i in 1..3) {
                    val bx = padX + whiteW * i - bkW * 0.5f
                    drawRoundRect(
                        color = if (i == 3) SurdoColors.AppleBlue else SurdoColors.OledBlack,
                        topLeft = Offset(bx, padY),
                        size = Size(bkW, bkH),
                        cornerRadius = bkCorner
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Staggered letter-by-letter "Surdoplay" wordmark
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                letters.forEachIndexed { idx, ch ->
                    Text(
                        text = ch.toString(),
                        color = SurdoColors.PureWhite,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.graphicsLayer {
                            alpha = letterAlphas[idx].value
                            translationY = letterOffsets[idx].value.dp.toPx()
                        }
                    )
                }
            }
        }
    }
}
