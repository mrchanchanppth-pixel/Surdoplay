package com.surdoplay.app.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surdoplay.app.data.model.InstrumentSound
import com.surdoplay.app.data.model.RhythmStyle
import com.surdoplay.app.ui.components.AppleSwitch
import com.surdoplay.app.ui.theme.SurdoColors

/**
 * Dedicated Apple-minimalist modal sheet for Instrument Sound
 * (Grand Piano, Electric Piano, Stage Bass + Auto by Song toggle).
 * Opened exclusively when tapping the Instrument pill on the Play screen.
 */
@Composable
fun InstrumentSoundSheet(
    selectedInstrument: InstrumentSound,
    autoBySong: Boolean,
    onSelectInstrument: (InstrumentSound) -> Unit,
    onToggleAutoBySong: (Boolean) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    AppleModalSheetContainer(
        title = "Instrument Sound",
        onBackdropDismiss = onDone,
        onCancel = onCancel,
        onDone = onDone
    ) {
        Text(
            text = "INSTRUMENT SOUND",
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
                        .clickable { onSelectInstrument(sound) }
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
                            imageVector = Icons.Rounded.Check,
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

        // Auto by Song toggle card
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
                text = "Auto by Song",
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
 * Dedicated Apple-minimalist modal sheet for Auto Rhythm
 * (Off, Slow Ballad, Pop, Acoustic + BPM stepper).
 * Opened exclusively when tapping the Rhythm pill on the Play screen.
 */
@Composable
fun AutoRhythmSheet(
    selectedRhythm: RhythmStyle,
    bpm: Int,
    onSelectRhythm: (RhythmStyle) -> Unit,
    onBpmChange: (Int) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    AppleModalSheetContainer(
        title = "Auto Rhythm",
        onBackdropDismiss = onDone,
        onCancel = onCancel,
        onDone = onDone
    ) {
        Text(
            text = "AUTO RHYTHM",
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
                        .clickable { onSelectRhythm(style) }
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
                            imageVector = Icons.Rounded.Check,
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

        // Centered Pill BPM Stepper (- | 85 BPM | +)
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
                        .clickable { onBpmChange((bpm - 5).coerceAtLeast(40)) },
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
                        .clickable { onBpmChange((bpm + 5).coerceAtMost(200)) },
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
private fun AppleModalSheetContainer(
    title: String,
    onBackdropDismiss: () -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onBackdropDismiss
            ),
        contentAlignment = Alignment.BottomCenter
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
                    onClick = {} // Swallow clicks inside sheet
                )
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            // Drag indicator pill
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF48484A))
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Sheet Header: Cancel | Title | Done
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cancel",
                    color = SurdoColors.TextPrimary,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onCancel)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
                Text(
                    text = title,
                    color = SurdoColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Done",
                    color = SurdoColors.AppleBlue,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDone)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            content()

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
