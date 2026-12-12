package com.foxden.foxmusic

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoxMusicApp(vm: MainViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showPlayer by rememberSaveable { mutableStateOf(false) }
    var openPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    val favorites by vm.favorites.collectAsState()
    val playlists by vm.playlists.collectAsState()

    BackHandler(enabled = showPlayer) { showPlayer = false }
    BackHandler(enabled = !showPlayer && tab == 2 && openPlaylistId != null) { openPlaylistId = null }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Obsidian,
            topBar = {
                TopAppBar(
                    title = { Text("Fox 🦊 Music 🎵", fontWeight = FontWeight.ExtraBold, color = FoxOrange) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Obsidian),
                )
            },
            bottomBar = {
                Column {
                    MiniPlayer(vm, onExpand = { showPlayer = true })
                    NavigationBar(containerColor = Elevated) {
                        val colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.Black,
                            selectedTextColor = FoxOrange,
                            indicatorColor = FoxOrange,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted,
                        )
                        NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Filled.MusicNote, null) }, label = { Text("Library") }, colors = colors)
                        NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Filled.Favorite, null) }, label = { Text("Favorites") }, colors = colors)
                        NavigationBarItem(tab == 2, { tab = 2 }, { Icon(Icons.Filled.LibraryMusic, null) }, label = { Text("Playlists") }, colors = colors)
                        NavigationBarItem(tab == 3, { tab = 3 }, { Text("🧡", fontSize = 20.sp) }, label = { Text("Donate") }, colors = colors)
                    }
                }
            },
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
                when (tab) {
                    0 -> LibraryScreen(vm, vm.tracks, favorites, playlists, "No tracks found in the app.")
                    1 -> LibraryScreen(
                        vm, vm.tracks.filter { it.id in favorites }, favorites, playlists,
                        "Tap the heart on a track to add it here.",
                    )
                    2 -> PlaylistsScreen(vm, playlists, favorites, openPlaylistId) { openPlaylistId = it }
                    else -> DonateScreen()
                }
            }
        }

        AnimatedVisibility(
            visible = showPlayer,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
        ) {
            NowPlayingScreen(vm, onCollapse = { showPlayer = false })
        }
    }
}

@Composable
fun NamePlaylistDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Elevated,
        title = { Text("New playlist") },
        text = {
            OutlinedTextField(
                value = name, onValueChange = { name = it }, singleLine = true,
                placeholder = { Text("Playlist name") },
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = FoxOrange, cursorColor = FoxOrange),
            )
        },
        confirmButton = {
            TextButton({ onCreate(name); onDismiss() }) { Text("Create", color = FoxOrange) }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = TextMuted) } },
    )
}

@Composable
fun LibraryScreen(
    vm: MainViewModel,
    source: List<Track>,
    favorites: Set<String>,
    playlists: List<Playlist>,
    emptyText: String,
) {
    val list = vm.visibleTracks(source)
    var pendingTrackId by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = vm.query,
            onValueChange = { vm.query = it },
            singleLine = true,
            placeholder = { Text("Search title or artist") },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = TextMuted) },
            trailingIcon = {
                if (vm.query.isNotEmpty()) {
                    IconButton({ vm.query = "" }) { Icon(Icons.Filled.Close, "Clear", tint = TextMuted) }
                }
            },
            shape = RoundedCornerShape(28.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = FoxOrange,
                unfocusedBorderColor = Color(0xFF333333),
                cursorColor = FoxOrange,
                focusedContainerColor = Elevated,
                unfocusedContainerColor = Elevated,
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SortMode.entries.forEach { mode ->
                FilterChip(
                    selected = vm.sortMode == mode,
                    onClick = { vm.sortMode = mode },
                    label = { Text(mode.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = FoxOrange,
                        selectedLabelColor = Color.Black,
                        containerColor = Elevated,
                        labelColor = TextMuted,
                    ),
                )
            }
        }
        Text(
            "${list.size} tracks",
            color = TextMuted, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (vm.query.isNotBlank()) "No matches for “${vm.query}”" else emptyText,
                    color = TextMuted, textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
                items(list, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = vm.currentId == track.id,
                        isPlaying = vm.isPlaying,
                        isFav = track.id in favorites,
                        playlists = playlists,
                        onClick = {
                            if (vm.currentId == track.id) vm.togglePlay() else vm.playFrom(list, track)
                        },
                        onFav = { vm.toggleFavorite(track.id) },
                        onAddToPlaylist = { vm.addToPlaylist(it, track.id) },
                        onNewPlaylist = { pendingTrackId = track.id },
                    )
                }
            }
        }
    }

    if (pendingTrackId != null) {
        NamePlaylistDialog(
            onDismiss = { pendingTrackId = null },
            onCreate = { vm.createPlaylist(it, pendingTrackId) },
        )
    }
}

