package com.surdoplay.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surdoplay.app.data.model.InstrumentSound
import com.surdoplay.app.data.model.RhythmStyle
import com.surdoplay.app.ui.components.AppleSwitch
import com.surdoplay.app.ui.components.SurdoIcons
import com.surdoplay.app.ui.components.springClickable
import com.surdoplay.app.ui.theme.LocalSurdoStrings
import com.surdoplay.app.ui.theme.SurdoColors

/**
 * Animated Apple-style modal sheet for Instrument Sound
 * (Grand Piano, Electric Piano, Stage Bass + Auto by Song toggle).
 */
@Composable
fun InstrumentSoundSheet(
    visible: Boolean,
    selectedInstrument: InstrumentSound,
    autoBySong: Boolean,
    onSelectInstrument: (InstrumentSound) -> Unit,
    onToggleAutoBySong: (Boolean) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    val strings = LocalSurdoStrings.current

    AppleAnimatedModalSheet(
        visible = visible,
        title = strings.instrumentSound,
        cancelLabel = strings.cancel,
        doneLabel = strings.done,
        onBackdropDismiss = onDone,
        onCancel = onCancel,
        onDone = onDone
    ) {
        Text(
            text = strings.instrumentSound.uppercase(),
            color = SurdoColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.6.sp,
            modifier = Modifier.padding(start = 10.dp, bottom = 6.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SurdoColors.CardSurface)
        ) {
            InstrumentSound.entries.forEachIndexed { idx, sound ->
                val isSelected = sound == selectedInstrument
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .springClickable(pressedScale = 0.98f) { onSelectInstrument(sound) }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = sound.displayName,
                        color = SurdoColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = SurdoIcons.Check,
                            contentDescription = "Selected",
                            tint = SurdoColors.AppleBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (idx < InstrumentSound.entries.lastIndex) {
                    HorizontalDivider(
                        color = SurdoColors.HairlineDivider,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SurdoColors.CardSurface)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.autoBySong,
                color = SurdoColors.TextPrimary,
                fontSize = 15.sp
            )
            AppleSwitch(
                checked = autoBySong,
                onCheckedChange = onToggleAutoBySong
            )
        }
    }
}

/**
 * Animated Apple-style modal sheet for Auto Rhythm
 * (Off, Slow Ballad, Pop, Acoustic + BPM stepper).
 */
@Composable
fun AutoRhythmSheet(
    visible: Boolean,
    selectedRhythm: RhythmStyle,
    bpm: Int,
    onSelectRhythm: (RhythmStyle) -> Unit,
    onBpmChange: (Int) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    val strings = LocalSurdoStrings.current

    AppleAnimatedModalSheet(
        visible = visible,
        title = strings.autoRhythm,
        cancelLabel = strings.cancel,
        doneLabel = strings.done,
        onBackdropDismiss = onDone,
        onCancel = onCancel,
        onDone = onDone
    ) {
        Text(
            text = strings.autoRhythm.uppercase(),
            color = SurdoColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.6.sp,
            modifier = Modifier.padding(start = 10.dp, bottom = 6.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SurdoColors.CardSurface)
        ) {
            RhythmStyle.entries.forEachIndexed { idx, style ->
                val isSelected = style == selectedRhythm
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .springClickable(pressedScale = 0.98f) { onSelectRhythm(style) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = style.displayName,
                        color = SurdoColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = SurdoIcons.Check,
                            contentDescription = "Selected",
                            tint = SurdoColors.AppleBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (idx < RhythmStyle.entries.lastIndex) {
                    HorizontalDivider(
                        color = SurdoColors.HairlineDivider,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SurdoColors.ElevatedSurface)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(50))
                        .springClickable(pressedScale = 0.88f) {
                            onBpmChange((bpm - 5).coerceAtLeast(40))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "−",
                        color = SurdoColors.TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SurdoColors.CardSurface)
                        .padding(horizontal = 18.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$bpm BPM",
                        color = SurdoColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(50))
                        .springClickable(pressedScale = 0.88f) {
                            onBpmChange((bpm + 5).coerceAtMost(200))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+",
                        color = SurdoColors.TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun AppleAnimatedModalSheet(
    visible: Boolean,
    title: String,
    cancelLabel: String,
    doneLabel: String,
    onBackdropDismiss: () -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    content: @Composable () -> Unit
) {
    val sheetSpring = remember {
        spring<IntOffset>(
            dampingRatio = 0.84f,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Smooth backdrop dimmer
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(220)),
            exit = fadeOut(animationSpec = tween(180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onBackdropDismiss
                    )
            )
        }

        // Smooth iOS slide-up + fade modal sheet
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(initialOffsetY = { it }, animationSpec = sheetSpring) +
                fadeIn(animationSpec = tween(200)),
            exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(200)) +
                fadeOut(animationSpec = tween(170)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.56f)
                    .wrapContentHeight()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(SurdoColors.SheetBackground)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF48484A))
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = cancelLabel,
                        color = SurdoColors.TextPrimary,
                        fontSize = 15.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .springClickable(pressedScale = 0.94f, onClick = onCancel)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                    Text(
                        text = title,
                        color = SurdoColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = doneLabel,
                        color = SurdoColors.AppleBlue,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .springClickable(pressedScale = 0.94f, onClick = onDone)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                content()

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
