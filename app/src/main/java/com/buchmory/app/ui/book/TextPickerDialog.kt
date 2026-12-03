package com.buchmory.app.ui.book

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.buchmory.app.data.PageText
import com.buchmory.app.data.PageTextJoiner
import com.buchmory.app.data.TextScanner
import java.io.File

private sealed interface ScanState {
    data class Reading(val message: String = "Reading the page…") : ScanState
    data class Done(val page: PageText) : ScanState
    data class Failed(val message: String) : ScanState
}

/** Reads the text in a page photo and lets the reader pick the lines to keep. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextPickerDialog(photoPath: String, onDismiss: () -> Unit, onUse: (String) -> Unit) {
    val context = LocalContext.current
    var state by remember { mutableStateOf<ScanState>(ScanState.Reading()) }
    var attempt by remember { mutableIntStateOf(0) }
    var selected by rememberSaveable { mutableStateOf(setOf<Int>()) }
    var listMode by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(photoPath, attempt) {
        state = ScanState.Reading()
        state = try {
            val page = TextScanner.read(context, photoPath) { state = ScanState.Reading(it) }
            if (page.lines.isEmpty()) ScanState.Failed("No text found. Try a sharper, closer photo of the page.")
            else ScanState.Done(page)
        } catch (e: TextScanner.ModelDownloading) {
            ScanState.Failed(e.message ?: "The text reader is still downloading. Try again in a minute.")
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            val code = (e as? com.google.mlkit.common.MlKitException)?.let { " (code ${it.errorCode})" } ?: ""
            ScanState.Failed("Couldn't read the text in this photo.\n\n${e.javaClass.simpleName}$code: ${e.message}")
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Pick text") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Cancel") }
                    },
                    actions = {
                        val s = state
                        if (s is ScanState.Done) {
                            val all = s.page.lines.indices.toSet()
                            TextButton(onClick = { selected = if (selected == all) emptySet() else all }) {
                                Text(if (selected == all) "Clear" else "Select all")
                            }
                        }
                    },
                )
            },
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                when (val s = state) {
                    is ScanState.Reading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(16.dp))
                            Text(s.message)
                        }
                    }
                    is ScanState.Failed -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Outlined.TextSnippet, contentDescription = null, Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(s.message, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(16.dp))
                            Button(onClick = { attempt++ }) { Text("Try again") }
                        }
                    }
                    is ScanState.Done -> {
                        SingleChoiceSegmentedButtonRow(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            SegmentedButton(
                                selected = !listMode,
                                onClick = { listMode = false },
                                shape = SegmentedButtonDefaults.itemShape(0, 2),
                            ) { Text("On the photo") }
                            SegmentedButton(
                                selected = listMode,
                                onClick = { listMode = true },
                                shape = SegmentedButtonDefaults.itemShape(1, 2),
                            ) { Text("As a list") }
                        }
                        val toggle = { i: Int -> selected = if (i in selected) selected - i else selected + i }
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            if (listMode) {
                                LineList(s.page, selected, toggle)
                            } else {
                                PhotoLines(photoPath, s.page, selected, toggle)
                            }
                        }
                        val chosen = s.page.lines.filterIndexed { i, _ -> i in selected }
                        val text = PageTextJoiner.join(chosen)
                        Surface(tonalElevation = 3.dp) {
                            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)) {
                                Text(
                                    text.ifEmpty { "Tap the lines you want to keep." },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (text.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(12.dp))
                                Button(
                                    onClick = { onUse(text) },
                                    enabled = text.isNotEmpty(),
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("Use this text") }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The photo, with a box over each line; tap a box to select it. */
@Composable
private fun PhotoLines(path: String, page: PageText, selected: Set<Int>, onToggle: (Int) -> Unit) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    // Where the photo sits inside the box with ContentScale.Fit.
    val scale = if (size.width == 0) 1f else minOf(size.width / page.width.toFloat(), size.height / page.height.toFloat())
    val dx = (size.width - page.width * scale) / 2f
    val dy = (size.height - page.height * scale) / 2f
    val primary = MaterialTheme.colorScheme.primary
    val slop = with(androidx.compose.ui.platform.LocalDensity.current) { 6.dp.toPx() }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .onSizeChanged { size = it }
            .pointerInput(page, scale, dx, dy) {
                detectTapGestures { tap ->
                    val x = (tap.x - dx) / scale
                    val y = (tap.y - dy) / scale
                    val pad = slop / scale
                    val hit = page.lines.indices.firstOrNull { i ->
                        val l = page.lines[i]
                        x >= l.left - pad && x <= l.right + pad && y >= l.top - pad && y <= l.bottom + pad
                    }
                    if (hit != null) onToggle(hit)
                }
            },
    ) {
        AsyncImage(
            model = File(path),
            contentDescription = "Photo of the page",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        Canvas(Modifier.fillMaxSize()) {
            page.lines.forEachIndexed { i, l ->
                val topLeft = Offset(dx + l.left * scale, dy + l.top * scale)
                val boxSize = Size((l.right - l.left) * scale, (l.bottom - l.top) * scale)
                if (i in selected) {
                    drawRect(primary.copy(alpha = 0.35f), topLeft, boxSize)
                }
                drawRect(primary.copy(alpha = if (i in selected) 1f else 0.5f), topLeft, boxSize, style = Stroke(width = 2f))
            }
        }
    }
}

/** The recognised lines as a checklist, grouped by paragraph. */
@Composable
private fun LineList(page: PageText, selected: Set<Int>, onToggle: (Int) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        itemsIndexed(page.lines) { i, line ->
            if (i > 0 && page.lines[i - 1].block != line.block) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
            }
            Row(
                Modifier.fillMaxWidth().clickable { onToggle(i) }.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Checkbox(checked = i in selected, onCheckedChange = { onToggle(i) })
                Text(line.text, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
