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

private val SubtleHighlightColor = SurdoColors.AppleBlue.copy(alpha = 0.24f)
private val SplitDividerColor = Color(0xFF48484A)

private data class KeyGeom(val midi: Int, val rect: Rect)

private class KeyLayoutCache {
    var width: Float = -1f
    var height: Float = -1f
    var showFeltStrip: Boolean = true
    var whiteNotes: List<Int> = emptyList()
    var whites: List<KeyGeom> = emptyList()
    var blacks: List<KeyGeom> = emptyList()
    var topInset: Float = 0f

    // Pre-allocated gradient brushes reused across all keys every frame (zero GC churn at 90Hz+)
    var feltBgBrush: Brush = Brush.verticalGradient(listOf(Color(0xFF1A1A1D), Color(0xFF0A0A0C)))
    var whiteIdleBrush: Brush = Brush.verticalGradient(listOf(SurdoColors.WhiteKeyTop, SurdoColors.WhiteKeyBottom))
    var whitePressedBrush: Brush = Brush.verticalGradient(listOf(SurdoColors.WhiteKeyPressedTop, SurdoColors.WhiteKeyPressedBottom))
    var whiteHighlightBrush: Brush = Brush.verticalGradient(listOf(Color(0xFF158BFF), SurdoColors.AppleBlue))
    var whiteHighlightPressedBrush: Brush = Brush.verticalGradient(listOf(Color(0xFF006AE0), Color(0xFF0A84FF)))
    var whiteSecondaryBrush: Brush = Brush.verticalGradient(listOf(Color(0xFF7D93AE), Color(0xFF6B7F99)))
    var whiteSecondaryPressedBrush: Brush = Brush.verticalGradient(listOf(Color(0xFF5D718B), Color(0xFF6B7F99)))
    var whiteErrorBrush: Brush = Brush.verticalGradient(listOf(Color(0xFFFF453A), SurdoColors.AppleRed))
    var blackIdleBrush: Brush = Brush.verticalGradient(listOf(SurdoColors.BlackKeyTop, SurdoColors.BlackKeyBottom))
    var blackPressedBrush: Brush = Brush.verticalGradient(listOf(SurdoColors.BlackKeyPressedTop, SurdoColors.BlackKeyPressedBottom))
    var blackHighlightBrush: Brush = Brush.verticalGradient(listOf(Color(0xFF0A84FF), Color(0xFF005EC2)))
    var blackSecondaryBrush: Brush = Brush.verticalGradient(listOf(Color(0xFF6B7F99), Color(0xFF4E6078)))
    var blackErrorBrush: Brush = Brush.verticalGradient(listOf(SurdoColors.AppleRed, Color(0xFFC91C14)))
    var shadowIdleBrush: Brush = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.14f), Color.Transparent))
    var shadowPressedBrush: Brush = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent))
    var specularIdleBrush: Brush = Brush.verticalGradient(listOf(SurdoColors.BlackKeySpecular.copy(alpha = 0.55f), Color.Transparent))
    var specularPressedBrush: Brush = Brush.verticalGradient(listOf(SurdoColors.BlackKeySpecular.copy(alpha = 0.25f), Color.Transparent))

    fun ensureUpdated(w: Float, h: Float, notes: List<Int>, felt: Boolean) {
        if (w == width && h == height && felt == showFeltStrip && notes == whiteNotes) return
        width = w
        height = h
        showFeltStrip = felt
        whiteNotes = notes
        if (notes.isEmpty() || w <= 0f || h <= 0f) {
            whites = emptyList()
            blacks = emptyList()
            topInset = 0f
            return
        }
        topInset = if (felt) h * 0.032f else 0f
        val keyHeight = h - topInset
        val whiteWidth = w / notes.size.toFloat()
        val blackWidth = whiteWidth * 0.62f
        val blackHeight = keyHeight * 0.61f

        val nextWhites = ArrayList<KeyGeom>(notes.size)
        val nextBlacks = ArrayList<KeyGeom>(notes.size)

        notes.forEachIndexed { idx, midi ->
            val left = idx * whiteWidth
            nextWhites += KeyGeom(midi, Rect(left, topInset, left + whiteWidth, h))
            val nextMidi = midi + 1
            if (PianoMath.isBlackKey(nextMidi) && idx < notes.size - 1) {
                val blackLeft = left + whiteWidth - blackWidth * 0.5f
                nextBlacks += KeyGeom(nextMidi, Rect(blackLeft, topInset, blackLeft + blackWidth, topInset + blackHeight))
            }
        }
        whites = nextWhites
        blacks = nextBlacks

        // Recompute height-aligned gradient brushes once per layout resize
        feltBgBrush = Brush.verticalGradient(
            colors = listOf(Color(0xFF1A1A1D), Color(0xFF0A0A0C)),
            startY = 0f,
            endY = topInset * 0.65f
        )
        whiteIdleBrush = Brush.verticalGradient(
            colors = listOf(SurdoColors.WhiteKeyTop, SurdoColors.WhiteKeyBottom),
            startY = topInset,
            endY = h
        )
        whitePressedBrush = Brush.verticalGradient(
            colors = listOf(SurdoColors.WhiteKeyPressedTop, SurdoColors.WhiteKeyPressedBottom),
            startY = topInset,
            endY = h
        )
        whiteHighlightBrush = Brush.verticalGradient(
            colors = listOf(Color(0xFF158BFF), SurdoColors.AppleBlue),
            startY = topInset,
            endY = h
        )
        whiteHighlightPressedBrush = Brush.verticalGradient(
            colors = listOf(Color(0xFF006AE0), Color(0xFF0A84FF)),
            startY = topInset,
            endY = h
        )
        whiteSecondaryBrush = Brush.verticalGradient(
            colors = listOf(Color(0xFF7D93AE), Color(0xFF6B7F99)),
            startY = topInset,
            endY = h
        )
        whiteSecondaryPressedBrush = Brush.verticalGradient(
            colors = listOf(Color(0xFF5D718B), Color(0xFF6B7F99)),
            startY = topInset,
            endY = h
        )
        whiteErrorBrush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFF453A), SurdoColors.AppleRed),
            startY = topInset,
            endY = h
        )
        blackIdleBrush = Brush.verticalGradient(
            colors = listOf(SurdoColors.BlackKeyTop, SurdoColors.BlackKeyBottom),
            startY = topInset,
            endY = topInset + blackHeight
        )
        blackPressedBrush = Brush.verticalGradient(
            colors = listOf(SurdoColors.BlackKeyPressedTop, SurdoColors.BlackKeyPressedBottom),
            startY = topInset,
            endY = topInset + blackHeight
        )
        blackHighlightBrush = Brush.verticalGradient(
            colors = listOf(Color(0xFF0A84FF), Color(0xFF005EC2)),
            startY = topInset,
            endY = topInset + blackHeight
        )
        blackSecondaryBrush = Brush.verticalGradient(
            colors = listOf(Color(0xFF6B7F99), Color(0xFF4E6078)),
            startY = topInset,
            endY = topInset + blackHeight
        )
        blackErrorBrush = Brush.verticalGradient(
            colors = listOf(SurdoColors.AppleRed, Color(0xFFC91C14)),
            startY = topInset,
            endY = topInset + blackHeight
        )
    }

    fun hitTest(pos: Offset): Int? {
        if (pos.x < 0f || pos.x > width || pos.y < 0f || pos.y > height) return null
        for (i in blacks.indices) {
            val g = blacks[i]
            if (g.rect.contains(pos)) return g.midi
        }
        for (i in whites.indices) {
            val g = whites[i]
            if (g.rect.contains(pos)) return g.midi
        }
        return null
    }
}

