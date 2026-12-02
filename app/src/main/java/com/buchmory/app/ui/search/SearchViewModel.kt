package com.buchmory.app.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buchmory.app.data.BookRepository
import com.buchmory.app.data.BookSearchResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest

sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data class Results(val books: List<BookSearchResult>) : SearchState
    data object NoResults : SearchState
    data class Error(val message: String) : SearchState
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(private val repository: BookRepository) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()
    private val retries = MutableStateFlow(0)

    val state: StateFlow<SearchState> = combine(_query.debounce(450), retries) { q, _ -> q.trim() }
        .transformLatest { q ->
            if (q.length < 2) {
                emit(SearchState.Idle)
                return@transformLatest
            }
            emit(SearchState.Loading)
            emit(
                runCatching { repository.searchBooks(q) }.fold(
                    onSuccess = { if (it.isEmpty()) SearchState.NoResults else SearchState.Results(it) },
                    onFailure = { SearchState.Error(it.message ?: "Search failed") },
                ),
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchState.Idle)

    fun setQuery(text: String) { _query.value = text }
    fun retry() { retries.value++ }
}
