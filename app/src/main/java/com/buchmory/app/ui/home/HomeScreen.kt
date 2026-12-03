@file:OptIn(ExperimentalMaterial3Api::class)

package com.buchmory.app.ui.home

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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.buchmory.app.data.Book
import com.buchmory.app.data.ProgressUnit
import com.buchmory.app.data.position
import com.buchmory.app.data.progress
import com.buchmory.app.data.total
import com.buchmory.app.ui.AppViewModelProvider
import com.buchmory.app.ui.book.MemoDialog
import com.buchmory.app.ui.components.BookCover
import com.buchmory.app.ui.components.formatDuration
import com.buchmory.app.ui.components.formatted
import java.time.LocalTime
import kotlin.math.abs

@Composable
fun HomeScreen(
    onBookClick: (Long) -> Unit,
    onAddBook: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogReading: (bookId: Long) -> Unit,
    onAddWord: (bookId: Long) -> Unit,
    viewModel: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var notingBookId by rememberSaveable { mutableStateOf<Long?>(null) }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "Buchmory",
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                    )
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddBook,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add book") },
            )
        },
    ) { padding ->
        if (state.loading) return@Scaffold
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        greeting(),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "What did you read today?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                if (state.reading.isEmpty()) {
                    StartReadingCard(hasBooks = state.hasBooks, onAddBook = onAddBook)
                } else {
                    ReadingPager(
                        cards = state.reading,
                        onOpen = onBookClick,
                        onLog = onLogReading,
                        onNote = { notingBookId = it },
                        onWord = onAddWord,
                    )
                }
            }
            item { WeekSummary(state) }
            if (state.upNext.isNotEmpty()) {
                item { UpNext(state.upNext, onBookClick) }
            }
        }
    }

    val notingBook = state.reading.firstOrNull { it.book.id == notingBookId }?.book
    if (notingBook != null) {
        MemoDialog(
            initial = null,
            defaultPage = notingBook.currentPage,
            onDismiss = { notingBookId = null },
            onSave = { text, page, isQuote, photo ->
                viewModel.addMemo(notingBook.id, text, page, isQuote, photo)
                notingBookId = null
            },
        )
    }
}

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    else -> "Good evening"
}

@Composable
private fun ReadingPager(
    cards: List<ReadingCard>,
    onOpen: (Long) -> Unit,
    onLog: (Long) -> Unit,
    onNote: (Long) -> Unit,
    onWord: (Long) -> Unit,
) {
    val pagerState = rememberPagerState { cards.size }
    Column {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = if (cards.size > 1) 32.dp else 16.dp),
            pageSpacing = 12.dp,
            key = { cards[it].book.id },
        ) { page ->
            val card = cards[page]
            ReadingBookCard(
                card,
                onOpen = { onOpen(card.book.id) },
                onLog = { onLog(card.book.id) },
                onNote = { onNote(card.book.id) },
                onWord = { onWord(card.book.id) },
            )
        }
        if (cards.size > 1) {
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                repeat(cards.size) { i ->
                    val selected = pagerState.currentPage == i
                    Surface(
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(horizontal = 3.dp).size(if (selected) 8.dp else 6.dp),
                    ) {}
                }
            }
            Text(
                "You're reading ${cards.size} books",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ReadingBookCard(
    card: ReadingCard,
    onOpen: () -> Unit,
    onLog: () -> Unit,
    onNote: () -> Unit,
    onWord: () -> Unit,
) {
    val book = card.book
    ElevatedCard(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row {
                BookCover(book.title, book.coverPath, width = 92.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    card.day?.let {
                        Text(
                            "Day $it",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        book.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (book.author.isNotBlank()) {
                        Text(
                            book.author,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    book.startDate?.let { InfoLine(Icons.Outlined.Event, "Since ${it.formatted()}") }
                    InfoLine(
                        Icons.AutoMirrored.Outlined.StickyNote2,
                        if (card.memoCount == 1) "1 note" else "${card.memoCount} notes",
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    book.position(book.currentPage),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (book.total > 0) {
                    if (book.progressUnit == ProgressUnit.PAGE) Text(
                        " / ${book.totalPages}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    Text("${(book.progress() * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                }
            }
            if (book.total > 0) {
                LinearProgressIndicator(
                    progress = { book.progress() },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
            }
            card.estimate?.let { e ->
                Text(
                    "Finish in ${e.inWords()} · ${e.dateText(java.time.LocalDate.now())}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            card.daysLeft?.let { left ->
                AssistChip(
                    onClick = onOpen,
                    label = {
                        Text(
                            when {
                                left > 1 -> "$left days remaining"
                                left == 1L -> "1 day remaining"
                                left == 0L -> "Target is today"
                                else -> "${abs(left)} days past target"
                            },
                        )
                    },
                    leadingIcon = { Icon(Icons.Outlined.Event, contentDescription = null, Modifier.size(AssistChipDefaults.IconSize)) },
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onLog, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Bookmark, contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Log")
                }
                OutlinedButton(onClick = onNote, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.EditNote, contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Note")
                }
                OutlinedIconButton(onClick = onWord) {
                    Icon(Icons.Outlined.Spellcheck, contentDescription = "Add a word")
                }
            }
        }
    }
}

@Composable
private fun InfoLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
        Icon(icon, contentDescription = null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StartReadingCard(hasBooks: Boolean, onAddBook: () -> Unit) {
    OutlinedCard(
        onClick = onAddBook,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(24.dp)) {
            Icon(
                Icons.AutoMirrored.Outlined.MenuBook,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                if (hasBooks) "Nothing on the go" else "Add your first book",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                if (hasBooks) "Start a book from your library, or add a new one."
                else "Is there a book you're reading? Search for it, scan its barcode or type it in.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WeekSummary(state: HomeUiState) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SummaryTile(
            icon = Icons.Outlined.LocalFireDepartment,
            value = "${state.streak}",
            label = "day streak",
            modifier = Modifier.weight(1f),
        )
        SummaryTile(
            icon = Icons.AutoMirrored.Outlined.MenuBook,
            value = "${state.pagesThisWeek}",
            label = if (state.secondsThisWeek > 0) {
                "pages · ${formatDuration(state.secondsThisWeek)} this week"
            } else {
                "pages this week"
            },
            modifier = Modifier.weight(1f),
        )
    }
    if (state.yearlyGoal > 0) {
        Spacer(Modifier.height(12.dp))
        Card(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${state.finishedThisYear} of ${state.yearlyGoal} books this year",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
                LinearProgressIndicator(
                    progress = { (state.finishedThisYear.toFloat() / state.yearlyGoal).coerceIn(0f, 1f) },
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun SummaryTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    modifier: Modifier,
) {
    Card(
        modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

@Composable
private fun UpNext(books: List<Book>, onBookClick: (Long) -> Unit) {
    Column {
        Text(
            "Books to read later",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(books, key = { it.id }) { book ->
                Column(
                    Modifier
                        .width(96.dp)
                        .clip(MaterialTheme.shapes.small)
                        .clickable { onBookClick(book.id) },
                ) {
                    BookCover(book.title, book.coverPath, width = 96.dp)
                    Text(
                        book.title,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}
