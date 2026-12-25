package com.magickamy.liquid.audio.youtube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimedLyricsRepositoryTest {
    private val repository = TimedLyricsRepository()

    @Test
    fun parsesFractionalTimestampsAndCalculatesLineEnds() {
        val lines = repository.parseSyncedLyrics(
            "[00:01.2]First line\n[00:03.45]Second line\n[00:04.678]Third line"
        )

        assertEquals(3, lines.size)
        assertEquals(1_200L, lines[0].startMs)
        assertEquals(3_450L, lines[0].endMs)
        assertEquals("First line", lines[0].text)
        assertEquals(3_450L, lines[1].startMs)
        assertEquals(4_678L, lines[1].endMs)
        assertEquals(4_678L, lines[2].startMs)
        assertEquals(Long.MAX_VALUE, lines[2].endMs)
    }

    @Test
    fun expandsMultipleTimestampsOnOneLrcLineAndSortsThem() {
        val lines = repository.parseSyncedLyrics(
            "[00:02.34][00:01.2]Repeated lyric\n[00:03]Next lyric"
        )

        assertEquals(listOf(1_200L, 2_340L, 3_000L), lines.map { it.startMs })
        assertEquals(listOf("Repeated lyric", "Repeated lyric", "Next lyric"), lines.map { it.text })
        assertEquals(2_340L, lines[0].endMs)
        assertEquals(3_000L, lines[1].endMs)
    }

    @Test
    fun ignoresMetadataAndBlankLyricLines() {
        val lines = repository.parseSyncedLyrics(
            "[ar:Artist]\n[ti:Title]\n[00:01.00]\n[00:02.00]  "
        )

        assertTrue(lines.isEmpty())
    }

    @Test
    fun acceptsColonFractionAndDotFractionFormats() {
        val lines = repository.parseSyncedLyrics("[00:01:23]Colon\n[00:02.3]Dot")

        assertEquals(listOf(1_230L, 2_300L), lines.map { it.startMs })
    }
}
