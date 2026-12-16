package com.surdoplay.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surdoplay.app.data.model.AppTab
import com.surdoplay.app.data.model.KeyboardSize
import com.surdoplay.app.ui.components.KeyboardSilhouetteCanvas
import com.surdoplay.app.ui.components.SegmentedNavBar
import com.surdoplay.app.ui.components.SurdoIcons
import com.surdoplay.app.ui.components.springClickable
import com.surdoplay.app.ui.theme.LocalSurdoStrings
import com.surdoplay.app.ui.theme.SurdoColors

/**
 * Screen 01: Home Screen matching 01_home_sizes.jpg
 * Top segmented pill navigation bar + clean top-right Settings gear button,
 * 3 spring-interactive keyboard size cards, and solid white "Start Playing" CTA.
 */
@Composable
fun HomeScreen(
    selectedSize: KeyboardSize,
    onSelectSize: (KeyboardSize) -> Unit,
    onStartPlaying: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectTab: (AppTab) -> Unit
) {
    val strings = LocalSurdoStrings.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurdoColors.OledBlack)
            .padding(horizontal = 36.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top bar: Centered segmented pill nav + right-aligned Settings gear icon button
        Box(modifier = Modifier.fillMaxWidth()) {
            SegmentedNavBar(
                activeTab = AppTab.HOME,
                onSelectTab = onSelectTab,
                highContrastActivePill = false,
                modifier = Modifier.align(Alignment.Center)
            )

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurdoColors.CardSurface)
                    .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(10.dp))
                    .springClickable(pressedScale = 0.92f, onClick = onOpenSettings),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SurdoIcons.Settings,
                    contentDescription = strings.pianoSettings,
                    tint = SurdoColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // 3 equal-width spring-interactive keyboard size cards
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            KeyboardSizeCard(
                title = strings.keys25,
                subtitle = strings.octaves2,
                octaves = 2,
                silhouetteWidthFraction = 0.42f,
                selected = selectedSize == KeyboardSize.KEYS_25,
                onClick = { onSelectSize(KeyboardSize.KEYS_25) },
                modifier = Modifier.weight(1f).fillMaxHeight(0.88f)
            )
            KeyboardSizeCard(
                title = strings.keys49,
                subtitle = strings.octaves4,
                octaves = 4,
                silhouetteWidthFraction = 0.72f,
                selected = selectedSize == KeyboardSize.KEYS_49,
                onClick = { onSelectSize(KeyboardSize.KEYS_49) },
                modifier = Modifier.weight(1f).fillMaxHeight(0.88f)
            )
            KeyboardSizeCard(
                title = strings.keys61,
                subtitle = strings.octaves5,
                octaves = 5,
                silhouetteWidthFraction = 0.88f,
                selected = selectedSize == KeyboardSize.KEYS_61,
                onClick = { onSelectSize(KeyboardSize.KEYS_61) },
                modifier = Modifier.weight(1f).fillMaxHeight(0.88f)
            )
        }

        // Bottom solid white Apple-minimalist CTA button with spring bounce
        Box(
            modifier = Modifier
                .width(260.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SurdoColors.PureWhite)
                .springClickable(pressedScale = 0.96f, onClick = onStartPlaying),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = strings.startPlaying,
                color = SurdoColors.PureBlack,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp
            )
        }
    }
}

@Composable
private fun KeyboardSizeCard(
    title: String,
    subtitle: String,
    octaves: Int,
    silhouetteWidthFraction: Float,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val surfaceColor by animateColorAsState(
        targetValue = if (selected) SurdoColors.CardSelectedSurface else SurdoColors.CardSurface,
        animationSpec = tween(180),
        label = "sizeCardBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) SurdoColors.SelectedCardBorder else Color.Transparent,
        animationSpec = tween(180),
        label = "sizeCardBorder"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(surfaceColor)
            .border(
                width = if (selected) 1.5.dp else 0.75.dp,
                color = if (selected) borderColor else SurdoColors.SubtleBorder.copy(alpha = 0.5f),
                shape = RoundedCornerShape(20.dp)
            )
            .springClickable(pressedScale = 0.965f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
            contentAlignment = Alignment.Center
        ) {
            KeyboardSilhouetteCanvas(
                octaves = octaves,
                selected = selected,
                modifier = Modifier
                    .fillMaxWidth(silhouetteWidthFraction)
                    .height(34.dp)
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = title,
            color = SurdoColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = subtitle,
            color = SurdoColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Normal
        )
    }
}
