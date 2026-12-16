package com.surdoplay.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surdoplay.app.data.model.ScanProgressState
import com.surdoplay.app.ui.theme.LocalSurdoStrings
import com.surdoplay.app.ui.theme.SurdoColors
import kotlin.math.roundToInt

/**
 * Sleek Apple-minimalist OLED scanning progress modal overlay shown while the Hybrid
 * C++ DSP + Spotify Basic Pitch AI pipeline decodes and transcribes an audio/video file.
 */
@Composable
fun ScanningProgressSheet(
    state: ScanProgressState,
    onCancel: () -> Unit,
    onDismissError: () -> Unit
) {
    val strings = LocalSurdoStrings.current
    val visible = state !is ScanProgressState.Idle

    val springSpec = remember {
        spring<IntOffset>(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.76f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(initialOffsetY = { it / 2 }, animationSpec = springSpec) + fadeIn(tween(200)),
            exit = slideOutVertically(targetOffsetY = { it / 2 }, animationSpec = tween(180)) + fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            when (state) {
                is ScanProgressState.Scanning -> {
                    val animProgress by animateFloatAsState(
                        targetValue = state.progress.coerceIn(0.03f, 1f),
                        animationSpec = tween(220),
                        label = "scanProgressBar"
                    )
                    Column(
                        modifier = Modifier
                            .width(400.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(SurdoColors.CardSurface)
                            .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(22.dp))
                            .padding(horizontal = 24.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = SurdoColors.AppleBlue,
                                trackColor = SurdoColors.ElevatedSurface,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = state.stageLabel,
                                color = SurdoColors.PureWhite,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Text(
                            text = state.fileName,
                            color = SurdoColors.TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        // Sleek Apple Blue progress bar
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(SurdoColors.ElevatedSurface)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animProgress)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(SurdoColors.AppleBlue)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Basic Pitch AI + DSP",
                                    color = SurdoColors.TextTertiary,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = "${(state.progress * 100f).roundToInt()}%",
                                    color = SurdoColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(SurdoColors.ElevatedSurface)
                                .springClickable(pressedScale = 0.94f, onClick = onCancel)
                                .padding(horizontal = 20.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.cancel,
                                color = SurdoColors.PureWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                is ScanProgressState.Error -> {
                    Column(
                        modifier = Modifier
                            .width(360.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(SurdoColors.CardSurface)
                            .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(20.dp))
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = SurdoIcons.GraphicEq,
                            contentDescription = null,
                            tint = SurdoColors.AppleRed,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "Scan Failed",
                            color = SurdoColors.PureWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = state.message,
                            color = SurdoColors.TextSecondary,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(SurdoColors.AppleBlue)
                                .springClickable(pressedScale = 0.94f, onClick = onDismissError)
                                .padding(horizontal = 24.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.done,
                                color = SurdoColors.PureWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                ScanProgressState.Idle -> Unit
            }
        }
    }
}
