package com.buchmory.app.ui.edit

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buchmory.app.data.Book
import com.buchmory.app.data.BookFormat
import com.buchmory.app.data.BookRepository
import com.buchmory.app.data.ProgressUnit
import com.buchmory.app.data.BookSearchResult
import com.buchmory.app.data.ReadingStatus
import com.buchmory.app.data.cleanTags
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import java.time.LocalDate

data class BookForm(
    val title: String = "",
    val author: String = "",
    val publisher: String = "",
    val totalPages: String = "",
    val currentPage: String = "",
    val status: ReadingStatus = ReadingStatus.WANT_TO_READ,
    val rating: Int = 0,
    val review: String = "",
    val startDate: LocalDate? = null,
    val finishDate: LocalDate? = null,
    val coverPath: String? = null,
    val isbn: String = "",
    val description: String = "",
    val targetDate: LocalDate? = null,
    val format: BookFormat = BookFormat.PAPERBACK,
    val progressUnit: ProgressUnit = ProgressUnit.PAGE,
    /** Comma-separated while editing. */
    val tags: String = "",
) {
    val total: Int get() = totalPages.toIntOrNull() ?: 0
    val current: Int get() = currentPage.toIntOrNull() ?: 0
    /** Highest allowed progress value in the chosen unit. */
    private val limit: Int get() = if (progressUnit == ProgressUnit.PERCENT) 100 else total
    val pageError: String?
        get() = if (limit > 0 && current > limit) "Can't be more than $limit" else null
    val isValid: Boolean get() = title.isNotBlank() && pageError == null

    companion object {
        fun from(book: Book) = BookForm(
            title = book.title,
            author = book.author,
            publisher = book.publisher,
            totalPages = book.totalPages.takeIf { it > 0 }?.toString() ?: "",
            currentPage = book.currentPage.takeIf { it > 0 }?.toString() ?: "",
            status = book.status,
            rating = book.rating,
            review = book.review,
            startDate = book.startDate,
            finishDate = book.finishDate,
            coverPath = book.coverPath,
            isbn = book.isbn,
            description = book.description,
            targetDate = book.targetDate,
            format = book.format,
            progressUnit = book.progressUnit,
            tags = book.tags.joinToString(", "),
        )

        fun from(result: BookSearchResult) = BookForm(
            title = result.title,
            author = result.authors.joinToString(", "),
            publisher = result.publisher,
            totalPages = result.pageCount.takeIf { it > 0 }?.toString() ?: "",
            isbn = result.isbn,
            description = result.description,
            tags = result.tags.joinToString(", "),
        )
    }
}

class EditBookViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: BookRepository,
) : ViewModel() {
    private val bookId: Long = savedStateHandle.get<Long>("bookId") ?: -1L
    val isNew: Boolean = bookId == -1L

    private var original: Book? = null
    /** Covers imported during this edit, so unused ones can be cleaned up. */
    private val importedCovers = mutableListOf<String>()

    var form by mutableStateOf(BookForm())
        private set
    var loading by mutableStateOf(!isNew)
        private set
    var coverDownloading by mutableStateOf(false)
        private set

    init {
        val draft = savedStateHandle.get<String>("draft")?.let(BookSearchResult::fromJson)
        if (isNew && draft != null) {
            form = BookForm.from(draft)
            draft.coverUrl?.let(::downloadCover)
        }
        if (!isNew) {
            viewModelScope.launch {
                repository.getBook(bookId)?.let {
                    original = it
                    form = BookForm.from(it)
                }
                loading = false
            }
        }
    }

    fun update(transform: (BookForm) -> BookForm) {
        form = transform(form)
    }

    fun setStatus(status: ReadingStatus) = update { f ->
        val today = LocalDate.now()
        f.copy(
            status = status,
            startDate = if (status == ReadingStatus.READING || status == ReadingStatus.FINISHED) f.startDate ?: today else f.startDate,
            finishDate = if (status == ReadingStatus.FINISHED) f.finishDate ?: today else f.finishDate,
            currentPage = when {
                status != ReadingStatus.FINISHED -> f.currentPage
                f.progressUnit == ProgressUnit.PERCENT -> "100"
                f.total > 0 -> f.totalPages
                else -> f.currentPage
            },
        )
    }

    /** Switching unit converts the current position so progress stays the same. */
    fun setProgressUnit(unit: ProgressUnit) = update { f ->
        if (f.progressUnit == unit) return@update f
        val converted = when {
            f.total <= 0 || f.current == 0 -> f.current
            unit == ProgressUnit.PERCENT -> (f.current * 100 / f.total).coerceAtMost(100)
            else -> f.current * f.total / 100
        }
        f.copy(progressUnit = unit, currentPage = if (converted > 0) converted.toString() else "")
    }

    fun pickCover(uri: Uri) {
        viewModelScope.launch {
            repository.importCover(uri)?.let { path ->
                importedCovers += path
                form = form.copy(coverPath = path)
            }
        }
    }

    private fun downloadCover(url: String) {
        viewModelScope.launch {
            coverDownloading = true
            repository.importCoverFromUrl(url)?.let { path ->
                importedCovers += path
                // Don't override a photo the user picked in the meantime.
                if (form.coverPath == null) form = form.copy(coverPath = path)
            }
            coverDownloading = false
        }
    }

    fun removeCover() = update { it.copy(coverPath = null) }

    fun save(onSaved: (id: Long, isNew: Boolean) -> Unit) {
        val f = form
        if (!f.isValid) return
        viewModelScope.launch {
            val base = original ?: Book(title = f.title)
            val book = base.copy(
                title = f.title.trim(),
                author = f.author.trim(),
                publisher = f.publisher.trim(),
                totalPages = f.total,
                currentPage = f.current,
                status = f.status,
                rating = f.rating,
                review = f.review.trim(),
                startDate = f.startDate,
                finishDate = f.finishDate,
                coverPath = f.coverPath,
                isbn = f.isbn.trim(),
                description = f.description.trim(),
                targetDate = f.targetDate,
                format = f.format,
                progressUnit = f.progressUnit,
                tags = cleanTags(f.tags.split(',')),
            )
            val id = repository.saveBook(book)
            // Remove cover files that are no longer used.
            val stale = importedCovers.filter { it != f.coverPath } +
                listOfNotNull(original?.coverPath?.takeIf { it != f.coverPath })
            stale.forEach { repository.deleteCover(it) }
            importedCovers.clear()
            onSaved(id, isNew)
        }
    }

    override fun onCleared() {
        // Discard covers picked for an edit that was never saved.
        val unused = importedCovers.toList()
        if (unused.isNotEmpty()) {
            MainScope().launch { unused.forEach { repository.deleteCover(it) } }
        }
    }
}
