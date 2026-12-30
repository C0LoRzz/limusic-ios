package com.simohypers.limusic

import com.simohypers.limusic.common.LOCAL_SONG
import com.simohypers.limusic.common.isImportedFilename
import com.simohypers.limusic.domain.data.model.browse.album.Track
import com.simohypers.limusic.domain.data.model.searchResult.songs.Album
import com.simohypers.limusic.domain.data.model.searchResult.songs.Artist
import com.simohypers.limusic.domain.data.model.searchResult.songs.Thumbnail
import kotlinx.coroutines.channels.Channel

/** Owned by a single Compose controller. Native chrome never builds a second player or back stack. */
interface ShellObserver {
    fun render(keys: List<String>, titles: List<String>, selected: String, visible: Boolean,
               dark: Boolean, accent: Int, compact: Boolean)
    fun openFiles()
}

class ImportedAudio(
    val filename: String,
    val title: String,
    val artist: String,
    val album: String,
    val seconds: Int,
    val cover: String,
) {
    internal fun asTrack() = Track(
        videoId = LOCAL_SONG + filename,
        title = title,
        artists = listOf(Artist(null, artist)),
        album = album.takeIf { it.isNotBlank() }?.let { Album("", it) },
        durationSeconds = seconds,
        duration = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}",
        thumbnails = listOf(Thumbnail(512, cover, 512)),
        isAvailable = true, isExplicit = false, likeStatus = "INDIFFERENT",
        videoType = "", category = null, feedbackTokens = null, resultType = null,
    )
}

class ShellNavigation(internal val observer: ShellObserver) {
    internal sealed interface Action {
        data class Tab(val key: String) : Action
        data class Files(val songs: List<ImportedAudio>, val index: Int) : Action
        data class Shortcut(val command: String) : Action
    }

    internal val actions = Channel<Action>(Channel.BUFFERED)

    fun select(key: String) { actions.trySend(Action.Tab(key)) }

    fun shortcut(command: String) { actions.trySend(Action.Shortcut(command)) }

    fun play(songs: List<ImportedAudio>, index: Int): Boolean {
        if (index !in songs.indices || songs.any { !isImportedFilename(it.filename) }) return false
        return actions.trySend(Action.Files(songs.toList(), index)).isSuccess
    }
}