/**
 * 90Hz/120Hz zero-recomposition multi-touch piano keyboard.
 * Reads pressed keys inside the Canvas draw phase via [pressedMidiNotesProvider] and caches
 * all key geometry and Brush objects so rapid multi-finger chords produce zero GC allocations.
 */
@Composable
fun PianoKeyboardView(
    visibleWhiteMidiNotes: List<Int>,
    pressedMidiNotesProvider: () -> Set<Int>,
    onNoteOn: (Int) -> Unit,
    onNoteOff: (Int) -> Unit,
    modifier: Modifier = Modifier,
    showLabels: Boolean = true,
    useDoReMiLabels: Boolean = false,
    highlightedNotes: Map<Int, Int?> = emptyMap(),
    errorNotesProvider: () -> Set<Int> = { emptySet() },
    showFeltStrip: Boolean = true,
    keyBadges: Map<Int, String> = emptyMap(),
    subtleHighlightedNotes: Set<Int> = emptySet(),
    secondaryHighlightedNotes: Set<Int> = emptySet(),
    splitAfterMidi: Int? = null
) {
    val currentWhiteNotes by rememberUpdatedState(visibleWhiteMidiNotes)
    val currentShowFelt by rememberUpdatedState(showFeltStrip)
    val currentOnNoteOn by rememberUpdatedState(onNoteOn)
    val currentOnNoteOff by rememberUpdatedState(onNoteOff)

    val layoutCache = remember { KeyLayoutCache() }
    val activePointers = remember { mutableMapOf<PointerId, Int>() }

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
    val badgePaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = android.graphics.Color.parseColor("#0A84FF")
        }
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
                        layoutCache.ensureUpdated(w, h, currentWhiteNotes, currentShowFelt)

                        for (change in event.changes) {
                            val id = change.id
                            val previousMidi = activePointers[id]

                            if (change.pressed) {
                                val hitMidi = layoutCache.hitTest(change.position)
                                if (hitMidi != previousMidi) {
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
        layoutCache.ensureUpdated(w, h, visibleWhiteMidiNotes, showFeltStrip)
        val whites = layoutCache.whites
        if (whites.isEmpty()) return@Canvas

        // Deferred state reads in Draw phase: pressing/releasing or flashing errors skips composition & layout!
        val pressedMidiNotes = pressedMidiNotesProvider()
        val errorMidiNotes = errorNotesProvider()
        val blacks = layoutCache.blacks
        val topInset = layoutCache.topInset

        // 1. Keybed background + subtle crimson felt strip
        drawRect(color = Color(0xFF0A0A0C), topLeft = Offset.Zero, size = Size(w, h))
        if (showFeltStrip) {
            drawRect(
                brush = layoutCache.feltBgBrush,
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
        val whiteCorner = CornerRadius(whiteRadius, whiteRadius)
        val gap = 1.2.dp.toPx()
        val bottomPad = 2.dp.toPx()
        val lipHeight = 4.dp.toPx()
        val sideShadowW = 3.dp.toPx()
        val pressedShadowH = 22.dp.toPx()
        val idleShadowH = 10.dp.toPx()
        val minLabelWidth = 14.dp.toPx()

        // 2. Render White Keys
        val badgeOutlinePx = 1.25.dp.toPx()
        for (i in whites.indices) {
            val geom = whites[i]
            val midi = geom.midi
            val rect = geom.rect
            val isPressed = midi in pressedMidiNotes
            val isError = midi in errorMidiNotes
            val isHighlighted = midi in highlightedNotes
            val isSecondaryHighlighted = !isError && !isHighlighted && midi in secondaryHighlightedNotes
            val isSubtleHighlighted = !isError && !isHighlighted && !isSecondaryHighlighted && midi in subtleHighlightedNotes
            val badgeText = keyBadges[midi]?.takeIf { it.isNotEmpty() }
                ?: highlightedNotes[midi]?.toString()

            val keyLeft = rect.left + gap * 0.5f
            val keyWidth = (rect.width - gap).coerceAtLeast(1f)
            val keyTop = rect.top
            val keyHeight = rect.height - bottomPad

            val keyBrush = when {
                isError -> layoutCache.whiteErrorBrush
                isHighlighted && isPressed -> layoutCache.whiteHighlightPressedBrush
                isHighlighted -> layoutCache.whiteHighlightBrush
                isSecondaryHighlighted && isPressed -> layoutCache.whiteSecondaryPressedBrush
                isSecondaryHighlighted -> layoutCache.whiteSecondaryBrush
                isPressed -> layoutCache.whitePressedBrush
                else -> layoutCache.whiteIdleBrush
            }

            drawRoundRect(
                brush = keyBrush,
                topLeft = Offset(keyLeft, keyTop),
                size = Size(keyWidth, keyHeight),
                cornerRadius = whiteCorner
            )

            if (isSubtleHighlighted) {
                drawRoundRect(
                    color = SubtleHighlightColor,
                    topLeft = Offset(keyLeft, keyTop),
                    size = Size(keyWidth, keyHeight),
                    cornerRadius = whiteCorner
                )
            }

            val topShadowH = if (isPressed) pressedShadowH else idleShadowH
            drawRect(
                color = Color.Black.copy(alpha = if (isPressed) 0.16f else 0.08f),
                topLeft = Offset(keyLeft, keyTop),
                size = Size(keyWidth, topShadowH * 0.45f)
            )

            if (!isPressed) {
                drawRoundRect(
                    color = Color.Black.copy(alpha = if (isHighlighted) 0.18f else 0.12f),
                    topLeft = Offset(keyLeft, keyTop + keyHeight - lipHeight),
                    size = Size(keyWidth, lipHeight),
                    cornerRadius = whiteCorner
                )
            } else {
                drawRect(
                    color = Color.Black.copy(alpha = 0.09f),
                    topLeft = Offset(keyLeft, keyTop),
                    size = Size(sideShadowW, keyHeight)
                )
                drawRect(
                    color = Color.Black.copy(alpha = 0.09f),
                    topLeft = Offset(keyLeft + keyWidth - sideShadowW, keyTop),
                    size = Size(sideShadowW, keyHeight)
                )
            }

            if (badgeText != null) {
                val badgeRadius = (keyWidth * 0.30f).coerceIn(9.dp.toPx(), 16.dp.toPx())
                val centerX = keyLeft + keyWidth * 0.5f
                val centerY = keyTop + keyHeight - badgeRadius - 12.dp.toPx()
                if (!isHighlighted && !isSecondaryHighlighted && !isError) {
                    drawCircle(
                        color = SurdoColors.AppleBlue,
                        radius = badgeRadius + badgeOutlinePx,
                        center = Offset(centerX, centerY)
                    )
                }
                drawCircle(
                    color = SurdoColors.PureWhite,
                    radius = badgeRadius,
                    center = Offset(centerX, centerY)
                )
                drawIntoCanvas { canvas ->
                    badgePaint.color = if (isSecondaryHighlighted) {
                        android.graphics.Color.parseColor("#546780")
                    } else {
                        android.graphics.Color.parseColor("#0A84FF")
                    }
                    badgePaint.textSize = badgeRadius * if (badgeText.length > 1) 0.95f else 1.25f
                    val baselineOffset = (badgePaint.descent() + badgePaint.ascent()) / 2f
                    canvas.nativeCanvas.drawText(
                        badgeText,
                        centerX,
                        centerY - baselineOffset,
                        badgePaint
                    )
                }
            } else if (showLabels && keyWidth >= minLabelWidth) {
                val labelText = PianoMath.labelFor(midi, useDoReMiLabels)
                val centerX = keyLeft + keyWidth * 0.5f
                val textY = keyTop + keyHeight - 10.dp.toPx()
                drawIntoCanvas { canvas ->
                    labelPaint.textSize = (keyWidth * 0.28f).coerceIn(8.5.dp.toPx(), 12.dp.toPx())
                    labelPaint.color = if (isHighlighted || isSecondaryHighlighted) {
                        android.graphics.Color.WHITE
                    } else {
                        android.graphics.Color.parseColor("#6E6E73")
                    }
                    canvas.nativeCanvas.drawText(labelText, centerX, textY, labelPaint)
                }
            }
        }

        // 3. Render Black Keys
        val blackRadius = 4.dp.toPx()
        val blackCorner = CornerRadius(blackRadius, blackRadius)
        val innerCorner = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        val pressShiftPx = 2.dp.toPx()

        for (i in blacks.indices) {
            val geom = blacks[i]
            val midi = geom.midi
            val rect = geom.rect
            val isPressed = midi in pressedMidiNotes
            val isError = midi in errorMidiNotes
            val isHighlighted = midi in highlightedNotes
            val isSecondaryHighlighted = !isError && !isHighlighted && midi in secondaryHighlightedNotes
            val isSubtleHighlighted = !isError && !isHighlighted && !isSecondaryHighlighted && midi in subtleHighlightedNotes
            val badgeText = keyBadges[midi]?.takeIf { it.isNotEmpty() }
                ?: highlightedNotes[midi]?.toString()

            val shadowOffset = if (isPressed) 1.dp.toPx() else 4.dp.toPx()
            drawRoundRect(
                color = Color.Black.copy(alpha = if (isPressed) 0.28f else 0.45f),
                topLeft = Offset(rect.left + 1.dp.toPx(), rect.top),
                size = Size(rect.width + 2.dp.toPx(), rect.height + shadowOffset),
                cornerRadius = blackCorner
            )

            val bodyBrush = when {
                isError -> layoutCache.blackErrorBrush
                isHighlighted -> layoutCache.blackHighlightBrush
                isSecondaryHighlighted -> layoutCache.blackSecondaryBrush
                isPressed -> layoutCache.blackPressedBrush
                else -> layoutCache.blackIdleBrush
            }
            val pressShift = if (isPressed) pressShiftPx else 0f
            drawRoundRect(
                brush = bodyBrush,
                topLeft = Offset(rect.left, rect.top),
                size = Size(rect.width, rect.height - pressShift),
                cornerRadius = blackCorner
            )

            val inset = rect.width * 0.13f
            val innerBottom = rect.height - pressShift - (if (isPressed) 4.dp.toPx() else 9.dp.toPx())
            if (innerBottom > 8f) {
                drawRoundRect(
                    brush = if (isPressed) layoutCache.specularPressedBrush else layoutCache.specularIdleBrush,
                    topLeft = Offset(rect.left + inset, rect.top + 2.dp.toPx()),
                    size = Size(rect.width - inset * 2f, innerBottom),
                    cornerRadius = innerCorner
                )
            }

            if (isSubtleHighlighted) {
                drawRoundRect(
                    color = SubtleHighlightColor,
                    topLeft = Offset(rect.left, rect.top),
                    size = Size(rect.width, rect.height - pressShift),
                    cornerRadius = blackCorner
                )
            }

            if (badgeText != null) {
                val badgeRadius = (rect.width * 0.34f).coerceIn(7.dp.toPx(), 13.dp.toPx())
                val cx = rect.left + rect.width * 0.5f
                val cy = rect.top + rect.height - badgeRadius - 8.dp.toPx()
                drawCircle(
                    color = SurdoColors.PureWhite,
                    radius = badgeRadius,
                    center = Offset(cx, cy)
                )
                drawIntoCanvas { canvas ->
                    badgePaint.color = if (isSecondaryHighlighted) {
                        android.graphics.Color.parseColor("#546780")
                    } else {
                        android.graphics.Color.parseColor("#0A84FF")
                    }
                    badgePaint.textSize = badgeRadius * if (badgeText.length > 1) 0.95f else 1.25f
                    val baselineOffset = (badgePaint.descent() + badgePaint.ascent()) / 2f
                    canvas.nativeCanvas.drawText(
                        badgeText,
                        cx,
                        cy - baselineOffset,
                        badgePaint
                    )
                }
            }
        }

        // 4. Optional Left/Right Thumb Split Hairline Divider (e.g. Track 2 splitAfterMidi = 59)
        if (splitAfterMidi != null) {
            val splitStrokePx = 2.dp.toPx()
            for (i in 0 until whites.lastIndex) {
                val geom = whites[i]
                if (geom.midi == splitAfterMidi) {
                    val splitX = geom.rect.right
                    drawLine(
                        color = SplitDividerColor,
                        start = Offset(splitX, topInset),
                        end = Offset(splitX, h),
                        strokeWidth = splitStrokePx
                    )
                    break
                }
            }
        }
    }
}
