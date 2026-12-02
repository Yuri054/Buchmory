@file:OptIn(ExperimentalMaterial3Api::class)

package com.buchmory.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.buchmory.app.data.SessionEntry
import com.buchmory.app.ui.AppViewModelProvider
import com.buchmory.app.ui.components.BookCover
import com.buchmory.app.ui.components.formatDuration
import com.buchmory.app.ui.components.formatted
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun CalendarScreen(
    onBookClick: (Long) -> Unit,
    viewModel: CalendarViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedEntries = state.byDate[state.selected].orEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Reading calendar") },
                actions = {
                    IconButton(onClick = viewModel::goToToday) {
                        Icon(Icons.Outlined.Today, contentDescription = "Go to today")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                MonthHeader(state.month, viewModel::previousMonth, viewModel::nextMonth)
                Text(
                    "${state.monthDays} days · ${state.monthPages} pages · ${formatDuration(state.monthSeconds)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
                MonthGrid(state.month, state.selected, state.byDate, viewModel::select)
            }
            item {
                Text(
                    state.selected.formatted(),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp),
                )
            }
            if (selectedEntries.isEmpty()) {
                item {
                    Text(
                        "No reading logged on this day.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
            items(selectedEntries, key = { it.session.id }) { entry ->
                SessionEntryItem(entry, onClick = { onBookClick(entry.session.bookId) })
            }
        }
    }
}

@Composable
private fun MonthHeader(month: YearMonth, onPrev: () -> Unit, onNext: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrev) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
        }
        Text(
            month.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale.getDefault())),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    selected: LocalDate,
    byDate: Map<LocalDate, List<SessionEntry>>,
    onSelect: (LocalDate) -> Unit,
) {
    val today = LocalDate.now()
    val leading = month.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value
    val cells: List<LocalDate?> = List(leading) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
    Column(Modifier.padding(horizontal = 12.dp)) {
        Row {
            DayOfWeek.values().forEach { dow ->
                Text(
                    dow.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                )
            }
        }
        cells.chunked(7).forEach { week ->
            Row {
                for (i in 0 until 7) {
                    val date = week.getOrNull(i)
                    Box(Modifier.weight(1f).aspectRatio(0.66f).padding(2.dp)) {
                        if (date != null) {
                            DayCell(
                                date = date,
                                entries = byDate[date].orEmpty(),
                                isSelected = date == selected,
                                isToday = date == today,
                                onClick = { onSelect(date) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    entries: List<SessionEntry>,
    isSelected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .clip(shape)
            .background(if (isSelected) colors.primaryContainer else Color.Transparent)
            .then(if (isToday) Modifier.border(1.5.dp, colors.primary, shape) else Modifier)
            .clickable(onClick = onClick),
    ) {
        // Show the cover of the first book read that day, like a bookshelf calendar.
        entries.firstOrNull()?.let { first ->
            BookCover(
                first.bookTitle,
                first.coverPath,
                width = null,
                modifier = Modifier.align(Alignment.BottomCenter).padding(3.dp),
            )
        }
        Text(
            date.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (entries.isNotEmpty()) Color.White else colors.onSurface,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(4.dp)
                .then(
                    if (entries.isNotEmpty()) {
                        Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 3.dp)
                    } else Modifier,
                ),
        )
        val otherBooks = entries.map { it.session.bookId }.distinct().size - 1
        if (otherBooks > 0) {
            Text(
                "+$otherBooks",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 3.dp),
            )
        }
    }
}

@Composable
private fun SessionEntryItem(entry: SessionEntry, onClick: () -> Unit) {
    val s = entry.session
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = { BookCover(entry.bookTitle, entry.coverPath, width = 40.dp) },
        headlineContent = { Text(entry.bookTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Text(
                buildString {
                    append("p. ${s.startPage} → ${s.endPage} · ${s.pagesRead} pages")
                    if (s.durationSeconds > 0) append(" · ${formatDuration(s.durationSeconds)}")
                },
            )
        },
    )
}
