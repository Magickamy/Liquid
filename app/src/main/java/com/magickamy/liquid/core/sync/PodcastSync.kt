package com.magickamy.liquid.core.sync

import android.content.Context
import android.util.Log
import com.magickamy.liquid.feature.podcasts.data.PodcastDatabase
import com.magickamy.liquid.feature.podcasts.data.PodcastEntity
import com.magickamy.liquid.feature.podcasts.data.PodcastEpisodeEntity
import com.magickamy.liquid.feature.podcasts.data.PodcastEpisodeStateEntity
import com.magickamy.liquid.feature.podcasts.data.PodcastRecommendationEventEntity
import com.magickamy.liquid.feature.podcasts.data.PodcastRepository
import com.magickamy.liquid.feature.podcasts.data.PodcastSubscriptionEntity
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Syncs podcast and audiobook user data: subscriptions, listening positions and taste signals.
 * Payloads hold only values that are identical on every device, so devices do not echo each other.
 */
internal object PodcastSync {
    private const val MAX_ID = 190
    private const val MAX_PAYLOAD = 4096

    fun entityId(key: String): String = if (key.length <= MAX_ID) key else "sha:" + sha256(key)

    fun subscriptionPayload(show: PodcastEntity, subscribedAtMs: Long): String = JSONObject()
        .put("feed_key", show.feedKey)
        .put("feed_url", show.feedUrl)
        .put("content_type", show.contentType)
        .put("subscribed_at", subscribedAtMs)
        .toString()

    suspend fun reconcile(context: Context, accountId: String, syncDao: SyncDao) {
        val dao = PodcastDatabase.get(context).podcastDao()
        suspend fun upload(kind: String, id: String, payload: String) {
            if (payload.length > MAX_PAYLOAD) return
            SyncRecorder.persistNow(context, accountId, "podcast", kind, id, payload, targetDao = syncDao)
        }
        // Removals are recorded when they happen; an entry missing here is never treated as deleted.
        dao.allSubscriptions().forEach { sub ->
            val show = dao.podcast(sub.feedKey) ?: return@forEach
            upload("subscription", entityId(sub.feedKey), subscriptionPayload(show, sub.subscribedAtMs))
        }
        dao.allEpisodeStates().forEach { state ->
            val episode = dao.episode(state.episodeKey) ?: return@forEach
            val show = dao.podcast(episode.feedKey) ?: return@forEach
            upload("episode_state", entityId(state.episodeKey), JSONObject()
                .put("episode_key", state.episodeKey)
                .put("feed_key", show.feedKey)
                .put("feed_url", show.feedUrl)
                .put("content_type", show.contentType)
                .put("position_ms", state.positionMs)
                .put("completed", state.completed)
                .put("updated_at", state.updatedAtMs)
                .toString())
        }
        dao.recommendationEvents().forEach { event ->
            upload("listen_event", "${event.createdAtMs}:${sha256(event.feedKey + event.action).take(24)}",
                JSONObject()
                    .put("feed_key", event.feedKey)
                    .put("content_type", if (event.feedKey.startsWith("audiobook:")) "AUDIOBOOK" else "PODCAST")
                    .put("action", event.action)
                    .put("topics", event.topics)
                    .put("created_at", event.createdAtMs)
                    .toString())
        }
    }

    suspend fun apply(context: Context, row: SyncEntityRow) {
        val dao = PodcastDatabase.get(context).podcastDao()
        if (row.deleted) {
            if (row.kind == "subscription") {
                dao.allSubscriptions().filter { entityId(it.feedKey) == row.entityId }
                    .forEach { dao.removeSubscription(it.feedKey) }
            }
            return
        }
        val data = JSONObject(row.payload ?: return)
        val feedKey = data.optString("feed_key").takeIf { it.isNotBlank() } ?: return
        when (row.kind) {
            "subscription" -> {
                ensureShow(context, feedKey, data)
                dao.putSubscription(PodcastSubscriptionEntity(feedKey, data.optLong("subscribed_at")))
            }
            "episode_state" -> {
                val key = data.optString("episode_key").takeIf { it.isNotBlank() } ?: return
                val updatedAt = data.optLong("updated_at")
                // Progress made here since the last sync wins over an older remote position.
                if ((dao.episodeState(key)?.updatedAtMs ?: 0L) > updatedAt) return
                ensureShow(context, feedKey, data)
                // Placeholder until the feed is refreshed.
                dao.insertEpisodeIfMissing(PodcastEpisodeEntity(key, feedKey, key, "", "", "",
                    null, null, null, null, null))
                dao.saveEpisodeState(PodcastEpisodeStateEntity(key, data.optLong("position_ms"),
                    data.optBoolean("completed"), updatedAt))
            }
            "listen_event" -> {
                val action = data.optString("action")
                val createdAt = data.optLong("created_at")
                if (!dao.hasRecommendationEvent(feedKey, action, createdAt)) {
                    dao.addRecommendationEvent(PodcastRecommendationEventEntity(feedKey = feedKey,
                        action = action, topics = data.optString("topics"), createdAtMs = createdAt))
                }
            }
        }
    }

    private suspend fun ensureShow(context: Context, feedKey: String, data: JSONObject) {
        val dao = PodcastDatabase.get(context).podcastDao()
        if (dao.podcast(feedKey) != null) return
        val url = data.optString("feed_url")
        dao.putPodcast(PodcastEntity(feedKey, url,
            android.net.Uri.parse(url).host.orEmpty(), null, "", null, null, null, null, null,
            0, 0L, data.optString("content_type", "PODCAST")))
    }

    /** Fetches titles, artwork and episodes for shows that arrived from another device. */
    suspend fun refreshPlaceholders(context: Context) {
        val dao = PodcastDatabase.get(context).podcastDao()
        val repository = PodcastRepository(dao)
        dao.placeholderShows().forEach { show ->
            try {
                repository.refreshFeed(show.feedUrl, show.contentType)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("PodcastSync", "Feed refresh will be retried at the next sync", e)
            }
        }
    }

    suspend fun trimLocal(context: Context) {
        val dao = PodcastDatabase.get(context).podcastDao()
        dao.trimEpisodeStates()
        dao.trimRecommendationEvents()
    }

    suspend fun clearUserData(context: Context) = PodcastDatabase.get(context).podcastDao().clearUserData()

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
}
