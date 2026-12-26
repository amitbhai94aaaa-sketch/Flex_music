package com.lastwave.app.ui.feed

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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lastwave.app.data.local.FLEX_THEME_OFF
import com.lastwave.app.data.music.YouTubeMusicTrack
import com.lastwave.app.ui.common.ArtworkImage
import com.lastwave.app.ui.theme.FlexGlassConfig
import com.lastwave.app.ui.theme.LocalIsDarkTheme

private const val MADE_FOR_YOU_COUNT = 8

/** Card colors from the app theme, so home matches Stats and Library. */
@Composable
private fun flexHomeColors(): Triple<Color, Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return Triple(scheme.surfaceContainerHigh, scheme.surfaceContainer, scheme.surfaceContainerLow)
}

@Composable
internal fun flexHomeBackground(): Brush {
    val page = MaterialTheme.colorScheme.background
    return Brush.linearGradient(listOf(page, page))
}

@Composable
private fun Modifier.flexCard(radius: Int): Modifier {
    val (pink, lavender, blue) = flexHomeColors()
    val shape = RoundedCornerShape(radius.dp)
    val rim = if (com.lastwave.app.ui.theme.LocalLiquidGlass.current) {
        Color.White.copy(alpha = if (LocalIsDarkTheme.current) 0.18f else 0.85f)
    } else {
        Color.Transparent
    }
    return this
        .shadow(4.dp, shape, ambientColor = Color(0x55404070), spotColor = Color(0x55404070))
        .background(Brush.linearGradient(listOf(pink, lavender, blue)), shape)
        .border(1.5.dp, rim, shape)
        .clip(shape)
}

/** Home screen: "Made For You" shelf followed by the "Song mixes" list. */
internal fun LazyListScope.flexHomeItems(
    tracks: List<YouTubeMusicTrack>,
    onPlay: (List<YouTubeMusicTrack>, Int, String) -> Unit,
    onMenu: (YouTubeMusicTrack) -> Unit,
) {
    val madeForYou = tracks.take(MADE_FOR_YOU_COUNT)
    val mixes = tracks.drop(MADE_FOR_YOU_COUNT).ifEmpty { tracks }

    item(key = "flex_made_for_you") {
        Column(
            Modifier
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .fillMaxWidth()
                .flexCard(32)
                .padding(vertical = 16.dp),
        ) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text("Made For You", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text("Handpicked tracks matched to your taste", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(14.dp))
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(madeForYou, key = { i, t -> "${i}_${t.videoId}" }) { index, track ->
                    Box(
                        Modifier
                            .size(132.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPlay(madeForYou, index, "Made For You") },
                    ) {
                        ArtworkImage(
                            name = track.title,
                            artist = track.artist,
                            embeddedUrl = track.artworkUrl,
                            fallbackIcon = Icons.Rounded.MusicNote,
                            modifier = Modifier.fillMaxSize(),
                            decodeSizePx = 400,
                        )
                        Text(
                            track.title,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                                .padding(8.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    item(key = "flex_song_mixes_header") {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Song mixes", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Box(
                Modifier
                    .flexCard(16)
                    .clickable { onPlay(mixes, 0, "Song mixes") }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text("Play all", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }

    mixes.forEachIndexed { index, track ->
        item(key = "flex_mix_${index}_${track.videoId}", contentType = "flex_mix") {
            Row(
                Modifier
                    .padding(horizontal = 12.dp, vertical = 3.dp)
                    .fillMaxWidth()
                    .flexCard(22)
                    .clickable { onPlay(mixes, index, "Song mixes") }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtworkImage(
                    name = track.title,
                    artist = track.artist,
                    embeddedUrl = track.artworkUrl,
                    fallbackIcon = Icons.Rounded.MusicNote,
                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)),
                    decodeSizePx = 160,
                )
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(track.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { onMenu(track) }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More options", tint = Color(0xFFEF8C9C))
                }
            }
        }
    }
}
