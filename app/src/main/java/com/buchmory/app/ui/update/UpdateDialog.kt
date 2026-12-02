package com.buchmory.app.ui.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.buchmory.app.BuildConfig
import com.buchmory.app.data.AppUpdater
import com.buchmory.app.data.UpdateState

/** Shows update checks, downloads and the install step. */
@Composable
fun UpdateDialog(updater: AppUpdater) {
    val show by updater.showDialog.collectAsStateWithLifecycle()
    val state by updater.state.collectAsStateWithLifecycle()
    if (!show) return

    val s = state
    AlertDialog(
        onDismissRequest = updater::dismiss,
        icon = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null) },
        title = {
            Text(
                when (s) {
                    is UpdateState.Available -> "Update available"
                    is UpdateState.Downloading -> "Downloading update"
                    is UpdateState.ReadyToInstall -> "Ready to install"
                    UpdateState.UpToDate -> "You're up to date"
                    is UpdateState.Failed -> "Update problem"
                    else -> "Checking for updates"
                },
            )
        },
        text = {
            Column {
                when (s) {
                    is UpdateState.Available -> {
                        Text("Buchmory ${s.release.version} is out. You have ${BuildConfig.VERSION_NAME}.")
                        val notes = s.release.notes.lines()
                            .filter { it.trimStart().startsWith("- ") }
                            .joinToString("\n") { "• " + it.trimStart().removePrefix("- ") }
                        if (notes.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                notes,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState()),
                            )
                        }
                    }
                    is UpdateState.Downloading -> {
                        Text("Buchmory ${s.release.version}")
                        Spacer(Modifier.height(16.dp))
                        val p = s.progress
                        if (p != null) {
                            LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                        } else {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                    }
                    is UpdateState.ReadyToInstall -> Text(
                        if (updater.canInstall()) {
                            "Tap Install, then confirm in Android's installer. Your library is kept."
                        } else {
                            "Allow Buchmory to install apps in the settings that opened, then come back and tap Install."
                        },
                    )
                    UpdateState.UpToDate -> Text("Buchmory ${BuildConfig.VERSION_NAME} is the latest version.")
                    is UpdateState.Failed -> Text(s.message)
                    else -> LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            when (s) {
                is UpdateState.Available -> TextButton(onClick = { updater.download(s.release) }) { Text("Update") }
                is UpdateState.ReadyToInstall -> TextButton(onClick = { updater.install(s.file) }) { Text("Install") }
                is UpdateState.Failed -> TextButton(onClick = { updater.check(silent = false) }) { Text("Try again") }
                is UpdateState.Downloading, UpdateState.Checking -> Unit
                else -> TextButton(onClick = updater::dismiss) { Text("OK") }
            }
        },
        dismissButton = {
            when (s) {
                is UpdateState.Available, is UpdateState.ReadyToInstall, is UpdateState.Failed ->
                    TextButton(onClick = updater::dismiss) { Text("Later") }
                is UpdateState.Downloading, UpdateState.Checking ->
                    TextButton(onClick = updater::dismiss) { Text("Hide") }
                else -> Unit
            }
        },
    )
}
