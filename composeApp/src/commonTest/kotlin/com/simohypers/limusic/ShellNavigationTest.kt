package com.simohypers.limusic

import com.simohypers.limusic.common.isImportedFilename
import com.simohypers.limusic.common.isLocalSong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShellNavigationTest {
    private val navigation = ShellNavigation(object : ShellObserver {
        override fun render(keys: List<String>, titles: List<String>, selected: String, visible: Boolean,
                            dark: Boolean, accent: Int, compact: Boolean) = error("No view attached")
        override fun openFiles() = error("No view attached")
    })
    private val filename = "CF086740-00AE-471B-AB01-72EC3435528B.m4a"
    private fun song(name: String) = ImportedAudio(name, "Track", "Artist", "Album", 185, "")

    @Test fun identifiersAreRelativeAndBounded() {
        assertTrue(isImportedFilename(filename))
        for (bad in listOf("", "../$filename", "/$filename", "file://$filename", "$filename/..",
                           "$filename?query", "$filename\n", "$filename.txt", "other.mp3")) {
            assertFalse(isImportedFilename(bad), bad)
        }
    }

    @Test fun invalidBatchesNeverReachPlayer() {
        assertFalse(navigation.play(emptyList(), 0))
        assertFalse(navigation.play(listOf(song(filename)), -1))
        assertFalse(navigation.play(listOf(song(filename)), 1))
        assertFalse(navigation.play(listOf(song(filename), song("../unsafe.mp3")), 0))
        assertTrue(navigation.actions.tryReceive().isFailure)
    }

    @Test fun tabsAndFilesUseOneOrderedQueue() {
        navigation.select("library")
        val tracks = mutableListOf(song(filename), song(filename.replace("m4a", "flac")))
        assertTrue(navigation.play(tracks, 1))
        tracks.clear()
        assertEquals(ShellNavigation.Action.Tab("library"), navigation.actions.tryReceive().getOrThrow())
        val action = navigation.actions.tryReceive().getOrThrow() as ShellNavigation.Action.Files
        assertEquals(1, action.index)
        val selected = action.songs[action.index].asTrack()
        assertTrue(selected.videoId.isLocalSong())
        assertEquals("LOCAL:" + filename.replace("m4a", "flac"), selected.videoId)
        assertEquals("3:05", selected.duration)
        assertEquals("Artist", selected.artists?.single()?.name)
        assertEquals("Album", selected.album?.name)
        assertEquals("", selected.thumbnails?.first()?.url)
    }

    @Test fun shortcutsDeliverCommands() {
        navigation.shortcut("search")
        navigation.shortcut("lyrics")
        assertEquals(ShellNavigation.Action.Shortcut("search"), navigation.actions.tryReceive().getOrThrow())
        assertEquals(ShellNavigation.Action.Shortcut("lyrics"), navigation.actions.tryReceive().getOrThrow())
    }
}
