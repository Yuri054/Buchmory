package com.buchmory.app.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buchmory.app.data.AppSettings
import com.buchmory.app.data.BackupManager
import com.buchmory.app.data.BookmoryImporter
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class SettingsViewModel(
    val settings: AppSettings,
    private val backup: BackupManager,
    private val bookmory: BookmoryImporter,
) : ViewModel() {
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun export(uri: Uri) = perform("Backup failed") {
        val s = backup.export(uri)
        "Backed up ${s.books} books, ${s.sessions} sessions, ${s.memos} notes and ${s.words} words"
    }

    fun restore(uri: Uri) = perform("Restore failed") {
        val s = backup.restore(uri)
        "Restored ${s.books} books, ${s.sessions} sessions, ${s.memos} notes and ${s.words} words"
    }

    fun importBookmory(uri: Uri) = perform("Import failed") {
        val r = bookmory.import(uri)
        buildString {
            append("Imported ${r.books} books, ${r.sessions} sessions")
            if (r.notes > 0) append(" and ${r.notes} notes")
            if (r.skipped > 0) append(" · ${r.skipped} already in your library")
        }
    }

    private fun perform(failure: String, block: suspend () -> String) {
        viewModelScope.launch {
            _busy.value = true
            val message = runCatching { block() }.getOrElse { "$failure: ${it.message ?: it.javaClass.simpleName}" }
            _busy.value = false
            _messages.send(message)
        }
    }
}
