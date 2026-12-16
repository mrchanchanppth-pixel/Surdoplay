package com.surdoplay.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
 * Screen 03: Sound & Rhythm Modal Sheet matching 03_sound_rhythm.jpg
 * Left column: INSTRUMENT SOUND (Grand Piano, Electric Piano, Stage Bass) + Auto by Song toggle.
 * Right column: AUTO RHYTHM (Off, Slow Ballad, Pop, Acoustic) + BPM stepper (- | 85 BPM | +).
 */
@Composable
fun SoundRhythmSheet(
    initialInstrument: InstrumentSound,
    initialAutoBySong: Boolean,
    initialRhythm: RhythmStyle,
    initialBpm: Int,
    onPreview: (InstrumentSound, RhythmStyle, Int) -> Unit,
    onCancel: () -> Unit,
    onDone: (InstrumentSound, Boolean, RhythmStyle, Int) -> Unit
) {
    var selectedInstrument by remember { mutableStateOf(initialInstrument) }
    var autoBySong by remember { mutableStateOf(initialAutoBySong) }
    var selectedRhythm by remember { mutableStateOf(initialRhythm) }
    var bpm by remember { mutableIntStateOf(initialBpm) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCancel
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .fillMaxHeight(0.92f)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(SurdoColors.SheetBackground)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {} // Swallow clicks inside sheet
                )
                .padding(horizontal = 24.dp, vertical = 10.dp)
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

            Spacer(modifier = Modifier.height(6.dp))

            // Sheet Header: Cancel | Sound & Rhythm | Done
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
                    text = "Sound & Rhythm",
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
                        .clickable { onDone(selectedInstrument, autoBySong, selectedRhythm, bpm) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Two-column landscape layout matching 03_sound_rhythm.jpg
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // LEFT COLUMN: INSTRUMENT SOUND + Auto by Song
                Column(modifier = Modifier.weight(1f)) {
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
                                    .clickable {
                                        selectedInstrument = sound
                                        onPreview(sound, selectedRhythm, bpm)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = sound.displayName,
                                    color = SurdoColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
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
                                    modifier = Modifier.padding(start = 14.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Auto by Song toggle row card
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurdoColors.CardSurface)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Auto by Song",
                            color = SurdoColors.TextPrimary,
                            fontSize = 14.sp
                        )
                        AppleSwitch(
                            checked = autoBySong,
                            onCheckedChange = { autoBySong = it }
                        )
                    }
                }

                // RIGHT COLUMN: AUTO RHYTHM + BPM Stepper
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "AUTO RHYTHM",
                        color = SurdoColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier
                            .align(Alignment.Start)
                            .padding(start = 10.dp, bottom = 6.dp)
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
                                    .clickable {
                                        selectedRhythm = style
                                        onPreview(selectedInstrument, style, bpm)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = style.displayName,
                                    color = SurdoColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = SurdoColors.PureWhite,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (idx < RhythmStyle.entries.lastIndex) {
                                HorizontalDivider(
                                    color = SurdoColors.HairlineDivider,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(start = 14.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Centered Pill BPM Stepper (- | 85 BPM | +)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(SurdoColors.ElevatedSurface)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    val next = (bpm - 5).coerceAtLeast(40)
                                    bpm = next
                                    onPreview(selectedInstrument, selectedRhythm, next)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "−",
                                color = SurdoColors.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(SurdoColors.CardSurface)
                                .padding(horizontal = 16.dp, vertical = 6.dp),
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
                                .size(34.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    val next = (bpm + 5).coerceAtMost(200)
                                    bpm = next
                                    onPreview(selectedInstrument, selectedRhythm, next)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+",
                                color = SurdoColors.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
