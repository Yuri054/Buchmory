package com.buchmory.app.ui.book

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.buchmory.app.data.Memo

/** Dialog to write or edit a memo / quote. */
@Composable
fun MemoDialog(
    initial: Memo?,
    defaultPage: Int,
    onDismiss: () -> Unit,
    onSave: (text: String, page: Int?, isQuote: Boolean) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial?.text ?: "") }
    var page by rememberSaveable {
        mutableStateOf(initial?.page?.toString() ?: defaultPage.takeIf { it > 0 }?.toString() ?: "")
    }
    var isQuote by rememberSaveable { mutableStateOf(initial?.isQuote ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New memo" else "Edit memo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(if (isQuote) "Quote" else "Your thoughts") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                )
                OutlinedTextField(
                    value = page,
                    onValueChange = { page = it.filter(Char::isDigit).take(6) },
                    label = { Text("Page (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("This is a quote", modifier = Modifier.weight(1f))
                    Switch(checked = isQuote, onCheckedChange = { isQuote = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(text.trim(), page.toIntOrNull(), isQuote) },
                enabled = text.isNotBlank(),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
