package com.magickamy.liquid.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.magickamy.liquid.R
import com.magickamy.liquid.data.model.HomeSlide
import com.magickamy.liquid.ui.theme.Liqueed
import com.magickamy.liquid.ui.theme.liqueedSurface
import java.util.Locale

/**
 * Liquid Glass hero with the original portrait poster kept entirely inside the slider card.
 * The poster is slightly enlarged and fades smoothly into the title area on the left.
 */
@Composable
fun LiquidHeroSlide(
    slide: HomeSlide,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val context = LocalContext.current
    val panel = RoundedCornerShape(28.dp)

    Box(modifier.clip(panel)) {
        Box(Modifier.matchParentSize()
            .liqueedSurface(panel, Liqueed.Default.copy(elevation = if (compact) 12.dp else 18.dp))) {
            Box(Modifier.matchParentSize().drawBehind {
                drawRect(Brush.horizontalGradient(
                    0f to Color.Black.copy(alpha = 0.36f),
                    0.62f to Color.Black.copy(alpha = 0.12f),
                    1f to Color.Transparent
                ))
            })
        }

        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(slide.poster)
                // Decode at native source resolution instead of requesting a small thumbnail.
                .size(Size.ORIGINAL)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.CenterEnd,
            modifier = Modifier.align(Alignment.CenterEnd)
                .fillMaxHeight()
                .aspectRatio(2f / 3f, matchHeightConstraintsFirst = true)
                .graphicsLayer {
                    scaleX = 1.16f
                    scaleY = 1.16f
                    transformOrigin = TransformOrigin(1f, 0.5f)
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.horizontalGradient(
                            0f to Color.Transparent,
                            0.58f to Color.Black,
                            1f to Color.Black
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        )

        Box(Modifier.matchParentSize().drawBehind {
            drawRect(Brush.horizontalGradient(
                0f to Color.Black.copy(alpha = 0.24f),
                0.48f to Color.Black.copy(alpha = 0.08f),
                0.78f to Color.Transparent
            ))
        })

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
