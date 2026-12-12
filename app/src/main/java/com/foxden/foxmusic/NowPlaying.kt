package com.foxden.foxmusic

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player

@Composable
fun NowPlayingScreen(vm: MainViewModel, onCollapse: () -> Unit) {
    val track = vm.currentTrack
    val favorites by vm.favorites.collectAsState()
    var drag by remember { mutableStateOf<Float?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Obsidian)
            .background(Brush.verticalGradient(listOf(Color(0xFF2E1300), Obsidian)))
            .pointerInput(Unit) { detectTapGestures { } } // swallow taps behind the overlay
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onCollapse) { Icon(Icons.Filled.KeyboardArrowDown, "Collapse", Modifier.size(32.dp)) }
            Text("NOW PLAYING", color = TextMuted, fontSize = 12.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            val isFav = track != null && track.id in favorites
            IconButton({ track?.let { vm.toggleFavorite(it.id) } }) {
                Icon(
                    if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    "Favorite", tint = if (isFav) FoxOrange else TextMuted,
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Image(
            painterResource(R.drawable.fox_cover), "Fox Music cover",
            Modifier
                .fillMaxWidth(0.82f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(28.dp))
                .border(BorderStroke(2.dp, FoxOrange.copy(alpha = 0.7f)), RoundedCornerShape(28.dp)),
            contentScale = ContentScale.Crop,
        )

        Spacer(Modifier.height(20.dp))
        EqualizerBars(vm.isPlaying, Modifier.fillMaxWidth().height(48.dp), barCount = 28)

        Spacer(Modifier.height(16.dp))
        Text(
            track?.title ?: "Nothing playing",
            fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Text(track?.artist ?: "", color = TextMuted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)

        Spacer(Modifier.height(12.dp))
        val dur = vm.durationMs.coerceAtLeast(1L)
        val frac = drag ?: (vm.positionMs.toFloat() / dur).coerceIn(0f, 1f)
        Slider(
            value = frac,
            onValueChange = { drag = it },
            onValueChangeFinished = {
                drag?.let { vm.seekTo((it * dur).toLong()) }
                drag = null
            },
            colors = SliderDefaults.colors(
                thumbColor = FoxOrange,
                activeTrackColor = FoxOrange,
                inactiveTrackColor = Color(0xFF3A3A3A),
            ),
        )
        val elapsed = (frac * dur).toLong()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(elapsed), color = TextMuted, fontSize = 12.sp)
            Text("-" + formatTime(dur - elapsed), color = TextMuted, fontSize = 12.sp)
        }

        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(vm::toggleShuffle) {
                Icon(Icons.Filled.Shuffle, "Shuffle", tint = if (vm.shuffleOn) FoxOrange else TextMuted)
            }
            IconButton(vm::previous) { Icon(Icons.Filled.SkipPrevious, "Previous", Modifier.size(40.dp)) }
            FilledIconButton(
                onClick = vm::togglePlay,
                modifier = Modifier.size(72.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = FoxOrange, contentColor = Color.Black),
            ) {
                Icon(
                    if (vm.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    "Play/Pause", Modifier.size(40.dp),
                )
            }
            IconButton(vm::next) { Icon(Icons.Filled.SkipNext, "Next", Modifier.size(40.dp)) }
            IconButton(vm::cycleRepeat) {
                val on = vm.repeatMode != Player.REPEAT_MODE_OFF
                Icon(
                    if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                    when (vm.repeatMode) {
                        Player.REPEAT_MODE_ONE -> "Repeat one"
                        Player.REPEAT_MODE_ALL -> "Repeat all"
                        else -> "Repeat off"
                    },
                    tint = if (on) FoxOrange else TextMuted,
                )
            }
        }
        Text(
            when (vm.repeatMode) {
                Player.REPEAT_MODE_ONE -> "Repeat: One"
                Player.REPEAT_MODE_ALL -> "Repeat: All"
                else -> "Repeat: Off"
            } + if (vm.shuffleOn) "  •  Shuffle on" else "",
            color = TextMuted, fontSize = 12.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
        )
    }
}
