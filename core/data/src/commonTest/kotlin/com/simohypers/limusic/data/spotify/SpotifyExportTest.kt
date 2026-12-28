package com.simohypers.limusic.data.spotify

import kotlinx.coroutines.runBlocking
import com.simohypers.limusic.domain.data.model.importdata.ImportSong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpotifyExportTest {
    @Test fun handlesBothAccountExportShapes() {
        val data = SpotifyExport.read("""
            {"tracks":[{"track":"Test A","artist":"Test B"}],
             "playlists":[{"name":"Set","items":[{"episode":{}},
             {"track":{"trackName":"Test C","artistName":"Test D"}}]}]}
        """)
        assertEquals(listOf("Liked Songs", "Set"), data.map { it.title })
        assertEquals("Test D", data.last().tracks.single().artists.single())
    }

    @Test fun csvQuotingDurationAndOrder() {
        val rows = SpotifyExport.read("""
            Track Name,Artist,Duration (ms),Playlist
            "Check, one",Test,182000,First
            Next,"Alpha;Beta",3:05,Second
        """.trimIndent())
        assertEquals("Check, one", rows.first().tracks.single().title)
        assertEquals(185000L, rows.last().tracks.single().durationMs)
        assertEquals(listOf("Alpha","Beta"), rows.last().tracks.single().artists)
    }

    @Test fun convertedBackupDoesNotTriggerCatalogQueries() {
        assertTrue(SpotifyExport.read("""{"songs":[],"playlists":[{"title":"Keep","videoIds":[]}]}""").isEmpty())
    }

    @Test fun oneSearchPerRecordingAndNoGuessForMissingSongs() = runBlocking {
        val first = SourceTrack(title = "Example", artists = listOf("Unit"))
        val missing = SourceTrack(title = "Unknown", artists = listOf("Other"))
        val lists = listOf(SourceList("First", listOf(first, missing)), SourceList("Second", listOf(first)))
        val progress = mutableListOf<Int>()
        val (matched, skipped) = matchPlaylists(lists, { done, _ -> progress.add(done) }) {
            listOf(ImportSong(videoId = "fixture", title = "Example", artistName = listOf("Unit")))
        }
        assertEquals(listOf(0, 1), progress)
        assertEquals(1, skipped)
        assertEquals(1, matched.songs.size)
        assertEquals(listOf("First", "Second"), matched.playlists.map { it.title })
        assertTrue(matched.playlists.all { it.videoIds == listOf("fixture") })
    }

    @Test fun studioRecordingOutranksDifferentPerformance() {
        val request = SourceTrack(title = "Example", artists = listOf("Unit"), durationMs = 120000)
        val studio = ImportSong(videoId = "fixture", title = "Example", artistName = listOf("Unit"), durationSeconds = 120)
        assertTrue(score(request, studio) >= MATCHED)
        assertTrue(score(request, studio.copy(title = "Example (Live)")) < MATCHED)
    }
}
