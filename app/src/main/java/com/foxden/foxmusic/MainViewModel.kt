package com.foxden.foxmusic

import android.app.Application
import android.content.ComponentName
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

fun Track.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(id)
    .setUri("asset:///music/$file")
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album.ifBlank { "Fox Music" })
            .build()
    )
    .build()

class MainViewModel(app: Application) : AndroidViewModel(app) {

    val tracks: List<Track> = TrackRepository.load(app)
    private val trackById = tracks.associateBy { it.id }
    private val store = UserStore(app)

    val favorites: StateFlow<Set<String>> =
        store.favorites.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    val playlists: StateFlow<List<Playlist>> =
        store.playlists.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Library UI state
    var query by mutableStateOf("")
    var sortMode by mutableStateOf(SortMode.TRACK_ORDER)

    // Playback UI state
    var currentId by mutableStateOf<String?>(null); private set
    var isPlaying by mutableStateOf(false); private set
    var positionMs by mutableLongStateOf(0L); private set
    var durationMs by mutableLongStateOf(0L); private set
    var shuffleOn by mutableStateOf(false); private set
    var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_OFF); private set

    val currentTrack: Track? get() = currentId?.let { trackById[it] }
    fun trackFor(id: String): Track? = trackById[id]

    private var controller: MediaController? = null
    private var queueIds: List<String> = emptyList()
    private var pendingAction: (() -> Unit)? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = syncState(player)
    }

    init {
        val ctx = getApplication<Application>()
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val future = MediaController.Builder(ctx, token).buildAsync()
        future.addListener({
            runCatching { future.get() }.getOrNull()?.let { c ->
                controller = c
                queueIds = List(c.mediaItemCount) { c.getMediaItemAt(it).mediaId }
                c.addListener(listener)
                syncState(c)
                pendingAction?.invoke()
                pendingAction = null
            }
        }, ContextCompat.getMainExecutor(ctx))

        viewModelScope.launch {
            while (isActive) {
                controller?.let { if (it.isPlaying) positionMs = it.currentPosition.coerceAtLeast(0L) }
                delay(250)
            }
        }
    }

    private fun syncState(c: Player) {
        currentId = c.currentMediaItem?.mediaId
        isPlaying = c.isPlaying
        shuffleOn = c.shuffleModeEnabled
        repeatMode = c.repeatMode
        positionMs = c.currentPosition.coerceAtLeast(0L)
        val d = c.duration
        durationMs = if (d != C.TIME_UNSET && d > 0) d else (currentTrack?.durationMs ?: 0L)
    }

    // ---- Library helpers ----
    fun visibleTracks(source: List<Track>): List<Track> {
        val q = query.trim()
        val filtered = if (q.isEmpty()) source else source.filter {
            it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true)
        }
        return when (sortMode) {
            SortMode.TRACK_ORDER -> filtered.sortedBy { it.order }
            SortMode.A_Z -> filtered.sortedBy { it.title.lowercase() }
            SortMode.DURATION -> filtered.sortedBy { it.durationMs }
        }
    }

    // ---- Playback controls ----
    fun playFrom(list: List<Track>, track: Track) {
        val action = {
            controller?.let { c ->
                val ids = list.map { it.id }
                val index = ids.indexOf(track.id).coerceAtLeast(0)
                if (ids != queueIds) {
                    c.setMediaItems(list.map { it.toMediaItem() }, index, 0L)
                    queueIds = ids
                    c.prepare()
                } else {
                    c.seekTo(index, 0L)
                }
                c.play()
            }
            Unit
        }
        if (controller == null) pendingAction = action else action()
    }

    fun togglePlay() {
        controller?.let { if (it.isPlaying) it.pause() else it.play() }
    }

    fun next() { controller?.seekToNext() }
    fun previous() { controller?.seekToPrevious() }

    fun seekTo(ms: Long) {
        controller?.seekTo(ms)
        positionMs = ms
    }

    fun toggleShuffle() { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }

    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    // ---- Favorites & playlists ----
    fun toggleFavorite(id: String) { viewModelScope.launch { store.toggleFavorite(id) } }

    fun createPlaylist(name: String, firstTrackId: String? = null) {
        val clean = name.trim().ifEmpty { "My Playlist" }
        val p = Playlist(UUID.randomUUID().toString(), clean, listOfNotNull(firstTrackId))
        viewModelScope.launch { store.savePlaylists(playlists.value + p) }
    }

    fun addToPlaylist(playlistId: String, trackId: String) {
        val updated = playlists.value.map {
            if (it.id == playlistId && trackId !in it.trackIds) it.copy(trackIds = it.trackIds + trackId) else it
        }
        viewModelScope.launch { store.savePlaylists(updated) }
    }

    fun removeFromPlaylist(playlistId: String, trackId: String) {
        val updated = playlists.value.map {
            if (it.id == playlistId) it.copy(trackIds = it.trackIds - trackId) else it
        }
        viewModelScope.launch { store.savePlaylists(updated) }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch { store.savePlaylists(playlists.value.filterNot { it.id == playlistId }) }
    }

    override fun onCleared() {
        controller?.removeListener(listener)
        controller?.release()
        controller = null
        super.onCleared()
    }
}
