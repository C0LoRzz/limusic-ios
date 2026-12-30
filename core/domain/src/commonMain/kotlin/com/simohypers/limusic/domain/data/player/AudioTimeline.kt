// SPDX-License-Identifier: GPL-3.0-only
package com.simohypers.limusic.domain.data.player

import kotlin.math.abs

private const val AAC_ROUNDING_TOLERANCE_MS = 3_000L

/** Keep upstream's catalog correction if the rendition's estimate disagrees materially. */
fun progressiveAacEndHintMs(catalogSeconds: Int?, renditionMillis: Long?): Long? {
    val catalog = catalogSeconds?.takeIf { it > 0 }?.let { it * 1_000L }
    val rendition = renditionMillis?.takeIf { it > 0L }
    return when {
        catalog == null -> rendition
        rendition != null && abs(rendition - catalog) <= AAC_ROUNDING_TOLERANCE_MS -> rendition
        else -> catalog
    }
}

/** An audio presentation end can supersede an inflated movie header, never extend the asset. */
fun correctedAudioEndMs(
    containerMs: Long,
    renditionMs: Long,
    audioTrackEndMs: Long,
    decodedEndMs: Long? = null,
): Long? {
    if (containerMs <= 0L) return null
    // A completed decode's final presentation timestamp includes any legitimate gaps and
    // encoded silence. When it supports the container, ignore conflicting metadata estimates.
    if (decodedEndMs != null) return decodedEndMs.takeIf { it > 0L && containerMs - it > 250L }
    // A precise, single audio track's presentation range includes edit-list offsets and silence
    // encoded in its samples. Only return early when the track ends before the movie header; when
    // both share the same inflated duration, fall through to the rendition/catalog hint if it is
    // materially shorter (e.g. doubled progressive AAC timelines).
    if (audioTrackEndMs > 0L) {
        if (containerMs - audioTrackEndMs > 250L) return audioTrackEndMs
        val fallbackTolerance = maxOf(AAC_ROUNDING_TOLERANCE_MS, renditionMs / 10L)
        return renditionMs.takeIf { it > 0L && containerMs - it > fallbackTolerance }
    }
    // Catalog durations can be rounded to seconds. Apply the upstream tolerance when a
    // progressive AAC rendition is longer by substantially more than rounding or AAC priming.
    return renditionMs.takeIf { it > 0L && containerMs - it > AAC_ROUNDING_TOLERANCE_MS }
}
