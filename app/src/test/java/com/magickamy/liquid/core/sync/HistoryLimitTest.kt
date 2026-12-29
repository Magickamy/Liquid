package com.magickamy.liquid.core.sync

import com.magickamy.liquid.data.model.WatchedEpisode
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryLimitTest {
    @Test
    fun keepsOnlyTheNewestEntries() {
        val episodes = (1..25).map { WatchedEpisode(1, 1, it, watchedAt = it.toLong()) }
        assertEquals((25 downTo 16).toList(), episodes.recentWatched().map { it.episodeId })
    }
}
