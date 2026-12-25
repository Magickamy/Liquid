package com.magickamy.liquid.audio.youtube

import android.content.Context
import com.maxrave.kotlinytmusicscraper.YouTube
import com.maxrave.kotlinytmusicscraper.models.SongItem
import com.maxrave.kotlinytmusicscraper.models.VideoItem
import com.maxrave.kotlinytmusicscraper.models.PlaylistItem
import com.maxrave.kotlinytmusicscraper.pages.RelatedPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Liquid-facing adapter over the pinned SimpMusic YouTube Music runtime.
 *
 * The scraper owns InnerTube requests and stream extraction. Liquid owns account storage, UI,
 * queue persistence and Media3 playback. Cookie values are never logged or stored in plain text.
 */
data class YouTubeMusicTrack(
    val videoId: String,
    val title: String,
    val artist: String,
    val album: String,
    val artworkUrl: String,
    val durationMs: Long?,
    val isVideo: Boolean = false,
)

data class YouTubeMusicAlbum(
    val browseId: String,
    val playlistId: String,
    val title: String,
    val artist: String,
    val artworkUrl: String,
    val year: Int?,
)

data class YouTubeMusicPlaylist(
    val id: String,
    val title: String,
    val author: String,
    val artworkUrl: String,
    val trackCount: String?,
)

data class YouTubeMusicStream(
    val url: String,
    val mimeType: String,
    val bitrate: Int,
    val expiresInSeconds: Int,
)

class YouTubeMusicRepository(context: Context) {
    private val appContext = context.applicationContext
    private val scraper = YouTube()
    private val requestMutex = Mutex()

    @Volatile private var forYouCache: Pair<Long, List<YouTubeMusicTrack>>? = null
    @Volatile private var releasesCache: Pair<Long, List<YouTubeMusicTrack>>? = null
    @Volatile private var albumsCache: Pair<Long, List<YouTubeMusicAlbum>>? = null
    @Volatile private var playlistsCache: Pair<Long, List<YouTubeMusicPlaylist>>? = null

    val isSignedIn: Boolean
        get() = !loadCookie().isNullOrBlank()

    private fun loadCookie(): String? =
        com.magickamy.liquid.utils.TokenStore.loadSecure(appContext, COOKIE_KEY)
            ?.takeIf { it.isNotBlank() }

    private fun applySession() {
        scraper.cookie = loadCookie()
    }

