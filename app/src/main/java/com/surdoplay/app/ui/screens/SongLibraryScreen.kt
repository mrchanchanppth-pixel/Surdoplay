package com.surdoplay.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surdoplay.app.data.model.AppTab
import com.surdoplay.app.data.model.SongItem
import com.surdoplay.app.ui.components.SegmentedNavBar
import com.surdoplay.app.ui.components.SurdoIcons
import com.surdoplay.app.ui.components.springClickable
import com.surdoplay.app.ui.theme.LocalSurdoStrings
import com.surdoplay.app.ui.theme.SurdoColors

private enum class LibraryFilter {
    ALL,
    UPLOADED,
    FAVORITES
}

/**
 * Screen 07: Song Library Screen matching 07_song_library.jpg
 * Supports direct SAF audio/video Upload & Scan, instant replay of saved uploaded songs under
 * Library -> Uploaded, and deleting user-uploaded songs cleanly.
 */
@Composable
fun SongLibraryScreen(
    songs: List<SongItem>,
    favoriteSongIds: Set<String>,
    onSelectTab: (AppTab) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onPlaySong: (SongItem) -> Unit,
    onUploadMediaUri: (Uri) -> Unit,
    onDeleteUploadedSong: (String) -> Unit
) {
    val strings = LocalSurdoStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(LibraryFilter.ALL) }
    var songPendingDelete by remember { mutableStateOf<SongItem?>(null) }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onUploadMediaUri(uri)
        }
    }

    val filteredSongs = remember(songs, favoriteSongIds, searchQuery, activeFilter) {
        songs.filter { song ->
            val matchesFilter = when (activeFilter) {
                LibraryFilter.ALL -> !song.isUploaded
                LibraryFilter.UPLOADED -> song.isUploaded
                LibraryFilter.FAVORITES -> song.id in favoriteSongIds
            }
            val q = searchQuery.trim()
            val matchesSearch = q.isEmpty() ||
                song.title.contains(q, ignoreCase = true) ||
                song.artist.contains(q, ignoreCase = true) ||
                song.detectedKey.contains(q, ignoreCase = true) ||
                song.chords.any { it.contains(q, ignoreCase = true) }
            matchesFilter && matchesSearch
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SurdoColors.OledBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 12.dp)
        ) {
            // Top row: Segmented Pill Navigation + Search bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SegmentedNavBar(
                    activeTab = AppTab.LIBRARY,
                    onSelectTab = onSelectTab,
                    highContrastActivePill = false
                )

                Spacer(modifier = Modifier.width(16.dp))

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurdoColors.CardSurface)
                        .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = SurdoIcons.Search,
                        contentDescription = null,
                        tint = SurdoColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = strings.searchPlaceholder,
                                color = SurdoColors.TextSecondary,
                                fontSize = 13.sp
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = SurdoColors.TextPrimary,
                                fontSize = 13.sp
                            ),
                            cursorBrush = SolidColor(SurdoColors.AppleBlue),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = SurdoColors.HairlineDivider, thickness = 0.6.dp)
            Spacer(modifier = Modifier.height(10.dp))

            // Filter Chips + Direct Upload & Scan SAF Picker button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LibraryFilter.entries.forEach { filter ->
                        val selected = filter == activeFilter
                        val filterLabel = when (filter) {
                            LibraryFilter.ALL -> strings.filterAll
                            LibraryFilter.UPLOADED -> strings.filterUploaded
                            LibraryFilter.FAVORITES -> strings.filterFavorites
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) SurdoColors.PureWhite else SurdoColors.CardSurface)
                                .springClickable(pressedScale = 0.94f) { activeFilter = filter }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = filterLabel,
                                color = if (selected) SurdoColors.PureBlack else SurdoColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    }
                }

                // Direct Upload & Scan button launching Android SAF audio/video picker
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SurdoColors.CardSurface)
                        .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(50))
                        .springClickable(pressedScale = 0.94f) {
                            mediaPicker.launch(SUPPORTED_MEDIA_MIME_TYPES)
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = SurdoIcons.Upload,
                        contentDescription = null,
                        tint = SurdoColors.PureWhite,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = strings.uploadAndScan,
                        color = SurdoColors.PureWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Scrollable Song List Cards
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredSongs, key = { it.id }) { song ->
                    SongRowCard(
                        song = song,
                        isFavorite = song.id in favoriteSongIds,
                        canDelete = song.isUploaded && !song.localAudioPath.isNullOrBlank(),
                        onToggleFavorite = { onToggleFavorite(song.id) },
                        onDelete = { songPendingDelete = song },
                        onPlay = { onPlaySong(song) }
                    )
                }
            }
        }

        // Apple-style OLED Delete Confirmation Dialog for Uploaded Songs
        val pending = songPendingDelete
        if (pending != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.75f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(340.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(SurdoColors.CardSurface)
                        .border(0.75.dp, SurdoColors.SubtleBorder, RoundedCornerShape(20.dp))
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.deleteSongTitle,
                        color = SurdoColors.PureWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "\"${pending.title}\" — ${strings.deleteSongBody}",
                        color = SurdoColors.TextSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(50))
                                .background(SurdoColors.ElevatedSurface)
                                .springClickable(pressedScale = 0.95f) {
                                    songPendingDelete = null
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(strings.cancel, color = SurdoColors.PureWhite, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(50))
                                .background(SurdoColors.AppleRed)
                                .springClickable(pressedScale = 0.95f) {
                                    songPendingDelete = null
                                    onDeleteUploadedSong(pending.id)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(strings.delete, color = SurdoColors.PureWhite, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SongRowCard(
    song: SongItem,
    isFavorite: Boolean,
    canDelete: Boolean,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
    onPlay: () -> Unit
) {
    val playLabel = LocalSurdoStrings.current.play
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurdoColors.CardSurface)
            .border(0.5.dp, SurdoColors.SubtleBorder.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SongArtworkThumbnail(
            style = song.artworkStyle,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = SurdoColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                text = song.artist,
                color = SurdoColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1
            )
        }

        // Chord progression summary pill
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(SurdoColors.ElevatedSurface)
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(
                text = song.chords.take(4).joinToString(" · "),
                color = Color(0xFFD1D1D6),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = "${song.bpm} BPM",
            color = SurdoColors.TextSecondary,
            fontSize = 12.sp,
            modifier = Modifier.width(56.dp)
        )

        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(50))
                .springClickable(pressedScale = 0.90f, onClick = onToggleFavorite),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isFavorite) SurdoIcons.Favorite else SurdoIcons.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (isFavorite) SurdoColors.PureWhite else SurdoColors.TextTertiary,
                modifier = Modifier.size(16.dp)
            )
        }

        if (canDelete) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(50))
                    .springClickable(pressedScale = 0.90f, onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SurdoIcons.Delete,
                    contentDescription = "Delete Uploaded Song",
                    tint = SurdoColors.AppleRed.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(SurdoColors.PureWhite)
                .springClickable(pressedScale = 0.93f, onClick = onPlay)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = SurdoIcons.Play,
                contentDescription = null,
                tint = SurdoColors.PureBlack,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = playLabel,
                color = SurdoColors.PureBlack,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SongArtworkThumbnail(style: String, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (style) {
            "MOONLIGHT" -> {
                drawRect(brush = Brush.verticalGradient(listOf(Color(0xFF1F2B38), Color(0xFF0E141B))))
                drawCircle(color = Color(0xFFE5E5EA), radius = w * 0.12f, center = Offset(w * 0.72f, h * 0.28f))
                drawRect(color = Color(0xFFE5E5EA), topLeft = Offset(0f, h * 0.62f), size = Size(w, h * 0.38f))
                for (i in 0..4) {
                    drawRect(
                        color = Color(0xFF1C1C1E),
                        topLeft = Offset(w * (0.12f + i * 0.19f), h * 0.62f),
                        size = Size(w * 0.09f, h * 0.22f)
                    )
                }
            }
            "RIVER" -> {
                drawRect(brush = Brush.verticalGradient(listOf(Color(0xFF3E4C59), Color(0xFF1F2933))))
                for (i in 1..3) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.22f),
                        radius = w * (0.14f * i),
                        center = Offset(w * 0.5f, h * 0.35f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                    )
                }
                drawRect(color = Color(0xFFE5E5EA), topLeft = Offset(0f, h * 0.72f), size = Size(w, h * 0.28f))
            }
            "GEOMETRIC" -> {
                drawRect(color = Color(0xFFD8D6D1))
                drawRect(color = Color(0xFF2C2C2E), topLeft = Offset(w * 0.18f, h * 0.18f), size = Size(w * 0.64f, h * 0.64f))
                drawCircle(color = Color(0xFF8E8E93), radius = w * 0.24f, center = Offset(w * 0.5f, h * 0.5f))
                drawRect(color = Color(0xFF141416), topLeft = Offset(w * 0.38f, h * 0.38f), size = Size(w * 0.24f, h * 0.24f))
            }
            "HAMMERS" -> {
                drawRect(color = Color(0xFF161618))
                for (i in 0..3) {
                    drawLine(
                        color = Color(0xFF8E8E93),
                        start = Offset(w * (0.2f + i * 0.18f), 0f),
                        end = Offset(w * (0.3f + i * 0.18f), h * 0.65f),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
                drawRect(color = Color(0xFFD1D1D6), topLeft = Offset(w * 0.25f, h * 0.62f), size = Size(w * 0.55f, h * 0.22f))
            }
            else -> {
                drawRect(color = Color(0xFF222226))
                val heights = listOf(0.25f, 0.55f, 0.78f, 0.42f, 0.68f, 0.35f)
                heights.forEachIndexed { idx, frac ->
                    val bx = w * (0.16f + idx * 0.13f)
                    val bh = h * frac
                    drawRect(
                        color = if (idx < 3) SurdoColors.AppleBlue else Color(0xFF8E8E93),
                        topLeft = Offset(bx, (h - bh) / 2f),
                        size = Size(w * 0.07f, bh)
                    )
                }
            }
        }
    }
}
