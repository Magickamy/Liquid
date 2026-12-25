package com.magickamy.liquid.screens

import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.magickamy.liquid.audio.AudioPlayerViewModel
import com.magickamy.liquid.audio.youtube.YouTubeMusicRepository
import com.magickamy.liquid.audio.youtube.YouTubeMusicTrack
import com.magickamy.liquid.audio.youtube.YouTubeMusicAlbum
import com.magickamy.liquid.audio.youtube.YouTubeMusicPlaylist
import com.magickamy.liquid.ui.theme.Liqueed
import com.magickamy.liquid.ui.theme.liqueedSurface
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

private enum class YouTubeMusicTab { FOR_YOU, NEW_RELEASES, LIBRARY, SEARCH }

@Composable
fun YouTubeMusicSection(
    audioPlayer: AudioPlayerViewModel,
    onOpenPlayer: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember(context) { YouTubeMusicRepository(context) }
    val scope = rememberCoroutineScope()
    var signedIn by remember { mutableStateOf(repository.isSignedIn) }
    var showLogin by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(YouTubeMusicTab.FOR_YOU) }
    var tracks by remember { mutableStateOf<List<YouTubeMusicTrack>>(emptyList()) }
    var albums by remember { mutableStateOf<List<YouTubeMusicAlbum>>(emptyList()) }
    var playlists by remember { mutableStateOf<List<YouTubeMusicPlaylist>>(emptyList()) }
    var selectedPlaylist by remember { mutableStateOf<YouTubeMusicPlaylist?>(null) }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun loadFeed(tab: YouTubeMusicTab, force: Boolean = false) {
        scope.launch {
            loading = true
            error = null
            try {
                when (tab) {
                    YouTubeMusicTab.FOR_YOU -> {
                        tracks = if (!repository.isSignedIn) emptyList() else repository.forYou(force)
                    }
                    YouTubeMusicTab.NEW_RELEASES -> {
                        tracks = repository.newReleases(force)
                        albums = repository.newReleaseAlbums()
                    }
                    YouTubeMusicTab.LIBRARY -> {
                        tracks = emptyList()
                        if (repository.isSignedIn) playlists = repository.libraryPlaylists(force)
                        else {
                            playlists = emptyList()
                            error = "Connect your YouTube Music account to view saved playlists."
                        }
                    }
                    YouTubeMusicTab.SEARCH -> tracks = if (query.isBlank()) emptyList() else repository.searchSongs(query)
                }
                signedIn = repository.isSignedIn
                if (tracks.isEmpty() && tab == YouTubeMusicTab.FOR_YOU && !signedIn) {
                    error = "Sign in to your YouTube Music account to load your personal For You feed."
                } else if (tracks.isEmpty() && tab != YouTubeMusicTab.LIBRARY) {
                    error = "No tracks were returned. Check your connection and try again."
                } else if (tab == YouTubeMusicTab.LIBRARY && playlists.isEmpty() && signedIn) {
                    error = "No saved playlists were found in this account."
                }
            } catch (e: Exception) {
                error = e.message ?: "YouTube Music could not load this section."
            } finally {
                loading = false
            }
        }
    }

    fun openPlaylist(playlist: YouTubeMusicPlaylist) {
        selectedPlaylist = playlist
        tracks = emptyList()
        scope.launch {
            loading = true
            error = null
            try {
                tracks = repository.playlistTracks(playlist.id)
                if (tracks.isEmpty()) error = "This playlist has no playable tracks."
            } catch (e: Exception) {
                error = e.message ?: "Could not load this playlist."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(selectedTab, signedIn) {
        selectedPlaylist = null
        if (selectedTab != YouTubeMusicTab.SEARCH) loadFeed(selectedTab)
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            androidx.compose.material3.Icon(Icons.Default.MusicNote, contentDescription = null,
                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Column(Modifier.weight(1f)) {
                Text("YouTube Music", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(if (signedIn) "Connected to your YouTube Music session" else "Browse music and sign in for personal recommendations",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (signedIn) {
                TextButton(onClick = {
                    scope.launch {
                        repository.disconnect()
                        signedIn = false
                        tracks = emptyList()
                        selectedTab = YouTubeMusicTab.NEW_RELEASES
                    }
                }) { Text("Disconnect") }
            } else {
                Button(onClick = { showLogin = true }) { Text("Connect") }
            }
        }

        Row(Modifier.fillMaxWidth().liqueedSurface(RoundedCornerShape(18.dp), Liqueed.Control).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            YouTubeMusicTab.entries.forEach { tab ->
                val (label, icon) = when (tab) {
                    YouTubeMusicTab.FOR_YOU -> "For You" to Icons.Default.AutoAwesome
                    YouTubeMusicTab.NEW_RELEASES -> "New Releases" to Icons.Default.NewReleases
                    YouTubeMusicTab.LIBRARY -> "Library" to Icons.Default.Album
                    YouTubeMusicTab.SEARCH -> "Search" to Icons.Default.Search
                }
                val selected = selectedTab == tab
                androidx.compose.material3.IconButton(
                    onClick = { selectedTab = tab },
                    modifier = Modifier.weight(1f).height(48.dp).clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                            else androidx.compose.ui.graphics.Color.Transparent
                        )
                        .semantics { this.selected = selected }
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        if (selectedPlaylist != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    selectedPlaylist = null
                    loadFeed(selectedTab, force = true)
                }) { Text("Back to library") }
                Text(selectedPlaylist?.title.orEmpty(), style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (selectedTab == YouTubeMusicTab.SEARCH) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("Search songs") },
                    leadingIcon = { androidx.compose.material3.Icon(Icons.Default.Search, contentDescription = null) },
                )
                Button(enabled = query.isNotBlank() && !loading, onClick = { loadFeed(YouTubeMusicTab.SEARCH) }) {
                    Text("Search")
                }
            }
        }

        if (selectedTab == YouTubeMusicTab.FOR_YOU && !signedIn) {
            Text("YouTube Music sign-in is separate from the YouTube Data API connection.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { showLogin = true }) { Text("Sign in to YouTube Music") }
        }

        if (selectedTab == YouTubeMusicTab.NEW_RELEASES && albums.isNotEmpty()) {
            Text("New albums", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                albums.forEach { album ->
                    Column(
                        modifier = Modifier.width(136.dp).clip(RoundedCornerShape(14.dp))
                            .clickable {
                                openPlaylist(YouTubeMusicPlaylist(album.playlistId, album.title, album.artist, album.artworkUrl, null))
                            }.padding(4.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        AsyncImage(model = album.artworkUrl, contentDescription = null,
                            modifier = Modifier.fillMaxWidth().height(136.dp).clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop)
                        Text(album.title, style = MaterialTheme.typography.labelLarge, maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                        Text(album.artist, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        if (loading) Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (selectedTab == YouTubeMusicTab.LIBRARY && selectedPlaylist == null) {
                items(playlists, key = { it.id }) { playlist ->
                    YouTubeMusicPlaylistRow(playlist) { openPlaylist(playlist) }
                }
            } else {
                items(tracks, key = { it.videoId }) { track ->
                    YouTubeMusicTrackRow(track) {
                        if (selectedPlaylist != null) {
                            audioPlayer.playYouTubeMusicQueue(tracks, track.videoId)
                        } else {
                            audioPlayer.playYouTubeMusic(track)
                        }
                        onOpenPlayer()
                    }
                }
            }
            if (selectedPlaylist != null && tracks.isNotEmpty()) {
                item {
                    OutlinedButton(onClick = {
                        audioPlayer.playYouTubeMusicQueue(tracks)
                        onOpenPlayer()
                    }, modifier = Modifier.fillMaxWidth()) { Text("Play playlist (${tracks.size} tracks)") }
                }
            }
        }
    }

    if (showLogin) {
        YouTubeMusicLoginDialog(
            onDismiss = { showLogin = false },
            onCookieCaptured = repository::saveCookie,
            onConnected = {
                signedIn = true
                showLogin = false
                selectedTab = YouTubeMusicTab.FOR_YOU
                loadFeed(YouTubeMusicTab.FOR_YOU, force = true)
            },
        )
    }
}

@Composable
private fun YouTubeMusicPlaylistRow(playlist: YouTubeMusicPlaylist, onOpen: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .liqueedSurface(RoundedCornerShape(18.dp), Liqueed.Control)
            .clickable(onClick = onOpen)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsyncImage(model = playlist.artworkUrl, contentDescription = null,
            modifier = Modifier.size(58.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(playlist.title, style = MaterialTheme.typography.titleSmall, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text(playlist.author.ifBlank { "YouTube Music" }, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            playlist.trackCount?.let { Text(it, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        androidx.compose.material3.Icon(Icons.Default.PlayArrow, contentDescription = "Open playlist",
            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun YouTubeMusicTrackRow(track: YouTubeMusicTrack, onPlay: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .liqueedSurface(RoundedCornerShape(18.dp), Liqueed.Control)
            .clickable(onClick = onPlay)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsyncImage(
            model = track.artworkUrl,
            contentDescription = null,
            modifier = Modifier.size(58.dp).clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.Crop,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (track.album.isNotBlank()) Text(track.album, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        androidx.compose.material3.Icon(Icons.Default.PlayArrow, contentDescription = "Play",
            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
    }
}

@Composable
internal fun YouTubeMusicLoginDialog(
    onDismiss: () -> Unit,
    onCookieCaptured: suspend (String) -> Boolean,
    onConnected: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val submitted = remember { AtomicBoolean(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(18.dp)
                .liqueedSurface(RoundedCornerShape(24.dp), Liqueed.Frosted)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Sign in to YouTube Music", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text("Complete Google sign-in below. Liquid stores the resulting session cookie encrypted with Android Keystore.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            AndroidView(
                modifier = Modifier.fillMaxWidth().height(520.dp).clip(RoundedCornerShape(16.dp)),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView, url: String) {
                                if (Uri.parse(url).host.equals("music.youtube.com", ignoreCase = true)) {
                                    val cookie = CookieManager.getInstance()
                                        .getCookie("https://music.youtube.com").orEmpty()
                                    val authenticated = listOf("SAPISID=", "__Secure-3PAPISID=", "__Secure-1PAPISID=")
                                        .any(cookie::contains)
                                    if (authenticated && submitted.compareAndSet(false, true)) {
                                        CookieManager.getInstance().flush()
                                        scope.launch {
                                            if (onCookieCaptured(cookie)) onConnected()
                                            else {
                                                submitted.set(false)
                                                error = "Google sign-in completed, but YouTube Music did not provide a usable session."
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        loadUrl("https://music.youtube.com/")
                    }
                },
                onRelease = { webView ->
                    webView.stopLoading()
                    webView.destroy()
                },
            )
            Spacer(Modifier.height(2.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Close") }
        }
    }
}
