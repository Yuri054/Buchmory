package com.buchmory.app.ui.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.buchmory.app.data.WordEntry
import com.buchmory.app.data.WordNerd
import kotlinx.coroutines.launch

/** Words saved while reading, with a shortcut to add each to Word Nerd. */
@Composable
fun WordList(
    words: List<WordEntry>,
    hasWords: Boolean,
    onOpenWord: (Long) -> Unit,
    onSent: (Long) -> Unit,
) {
    val context = LocalContext.current
    val wordNerd = remember { WordNerd.isInstalled(context) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize()) {
        if (words.isEmpty()) {
            EmptyWords(hasWords)
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(words, key = { it.word.id }) { entry ->
                    WordCard(
                        entry = entry,
                        showSend = wordNerd,
                        onClick = { onOpenWord(entry.word.id) },
                        onSend = {
                            val result = WordNerd.send(context, entry.word, entry.bookTitle, entry.bookAuthor)
                            val problem = WordNerd.message(result)
                            if (problem == null) onSent(entry.word.id)
                            else scope.launch { snackbar.showSnackbar(problem) }
                        },
                    )
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun WordCard(entry: WordEntry, showSend: Boolean, onClick: () -> Unit, onSend: () -> Unit) {
    val w = entry.word
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)) {
            Column(Modifier.weight(1f).padding(top = 4.dp)) {
                Text(
                    w.word,
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                )
                val meta = listOf(w.partOfSpeech, w.pronunciation.takeIf { it.isNotBlank() }?.let { "/$it/" })
                    .filter { !it.isNullOrBlank() }
                    .joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(
                        meta,
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (w.definition.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(w.definition, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                val from = listOfNotNull(entry.bookTitle, w.page?.let { "p. $it" }).joinToString(" · ")
                if (from.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        from,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (showSend) {
                IconButton(onClick = onSend) {
                    if (w.sentAt != null) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = "In Word Nerd. Send again",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(Icons.Outlined.Spellcheck, contentDescription = "Add to Word Nerd")
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyWords(hasWords: Boolean) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Outlined.Spellcheck,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(16.dp))
            Text(if (hasWords) "No words match" else "Collect interesting words", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                if (hasWords) "Try another search."
                else "Met a word worth keeping? Tap “Add word” and its meaning, pronunciation and origin fill in by themselves.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(280.dp),
            )
        }
    }
}
