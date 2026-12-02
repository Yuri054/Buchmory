package com.buchmory.app.ui.log

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buchmory.app.data.Book
import com.buchmory.app.data.BookRepository
import com.buchmory.app.data.ReadingSession
import com.buchmory.app.data.position
import com.buchmory.app.data.total
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * State for the "Save reading session" page. Used both to add a new session and,
 * when a session id is given, to edit an existing one.
 */
class LogSessionViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: BookRepository,
) : ViewModel() {
    private val bookId: Long = checkNotNull(savedStateHandle.get<Long>("bookId"))
    private val sessionId: Long = savedStateHandle.get<Long>("sessionId") ?: -1L
    val isEdit: Boolean = sessionId != -1L

    private var original: ReadingSession? = null

    var book by mutableStateOf<Book?>(null)
        private set
    var date by mutableStateOf(LocalDate.now())
    var time by mutableStateOf(LocalTime.now().withSecond(0).withNano(0))
    /** Page (or percent) the session started from. */
    var startPage by mutableStateOf(0)
    /** Page (or percent) reached. */
    var endPage by mutableStateOf(0)
    var includeTime by mutableStateOf(false)
    var hours by mutableStateOf("")
    var minutes by mutableStateOf("")
    var keyboardMode by mutableStateOf(false)

    /** Lowest and highest values the wheel offers. */
    var range by mutableStateOf(0..0)
        private set

    init {
        viewModelScope.launch {
            val b = repository.observeBook(bookId).first() ?: return@launch
            val session = if (isEdit) {
                repository.observeSessions(bookId).firstOrNull()?.firstOrNull { it.id == sessionId }
            } else null
            original = session
            if (session != null) {
                val at = Instant.ofEpochMilli(session.createdAt).atZone(ZoneId.systemDefault())
                date = session.date
                time = at.toLocalTime().withSecond(0).withNano(0)
                startPage = session.startPage
                endPage = session.endPage
                if (session.durationSeconds > 0) {
                    includeTime = true
                    hours = (session.durationSeconds / 3600).takeIf { it > 0 }?.toString() ?: ""
                    minutes = ((session.durationSeconds % 3600) / 60).toString()
                }
            } else {
                startPage = b.currentPage
                endPage = b.currentPage
            }
            val upper = if (b.total > 0) b.total else maxOf(b.currentPage, endPage) + 2000
            range = (if (isEdit) 0 else b.currentPage)..maxOf(upper, endPage)
            book = b
        }
    }

    val pagesRead: Int get() = (endPage - startPage).coerceAtLeast(0)

    val durationSeconds: Long
        get() = if (!includeTime) 0L
        else (hours.toLongOrNull() ?: 0L) * 3600 + (minutes.toLongOrNull() ?: 0L) * 60

    val error: String?
        get() {
            val b = book ?: return null
            return when {
                endPage < startPage -> "Can't be before ${b.position(startPage)}"
                b.total > 0 && endPage > b.total -> "This book ends at ${b.position(b.total)}"
                else -> null
            }
        }

    val canSave: Boolean get() = book != null && error == null && (isEdit || endPage > startPage || durationSeconds > 0)

    fun readItAll() {
        val b = book ?: return
        if (b.total > 0) endPage = b.total
    }

    fun save(onDone: () -> Unit) {
        if (!canSave) return
        val startedAt = LocalDateTime.of(date, time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        viewModelScope.launch {
            val old = original
            if (old != null) {
                repository.updateSession(
                    old,
                    old.copy(
                        date = date,
                        startPage = startPage,
                        endPage = endPage,
                        durationSeconds = durationSeconds,
                        createdAt = startedAt,
                    ),
                )
            } else {
                repository.logReading(bookId, endPage, durationSeconds, date, startedAt)
            }
            onDone()
        }
    }
}
