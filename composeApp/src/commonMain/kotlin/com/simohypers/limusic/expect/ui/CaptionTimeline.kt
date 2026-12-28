package com.simohypers.limusic.expect.ui

import com.simohypers.limusic.domain.data.model.metadata.Line

/** Preserve source indices for the parallel translation, including after seeks or malformed lines. */
internal class CaptionTimeline(lines: List<Line>) {
    private data class Cue(val start: Long, val end: Long?, val index: Int)
    private val cues = lines.mapIndexedNotNull { index, line ->
        val start = line.startTimeMs.toLongOrNull()?.takeIf { it >= 0 } ?: return@mapIndexedNotNull null
        Cue(start, line.endTimeMs.toLongOrNull()?.takeIf { it > start }, index)
    }.sortedBy { it.start }.takeUnless { it.size > 1 && it.last().start == 0L }.orEmpty()

    fun lineAt(positionMs: Long): Int {
        // Upper bound finds the last line at or before playback, including simultaneous cues.
        var left = 0
        var right = cues.size
        while (left < right) {
            val mid = (left + right) ushr 1
            if (cues[mid].start <= positionMs) left = mid + 1 else right = mid
        }
        val cue = cues.getOrNull(left - 1) ?: return -1
        if (cue.end != null && positionMs >= cue.end) return -1
        if (cue.end == null && left == cues.size && positionMs - cue.start >= 60_000L) return -1
        return cue.index
    }
}
