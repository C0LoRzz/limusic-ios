package com.simohypers.limusic.data.spotify

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal data class SourceTrack(
    /** Spotify's track id, when the source names one. The match cache is filed under it. */
    val id: String? = null,
    val title: String,
    val artists: List<String> = emptyList(),
    val album: String? = null,
    val durationMs: Long? = null,
    val explicit: Boolean? = null,
)

internal data class SourceList(val title: String, val tracks: List<SourceTrack>)

/** Parses user-picked metadata only. A Limusic backup already contains video IDs and bypasses matching. */
internal object SpotifyExport {
    private fun JsonObject.text(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull?.let(::nonEmpty)
    private fun nonEmpty(s: String?) = s?.trim()?.takeIf { it.isNotEmpty() }
    private fun trackId(uri: String?) = uri?.takeIf { it.startsWith("spotify:track:") }?.substringAfterLast(':')

    private fun tracks(items: JsonElement?, nested: Boolean): List<SourceTrack> =
        (items as? JsonArray).orEmpty().mapNotNull { item ->
            val row = item as? JsonObject ?: return@mapNotNull null
            val song = if (nested) row["track"] as? JsonObject ?: return@mapNotNull null else row
            SourceTrack(
                title = song.text(if (nested) "trackName" else "track") ?: return@mapNotNull null,
                artists = listOfNotNull(song.text(if (nested) "artistName" else "artist")),
                album = song.text(if (nested) "albumName" else "album"),
                id = trackId(song.text(if (nested) "trackUri" else "uri")),
            )
        }

    fun read(input: String): List<SourceList> {
        val text = input.trimStart().removePrefix("\uFEFF").trimStart()
        val lists = mutableListOf<SourceList>()
        if (text.startsWith("{")) {
            val root = Json.parseToJsonElement(text) as? JsonObject ?: return emptyList()
            if ("songs" in root) return emptyList()
            val liked = tracks(root["tracks"], false)
            if (liked.isNotEmpty()) lists += SourceList("Liked Songs", liked)
            for (element in (root["playlists"] as? JsonArray).orEmpty()) {
                val playlist = element as? JsonObject ?: continue
                val rows = tracks(playlist["items"], true)
                if (rows.isNotEmpty()) lists += SourceList(playlist.text("name") ?: "Imported playlist", rows)
            }
        } else {
            readCsv(text, lists)
        }
        return lists.filter { it.tracks.isNotEmpty() }
    }

    // RFC 4180 parser and header aliases from the Android client.
    private fun headerKey(h: String) = h.filter { it in 'a'..'z' || it in 'A'..'Z' }.lowercase()

    /** "3:45", "225000" (ms) or "225" (seconds). */
    internal fun parseDuration(s: String): Long? {
        val t = s.trim()
        if (':' in t) {
            val m = t.substringBefore(':').trim().toLongOrNull() ?: return null
            val sec = t.substringAfter(':').trim().toLongOrNull() ?: return null
            return (m * 60 + sec) * 1000
        }
        val n = t.toDoubleOrNull()?.toLong() ?: return null
        return if (n > 0) (if (n > 10_000) n else n * 1000) else null
    }

    /** RFC 4180 records: quoted fields may hold commas, doubled quotes and line breaks. */
    internal fun csvRecords(text: String): List<List<String>> {
        val records = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && text.getOrNull(i + 1) == '"' -> {
                    field.append('"')
                    i++
                }
                c == '"' -> quoted = !quoted
                !quoted && c == ',' -> {
                    row += field.toString()
                    field.clear()
                }
                !quoted && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && text.getOrNull(i + 1) == '\n') i++
                    row += field.toString()
                    field.clear()
                    if (row.any { it.isNotEmpty() }) records += row
                    row = ArrayList()
                }
                else -> field.append(c)
            }
            i++
        }
        row += field.toString()
        if (row.any { it.isNotEmpty() }) records += row
        return records
    }

    private fun readCsv(
        text: String,
        lists: MutableList<SourceList>,
    ) {
        val records = csvRecords(text)
        val headers = records.firstOrNull()?.map(::headerKey) ?: return
        fun column(vararg names: String) = names.firstNotNullOfOrNull { n -> headers.indexOf(n).takeIf { it >= 0 } }
        val title = column("trackname", "title", "songname", "name", "song", "track") ?: return
        val artist = column("artistnames", "artistname", "artists", "artist")
        val album = column("albumname", "album")
        val duration = column("durationms", "trackdurationms", "duration", "length", "time")
        val explicit = column("explicit")
        val uri = column("trackuri", "spotifyid", "spotifyuri", "uri")
        val playlist = column("playlistname", "playlist")
        val fallback = "Imported playlist"

        // One CSV can hold several playlists (TuneMyMusic's column), kept in first-seen order.
        val byName = LinkedHashMap<String, MutableList<SourceTrack?>>()
        for (record in records.drop(1)) {
            fun get(i: Int?) = i?.let { record.getOrNull(it) }?.trim().orEmpty()
            val name = nonEmpty(get(playlist)) ?: fallback
            val row =
                nonEmpty(get(title))?.let { t ->
                    val artists = get(artist)
                    val sep = if (';' in artists) ';' else ','
                    val id = get(uri)
                    SourceTrack(
                        id = trackId(id) ?: id.takeIf { it.length == 22 && it.all { c -> c.isLetterOrDigit() && c.code < 128 } },
                        title = t,
                        artists = artists.split(sep).mapNotNull(::nonEmpty),
                        album = nonEmpty(get(album)),
                        durationMs = parseDuration(get(duration)),
                        explicit =
                            when (get(explicit).lowercase()) {
                                "true", "yes", "1" -> true
                                "false", "no", "0" -> false
                                else -> null
                            },
                    )
                }
            byName.getOrPut(name) { ArrayList() } += row
        }
        byName.forEach { (n, rows) -> lists += SourceList(n, rows.filterNotNull()) }
    }
}
