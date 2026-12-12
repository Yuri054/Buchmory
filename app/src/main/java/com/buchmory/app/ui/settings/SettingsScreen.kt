@file:OptIn(ExperimentalMaterial3Api::class)

package com.buchmory.app.ui.settings

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.buchmory.app.BuildConfig
import com.buchmory.app.data.GildroidManager
import com.buchmory.app.data.SearchLanguage
import com.buchmory.app.data.ThemeMode
import com.buchmory.app.ui.AppViewModelProvider
import java.time.LocalDate

private enum class SettingsDialog { GOAL, LANGUAGE, THEME, CONFIRM_RESTORE }

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onCheckForUpdates: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val settings = viewModel.settings
    val themeMode by settings.themeMode.collectAsStateWithLifecycle()
    val dynamicColor by settings.dynamicColor.collectAsStateWithLifecycle()
    val language by settings.searchLanguage.collectAsStateWithLifecycle()
    val goal by settings.yearlyGoal.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }
    var restoreUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    LaunchedEffect(Unit) { viewModel.messages.collect { snackbar.showSnackbar(it) } }

    // Updates are left to Gildroid Manager when it's installed.
    val context = LocalContext.current
    var managed by remember { mutableStateOf(GildroidManager.isInstalled(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { managed = GildroidManager.isInstalled(context) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let(viewModel::export)
    }
    val bookmoryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importBookmory)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            restoreUri = uri
            dialog = SettingsDialog.CONFIRM_RESTORE
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())

            Section("Reading")
            ListItem(
                modifier = Modifier.clickable { dialog = SettingsDialog.GOAL },
                leadingContent = { Icon(Icons.Outlined.EmojiEvents, contentDescription = null) },
                headlineContent = { Text("Yearly reading goal") },
                supportingContent = { Text(if (goal > 0) "$goal books in ${LocalDate.now().year}" else "No goal set") },
            )
            ListItem(
                modifier = Modifier.clickable { dialog = SettingsDialog.LANGUAGE },
                leadingContent = { Icon(Icons.Outlined.Language, contentDescription = null) },
                headlineContent = { Text("Search language") },
                supportingContent = { Text(language.label) },
            )

            Section("Reminder")
            com.buchmory.app.reminder.StreakReminderSettings()

            Section("Appearance")
            ListItem(
                modifier = Modifier.clickable { dialog = SettingsDialog.THEME },
                leadingContent = { Icon(Icons.Outlined.DarkMode, contentDescription = null) },
                headlineContent = { Text("Theme") },
                supportingContent = { Text(themeMode.label) },
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ListItem(
                    modifier = Modifier.clickable { settings.setDynamicColor(!dynamicColor) },
                    leadingContent = { Icon(Icons.Outlined.Palette, contentDescription = null) },
                    headlineContent = { Text("Dynamic colour") },
                    supportingContent = { Text("Use colours from your wallpaper") },
                    trailingContent = { Switch(checked = dynamicColor, onCheckedChange = settings::setDynamicColor) },
                )
            }

            Section("Backup and restore")
            ListItem(
                modifier = Modifier.clickable(enabled = !busy) {
                    exportLauncher.launch("buchmory-backup-${LocalDate.now()}.zip")
                },
                leadingContent = { Icon(Icons.Outlined.Backup, contentDescription = null) },
                headlineContent = { Text("Back up to a file") },
                supportingContent = { Text("Save books, history, notes and covers, e.g. to Google Drive") },
            )
            ListItem(
                modifier = Modifier.clickable(enabled = !busy) {
                    restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                },
                leadingContent = { Icon(Icons.Outlined.Restore, contentDescription = null) },
                headlineContent = { Text("Restore from a file") },
                supportingContent = { Text("Replaces everything currently in the app") },
            )

            Section("Import")
            ListItem(
                modifier = Modifier.clickable(enabled = !busy) { bookmoryLauncher.launch(arrayOf("*/*")) },
                leadingContent = { Icon(Icons.Outlined.FileDownload, contentDescription = null) },
                headlineContent = { Text("Import from Bookmory") },
                supportingContent = {
                    Text("Choose a .bookmory backup file. Books, reading history, ratings, reviews and tags are added to your library.")
                },
            )

            Section("About")
            ListItem(
                leadingContent = { Icon(Icons.Outlined.Info, contentDescription = null) },
                headlineContent = { Text("Buchmory ${BuildConfig.VERSION_NAME}") },
                supportingContent = { Text("Book data from Google Books and Open Library. Your library stays on this device.") },
            )
            if (managed) {
                ListItem(
                    modifier = Modifier.clickable { GildroidManager.open(context) },
                    leadingContent = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null) },
                    headlineContent = { Text("Updates come from Gildroid Manager") },
                    supportingContent = { Text("Tap to open Gildroid Manager") },
                )
            } else {
                ListItem(
                    modifier = Modifier.clickable(onClick = onCheckForUpdates),
                    leadingContent = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null) },
                    headlineContent = { Text("Check for updates") },
                    supportingContent = { Text("Download and install the latest release") },
                )
            }
        }
    }

    when (dialog) {
        SettingsDialog.GOAL -> GoalDialog(goal, onDismiss = { dialog = null }) {
            settings.setYearlyGoal(it)
            dialog = null
        }
        SettingsDialog.LANGUAGE -> ChoiceDialog(
            title = "Search language",
            options = SearchLanguage.entries,
            selected = language,
            label = { it.label },
            onDismiss = { dialog = null },
            onSelect = { settings.setSearchLanguage(it); dialog = null },
        )
        SettingsDialog.THEME -> ChoiceDialog(
            title = "Theme",
            options = ThemeMode.entries,
            selected = themeMode,
            label = { it.label },
            onDismiss = { dialog = null },
            onSelect = { settings.setThemeMode(it); dialog = null },
        )
        SettingsDialog.CONFIRM_RESTORE -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Restore this backup?") },
            text = { Text("All books, reading history and notes currently in the app will be replaced.") },
            confirmButton = {
                TextButton(onClick = {
                    restoreUri?.let(viewModel::restore)
                    dialog = null
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
        )
        null -> Unit
    }
}

@Composable
private fun Section(title: String) {
    HorizontalDivider(Modifier.padding(top = 8.dp))
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun GoalDialog(current: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf(if (current > 0) current.toString() else "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yearly reading goal") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.filter(Char::isDigit).take(4) },
                label = { Text("Books to finish this year") },
                supportingText = { Text("Leave empty for no goal") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text.toIntOrNull() ?: 0) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = option == selected, role = Role.RadioButton) { onSelect(option) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option == selected, onClick = null)
                        Text(label(option), modifier = Modifier.padding(start = 16.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
