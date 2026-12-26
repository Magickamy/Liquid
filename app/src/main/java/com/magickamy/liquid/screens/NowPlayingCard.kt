package com.magickamy.liquid.screens

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magickamy.liquid.audio.MediaListenerService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray

internal data class NowPlaying(val controller: MediaController, val title: String,
    val artist: String, val art: Bitmap?, val position: Long, val playing: Boolean)

/** Null when nothing is playing or notification access is not granted. */
@Composable
internal fun rememberNowPlaying(): NowPlaying? {
    val context = LocalContext.current
    val state by produceState<NowPlaying?>(null) {
        while (true) {
            value = read(context)
            delay(500)
        }
    }
    return state
}

private fun read(context: Context): NowPlaying? = runCatching {
    val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    val sessions = manager.getActiveSessions(ComponentName(context, MediaListenerService::class.java))
    val controller = sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        ?: sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PAUSED }
        ?: return null
    val data = controller.metadata ?: return null
    val state = controller.playbackState ?: return null
    val playing = state.state == PlaybackState.STATE_PLAYING
    val elapsed = if (playing) ((SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) *
        state.playbackSpeed).toLong() else 0L
    NowPlaying(controller,
        data.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
        data.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
        data.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: data.getBitmap(MediaMetadata.METADATA_KEY_ART),
        state.position + elapsed, playing)
}.getOrNull()

private val http = OkHttpClient()

/** Timed lines from LRCLIB; empty when there are none. Blocking. */
private fun lyrics(title: String, artist: String): List<Pair<Long, String>> = runCatching {
    val url = "https://lrclib.net/api/search?track_name=${Uri.encode(title)}&artist_name=${Uri.encode(artist)}"
    val results = http.newCall(Request.Builder().url(url).build()).execute().use {
        JSONArray(it.body!!.string())
    }
    val synced = (0 until results.length()).map { results.getJSONObject(it) }
        .firstOrNull { !it.isNull("syncedLyrics") }?.getString("syncedLyrics") ?: return emptyList()
    val line = Regex("""\[(\d+):(\d+(?:\.\d+)?)](.*)""")
    synced.lines().mapNotNull { text ->
        line.find(text)?.destructured?.let { (m, s, words) ->
            (m.toLong() * 60000 + (s.toDouble() * 1000).toLong()) to words.trim()
        }
    }
}.getOrDefault(emptyList())

@Composable
internal fun NowPlayingCard(now: NowPlaying, onOpenOwnPlayer: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val lines by produceState(emptyList<Pair<Long, String>>(), now.title, now.artist) {
        value = emptyList()
        value = withContext(Dispatchers.IO) { lyrics(now.title, now.artist) }
    }
    val index = lines.indexOfLast { it.first <= now.position }
    Box(modifier.aspectRatio(1f).clip(RoundedCornerShape(20.dp)).background(Color.Black)
        .clickable {
            if (now.controller.packageName == context.packageName) onOpenOwnPlayer()
            else runCatching {
                now.controller.sessionActivity?.send() ?: context.startActivity(
                    context.packageManager.getLaunchIntentForPackage(now.controller.packageName))
            }
        }) {
        now.art?.let { art ->
            // Scaling a tiny copy up blurs on every Android version.
            val soft = remember(now.title) { Bitmap.createScaledBitmap(art, 24, 24, true).asImageBitmap() }
            Image(soft, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High)
        }
        Column(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${now.title}\n${now.artist}", color = Color.White, fontSize = 13.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            Crossfade(index, label = "lyric") { i ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    for (n in i..i + 1) Text(lines.getOrNull(n)?.second.orEmpty(),
                        color = Color.White.copy(alpha = if (n == i) 1f else 0.5f),
                        fontSize = if (n == i) 18.sp else 14.sp, maxLines = 2, textAlign = TextAlign.Center)
                }
            }
            Text(if (now.playing) "❚❚" else "▶", color = Color.White, fontSize = 20.sp,
                modifier = Modifier.clickable {
                    now.controller.transportControls.run { if (now.playing) pause() else play() }
                }.padding(8.dp))
        }
    }
}

/** Shown until notification access is granted. */
@Composable
internal fun MediaAccessButton() {
    val context = LocalContext.current
    if (context.packageName in androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(context)) return
    Text("Show music from other apps / نمایش موسیقی برنامه‌های دیگر",
        color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
        modifier = Modifier.clickable {
            runCatching {
                context.startActivity(android.content.Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
            }.onFailure {
                android.widget.Toast.makeText(context, "This device has no notification access screen",
                    android.widget.Toast.LENGTH_LONG).show()
            }
        }.padding(8.dp))
}
