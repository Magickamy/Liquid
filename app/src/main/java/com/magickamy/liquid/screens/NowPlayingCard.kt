@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.magickamy.liquid.screens

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
    BoxWithConstraints(modifier.aspectRatio(1f).clip(RoundedCornerShape(20.dp)).background(Color.Black)
        .clickable {
            if (now.controller.packageName == context.packageName) onOpenOwnPlayer()
            else runCatching {
                now.controller.sessionActivity?.send() ?: context.startActivity(
                    context.packageManager.getLaunchIntentForPackage(now.controller.packageName))
            }
        }) {
        val small = maxWidth < 170.dp
        // Blur only behind lyrics; otherwise the artwork stays sharp.
        val showingLyrics = lines.isNotEmpty()
        now.art?.let { art ->
            val shown = remember(now.title, art.generationId, showingLyrics) {
                (if (showingLyrics) gaussian(art) else art).asImageBitmap()
            }
            Image(shown, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High)
        }
        // Lyrics need an even dim; bare artwork only darkens behind the title and the button.
        val scrim = if (showingLyrics) SolidColor(Color.Black.copy(alpha = 0.45f)) else Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.65f), 0.35f to Color.Transparent,
            0.7f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f))
        Column(Modifier.fillMaxSize().background(scrim).padding(if (small) 6.dp else 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(now.title, Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE),
                color = Color.White, fontSize = if (small) 11.sp else 14.sp, maxLines = 1,
                textAlign = TextAlign.Center)
            if (!small) Text(now.artist, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Crossfade(index, Modifier.weight(1f).fillMaxWidth(), label = "lyric") { i ->
                if (showingLyrics) FittedLyric(lines.getOrNull(i)?.second.orEmpty(),
                    lines.getOrNull(i + 1)?.second.orEmpty())
            }
            Text(if (now.playing) "❚❚" else "▶", color = Color.White,
                fontSize = if (small) 13.sp else 20.sp,
                modifier = Modifier.clickable {
                    now.controller.transportControls.run { if (now.playing) pause() else play() }
                }.padding(if (small) 3.dp else 8.dp))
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

/** The largest size at which the current and next line fit the card without being cut. */
@Composable
private fun FittedLyric(current: String, next: String) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val measurer = rememberTextMeasurer()
        val (text, style) = remember(current, next, constraints) {
            var size = 30
            while (true) {
                val text = buildAnnotatedString {
                    append(current)
                    if (next.isNotEmpty()) withStyle(SpanStyle(Color.White.copy(alpha = 0.5f),
                        fontSize = (size * 0.7f).sp)) { append("\n" + next) }
                }
                val style = TextStyle(Color.White, fontSize = size.sp,
                    lineHeight = (size * 1.3f).sp, textAlign = TextAlign.Center)
                val height = measurer.measure(text, style,
                    constraints = Constraints(maxWidth = constraints.maxWidth)).size.height
                if (height <= constraints.maxHeight || size <= 8) return@remember text to style
                size--
            }
            @Suppress("UNREACHABLE_CODE") error("unreachable")
        }
        Text(text, style = style)
    }
}

/** A real Gaussian blur on a small copy, so it also works below Android 12. */
private fun gaussian(source: Bitmap): Bitmap {
    val n = 96
    val radius = 12
    val small = Bitmap.createScaledBitmap(source, n, n, true)
        .copy(Bitmap.Config.ARGB_8888, false)
    var pixels = IntArray(n * n).also { small.getPixels(it, 0, n, 0, 0, n, n) }
    val kernel = FloatArray(radius * 2 + 1) {
        val x = (it - radius).toFloat()
        kotlin.math.exp(-x * x / (2f * 6f * 6f))
    }
    val total = kernel.sum()
    for (horizontal in listOf(true, false)) {
        val input = pixels
        pixels = IntArray(n * n) { i ->
            var r = 0f
            var g = 0f
            var b = 0f
            for (k in kernel.indices) {
                val x = if (horizontal) (i % n + k - radius).coerceIn(0, n - 1) else i % n
                val y = if (horizontal) i / n else (i / n + k - radius).coerceIn(0, n - 1)
                val c = input[y * n + x]
                r += (c shr 16 and 255) * kernel[k]
                g += (c shr 8 and 255) * kernel[k]
                b += (c and 255) * kernel[k]
            }
            android.graphics.Color.rgb((r / total).toInt(), (g / total).toInt(), (b / total).toInt())
        }
    }
    return Bitmap.createBitmap(pixels, n, n, Bitmap.Config.ARGB_8888)
}
