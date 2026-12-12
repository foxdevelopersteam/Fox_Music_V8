package com.foxden.foxmusic

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

data class Track(
    val id: String,
    val file: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val order: Int,
)

data class Playlist(val id: String, val name: String, val trackIds: List<String>)

enum class SortMode(val label: String) {
    TRACK_ORDER("Track Order"),
    A_Z("A–Z"),
    DURATION("Duration"),
}

object TrackRepository {
    fun load(context: Context): List<Track> {
        val parsed = runCatching {
            val text = context.assets.open("tracks.json").bufferedReader().use { it.readText() }
            parse(text)
        }.getOrNull()
        if (!parsed.isNullOrEmpty()) return parsed
        return fromAssetFolder(context)
    }

    private fun parse(text: String): List<Track> {
        val arr = JSONObject(text).getJSONArray("tracks")
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val file = o.getString("file")
            val id = o.optString("id").ifBlank { file.substringBeforeLast('.') }
            Track(
                id = id,
                file = file,
                title = o.optString("title").ifBlank { id },
                artist = o.optString("artist").ifBlank { "Fox Music" },
                album = o.optString("album"),
                durationMs = o.optLong("durationMs", 0L),
                order = o.optInt("order", i + 1),
            )
        }
    }

    // Used only if tracks.json is missing: list whatever is in assets/music
    private fun fromAssetFolder(context: Context): List<Track> {
        val names = context.assets.list("music").orEmpty()
            .filter { it.endsWith(".m4a", ignoreCase = true) }
            .sorted()
        return names.mapIndexed { i, name ->
            val id = name.substringBeforeLast('.')
            Track(id, name, id.replace('_', ' '), "Fox Music", "", 0L, i + 1)
        }
    }
}

private val Context.foxDataStore: DataStore<Preferences> by preferencesDataStore(name = "fox_music")

class UserStore(private val context: Context) {
    private val favKey = stringSetPreferencesKey("favorites")
    private val playlistKey = stringPreferencesKey("playlists")

    val favorites: Flow<Set<String>> = context.foxDataStore.data.map { it[favKey] ?: emptySet() }

    val playlists: Flow<List<Playlist>> = context.foxDataStore.data.map { prefs ->
        runCatching {
            val arr = JSONArray(prefs[playlistKey] ?: "[]")
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val ids = o.getJSONArray("tracks")
                Playlist(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    trackIds = List(ids.length()) { j -> ids.getString(j) },
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun toggleFavorite(id: String) {
        context.foxDataStore.edit { prefs ->
            val cur = prefs[favKey] ?: emptySet()
            prefs[favKey] = if (id in cur) cur - id else cur + id
        }
    }

    suspend fun savePlaylists(list: List<Playlist>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("tracks", JSONArray(p.trackIds))
            )
        }
        context.foxDataStore.edit { it[playlistKey] = arr.toString() }
    }
}
