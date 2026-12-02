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
import com.buchmory.app.ui.library.LibraryViewModel
import com.buchmory.app.ui.search.SearchViewModel
import com.buchmory.app.ui.stats.StatsViewModel

object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer { LibraryViewModel(repository()) }
        initializer { BookDetailViewModel(createSavedStateHandle(), repository()) }
        initializer { EditBookViewModel(createSavedStateHandle(), repository()) }
        initializer { CalendarViewModel(repository()) }
        initializer { StatsViewModel(repository()) }
        initializer { SearchViewModel(repository()) }
    }
}

private fun CreationExtras.repository(): BookRepository =
    (this[APPLICATION_KEY] as BuchmoryApplication).repository
