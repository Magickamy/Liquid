package com.magickamy.liquid.data.repository

import android.content.Context
import com.magickamy.liquid.data.model.FilterType
import com.magickamy.liquid.data.model.HomeSlide
import com.magickamy.liquid.feature.podcasts.data.PodcastDatabase
import com.magickamy.liquid.utils.StorageUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** On-device picks from favourite genres and followed podcasts, renewed each day. */
class Recommendations(private val context: Context) {
    suspend fun today(): List<HomeSlide> = withContext(Dispatchers.IO) {
        val favorites = StorageUtils.loadAllFavorites(context)
        val podcasts = attempt {
            PodcastDatabase.get(context).podcastDao().observeSubscriptions().first()
        }.orEmpty().joinToString(" ") { "${it.title} ${it.description}" }.lowercase()
        if (favorites.isEmpty() && podcasts.isBlank()) return@withContext emptyList()

        val weights = favorites.flatMap { it.genres }.groupingBy { it.id }.eachCount()
        val movies = MovieRepository(context)
        val series = SeriesRepository(context)
        val genres = weights.entries.sortedByDescending { it.value }.take(3).map { it.key }.ifEmpty { listOf(0) }
        val pool = genres.flatMap { genre ->
            val films = listOf(FilterType.DEFAULT, FilterType.BY_IMDB).flatMap { type ->
                attempt { movies.getMovieBatch(0, genre, type).items }.orEmpty()
            }.map { HomeSlide.MovieSlide(it) }
            val shows = attempt { series.getSeries(0, genre, FilterType.DEFAULT) }.orEmpty()
                .map { HomeSlide.SeriesSlide(it) }
            films + shows
        }.distinctBy { it.key }

        val prefs = context.getSharedPreferences("recommendations", Context.MODE_PRIVATE)
        val day = LocalDate.now().toString()
        val newDay = prefs.getString("day", null) != day
        val previous = prefs.getStringSet(if (newDay) "shown" else "previous", emptySet()).orEmpty().toSet()
        val liked = favorites.map { "${it.type == "movie"}:${it.id}" }.toSet()

        fun score(slide: HomeSlide): Double {
            val ids = when (slide) {
                is HomeSlide.MovieSlide -> slide.movie.genres.map { it.id }
                is HomeSlide.SeriesSlide -> slide.series.genres.map { it.id }
                else -> emptyList()
            }
            val taste = ids.sumOf { weights[it] ?: 0 }.toDouble() / favorites.size.coerceAtLeast(1)
            val talk = slide.genres.count { it.isNotBlank() && it.lowercase() in podcasts }
            // Stable within a day, different across days.
            val jitter = kotlin.random.Random((day + slide.key).hashCode()).nextDouble()
            return taste * 2 + talk + slide.imdb / 10 + jitter
        }

        val picks = pool.filter {
            val id = it.key.substringAfter(':')
            it.key !in previous && "${it.key.startsWith("movie")}:$id" !in liked
        }.sortedByDescending(::score).take(15)

        if (picks.isNotEmpty()) prefs.edit().putString("day", day)
            .putStringSet("previous", previous)
            .putStringSet("shown", picks.map { it.key }.toSet()).apply()
        picks
    }

    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}
