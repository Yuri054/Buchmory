package com.buchmory.app.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.buchmory.app.BuchmoryApplication
import com.buchmory.app.data.BookRepository
import com.buchmory.app.ui.book.BookDetailViewModel
import com.buchmory.app.ui.calendar.CalendarViewModel
import com.buchmory.app.ui.edit.EditBookViewModel
import com.buchmory.app.ui.home.HomeViewModel
import com.buchmory.app.ui.library.LibraryViewModel
import com.buchmory.app.ui.log.LogSessionViewModel
import com.buchmory.app.ui.notes.NotesViewModel
import com.buchmory.app.ui.settings.SettingsViewModel
import com.buchmory.app.ui.search.SearchViewModel
import com.buchmory.app.ui.stats.StatsViewModel
import com.buchmory.app.ui.words.WordEditViewModel

object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer { LibraryViewModel(repository()) }
        initializer { BookDetailViewModel(createSavedStateHandle(), repository()) }
        initializer { EditBookViewModel(createSavedStateHandle(), repository()) }
        initializer { CalendarViewModel(repository()) }
        initializer { StatsViewModel(repository()) }
        initializer { SearchViewModel(createSavedStateHandle(), repository(), app().settings) }
        initializer { HomeViewModel(repository(), app().settings) }
        initializer { NotesViewModel(repository()) }
        initializer { WordEditViewModel(createSavedStateHandle(), repository()) }
        initializer { LogSessionViewModel(createSavedStateHandle(), repository()) }
        initializer { SettingsViewModel(app().settings, app().backupManager, app().bookmoryImporter) }
    }
}

private fun CreationExtras.app(): BuchmoryApplication = this[APPLICATION_KEY] as BuchmoryApplication

private fun CreationExtras.repository(): BookRepository = app().repository
