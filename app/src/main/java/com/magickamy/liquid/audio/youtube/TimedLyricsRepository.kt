package com.magickamy.liquid.audio.youtube

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class TimedLyricLine(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

/** LRCLIB timed-LRC adapter. The lookup is keyed by title, artist and duration, not an expiring stream URL. */
class TimedLyricsRepository {
    suspend fun find(
        title: String,
        artist: String,
        durationMs: Long?,
    ): List<TimedLyricLine> = withContext(Dispatchers.IO) {
        if (title.isBlank() || artist.isBlank()) return@withContext emptyList()
        val uri = Uri.parse("https://lrclib.net/api/get").buildUpon()
            .appendQueryParameter("track_name", title)
            .appendQueryParameter("artist_name", artist)
            .apply { durationMs?.takeIf { it > 0L }?.let { appendQueryParameter("duration", (it / 1000L).toString()) } }
            .build()
        val connection = (URL(uri.toString()).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", "Liquid-Android/1.0")
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (connection.responseCode !in 200..299) return@withContext emptyList()
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            parseSyncedLyrics(json.optString("syncedLyrics").takeIf { it.isNotBlank() })
        } finally {
            connection.disconnect()
        }
    }

    internal fun parseSyncedLyrics(lrc: String?): List<TimedLyricLine> {
        if (lrc.isNullOrBlank()) return emptyList()
        val timestamp = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?\]""")
        val parsed = lrc.lineSequence().flatMap { line ->
            val matches = timestamp.findAll(line).toList()
            if (matches.isEmpty()) return@flatMap emptySequence()
            // LRC permits several timestamps before one lyric; all timestamps share the
            // text following the final timestamp tag.
            val text = line.substring(matches.last().range.last + 1).trim()
            if (text.isBlank()) return@flatMap emptySequence()
            matches.asSequence().map { match ->
                val minutes = match.groupValues[1].toLong()
                val seconds = match.groupValues[2].toLong()
                val fraction = match.groupValues[3]
                val millis = when (fraction.length) {
                    1 -> fraction.toLong() * 100L
                    2 -> fraction.toLong() * 10L
                    3 -> fraction.toLong()
                    else -> 0L
                }
                (minutes * 60_000L + seconds * 1_000L + millis) to text
            }
        }.sortedBy { it.first }.toList()
        return parsed.mapIndexed { index, (start, text) ->
            TimedLyricLine(start, parsed.getOrNull(index + 1)?.first ?: Long.MAX_VALUE, text)
        }
    }
}