@Composable
fun PlaylistsScreen(
    vm: MainViewModel,
    playlists: List<Playlist>,
    favorites: Set<String>,
    openId: String?,
    onOpen: (String?) -> Unit,
) {
    var showCreate by remember { mutableStateOf(false) }
    val open = playlists.firstOrNull { it.id == openId }

    if (open == null) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Button(
                onClick = { showCreate = true },
                colors = ButtonDefaults.buttonColors(containerColor = FoxOrange, contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Add, null)
                Text("  New playlist", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            if (playlists.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No playlists yet.\nCreate one, then add songs from the ⋮ menu.", color = TextMuted, textAlign = TextAlign.Center)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(playlists, key = { it.id }) { p ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Elevated),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().clickable { onOpen(p.id) },
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(p.name, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                Text("${p.trackIds.size} tracks", color = TextMuted, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
        if (showCreate) {
            NamePlaylistDialog(onDismiss = { showCreate = false }, onCreate = { vm.createPlaylist(it) })
        }
    } else {
        val list = open.trackIds.mapNotNull { vm.trackFor(it) }
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(open.name, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text("${list.size} tracks", color = TextMuted, fontSize = 13.sp)
                }
                IconButton(
                    onClick = { list.firstOrNull()?.let { vm.playFrom(list, it) } },
                    enabled = list.isNotEmpty(),
                ) { Icon(Icons.Filled.PlayArrow, "Play all", tint = FoxOrange) }
                IconButton({ vm.deletePlaylist(open.id); onOpen(null) }) {
                    Icon(Icons.Filled.Delete, "Delete playlist", tint = TextMuted)
                }
            }
            if (list.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text("Empty playlist. Add songs from the ⋮ menu in the Library.", color = TextMuted, textAlign = TextAlign.Center)
                }
            } else {
                LazyColumn {
                    items(list, key = { it.id }) { track ->
                        TrackRow(
                            track = track,
                            isCurrent = vm.currentId == track.id,
                            isPlaying = vm.isPlaying,
                            isFav = track.id in favorites,
                            playlists = emptyList(),
                            onClick = {
                                if (vm.currentId == track.id) vm.togglePlay() else vm.playFrom(list, track)
                            },
                            onFav = { vm.toggleFavorite(track.id) },
                            onAddToPlaylist = {},
                            onNewPlaylist = {},
                            onRemove = { vm.removeFromPlaylist(open.id, track.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DonateScreen() {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painterResource(R.drawable.fox_banner), "Fox Music banner",
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)),
            contentScale = ContentScale.FillWidth,
        )
        Spacer(Modifier.height(20.dp))
        Text("Donate Us With 🧡", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = FoxOrange)
        Spacer(Modifier.height(8.dp))
        Text(
            "Fox Music is free and made with love by Fox Den Startups. If it brightens your day, a small donation keeps the beats going.",
            color = TextMuted, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = Elevated),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth(),
        ) {
            Image(
                painterResource(R.drawable.donate_qr), "UPI QR code",
                Modifier.fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.FillWidth,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text("Scan to pay with any UPI app", color = MaterialThemeText, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(4.dp))
        Text("Thank you for supporting Fox Music! 🦊🎵", color = TextMuted, fontSize = 13.sp)
        Spacer(Modifier.height(24.dp))
    }
}

private val MaterialThemeText = Color(0xFFF0F0F0)
