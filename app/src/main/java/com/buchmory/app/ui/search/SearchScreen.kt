@file:OptIn(ExperimentalMaterial3Api::class)

package com.buchmory.app.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.automirrored.outlined.ManageSearch
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.buchmory.app.data.BookSearchResult
import com.buchmory.app.data.SearchLanguage
import com.buchmory.app.ui.AppViewModelProvider
import com.buchmory.app.ui.components.BookCover

/** Find a book online (Google Books + Open Library) to add it with its details filled in. */
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onPick: (BookSearchResult) -> Unit,
    onAddManually: () -> Unit,
    viewModel: SearchViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    var languageMenu by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { if (query.isEmpty()) focusRequester.requestFocus() }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    TextField(
                        value = query,
                        onValueChange = viewModel::setQuery,
                        placeholder = { Text("Title, author or ISBN") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                        ),
                        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    )
                },
                actions = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setQuery("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().imePadding()) {
            Box(Modifier.padding(horizontal = 16.dp)) {
                AssistChip(
                    onClick = { languageMenu = true },
                    label = { Text("Language: ${language.label}") },
                    leadingIcon = { Icon(Icons.Outlined.Language, contentDescription = null, Modifier.size(AssistChipDefaults.IconSize)) },
                    trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null, Modifier.size(AssistChipDefaults.IconSize)) },
                )
                DropdownMenu(expanded = languageMenu, onDismissRequest = { languageMenu = false }) {
                    SearchLanguage.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = { viewModel.setLanguage(option); languageMenu = false },
                            leadingIcon = { if (option == language) Icon(Icons.Filled.Check, contentDescription = "Selected") },
                        )
                    }
                }
            }
            Box(Modifier.fillMaxSize()) {
                when (val s = state) {
                    SearchState.Idle -> Message(
                        Icons.AutoMirrored.Outlined.ManageSearch,
                        "Search for a book",
                        "Results come from Google Books and Open Library. Pick one to fill in the details and cover.",
                        onAddManually,
                    )
                    SearchState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    SearchState.NoResults -> Message(
                        Icons.AutoMirrored.Outlined.ManageSearch,
                        "No books found",
                        "Check the spelling or try the author's name or the ISBN.",
                        onAddManually,
                    )
                    is SearchState.Error -> Message(
                        Icons.Outlined.CloudOff,
                        "Couldn't search",
                        "${s.message}. Check your internet connection.",
                        onAddManually,
                        onRetry = viewModel::retry,
                    )
                    is SearchState.Results -> LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                        items(s.books) { book ->
                            ResultItem(book, onClick = { onPick(book) })
                        }
                        item {
                            Column(
                                Modifier.fillMaxWidth().padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    "Can't find your edition?",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TextButton(onClick = onAddManually) { Text("Add it manually") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultItem(book: BookSearchResult, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = { BookCover(book.title, book.coverUrl, width = 48.dp) },
        overlineContent = {
            val details = listOfNotNull(
                book.year?.toString(),
                book.pageCount.takeIf { it > 0 }?.let { "$it pages" },
                book.publisher.takeIf { it.isNotEmpty() },
            )
            if (details.isNotEmpty()) {
                Text(details.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        headlineContent = {
            Text(
                if (book.subtitle.isNotEmpty()) "${book.title}: ${book.subtitle}" else book.title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            if (book.authors.isNotEmpty()) {
                Text(book.authors.joinToString(", "), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
    )
}

@Composable
private fun Message(
    icon: ImageVector,
    title: String,
    body: String,
    onAddManually: () -> Unit,
    onRetry: (() -> Unit)? = null,
) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        if (onRetry != null) {
            OutlinedButton(onClick = onRetry) { Text("Try again") }
            Spacer(Modifier.height(8.dp))
        }
        TextButton(onClick = onAddManually) {
            Icon(Icons.Outlined.EditNote, contentDescription = null, Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Add manually")
        }
    }
}
