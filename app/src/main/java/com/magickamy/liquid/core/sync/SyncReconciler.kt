package com.magickamy.liquid.core.sync

import android.content.Context
import com.magickamy.liquid.data.model.FavoriteGroup
import com.magickamy.liquid.data.model.FavoriteItem
import com.magickamy.liquid.data.model.PlaybackRecord
import com.magickamy.liquid.data.model.WatchedEpisode
import com.magickamy.liquid.utils.StorageUtils
import com.magickamy.liquid.utils.ProfileStore
import org.json.JSONObject

/** Rebuilds the outbox from account-scoped durable local state before every network upload. */
internal object SyncReconciler {
    suspend fun reconcile(context: Context, accountId: String, dao: SyncDao) {
        val app = context.applicationContext
        trimHistoryEntities(dao, accountId)
        val favorites = StorageUtils.favoritesForSync(app, accountId).associate { item ->
            "${item.type}:${item.id}" to favoritePayload(item)
        }
        reconcileKind(app, dao, accountId, "video", "favorite", favorites)

        val groups = StorageUtils.favoriteGroupsForSync(app, accountId)
        val groupPayloads = groups.associate { group -> group.id to groupPayload(group) }
        reconcileKind(app, dao, accountId, "video", "fav_group", groupPayloads)
        val members = groups.flatMap { group ->
            group.movieIds.map { id -> "${group.id}:movie:$id" to """{"present":true}""" } +
                group.seriesIds.map { id -> "${group.id}:series:$id" to """{"present":true}""" }
        }.toMap()
        reconcileKind(app, dao, accountId, "video", "fav_group_member", members)

        val watched = StorageUtils.watchedForSync(app, accountId).associate { item ->
            watchedId(item) to watchedPayload(item, true)
        }
        reconcileKind(app, dao, accountId, "video", "watched", watched)

        val progress = StorageUtils.playbackForSync(app, accountId)
            .filter { it.type == "movie" || (it.type == "series" && it.seasonId != null && it.episodeId != null) }
            .associate { item -> playbackId(item) to playbackPayload(item) }
        reconcileKind(app, dao, accountId, "video", "progress", progress)

        PodcastSync.reconcile(app, accountId, dao)
        reconcileKind(app, dao, accountId, "account", "profile", ProfileStore.profileForSync(app))
    }

    /** Forget (rather than delete) synced rows that fell out of the history limit. */
    private suspend fun trimHistoryEntities(dao: SyncDao, accountId: String) {
        for ((module, kind) in listOf("video" to "progress", "video" to "watched",
            "podcast" to "episode_state", "podcast" to "listen_event")) {
            dao.entities(accountId, module, kind)
                .map { row -> row to row.payload?.let { runCatching { JSONObject(it) }.getOrNull() } }
                .groupBy { (row, data) ->
                    row.deleted to (data?.optString("type").orEmpty() + data?.optString("content_type").orEmpty())
                }
                .values.forEach { group ->
                    group.sortedWith(compareByDescending<Pair<SyncEntityRow, JSONObject?>> { (_, data) ->
                        maxOf(data?.optLong("updated_at") ?: 0L, data?.optLong("watched_at") ?: 0L,
                            data?.optLong("created_at") ?: 0L)
                    }.thenByDescending { it.first.hlc })
                        .drop(HISTORY_LIMIT)
                        .forEach { (row, _) -> dao.deleteEntity(accountId, module, kind, row.entityId) }
                }
        }
    }

    private suspend fun reconcileKind(
        context: Context,
        dao: SyncDao,
        accountId: String,
        module: String,
        kind: String,
        local: Map<String, String>,
    ) {
        local.forEach { (entityId, payload) ->
            SyncRecorder.persistNow(context, accountId, module, kind, entityId, payload, targetDao = dao)
        }
        dao.liveEntities(accountId, module, kind).forEach { old ->
            if (old.entityId !in local) {
                SyncRecorder.persistNow(context, accountId, module, kind, old.entityId, null, deleted = true, targetDao = dao)
            }
        }
    }

    private fun favoritePayload(item: FavoriteItem): String = JSONObject()
        .put("id", item.id)
        .put("type", item.type)
        .put("title", item.title)
        .put("image", item.image)
        .put("cover", item.cover)
        .put("year", item.year)
        .toString()

    private fun groupPayload(group: FavoriteGroup): String = JSONObject()
        .put("id", group.id)
        .put("name", group.name)
        .put("is_default", group.isDefault)
        .toString()

    private fun watchedId(item: WatchedEpisode): String =
        "series:${item.seriesId}:${item.seasonId}:${item.episodeId}"

    private fun watchedPayload(item: WatchedEpisode, watched: Boolean): String = JSONObject()
        .put("series_id", item.seriesId)
        .put("season_id", item.seasonId)
        .put("episode_id", item.episodeId)
        .put("watched", watched)
        .put("watched_at", item.watchedAt)
        .toString()

    private fun playbackId(item: PlaybackRecord): String = buildString {
        append(item.type).append(':').append(item.contentId)
        item.seasonId?.let { append(':').append(it) }
        item.episodeId?.let { append(':').append(it) }
    }

    private fun playbackPayload(item: PlaybackRecord): String = JSONObject()
        .put("type", item.type)
        .put("content_id", item.contentId)
        .put("title", item.title)
        .put("image", item.image)
        .put("season_id", item.seasonId ?: JSONObject.NULL)
        .put("season_title", item.seasonTitle ?: JSONObject.NULL)
        .put("episode_id", item.episodeId ?: JSONObject.NULL)
        .put("episode_title", item.episodeTitle ?: JSONObject.NULL)
        .put("position_ms", item.positionMs)
        .put("duration_ms", item.durationMs)
        .put("completed", item.isFinished)
        .put("updated_at", item.updatedAt)
        .toString()
}
