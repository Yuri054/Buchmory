
package com.buchmory.app.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.buchmory.app.data.ReadingStatus
import com.buchmory.app.ui.AppViewModelProvider
import com.buchmory.app.ui.components.BookCover
import com.buchmory.app.ui.components.RatingBar
import com.buchmory.app.ui.components.formatDuration
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

/** Yearly reading statistics. Shown inside the Insights tab. */
@Composable
fun StatsContent(
    onBookClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StatsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val y = state.year

    run {
        LazyColumn(
            modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = viewModel::previousYear) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous year")
                    }
                    Text(
                        y.year.toString(),
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = viewModel::nextYear) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next year")
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(Icons.Outlined.EmojiEvents, "Books finished", y.booksFinished.toString(), Modifier.weight(1f))
                    StatTile(Icons.Outlined.AutoStories, "Pages read", y.pagesRead.toString(), Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (y.secondsRead > 0) {
                        StatTile(Icons.Outlined.Schedule, "Reading time", formatDuration(y.secondsRead), Modifier.weight(1f))
                    } else {
                        // No timed sessions: show pace instead of a misleading "0m".
                        val perDay = if (y.daysRead > 0) y.pagesRead / y.daysRead else 0
                        StatTile(Icons.Outlined.Speed, "Pages per reading day", perDay.toString(), Modifier.weight(1f))
                    }
                    StatTile(Icons.Outlined.CalendarMonth, "Days read", y.daysRead.toString(), Modifier.weight(1f))
                }
            }
            item {
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.LocalFireDepartment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${state.currentStreak} day streak",
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                "Longest: ${state.longestStreak} days",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item {
                ChartCard("Pages per month", y.pagesPerMonth)
            }
            item {
                ChartCard("Books finished per month", y.booksPerMonth)
            }
            if (state.finishedThisYear.isNotEmpty()) {
                item {
                    Text("Finished in ${y.year}", style = MaterialTheme.typography.titleMedium)
                    y.averageRating?.let {
                        Text(
                            "Average rating %.1f ★".format(it),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(state.finishedThisYear, key = { it.id }) { book ->
                            Column(Modifier.width(88.dp).clickable { onBookClick(book.id) }) {
                                BookCover(book.title, book.coverPath, width = 88.dp)
                                Text(
                                    book.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                                if (book.rating > 0) RatingBar(book.rating, starSize = 12.dp)
                            }
                        }
                    }
                }
            }
            item { StatusBreakdown(state.statusCounts, state.totalBooks) }
        }
    }
}

@Composable
private fun StatTile(icon: ImageVector, label: String, value: String, modifier: Modifier) {
    Card(
        modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.height(8.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

@Composable
private fun ChartCard(title: String, values: List<Int>) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    "max ${values.maxOrNull() ?: 0}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(12.dp))
            MonthBarChart(values)
        }
    }
}

/** Simple 12-bar chart drawn on a Canvas, one bar per month. */
@Composable
private fun MonthBarChart(values: List<Int>) {
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Column {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val slot = size.width / 12f
            val barWidth = slot * 0.6f
            val radius = CornerRadius(4.dp.toPx())
            values.forEachIndexed { i, v ->
                val left = i * slot + (slot - barWidth) / 2f
                drawRoundRect(trackColor, Offset(left, 0f), Size(barWidth, size.height), radius)
                val h = size.height * v / max
                if (h > 0f) {
                    drawRoundRect(barColor, Offset(left, size.height - h), Size(barWidth, h), radius)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Month.values().forEach { m ->
                Text(
                    m.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun StatusBreakdown(counts: Map<ReadingStatus, Int>, total: Int) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Library · $total books", style = MaterialTheme.typography.titleMedium)
            }
            ReadingStatus.entries.forEach { status ->
                val n = counts[status] ?: 0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(status.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(110.dp))
                    LinearProgressIndicator(
                        progress = { if (total == 0) 0f else n.toFloat() / total },
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        n.toString(),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(36.dp),
                    )
                }
            }
        }
    }
}
