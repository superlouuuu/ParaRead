package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BookRepository
import com.example.data.local.BookEntity
import com.example.data.model.BookFormat
import com.example.data.model.LibraryFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val allBooks: List<BookEntity> = emptyList(),
    val filteredBooks: List<BookEntity> = emptyList(),
    val continueReadingBook: BookEntity? = null,
    val selectedFilter: LibraryFilter = LibraryFilter.ALL,
    val searchQuery: String = "",
    val isImporting: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = BookRepository(application.applicationContext)

    private val selectedFilter = MutableStateFlow(LibraryFilter.ALL)
    private val searchQuery = MutableStateFlow("")
    private val isImporting = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            repository.ensureSampleBooksSeeded()
        }
    }

    private val filterAndSearch = combine(selectedFilter, searchQuery) { f, q -> f to q }
    private val feedbackState = combine(isImporting, statusMessage, errorMessage) { imp, status, err ->
        Triple(imp, status, err)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.allBooks,
        filterAndSearch,
        feedbackState
    ) { books, (filter, query), (importing, status, error) ->
        val normalizedQuery = query.trim().lowercase()
        val filtered = books.filter { book ->
            val matchesFilter = when (filter) {
                LibraryFilter.ALL -> true
                LibraryFilter.READING -> book.progressPercent > 0f && book.progressPercent < 0.995f
                LibraryFilter.FINISHED -> book.progressPercent >= 0.995f
                LibraryFilter.PDF -> book.format.equals(BookFormat.PDF.name, ignoreCase = true)
                LibraryFilter.EPUB -> book.format.equals(BookFormat.EPUB.name, ignoreCase = true)
            }
            val matchesSearch = normalizedQuery.isEmpty() ||
                book.title.lowercase().contains(normalizedQuery) ||
                book.author.lowercase().contains(normalizedQuery)
            matchesFilter && matchesSearch
        }

        val continueBook = books
            .filter { it.lastReadAt > 0L && it.progressPercent < 0.995f }
            .maxByOrNull { it.lastReadAt }
            ?: books.firstOrNull()

        LibraryUiState(
            allBooks = books,
            filteredBooks = filtered,
            continueReadingBook = continueBook,
            selectedFilter = filter,
            searchQuery = query,
            isImporting = importing,
            statusMessage = status,
            errorMessage = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LibraryUiState()
    )

    fun setFilter(filter: LibraryFilter) {
        selectedFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun importBook(uri: Uri, onImported: (Long) -> Unit = {}) {
        if (isImporting.value) return
        viewModelScope.launch {
            isImporting.value = true
            errorMessage.value = null
            statusMessage.value = null
            val result = repository.importDocument(uri)
            isImporting.value = false
            result.fold(
                onSuccess = { importedBook ->
                    statusMessage.value = "Đã nhập \"${importedBook.title}\" (${importedBook.totalPages} trang)"
                    onImported(importedBook.id)
                },
                onFailure = { throwable ->
                    errorMessage.value = throwable.message ?: "Không thể nhập tệp. Vui lòng thử tệp PDF hoặc EPUB hợp lệ."
                }
            )
        }
    }

    fun deleteBook(book: BookEntity) {
        viewModelScope.launch {
            repository.deleteBook(book)
            statusMessage.value = "Đã xóa \"${book.title}\""
        }
    }

    fun clearFeedback() {
        statusMessage.value = null
        errorMessage.value = null
    }
}
