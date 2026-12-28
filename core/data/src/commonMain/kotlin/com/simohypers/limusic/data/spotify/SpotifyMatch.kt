package com.simohypers.limusic.data.spotify

import com.simohypers.limusic.domain.data.model.importdata.ImportData
import com.simohypers.limusic.domain.data.model.importdata.ImportPlaylist
import kotlinx.coroutines.delay
import com.simohypers.limusic.domain.data.model.importdata.ImportSong
import kotlin.math.abs

// Adapted from Limusic Android 5bcd2e03. Accept only the automatic-match tier.
internal const val MATCHED = 0.80

private val VERSIONS =
    listOf(
        "live", "acoustic", "remix", "instrumental", "karaoke", "cover", "demo", "sped", "slowed",
        "reverb", "nightcore", "8d", "acapella", "cappella", "unplugged", "orchestral", "piano",
        "lofi", "extended", "reprise", "taylors",
    )

// Common Kotlin has no java.text.Normalizer. Keep non-Latin letters and ignore combining marks.
internal fun norm(s: String): String = buildString {
    for (c in s.lowercase()) when {
        c.isLetterOrDigit() -> append(c)
        c == '&' -> append(" and ")
        c in "'’`" || c.category in setOf(CharCategory.NON_SPACING_MARK, CharCategory.COMBINING_SPACING_MARK, CharCategory.ENCLOSING_MARK) -> Unit
        else -> append(' ')
    }
}.split(' ').filter(String::isNotEmpty).joinToString(" ")

internal fun stripDressing(title: String): Pair<String, String> {
    val baseSb = StringBuilder()
    val dressing = StringBuilder()
    var depth = 0
    for (c in title) {
        when (c) {
            '(', '[', '{' -> {
                depth++
                dressing.append(' ')
            }
            ')', ']', '}' -> {
                depth = maxOf(0, depth - 1)
                dressing.append(' ')
            }
            else -> if (depth > 0) dressing.append(c) else baseSb.append(c)
        }
    }
    var base = baseSb.toString()
    for (sep in listOf(" - ", " – ", " — ")) {
        val i = base.indexOf(sep)
        if (i >= 0) {
            dressing.append(' ').append(base.substring(i + sep.length))
            base = base.substring(0, i)
        }
    }
    val feat =
        base.indices.firstOrNull { i ->
            base[i] == ' ' && base.substring(i + 1).substringBefore(' ').lowercase().trimEnd('.') in FEAT
        }
    if (feat != null) {
        dressing.append(base.substring(feat))
        base = base.substring(0, feat)
    }
    val trimmed = base.trim()
    // All dressing ("(Intro)"): the dressing is the title.
    if (trimmed.isEmpty()) return title.trim() to ""
    return trimmed to dressing.toString()
}

private val FEAT = setOf("feat", "ft", "featuring")

internal fun versions(dressing: String): List<String> {
    val words = norm(dressing).split(' ').toSet()
    return VERSIONS.filter { it in words }
}

private fun artistLine(cand: ImportSong) = cand.artistName.orEmpty().joinToString(", ")

/**
 * How much of the source's artist list the candidate names. The first artist counts most; a
 * featured artist is looked for in the title too, which is where YouTube often puts one.
 */
private fun artistScore(
    src: List<String>,
    cand: ImportSong,
): Double {
    val first = src.firstOrNull() ?: return 0.5
    val rest = src.drop(1)
    val line = artistLine(cand)
    val hay = " ${norm(line)} ${norm(cand.title)} "
    val pieces = line.split(',', '&').map(::norm).filter { it.isNotEmpty() }
    fun found(a: String): Boolean {
        val n = norm(a)
        return n.isNotEmpty() && (hay.contains(" $n ") || pieces.any { jaroWinkler(it, n) >= 0.92 })
    }
    val others = if (rest.isEmpty()) null else rest.count(::found).toDouble() / rest.size
    // The order differs between the two (a collab listed the other way round): partial credit.
    return if (found(first)) 0.7 + 0.3 * (others ?: 1.0) else 0.35 * (others ?: 0.0)
}

private fun sameAlbum(
    src: String?,
    cand: String?,
): Boolean {
    if (src == null || cand == null) return false
    val a = norm(stripDressing(src).first)
    val b = norm(stripDressing(cand).first)
    return a.isNotEmpty() && b.isNotEmpty() && (a == b || a.contains(b) || b.contains(a))
}

internal fun titleScore(
    a: String,
    b: String,
): Double = sorensenDice(norm(a), norm(b))

/**
 * How sure we are that `cand` is `src`, 0 to 1. Title, artists and duration carry it; the album
 * is a small bonus (a single and its album cut are the same song); a version word on one side
 * only (live, remix, sped up) is a heavy penalty, and so is a duration off by more than 20 s,
 * which is how a cover or an extended mix with the right name gives itself away.
 */
