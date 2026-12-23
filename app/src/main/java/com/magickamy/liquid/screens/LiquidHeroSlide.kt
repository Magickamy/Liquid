package com.magickamy.liquid.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.magickamy.liquid.data.model.HomeSlide
import com.magickamy.liquid.ui.theme.Liqueed
import com.magickamy.liquid.ui.theme.liqueedSurface
import java.util.Locale

/**
 * Liquid Glass hero: a translucent glass panel with the original poster artwork on the right
 * and the title and details on the left. Poster artwork is displayed unchanged.
 */
@Composable
fun LiquidHeroSlide(
    slide: HomeSlide,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val panel = RoundedCornerShape(28.dp)

    Box(modifier) {
        Box(Modifier.matchParentSize()
            .liqueedSurface(panel, Liqueed.Default.copy(elevation = if (compact) 12.dp else 18.dp)))

        AsyncImage(
            model = slide.poster,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.align(Alignment.CenterEnd)
                .fillMaxHeight()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp))
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.Black),
                            startX = 0f,
                            endX = size.width * 0.5f
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        )

        Column(
            Modifier.align(Alignment.CenterStart).fillMaxWidth(if (compact) 0.62f else 0.56f)
                .padding(start = if (compact) 16.dp else 32.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
        ) {
            if (slide.imdb > 0) {
                GlassChip {
                    Icon(Icons.Default.Star, contentDescription = null,
                        tint = Color(0xFFFFCA28), modifier = Modifier.size(13.dp))
                    Text(String.format(Locale.getDefault(), "%.1f", slide.imdb),
                        color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(slideTypeLabel(slide)),
                        color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
                }
            }
            Text(slide.title, color = Color.White, fontWeight = FontWeight.Bold,
                fontSize = if (compact) 22.sp else 34.sp, lineHeight = if (compact) 26.sp else 38.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (slide.genres.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    slide.genres.take(3).forEach { genre ->
                        GlassChip { Text(genre, color = Color.White, fontSize = 12.sp, maxLines = 1) }
                    }
                }
            }
            if (!compact && slide.summary.isNotBlank()) {
                Text(slide.summary, color = Color.White.copy(alpha = 0.80f), fontSize = 14.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 19.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically) { actions() }
        }
    }
}

@Composable
private fun GlassChip(content: @Composable RowScope.() -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier.liqueedSurface(shape, Liqueed.Control.copy(elevation = 0.dp, sampleBackdrop = false), shadow = false)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}
