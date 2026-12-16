package com.surdoplay.app.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.surdoplay.app.data.model.PianoMath
import com.surdoplay.app.ui.theme.SurdoColors

/**
 * High-performance realistic multi-touch piano keyboard matching 02_play_piano.jpg,
 * 06_finger_guide.jpg (highlighted chord keys + circular finger badges), and 08_upload_scan.jpg.
 */
@Composable
fun PianoKeyboardView(
    visibleWhiteMidiNotes: List<Int>,
    pressedMidiNotes: Set<Int>,
    onNoteOn: (Int) -> Unit,
    onNoteOff: (Int) -> Unit,
    modifier: Modifier = Modifier,
    showLabels: Boolean = true,
    useDoReMiLabels: Boolean = false,
    highlightedNotes: Map<Int, Int?> = emptyMap(), // midi -> optional finger number (1..5)
    showFeltStrip: Boolean = true
) {
    val currentWhiteNotes by rememberUpdatedState(visibleWhiteMidiNotes)
    val currentOnNoteOn by rememberUpdatedState(onNoteOn)
    val currentOnNoteOff by rememberUpdatedState(onNoteOff)

    // Active touch pointers -> MIDI note currently held by that pointer
    val activePointers = remember { mutableMapOf<PointerId, Int>() }

    // Ensure clean note release if visible window shifts dramatically or composable leaves composition
    DisposableEffect(Unit) {
        onDispose {
            activePointers.values.toSet().forEach { midi ->
                currentOnNoteOff(midi)
            }
            activePointers.clear()
        }
    }

    val labelPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }
    val fingerNumberPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = android.graphics.Color.parseColor("#0A84FF")
        }
    }

    // Build layout geometry helper for consistent drawing & hit testing
    fun computeKeyGeometries(width: Float, height: Float, whiteNotes: List<Int>): Pair<List<Pair<Int, Rect>>, List<Pair<Int, Rect>>> {
        if (whiteNotes.isEmpty() || width <= 0f || height <= 0f) {
            return emptyList<Pair<Int, Rect>>() to emptyList()
        }
        val topInset = if (showFeltStrip) height * 0.032f else 0f
        val keyHeight = height - topInset
        val whiteWidth = width / whiteNotes.size.toFloat()
        val blackWidth = whiteWidth * 0.62f
        val blackHeight = keyHeight * 0.61f

        val whites = ArrayList<Pair<Int, Rect>>(whiteNotes.size)
        val blacks = ArrayList<Pair<Int, Rect>>(whiteNotes.size)

        whiteNotes.forEachIndexed { idx, midi ->
            val left = idx * whiteWidth
            whites += midi to Rect(left, topInset, left + whiteWidth, height)

            // Check if a black key sits directly above this white key (midi + 1)
            val nextMidi = midi + 1
            if (PianoMath.isBlackKey(nextMidi) && idx < whiteNotes.size - 1) {
                val blackLeft = left + whiteWidth - blackWidth * 0.5f
                blacks += nextMidi to Rect(blackLeft, topInset, blackLeft + blackWidth, topInset + blackHeight)
            }
        }
        return whites to blacks
    }

    fun hitTestMidi(pos: Offset, width: Float, height: Float, whiteNotes: List<Int>): Int? {
        if (pos.x < 0f || pos.x > width || pos.y < 0f || pos.y > height) return null
        val (whites, blacks) = computeKeyGeometries(width, height, whiteNotes)
        // Black keys always take priority over white keys in their region
        for ((midi, rect) in blacks) {
            if (rect.contains(pos)) return midi
        }
        for ((midi, rect) in whites) {
            if (rect.contains(pos)) return midi
        }
        return null
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val whites = currentWhiteNotes

                        for (change in event.changes) {
                            val id = change.id
                            val previousMidi = activePointers[id]

                            if (change.pressed) {
                                val hitMidi = hitTestMidi(change.position, w, h, whites)
                                if (hitMidi != previousMidi) {
                                    // Glissando / finger moved to adjacent key
                                    if (previousMidi != null) {
                                        activePointers.remove(id)
                                        if (previousMidi !in activePointers.values) {
                                            currentOnNoteOff(previousMidi)
                                        }
                                    }
                                    if (hitMidi != null) {
                                        val alreadyHeld = hitMidi in activePointers.values
                                        activePointers[id] = hitMidi
                                        if (!alreadyHeld) {
                                            currentOnNoteOn(hitMidi)
                                        }
                                    }
                                }
                            } else {
                                if (previousMidi != null) {
                                    activePointers.remove(id)
                                    if (previousMidi !in activePointers.values) {
                                        currentOnNoteOff(previousMidi)
                                    }
                                }
                            }
                            change.consume()
                        }
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val (whites, blacks) = computeKeyGeometries(w, h, visibleWhiteMidiNotes)
        if (whites.isEmpty()) return@Canvas

        val topInset = if (showFeltStrip) h * 0.032f else 0f

        // 1. Keybed background + subtle crimson felt strip matching 02_play_piano.jpg
        drawRect(color = Color(0xFF0A0A0C), topLeft = Offset.Zero, size = Size(w, h))
        if (showFeltStrip) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF1A1A1D), Color(0xFF0A0A0C))
                ),
                topLeft = Offset.Zero,
                size = Size(w, topInset * 0.65f)
            )
            drawRect(
                color = SurdoColors.FeltCrimson,
                topLeft = Offset(0f, topInset * 0.62f),
                size = Size(w, topInset * 0.38f)
            )
        }

        val whiteRadius = 5.dp.toPx()
        val gap = 1.2.dp.toPx()

        // 2. Render White Keys
        for ((midi, rect) in whites) {
            val isPressed = midi in pressedMidiNotes
            val isHighlighted = midi in highlightedNotes
            val fingerNum = highlightedNotes[midi]

            val keyLeft = rect.left + gap * 0.5f
            val keyWidth = (rect.width - gap).coerceAtLeast(1f)
            val keyTop = rect.top
            val keyHeight = rect.height - 2.dp.toPx()

            val keyBrush = when {
                isHighlighted && isPressed -> Brush.verticalGradient(
                    colors = listOf(Color(0xFF006AE0), Color(0xFF0A84FF))
                )
                isHighlighted -> Brush.verticalGradient(
                    colors = listOf(Color(0xFF158BFF), SurdoColors.AppleBlue)
                )
                isPressed -> Brush.verticalGradient(
                    colors = listOf(SurdoColors.WhiteKeyPressedTop, SurdoColors.WhiteKeyPressedBottom)
                )
                else -> Brush.verticalGradient(
                    colors = listOf(SurdoColors.WhiteKeyTop, SurdoColors.WhiteKeyBottom)
                )
            }

            // Key body
            drawRoundRect(
                brush = keyBrush,
                topLeft = Offset(keyLeft, keyTop),
                size = Size(keyWidth, keyHeight),
                cornerRadius = CornerRadius(whiteRadius, whiteRadius)
            )

            // Realistic top recessed shadow + press-down depth shadow
            val topShadowH = if (isPressed) 22.dp.toPx() else 10.dp.toPx()
            val topShadowAlpha = if (isPressed) 0.28f else 0.14f
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Black.copy(alpha = topShadowAlpha), Color.Transparent),
                    startY = keyTop,
                    endY = keyTop + topShadowH
                ),
                topLeft = Offset(keyLeft, keyTop),
                size = Size(keyWidth, topShadowH)
            )

            // Bottom physical bevel lip (collapses when pressed for tactile feel)
            if (!isPressed) {
                drawRoundRect(
                    color = Color.Black.copy(alpha = if (isHighlighted) 0.18f else 0.12f),
                    topLeft = Offset(keyLeft, keyTop + keyHeight - 4.dp.toPx()),
                    size = Size(keyWidth, 4.dp.toPx()),
                    cornerRadius = CornerRadius(whiteRadius, whiteRadius)
                )
            } else {
                // Subtle side press-in shadow
                drawRect(
                    color = Color.Black.copy(alpha = 0.08f),
                    topLeft = Offset(keyLeft, keyTop),
                    size = Size(3.dp.toPx(), keyHeight)
                )
                drawRect(
                    color = Color.Black.copy(alpha = 0.08f),
                    topLeft = Offset(keyLeft + keyWidth - 3.dp.toPx(), keyTop),
                    size = Size(3.dp.toPx(), keyHeight)
                )
            }

            // Finger badge (e.g., 1, 3, 5 in 06_finger_guide.jpg)
            if (fingerNum != null) {
                val badgeRadius = (keyWidth * 0.30f).coerceIn(9.dp.toPx(), 16.dp.toPx())
                val centerX = keyLeft + keyWidth * 0.5f
                val centerY = keyTop + keyHeight - badgeRadius - 12.dp.toPx()
                drawCircle(
                    color = SurdoColors.PureWhite,
                    radius = badgeRadius,
                    center = Offset(centerX, centerY)
                )
                drawIntoCanvas { canvas ->
                    fingerNumberPaint.textSize = badgeRadius * 1.25f
                    val baselineOffset = (fingerNumberPaint.descent() + fingerNumberPaint.ascent()) / 2f
                    canvas.nativeCanvas.drawText(
                        fingerNum.toString(),
                        centerX,
                        centerY - baselineOffset,
                        fingerNumberPaint
                    )
                }
            } else if (showLabels && keyWidth >= 14.dp.toPx()) {
                // Crisp C3/D3 or Do/Re/Mi key label at the bottom of white keys
                val labelText = PianoMath.labelFor(midi, useDoReMiLabels)
                val centerX = keyLeft + keyWidth * 0.5f
                val textY = keyTop + keyHeight - 10.dp.toPx()
                drawIntoCanvas { canvas ->
                    labelPaint.textSize = (keyWidth * 0.28f).coerceIn(8.5.dp.toPx(), 12.dp.toPx())
                    labelPaint.color = if (isHighlighted) {
                        android.graphics.Color.WHITE
                    } else {
                        android.graphics.Color.parseColor("#6E6E73")
                    }
                    canvas.nativeCanvas.drawText(labelText, centerX, textY, labelPaint)
                }
            }
        }

        // 3. Render Black Keys (with realistic cast shadow + specular bevel + press depth)
        val blackRadius = 4.dp.toPx()
        for ((midi, rect) in blacks) {
            val isPressed = midi in pressedMidiNotes
            val isHighlighted = midi in highlightedNotes
            val fingerNum = highlightedNotes[midi]

            // Cast drop shadow onto neighboring white keys
            val shadowOffset = if (isPressed) 1.dp.toPx() else 4.dp.toPx()
            drawRoundRect(
                color = Color.Black.copy(alpha = if (isPressed) 0.28f else 0.45f),
                topLeft = Offset(rect.left + 1.dp.toPx(), rect.top),
                size = Size(rect.width + 2.dp.toPx(), rect.height + shadowOffset),
                cornerRadius = CornerRadius(blackRadius, blackRadius)
            )

            // Main obsidian black key body (or Apple Blue when highlighted)
            val bodyBrush = when {
                isHighlighted -> Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A84FF), Color(0xFF005EC2))
                )
                isPressed -> Brush.verticalGradient(
                    colors = listOf(SurdoColors.BlackKeyPressedTop, SurdoColors.BlackKeyPressedBottom)
                )
                else -> Brush.verticalGradient(
                    colors = listOf(SurdoColors.BlackKeyTop, SurdoColors.BlackKeyBottom)
                )
            }
            val pressShift = if (isPressed) 2.dp.toPx() else 0f
            drawRoundRect(
                brush = bodyBrush,
                topLeft = Offset(rect.left, rect.top),
                size = Size(rect.width, rect.height - pressShift),
                cornerRadius = CornerRadius(blackRadius, blackRadius)
            )

            // Subtle inner glossy bevel highlight (Apple realistic piano key look)
            val inset = rect.width * 0.13f
            val innerBottom = rect.height - pressShift - (if (isPressed) 4.dp.toPx() else 9.dp.toPx())
            if (innerBottom > 8f) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            SurdoColors.BlackKeySpecular.copy(alpha = if (isPressed) 0.25f else 0.55f),
                            Color.Transparent
                        )
                    ),
                    topLeft = Offset(rect.left + inset, rect.top + 2.dp.toPx()),
                    size = Size(rect.width - inset * 2f, innerBottom),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }

            // Finger badge on black key if part of a highlighted chord
            if (fingerNum != null) {
                val badgeRadius = (rect.width * 0.34f).coerceIn(7.dp.toPx(), 13.dp.toPx())
                val cx = rect.left + rect.width * 0.5f
                val cy = rect.top + rect.height - badgeRadius - 8.dp.toPx()
                drawCircle(
                    color = SurdoColors.PureWhite,
                    radius = badgeRadius,
                    center = Offset(cx, cy)
                )
                drawIntoCanvas { canvas ->
                    fingerNumberPaint.textSize = badgeRadius * 1.25f
                    val baselineOffset = (fingerNumberPaint.descent() + fingerNumberPaint.ascent()) / 2f
                    canvas.nativeCanvas.drawText(
                        fingerNum.toString(),
                        cx,
                        cy - baselineOffset,
                        fingerNumberPaint
                    )
                }
            }
        }
    }
}
