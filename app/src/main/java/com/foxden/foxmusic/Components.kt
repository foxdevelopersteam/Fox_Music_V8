package com.foxden.foxmusic

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun formatTime(ms: Long): String {
    val s = ms.coerceAtLeast(0L) / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

/** Animated equalizer / waveform bars. Bars dance while [active], otherwise rest low. */
@Composable
fun EqualizerBars(
    active: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 5,
) {
    val transition = rememberInfiniteTransition(label = "eq")
    val phases = List(barCount) { i ->
        transition.animateFloat(
            initialValue = 0.2f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 380 + (i * 97) % 520, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(i * 53),
            ),
            label = "bar$i",
        )
    }
    val gain by animateFloatAsState(if (active) 1f else 0.15f, label = "gain")
    val brush = Brush.verticalGradient(listOf(FoxAmber, FoxOrange))

    Canvas(modifier) {
        val n = barCount
        val barW = size.width / (n + (n - 1) * 0.6f)
        val gap = barW * 0.6f
        for (i in 0 until n) {
            val h = (size.height * (0.12f + 0.88f * phases[i].value) * gain).coerceAtLeast(barW)
            drawRoundRect(
                brush = brush,
                topLeft = Offset(i * (barW + gap), size.height - h),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2, barW / 2),
            )
        }
    }
}

@Composable
fun TrackRow(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFav: Boolean,
    playlists: List<Playlist>,
    onClick: () -> Unit,
    onFav: () -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onNewPlaylist: () -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Elevated),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painterResource(R.drawable.fox_thumb), null,
                Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            )
            if (isCurrent) {
                Box(
                    Modifier.fillMaxSize().background(Color(0xAA000000)),
                    contentAlignment = Alignment.Center,
                ) { EqualizerBars(isPlaying, Modifier.size(22.dp), barCount = 4) }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                color = if (isCurrent) FoxOrange else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val sub = if (track.durationMs > 0) "${track.artist} • ${formatTime(track.durationMs)}" else track.artist
            Text(sub, color = TextMuted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onFav) {
            Icon(
                if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (isFav) FoxOrange else TextMuted,
            )
        }
        Box {
            IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "More", tint = TextMuted) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("New playlist…") }, onClick = { menu = false; onNewPlaylist() })
                playlists.forEach { p ->
                    DropdownMenuItem(
                        text = { Text("Add to ${p.name}") },
                        onClick = { menu = false; onAddToPlaylist(p.id) },
                    )
                }
                if (onRemove != null) {
                    DropdownMenuItem(
                        text = { Text("Remove from playlist") },
                        onClick = { menu = false; onRemove() },
                    )
                }
            }
        }
    }
}

@Composable
fun MiniPlayer(vm: MainViewModel, onExpand: () -> Unit) {
    val t = vm.currentTrack ?: return
    val dur = vm.durationMs.coerceAtLeast(1L)
    val frac = (vm.positionMs.toFloat() / dur).coerceIn(0f, 1f)
    Column(
        Modifier
            .fillMaxWidth()
            .background(Elevated)
            .clickable(onClick = onExpand)
    ) {
        LinearProgressIndicator(
            progress = { frac },
            modifier = Modifier.fillMaxWidth().height(2.dp),
            color = FoxOrange,
            trackColor = Color(0xFF333333),
        )
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painterResource(R.drawable.fox_thumb), null,
                Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t.artist, color = TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(vm::togglePlay) {
                Icon(
                    if (vm.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    "Play/Pause", tint = FoxOrange, modifier = Modifier.size(32.dp),
                )
            }
            IconButton(vm::next) { Icon(Icons.Filled.SkipNext, "Next", tint = MaterialTheme.colorScheme.onSurface) }
        }
    }
}
