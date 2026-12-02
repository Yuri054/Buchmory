package com.buchmory.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs

private val coverPalette = listOf(
    Color(0xFF5B4B8A), Color(0xFF7E5260), Color(0xFF3F6A5C), Color(0xFF8A5A2B),
    Color(0xFF345D8A), Color(0xFF7A4B8A), Color(0xFF5C6B2F), Color(0xFF8A3B3B),
)

/**
 * Shows the book's cover photo, or a coloured placeholder with the title.
 * [coverPath] is a local file or, for search results, an https URL.
 * With [width] null the cover fills the available width in a 2:3 shape.
 */
@Composable
fun BookCover(
    title: String,
    coverPath: String?,
    modifier: Modifier = Modifier,
    width: Dp? = 64.dp,
) {
    val shape = RoundedCornerShape(6.dp)
    val sized = if (width != null) modifier.size(width = width, height = width * 1.5f)
    else modifier.fillMaxWidth().coverAspect()
    Box(modifier = sized.clip(shape)) {
        if (coverPath != null) {
            AsyncImage(
                model = if (coverPath.startsWith("http")) coverPath else File(coverPath),
                contentDescription = "Cover of $title",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val color = coverPalette[abs(title.hashCode()) % coverPalette.size]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(color)
                    .padding(6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    style = if (width != null && width < 56.dp) MaterialTheme.typography.labelSmall
                    else MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

/** A row of five stars. Pass [onRate] to make it editable; tapping the current rating clears it. */
@Composable
fun RatingBar(
    rating: Int,
    modifier: Modifier = Modifier,
    starSize: Dp = 20.dp,
    onRate: ((Int) -> Unit)? = null,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in 1..5) {
            val filled = i <= rating
            val icon = if (filled) Icons.Filled.Star else Icons.Outlined.StarOutline
            val tint = if (filled) Color(0xFFF5B400) else MaterialTheme.colorScheme.outline
            if (onRate != null) {
                IconButton(onClick = { onRate(if (rating == i) 0 else i) }, modifier = Modifier.size(starSize + 16.dp)) {
                    Icon(icon, contentDescription = "$i stars", tint = tint, modifier = Modifier.size(starSize))
                }
            } else {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(starSize))
            }
        }
    }
}

private val dateFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

fun LocalDate.formatted(): String = format(dateFormatter)

fun formatDuration(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m"
        seconds > 0 -> "${seconds}s"
        else -> "0m"
    }
}

/** Keeps cover thumbnails in a book's 2:3 shape inside grids. */
fun Modifier.coverAspect(): Modifier = aspectRatio(2f / 3f)
