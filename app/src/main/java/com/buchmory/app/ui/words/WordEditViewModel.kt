package com.buchmory.app.ui.words

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buchmory.app.data.Book
import com.buchmory.app.data.BookRepository
import com.buchmory.app.data.SavedWord
import com.buchmory.app.data.WordSense
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class WordField { PRONUNCIATION, PART_OF_SPEECH, DEFINITION, EXAMPLE, ORIGIN }

sealed interface LookupStatus {
    data object Idle : LookupStatus
    data object Loading : LookupStatus
    data object Found : LookupStatus
    data object NotFound : LookupStatus
    data object Failed : LookupStatus
}

data class WordForm(
    val word: String = "",
    val fields: Map<WordField, String> = emptyMap(),
    val bookId: Long? = null,
    val page: String = "",
) {
    operator fun get(f: WordField) = fields[f].orEmpty()
}

data class WordEditUiState(
    val isNew: Boolean = true,
    val loading: Boolean = true,
    val form: WordForm = WordForm(),
    val lookup: LookupStatus = LookupStatus.Idle,
    val senses: List<WordSense> = emptyList(),
    val selectedSense: Int = -1,
    val sentAt: Long? = null,
) {
    val canSave get() = form.word.isNotBlank()
}

/** What the screen should do after a save. */
data class SavedEvent(val word: SavedWord, val bookTitle: String?, val bookAuthor: String?, val send: Boolean)

class WordEditViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: BookRepository,
) : ViewModel() {
    private val wordId: Long = savedStateHandle.get<Long>("wordId") ?: -1L
    private val initialBookId: Long = savedStateHandle.get<Long>("bookId") ?: -1L

    private val _state = MutableStateFlow(WordEditUiState(isNew = wordId < 0))
    val uiState: StateFlow<WordEditUiState> = _state.asStateFlow()

    val books: StateFlow<List<Book>> = repository.observeBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _events = Channel<SavedEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()
    private val _closed = Channel<Unit>(Channel.BUFFERED)
    val closed = _closed.receiveAsFlow()

    /** Fields filled from the dictionary (not typed), which a new lookup may replace. */
    private val autoFilled = mutableSetOf<WordField>()
    private var lookupJob: Job? = null
    private var original: SavedWord? = null

    init {
        viewModelScope.launch {
            if (wordId >= 0) {
                val w = repository.getWord(wordId)
                original = w
                if (w != null) {
                    _state.value = WordEditUiState(
                        isNew = false,
                        loading = false,
                        form = WordForm(
                            word = w.word,
                            fields = mapOf(
                                WordField.PRONUNCIATION to w.pronunciation,
                                WordField.PART_OF_SPEECH to w.partOfSpeech,
                                WordField.DEFINITION to w.definition,
                                WordField.EXAMPLE to w.example,
                                WordField.ORIGIN to w.origin,
                            ),
                            bookId = w.bookId,
                            page = w.page?.toString().orEmpty(),
                        ),
                        sentAt = w.sentAt,
                    )
                    return@launch
                }
            }
            val book = initialBookId.takeIf { it >= 0 }?.let { repository.getBook(it) }
            _state.update {
                it.copy(
                    loading = false,
                    form = it.form.copy(
                        bookId = book?.id,
                        page = book?.currentPage?.takeIf { p -> p > 0 }?.toString().orEmpty(),
                    ),
                )
            }
        }
    }

    fun setWord(value: String) {
        val changed = value.trim() != _state.value.form.word.trim()
        _state.update { it.copy(form = it.form.copy(word = value)) }
        // Look new words up automatically once typing pauses.
        if (changed && _state.value.isNew) lookUp(delayMs = 800, replaceTyped = false)
    }

    fun setField(field: WordField, value: String) {
        autoFilled -= field
        _state.update { it.copy(form = it.form.copy(fields = it.form.fields + (field to value))) }
    }

    fun setBook(id: Long?) = _state.update { it.copy(form = it.form.copy(bookId = id)) }
    fun setPage(value: String) = _state.update { it.copy(form = it.form.copy(page = value.filter(Char::isDigit).take(5))) }

    /**
     * Looks the word up online. Fills empty fields and ones filled by an
     * earlier lookup; with [replaceTyped] it also replaces what was typed.
     */
    fun lookUp(delayMs: Long = 0, replaceTyped: Boolean = true) {
        lookupJob?.cancel()
        val word = _state.value.form.word.trim()
        if (word.length < 2) {
            _state.update { it.copy(lookup = LookupStatus.Idle, senses = emptyList(), selectedSense = -1) }
            return
        }
        lookupJob = viewModelScope.launch {
            delay(delayMs)
            _state.update { it.copy(lookup = LookupStatus.Loading) }
            val result = runCatching { repository.lookUpWord(word) }.getOrNull()
            if (_state.value.form.word.trim() != word) return@launch
            if (result == null) {
                _state.update { it.copy(lookup = LookupStatus.Failed) }
                return@launch
            }
            if (result.isEmpty) {
                _state.update { it.copy(lookup = LookupStatus.NotFound, senses = emptyList(), selectedSense = -1) }
                return@launch
            }
            // The example is often a sentence copied from the book, so a lookup never replaces it.
            if (replaceTyped) autoFilled += WordField.entries - WordField.EXAMPLE
            val sense = result.senses.firstOrNull()
            fill(WordField.PRONUNCIATION, result.pronunciation)
            fill(WordField.ORIGIN, result.origin)
            if (sense != null) applySense(sense)
            _state.update {
                it.copy(lookup = LookupStatus.Found, senses = result.senses, selectedSense = if (sense != null) 0 else -1)
            }
        }
    }

    /** Use another of the dictionary's meanings. */
    fun chooseSense(index: Int) {
        val sense = _state.value.senses.getOrNull(index) ?: return
        autoFilled += setOf(WordField.PART_OF_SPEECH, WordField.DEFINITION)
        applySense(sense)
        _state.update { it.copy(selectedSense = index) }
    }

    private fun applySense(sense: WordSense) {
        fill(WordField.PART_OF_SPEECH, sense.partOfSpeech)
        fill(WordField.DEFINITION, sense.definition)
        // Keep a sentence the reader copied from their book; otherwise use the dictionary's.
        fill(WordField.EXAMPLE, sense.example, keepIfTyped = true)
    }

    private fun fill(field: WordField, value: String, keepIfTyped: Boolean = false) {
        val current = _state.value.form[field]
        val replaceable = current.isBlank() || field in autoFilled
        if (!replaceable || (keepIfTyped && current.isNotBlank() && field !in autoFilled)) return
        if (value.isBlank() && current.isNotBlank() && field !in autoFilled) return
        autoFilled += field
        _state.update { it.copy(form = it.form.copy(fields = it.form.fields + (field to value))) }
    }

    fun save(sendToWordNerd: Boolean) {
        val s = _state.value
        if (!s.canSave) return
        viewModelScope.launch {
            val f = s.form
            val word = (original ?: SavedWord(word = "")).copy(
                bookId = f.bookId,
                word = f.word.trim(),
                pronunciation = f[WordField.PRONUNCIATION].trim().trim('/'),
                partOfSpeech = f[WordField.PART_OF_SPEECH].trim().lowercase(),
                definition = f[WordField.DEFINITION].trim(),
                example = f[WordField.EXAMPLE].trim(),
                origin = f[WordField.ORIGIN].trim(),
                page = f.page.toIntOrNull(),
            )
            val id = repository.saveWord(word)
            val book = f.bookId?.let { repository.getBook(it) }
            _events.send(SavedEvent(word.copy(id = id), book?.title, book?.author, sendToWordNerd))
        }
    }

    fun markSent(id: Long) = viewModelScope.launch { repository.markWordSent(id) }

    fun delete() {
        val w = original ?: return
        viewModelScope.launch {
            repository.deleteWord(w)
            _closed.send(Unit)
        }
    }
}
