package com.buchmory.app.ui.book

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.buchmory.app.data.Memo
import com.buchmory.app.data.MemoPhotos
import com.buchmory.app.data.TextScanner
import com.buchmory.app.ui.components.PagePhoto
import kotlinx.coroutines.launch

/** Dialog to write or edit a memo / quote, optionally with a photo of the page. */
@Composable
fun MemoDialog(
    initial: Memo?,
    defaultPage: Int,
    onDismiss: () -> Unit,
    onSave: (text: String, page: Int?, isQuote: Boolean, photoPath: String?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf(initial?.text ?: "") }
    var page by rememberSaveable {
        mutableStateOf(initial?.page?.toString() ?: defaultPage.takeIf { it > 0 }?.toString() ?: "")
    }
    var isQuote by rememberSaveable { mutableStateOf(initial?.isQuote ?: false) }
    var photo by rememberSaveable { mutableStateOf(initial?.photoPath) }
    var importing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    // Where the camera app is writing the current capture.
    var captureUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }

    /** Photos added in this dialog that aren't saved yet, to clean up on cancel. */
    fun discardUnsaved(keep: String?) {
        val p = photo
        if (p != null && p != initial?.photoPath && p != keep) scope.launch { MemoPhotos.delete(p) }
    }

    fun importPhoto(uri: Uri) {
        importing = true
        error = null
        scope.launch {
            val path = runCatching { MemoPhotos.import(context, uri) }.getOrNull()
            importing = false
            if (path == null) {
                error = "Couldn't use that photo. Try again."
            } else {
                discardUnsaved(keep = null)
                photo = path
            }
            MemoPhotos.clearCaptures(context)
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val uri = captureUri
        if (taken && uri != null) importPhoto(uri) else MemoPhotos.clearCaptures(context)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) importPhoto(uri)
    }

    val dismiss = {
        discardUnsaved(keep = null)
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(if (initial == null) "New memo" else "Edit memo") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val p = photo
                if (p != null) {
                    Box {
                        PagePhoto(p, height = 180.dp)
                        FilledTonalIconButton(
                            onClick = {
                                discardUnsaved(keep = null)
                                photo = null
                            },
                            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(32.dp),
                        ) { Icon(Icons.Filled.Close, contentDescription = "Remove photo", Modifier.size(18.dp)) }
                    }
                }
                if (p != null && TextScanner.ENABLED) {
                    FilledTonalButton(
                        onClick = { picking = true },
                        enabled = !importing,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.TextSnippet, contentDescription = null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pick text from photo")
                    }
                }
                if (importing) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val (_, uri) = MemoPhotos.newCaptureTarget(context)
                            captureUri = uri
                            camera.launch(uri)
                        },
                        enabled = !importing,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.PhotoCamera, contentDescription = null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (photo == null) "Photo" else "Retake")
                    }
                    OutlinedButton(
                        onClick = {
                            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !importing,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Gallery")
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(if (isQuote) "Quote" else "Your thoughts") },
                    placeholder = if (photo != null) { { Text("Optional with a photo") } } else null,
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
                onClick = { onSave(text.trim(), page.toIntOrNull(), isQuote, photo) },
                enabled = !importing && (text.isNotBlank() || photo != null),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } },
    )

    val p = photo
    if (picking && p != null && TextScanner.ENABLED) {
        TextPickerDialog(
            photoPath = p,
            onDismiss = { picking = false },
            onUse = { picked ->
                if (text.isBlank()) {
                    text = picked
                    isQuote = true
                } else {
                    text = text.trimEnd() + "\n\n" + picked
                }
                picking = false
            },
        )
    }
}