internal fun score(
    src: SourceTrack,
    cand: ImportSong,
): Double {
    val (srcBase, srcDressing) = stripDressing(src.title)
    val (candBase, candDressing) = stripDressing(cand.title)
    val title = maxOf(titleScore(srcBase, candBase), titleScore(src.title, cand.title))
    var num = 0.45 * title + 0.35 * artistScore(src.artists, cand)
    var den = 0.8
    var penalty = 0.0
    val ms = src.durationMs
    val secs = cand.durationSeconds.takeIf { it > 0 }
    if (ms != null && secs != null) {
        val off = abs(ms / 1000.0 - secs)
        num += 0.2 * maxOf(0.0, 1.0 - maxOf(0.0, off - 3.0) / 17.0)
        den += 0.2
        if (off > 20.0) penalty += 0.15
    }
    var s = num / den
    if (sameAlbum(src.album, cand.albumName)) s += 0.05
    if (versions(srcDressing) != versions(candDressing)) penalty += 0.35
    if (src.explicit != null && src.explicit != cand.isExplicit) penalty += 0.04
    return (s - penalty).coerceIn(0.0, 1.0)
}

/**
 * What to type into the search box: the bare title, any version word (searching "Song" for
 * "Song (Live)" finds the studio cut), and the first artist.
 */
internal fun query(t: SourceTrack): String {
    val (base, dressing) = stripDressing(t.title)
    return (listOf(base) + versions(dressing) + listOfNotNull(t.artists.firstOrNull())).joinToString(" ")
}

internal fun sorensenDice(
    a: String,
    b: String,
): Double {
    val x = a.filterNot { it.isWhitespace() }
    val y = b.filterNot { it.isWhitespace() }
    if (x == y) return 1.0
    if (x.length < 2 || y.length < 2) return 0.0
    val grams = HashMap<String, Int>()
    for (i in 0 until x.length - 1) {
        val key = x.substring(i, i + 2)
        grams[key] = (grams[key] ?: 0) + 1
    }
    var shared = 0
    for (i in 0 until y.length - 1) {
        val g = y.substring(i, i + 2)
        val n = grams[g] ?: 0
        if (n > 0) {
            grams[g] = n - 1
            shared++
        }
    }
    return 2.0 * shared / (x.length + y.length - 2)
}

private fun jaro(
    a: String,
    b: String,
): Double {
    if (a.isEmpty() && b.isEmpty()) return 1.0
    if (a.isEmpty() || b.isEmpty()) return 0.0
    if (a.length == 1 && b.length == 1) return if (a == b) 1.0 else 0.0
    val range = maxOf(a.length, b.length) / 2 - 1
    val used = BooleanArray(b.length)
    var matches = 0.0
    var transpositions = 0.0
    var lastMatch = 0
    for (i in a.indices) {
        val lo = if (i > range) i - range else 0
        val hi = minOf(b.length, i + range + 1)
        for (j in lo until hi) {
            if (a[i] == b[j] && !used[j]) {
                used[j] = true
                matches++
                if (j < lastMatch) transpositions++
                lastMatch = j
                break
            }
        }
    }
    if (matches == 0.0) return 0.0
    return (matches / a.length + matches / b.length + (matches - transpositions) / matches) / 3.0
}

internal fun jaroWinkler(
    a: String,
    b: String,
): Double {
    val sim = jaro(a, b)
    if (sim <= 0.7) return sim
    val prefix = a.take(4).zip(b).takeWhile { it.first == it.second }.size
    return sim + 0.1 * prefix * (1.0 - sim)
}

/** Match once per recording. Preserve playlist order and repeats, leaving uncertain rows out. */
internal suspend fun matchPlaylists(
    lists: List<SourceList>,
    progress: suspend (Int, Int) -> Unit,
    search: suspend (String) -> List<ImportSong>,
): Pair<ImportData, Int> {
    val tracks = lists.flatMap { it.tracks }.distinct()
    val matches = mutableMapOf<SourceTrack, ImportSong>()
    for ((index, track) in tracks.withIndex()) {
        progress(index, tracks.size)
        if (index > 0) delay(350)
        val candidates = search(query(track))
        val best = candidates.mapIndexed { pos, row ->
            row to (score(track, row) + if (pos == 0) 0.02 else 0.0)
        }.maxByOrNull { it.second }
        if (best != null && best.second >= MATCHED) matches[track] = best.first
    }
    var missed = 0
    val playlists = lists.mapNotNull { list ->
        val ids = list.tracks.mapNotNull { matches[it]?.videoId }
        missed += list.tracks.size - ids.size
        if (ids.isEmpty()) null else ImportPlaylist(title = list.title, videoIds = ids)
    }
    return ImportData(matches.values.distinctBy { it.videoId }, playlists) to missed
}
