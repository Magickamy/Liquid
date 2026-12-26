package com.magickamy.liquid.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.magickamy.liquid.R
import com.magickamy.liquid.data.model.HomeSlide
import com.magickamy.liquid.navigation.tvFocusItem
import com.magickamy.liquid.utils.StorageUtils

@Composable
internal fun ForYouRow(navController: NavController, picks: List<HomeSlide>) {
    val context = LocalContext.current
    Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.home_for_you), style = MaterialTheme.typography.titleLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(6.dp)) {
            items(picks, key = { it.key }) { slide ->
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                var focused by remember { mutableStateOf(false) }
                val scale by animateFloatAsState(
                    if (pressed) 0.97f else if (focused) 1.05f else 1f,
                    spring(stiffness = Spring.StiffnessMediumLow), label = "card",
                )
                Column(Modifier.width(120.dp)
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .tvFocusItem("for-you-${slide.key}")
                    .onFocusChanged { focused = it.isFocused }
                    .clickable(interaction, indication = null) {
                        when (slide) {
                            is HomeSlide.MovieSlide -> {
                                StorageUtils.saveMovieToFile(context, slide.movie)
                                navController.navigate("single_movie/${slide.movie.id}")
                            }
                            is HomeSlide.SeriesSlide -> {
                                StorageUtils.saveSeriesToFile(context, slide.series)
                                navController.navigate("single_series/${slide.series.id}")
                            }
                            is HomeSlide.VideoSlide -> Unit
                        }
                    }) {
                    AsyncImage(slide.poster, contentDescription = slide.title, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(12.dp)))
                    Text(slide.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
