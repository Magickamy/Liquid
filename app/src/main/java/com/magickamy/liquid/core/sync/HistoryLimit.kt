package com.magickamy.liquid.core.sync

import com.magickamy.liquid.data.model.PlaybackRecord
import com.magickamy.liquid.data.model.WatchedEpisode

/** Watching and listening history keeps only this many recent entries in each field. */
const val HISTORY_LIMIT = 10

/** Movies and series are separate fields. Newest first. */
fun List<PlaybackRecord>.recentPlayback(): List<PlaybackRecord> =
    sortedByDescending { it.updatedAt }.groupBy { it.type }.values
        .flatMap { it.take(HISTORY_LIMIT) }.sortedByDescending { it.updatedAt }

fun List<WatchedEpisode>.recentWatched(): List<WatchedEpisode> =
    sortedByDescending { it.watchedAt }.take(HISTORY_LIMIT)
