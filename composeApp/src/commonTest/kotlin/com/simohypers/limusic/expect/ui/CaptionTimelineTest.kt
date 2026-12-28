package com.simohypers.limusic.expect.ui

import com.simohypers.limusic.domain.data.model.metadata.Line
import kotlin.test.Test
import kotlin.test.assertEquals

class CaptionTimelineTest {
    private fun line(start: String, end: String = "0") = Line(end, start, words = "")

    @Test fun seeksAndEndTimes() {
        val track = CaptionTimeline(listOf(line("200", "350"), line("500")))
        assertEquals(-1, track.lineAt(199))
        assertEquals(0, track.lineAt(200))
        assertEquals(-1, track.lineAt(350))
        assertEquals(1, track.lineAt(500))
        assertEquals(-1, track.lineAt(60_500))
        assertEquals(0, track.lineAt(260))
    }

    @Test fun keepsTranslationIndicesWhenTimesAreOutOfOrderOrInvalid() {
        val track = CaptionTimeline(listOf(line("300"), line("?"), line("90"), line("300")))
        assertEquals(2, track.lineAt(299))
        assertEquals(3, track.lineAt(300))
    }

    @Test fun unsynchronizedTextStaysHidden() {
        assertEquals(-1, CaptionTimeline(emptyList()).lineAt(0))
        assertEquals(-1, CaptionTimeline(listOf(line("0"), line("0"))).lineAt(100))
        assertEquals(-1, CaptionTimeline(listOf(line("-1"))).lineAt(0))
    }
}