    suspend fun saveCookie(cookie: String): Boolean = withContext(Dispatchers.IO) {
        val normalized = cookie.trim().replace(Regex("\\s+"), " ")
        if (normalized.isBlank()) return@withContext false
        val hasGoogleSession = listOf("SAPISID=", "__Secure-3PAPISID=", "__Secure-1PAPISID=")
            .any(normalized::contains)
        if (!hasGoogleSession) return@withContext false
        com.magickamy.liquid.utils.TokenStore.saveSecure(appContext, COOKIE_KEY, normalized)
        requestMutex.withLock { scraper.cookie = normalized }
        invalidateCaches()
        true
    }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        com.magickamy.liquid.utils.TokenStore.clearSecure(appContext, COOKIE_KEY)
        requestMutex.withLock { scraper.cookie = null }
        invalidateCaches()
    }

    suspend fun searchSongs(query: String): List<YouTubeMusicTrack> = withContext(Dispatchers.IO) {
        val term = query.trim()
        if (term.isBlank()) return@withContext emptyList()
        requestMutex.withLock {
            applySession()
            scraper.search(term, YouTube.SearchFilter.FILTER_SONG).getOrThrow().items
                .filterIsInstance<SongItem>()
                .map { it.toLiquidTrack() }
        }
    }

    /** YouTube Music's actual mixed-for-you feed, not the YouTube Data API trending chart. */
    suspend fun forYou(forceRefresh: Boolean = false): List<YouTubeMusicTrack> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        forYouCache?.takeIf { !forceRefresh && now - it.first < HOME_CACHE_MS }?.let { return@withContext it.second }
        requestMutex.withLock {
            val cached = forYouCache
            if (!forceRefresh && cached != null && System.currentTimeMillis() - cached.first < HOME_CACHE_MS) {
                return@withContext cached.second
            }
            applySession()
            // This endpoint is login-gated. getMixedForYou() sets the authenticated WEB_REMIX
            // client; browse() does not, so using browse() here silently returned an empty feed.
            val response = scraper.getMixedForYou().getOrThrow()
            val sections = response.contents
                ?.singleColumnBrowseResultsRenderer
                ?.tabs
                ?.firstOrNull()
                ?.tabRenderer
                ?.content
                ?.sectionListRenderer
                ?.contents
                .orEmpty()
            val tracks = buildList {
                sections.forEach { section ->
                    section.gridRenderer?.items.orEmpty()
                        .mapNotNull { it.musicTwoRowItemRenderer }
                        .forEach { renderer ->
                            when (val item = RelatedPage.fromMusicTwoRowItemRenderer(renderer)) {
                                is SongItem -> add(item.toLiquidTrack())
                                is VideoItem -> add(item.toLiquidTrack())
                                else -> Unit
                            }
                        }
                    section.musicCarouselShelfRenderer?.contents.orEmpty()
                        .forEach { content ->
                            content.musicTwoRowItemRenderer?.let { RelatedPage.fromMusicTwoRowItemRenderer(it) }
                                ?.let { item ->
                                    when (item) {
                                        is SongItem -> add(item.toLiquidTrack())
                                        is VideoItem -> add(item.toLiquidTrack())
                                        else -> Unit
                                    }
                                }
                            content.musicResponsiveListItemRenderer
                                ?.let(RelatedPage::fromMusicResponsiveListItemRenderer)
                                ?.let { add(it.toLiquidTrack()) }
                        }
                    section.musicShelfRenderer?.contents.orEmpty()
                        .forEach { content ->
                            content.musicResponsiveListItemRenderer
                                ?.let(RelatedPage::fromMusicResponsiveListItemRenderer)
                                ?.let { add(it.toLiquidTrack()) }
                        }
                    section.musicPlaylistShelfRenderer?.contents.orEmpty()
                        .forEach { content ->
                            content.musicResponsiveListItemRenderer
                                ?.let(RelatedPage::fromMusicResponsiveListItemRenderer)
                                ?.let { add(it.toLiquidTrack()) }
                        }
                }
            }.distinctBy { it.videoId }.take(MAX_HOME_ITEMS)
            if (tracks.isNotEmpty()) forYouCache = System.currentTimeMillis() to tracks
            tracks
        }
    }

    /** New-release music videos are directly playable; album shelves are exposed separately. */
    suspend fun newReleases(forceRefresh: Boolean = false): List<YouTubeMusicTrack> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        releasesCache?.takeIf { !forceRefresh && now - it.first < RELEASE_CACHE_MS }?.let { return@withContext it.second }
        requestMutex.withLock {
            val cached = releasesCache
            if (!forceRefresh && cached != null && System.currentTimeMillis() - cached.first < RELEASE_CACHE_MS) {
                return@withContext cached.second
            }
            applySession()
            val result = scraper.newRelease().getOrThrow()
            val tracks = result.musicVideo.map { it.toLiquidTrack() }.distinctBy { it.videoId }.take(MAX_HOME_ITEMS)
            val albums = result.released.map { album ->
                YouTubeMusicAlbum(
                    browseId = album.browseId,
                    playlistId = album.playlistId,
                    title = album.title,
                    artist = album.artists.orEmpty().joinToString(", ") { it.name },
                    artworkUrl = album.thumbnail,
                    year = album.year,
                )
            }
            albumsCache = System.currentTimeMillis() to albums
            if (tracks.isNotEmpty()) releasesCache = System.currentTimeMillis() to tracks
            tracks
        }
    }

    suspend fun newReleaseAlbums(): List<YouTubeMusicAlbum> {
        albumsCache?.let { if (System.currentTimeMillis() - it.first < RELEASE_CACHE_MS) return it.second }
        newReleases()
        return albumsCache?.second.orEmpty()
    }

    /** Authenticated library playlists. Cache avoids repeating the account browse request on tab changes. */
    suspend fun libraryPlaylists(forceRefresh: Boolean = false): List<YouTubeMusicPlaylist> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        playlistsCache?.takeIf { !forceRefresh && now - it.first < LIBRARY_CACHE_MS }?.let { return@withContext it.second }
        requestMutex.withLock {
            val cached = playlistsCache
            if (!forceRefresh && cached != null && System.currentTimeMillis() - cached.first < LIBRARY_CACHE_MS) {
                return@withContext cached.second
            }
            check(!loadCookie().isNullOrBlank()) { "Sign in to YouTube Music to view your library." }
            applySession()
            val response = scraper.getLibraryPlaylists().getOrThrow()
            val sections = response.contents
                ?.singleColumnBrowseResultsRenderer
                ?.tabs
                ?.firstOrNull()
                ?.tabRenderer
                ?.content
                ?.sectionListRenderer
                ?.contents
                .orEmpty()
            val playlists = buildList {
                sections.forEach { section ->
                    section.gridRenderer?.items.orEmpty().forEach { item ->
                        item.musicTwoRowItemRenderer
                            ?.let(RelatedPage::fromMusicTwoRowItemRenderer)
                            ?.let { if (it is PlaylistItem) add(it.toLiquidPlaylist()) }
                    }
                    section.musicCarouselShelfRenderer?.contents.orEmpty().forEach { item ->
                        item.musicTwoRowItemRenderer
                            ?.let(RelatedPage::fromMusicTwoRowItemRenderer)
                            ?.let { if (it is PlaylistItem) add(it.toLiquidPlaylist()) }
                    }
                    section.musicPlaylistShelfRenderer?.contents.orEmpty().forEach { item ->
                        item.musicTwoRowItemRenderer
                            ?.let(RelatedPage::fromMusicTwoRowItemRenderer)
                            ?.let { if (it is PlaylistItem) add(it.toLiquidPlaylist()) }
                    }
                }
            }.distinctBy { it.id }.take(MAX_LIBRARY_PLAYLISTS)
            playlistsCache = System.currentTimeMillis() to playlists
            playlists
        }
    }

    /** Keep playlist queues bounded: each YouTube stream URL must be resolved before Media3 starts. */
    suspend fun playlistTracks(playlistId: String, limit: Int = MAX_PLAYLIST_TRACKS): List<YouTubeMusicTrack> =
        withContext(Dispatchers.IO) {
            require(playlistId.isNotBlank()) { "A playlist ID is required." }
            requestMutex.withLock {
                applySession()
                scraper.getPlaylistFullTracks(playlistId).getOrThrow()
                    .take(limit.coerceIn(1, MAX_PLAYLIST_TRACKS))
                    .map { it.toLiquidTrack() }
            }
        }

    /** Resolves a fresh, deciphered audio URL. Never persist the expiring CDN URL as queue identity. */
    suspend fun resolveAudio(videoId: String): YouTubeMusicStream = withContext(Dispatchers.IO) {
        require(videoId.isNotBlank()) { "A YouTube Music video ID is required." }
        requestMutex.withLock {
            applySession()
            val response = scraper.player(videoId).getOrThrow().second
            val data = response.streamingData ?: error("YouTube did not return audio streams.")
            val audioFormats = data.adaptiveFormats
                .filter { it.isAudio && !it.url.isNullOrBlank() }
            val quality = YouTubeMusicSettings.audioQuality(appContext)
            val format = when (quality) {
                YouTubeMusicSettings.AudioQuality.AUTO,
                YouTubeMusicSettings.AudioQuality.HIGH -> audioFormats.maxByOrNull { it.bitrate }
                YouTubeMusicSettings.AudioQuality.NORMAL -> audioFormats.minByOrNull { kotlin.math.abs(it.bitrate - 128_000) }
                YouTubeMusicSettings.AudioQuality.DATA_SAVER -> audioFormats.minByOrNull { it.bitrate }
            } ?: error("No playable audio format was returned.")
            YouTubeMusicStream(
                url = requireNotNull(format.url),
                mimeType = format.mimeType,
                bitrate = format.bitrate,
                expiresInSeconds = data.expiresInSeconds,
            )
        }
    }

    fun invalidateCaches() {
        forYouCache = null
        releasesCache = null
        albumsCache = null
        playlistsCache = null
    }

    private fun PlaylistItem.toLiquidPlaylist() = YouTubeMusicPlaylist(
        id = id,
        title = title,
        author = author?.name.orEmpty(),
        artworkUrl = thumbnail,
        trackCount = songCountText,
    )

    private fun SongItem.toLiquidTrack() = YouTubeMusicTrack(
        videoId = id,
        title = title,
        artist = artists.joinToString(", ") { it.name },
        album = album?.name.orEmpty(),
        artworkUrl = thumbnail,
        durationMs = duration?.toLong()?.times(1000L),
    )

    private fun VideoItem.toLiquidTrack() = YouTubeMusicTrack(
        videoId = id,
        title = title,
        artist = artists.joinToString(", ") { it.name },
        album = album?.name.orEmpty(),
        artworkUrl = thumbnail,
        durationMs = duration?.toLong()?.times(1000L),
        isVideo = true,
    )

    private companion object {
        const val COOKIE_KEY = "youtube_music_cookie"
        const val HOME_CACHE_MS = 15L * 60L * 1000L
        const val RELEASE_CACHE_MS = 6L * 60L * 60L * 1000L
        const val MAX_HOME_ITEMS = 18
        const val MAX_LIBRARY_PLAYLISTS = 60
        const val MAX_PLAYLIST_TRACKS = 20
        const val LIBRARY_CACHE_MS = 5L * 60L * 1000L
    }
}
