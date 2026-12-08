package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BookRepository
import com.example.data.local.BookEntity
import com.example.data.local.BookmarkEntity
import com.example.data.model.PageSummary
import com.example.data.model.ReaderPreferences
import com.example.data.model.ReaderThemeMode
import com.example.data.parser.PdfParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class GestureDirection {
    NEXT_PARAGRAPH,
    PREV_PARAGRAPH,
    NEXT_PAGE,
    PREV_PAGE,
    BOOK_START,
    BOOK_FINISHED
}

data class GestureCue(
    val direction: GestureDirection,
    val timestamp: Long = System.currentTimeMillis()
)

data class ReaderUiState(
    val book: BookEntity? = null,
    val currentPageIndex: Int = 0,
    val currentParagraphIndex: Int = 0,
    val chapterTitle: String = "",
    val paragraphs: List<String> = emptyList(),
    val startGlobalParagraphIndex: Int = 0,
    val isImageOnlyPdfPage: Boolean = false,
    val pdfPageBitmap: Bitmap? = null,
    val pageSummaries: List<PageSummary> = emptyList(),
    val bookmarks: List<BookmarkEntity> = emptyList(),
    val isCurrentBookmarked: Boolean = false,
    val preferences: ReaderPreferences = ReaderPreferences(),
    val isLoading: Boolean = true,
    val isFinishedBook: Boolean = false,
    val hasInteracted: Boolean = false,
    val gestureCue: GestureCue? = null,
    val bookmarkMessage: String? = null
) {
    val progressPercent: Float
        get() {
            val total = (book?.totalParagraphs ?: 1).coerceAtLeast(1)
            val currentGlobal = (startGlobalParagraphIndex + currentParagraphIndex + 1).coerceIn(1, total)
            return (currentGlobal.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }
}

class ReaderViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = BookRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private var activeBookId: Long = -1L

    init {
        viewModelScope.launch {
            repository.readerPreferences.collectLatest { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
            }
        }
    }

    fun loadBook(bookId: Long) {
        if (activeBookId == bookId && _uiState.value.book != null) return
        activeBookId = bookId

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val book = repository.getBookById(bookId) ?: run {
                _uiState.update { it.copy(isLoading = false) }
                return@launch
            }
            val summaries = repository.getPageSummaries(bookId)
            val safePageIndex = book.currentPageIndex.coerceIn(0, (book.totalPages - 1).coerceAtLeast(0))

            _uiState.update {
                it.copy(
                    book = book,
                    pageSummaries = summaries,
                    isFinishedBook = false
                )
            }
            loadPageInternal(
                book = book,
                pageIndex = safePageIndex,
                targetParagraphIndex = book.currentParagraphIndex,
                saveProgress = false
            )
        }

        viewModelScope.launch {
            repository.observeBookmarks(bookId).collectLatest { list ->
                _uiState.update { state ->
                    val bookmarked = list.any {
                        it.pageIndex == state.currentPageIndex &&
                            it.paragraphIndex == state.currentParagraphIndex
                    }
                    state.copy(bookmarks = list, isCurrentBookmarked = bookmarked)
                }
            }
        }
    }

    fun nextParagraph() {
        val state = _uiState.value
        val book = state.book ?: return
        if (state.isLoading || state.paragraphs.isEmpty()) return

        val nextPara = state.currentParagraphIndex + 1
        if (nextPara < state.paragraphs.size) {
            updateParagraphInCurrentPage(
                book = book,
                newParagraphIndex = nextPara,
                direction = GestureDirection.NEXT_PARAGRAPH
            )
        } else {
            val nextPage = state.currentPageIndex + 1
            if (nextPage < book.totalPages) {
                viewModelScope.launch {
                    loadPageInternal(
                        book = book,
                        pageIndex = nextPage,
                        targetParagraphIndex = 0,
                        saveProgress = true,
                        cueDirection = GestureDirection.NEXT_PAGE
                    )
                }
            } else {
                // Reached end of book
                _uiState.update {
                    it.copy(
                        isFinishedBook = true,
                        hasInteracted = true,
                        gestureCue = GestureCue(GestureDirection.BOOK_FINISHED)
                    )
                }
                viewModelScope.launch {
                    repository.updateReadingProgress(
                        bookId = book.id,
                        pageIndex = state.currentPageIndex,
                        paragraphIndex = state.currentParagraphIndex,
                        globalParagraphPosition = book.totalParagraphs - 1,
                        totalParagraphs = book.totalParagraphs
                    )
                }
            }
        }
    }

    fun previousParagraph() {
        val state = _uiState.value
        val book = state.book ?: return
        if (state.isLoading || state.paragraphs.isEmpty()) return

        if (state.isFinishedBook) {
            _uiState.update {
                it.copy(
                    isFinishedBook = false,
                    hasInteracted = true,
                    gestureCue = GestureCue(GestureDirection.PREV_PARAGRAPH)
                )
            }
            return
        }

        val prevPara = state.currentParagraphIndex - 1
        if (prevPara >= 0) {
            updateParagraphInCurrentPage(
                book = book,
                newParagraphIndex = prevPara,
                direction = GestureDirection.PREV_PARAGRAPH
            )
        } else {
            val prevPage = state.currentPageIndex - 1
            if (prevPage >= 0) {
                viewModelScope.launch {
                    loadPageInternal(
                        book = book,
                        pageIndex = prevPage,
                        targetParagraphIndex = Int.MAX_VALUE, // jump to last paragraph of previous page
                        saveProgress = true,
                        cueDirection = GestureDirection.PREV_PAGE
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        hasInteracted = true,
                        gestureCue = GestureCue(GestureDirection.BOOK_START)
                    )
                }
            }
        }
    }

    fun selectParagraph(paragraphIndex: Int) {
        val state = _uiState.value
        val book = state.book ?: return
        if (state.isLoading || paragraphIndex !in state.paragraphs.indices) return
        val direction = if (paragraphIndex >= state.currentParagraphIndex) {
            GestureDirection.NEXT_PARAGRAPH
        } else {
            GestureDirection.PREV_PARAGRAPH
        }
        updateParagraphInCurrentPage(
            book = book,
            newParagraphIndex = paragraphIndex,
            direction = direction
        )
    }

    fun jumpToLocation(pageIndex: Int, paragraphIndex: Int = 0) {
        val book = _uiState.value.book ?: return
        val safePage = pageIndex.coerceIn(0, (book.totalPages - 1).coerceAtLeast(0))
        viewModelScope.launch {
            _uiState.update { it.copy(isFinishedBook = false) }
            loadPageInternal(
                book = book,
                pageIndex = safePage,
                targetParagraphIndex = paragraphIndex,
                saveProgress = true
            )
        }
    }

    fun restartBook() {
        jumpToLocation(0, 0)
    }

    fun toggleCurrentBookmark() {
        val state = _uiState.value
        val book = state.book ?: return
        val paragraphText = state.paragraphs.getOrNull(state.currentParagraphIndex) ?: return

        viewModelScope.launch {
            val added = repository.toggleBookmark(
                bookId = book.id,
                pageIndex = state.currentPageIndex,
                paragraphIndex = state.currentParagraphIndex,
                chapterTitle = state.chapterTitle,
                paragraphText = paragraphText
            )
            _uiState.update {
                it.copy(
                    bookmarkMessage = if (added) "Đã lưu dấu trang" else "Đã bỏ dấu trang"
                )
            }
        }
    }

    fun deleteBookmark(bookmarkId: Long) {
        viewModelScope.launch {
            repository.deleteBookmark(bookmarkId)
        }
    }

    fun clearBookmarkMessage() {
        _uiState.update { it.copy(bookmarkMessage = null) }
    }

    fun recordSessionDuration(elapsedMs: Long) {
        val bookId = activeBookId
        if (bookId <= 0L || elapsedMs < 1_000L) return
        viewModelScope.launch {
            repository.addReadingTime(bookId, elapsedMs)
        }
    }

    fun updateTheme(mode: ReaderThemeMode) {
        viewModelScope.launch { repository.updateTheme(mode) }
    }

    fun updateFontSize(sizeSp: Float) {
        viewModelScope.launch { repository.updateFontSize(sizeSp) }
    }

    fun updateLineHeight(multiplier: Float) {
        viewModelScope.launch { repository.updateLineHeight(multiplier) }
    }

    fun updateDimAlpha(alpha: Float) {
        viewModelScope.launch { repository.updateDimAlpha(alpha) }
    }

    fun updateSpotlightEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updateSpotlightEnabled(enabled) }
    }

    private fun updateParagraphInCurrentPage(
        book: BookEntity,
        newParagraphIndex: Int,
        direction: GestureDirection
    ) {
        val state = _uiState.value
        val isBookmarked = state.bookmarks.any {
            it.pageIndex == state.currentPageIndex && it.paragraphIndex == newParagraphIndex
        }
        _uiState.update {
            it.copy(
                currentParagraphIndex = newParagraphIndex,
                isCurrentBookmarked = isBookmarked,
                isFinishedBook = false,
                hasInteracted = true,
                gestureCue = GestureCue(direction)
            )
        }
        viewModelScope.launch {
            repository.updateReadingProgress(
                bookId = book.id,
                pageIndex = state.currentPageIndex,
                paragraphIndex = newParagraphIndex,
                globalParagraphPosition = state.startGlobalParagraphIndex + newParagraphIndex,
                totalParagraphs = book.totalParagraphs
            )
        }
    }

    private suspend fun loadPageInternal(
        book: BookEntity,
        pageIndex: Int,
        targetParagraphIndex: Int,
        saveProgress: Boolean,
        cueDirection: GestureDirection? = null
    ) {
        val pageEntity = repository.getPage(book.id, pageIndex)
        if (pageEntity == null) {
            _uiState.update { it.copy(isLoading = false) }
            return
        }

        val paragraphs = pageEntity.decodeParagraphs()
        val safeParaIndex = if (paragraphs.isEmpty()) {
            0
        } else {
            targetParagraphIndex.coerceIn(0, paragraphs.lastIndex)
        }

        val renderedBitmap = if (pageEntity.isImageOnlyPdfPage && book.filePath.isNotBlank()) {
            withContext(Dispatchers.IO) {
                PdfParser.renderPdfPageBitmap(book.filePath, pageIndex)
            }
        } else {
            null
        }

        _uiState.update { state ->
            val isBookmarked = state.bookmarks.any {
                it.pageIndex == pageIndex && it.paragraphIndex == safeParaIndex
            }
            state.copy(
                currentPageIndex = pageIndex,
                currentParagraphIndex = safeParaIndex,
                chapterTitle = pageEntity.chapterTitle,
                paragraphs = paragraphs,
                startGlobalParagraphIndex = pageEntity.startGlobalParagraphIndex,
                isImageOnlyPdfPage = pageEntity.isImageOnlyPdfPage,
                pdfPageBitmap = renderedBitmap,
                isCurrentBookmarked = isBookmarked,
                isLoading = false,
                hasInteracted = state.hasInteracted || cueDirection != null,
                gestureCue = cueDirection?.let { GestureCue(it) } ?: state.gestureCue
            )
        }

        if (saveProgress) {
            repository.updateReadingProgress(
                bookId = book.id,
                pageIndex = pageIndex,
                paragraphIndex = safeParaIndex,
                globalParagraphPosition = pageEntity.startGlobalParagraphIndex + safeParaIndex,
                totalParagraphs = book.totalParagraphs
            )
        }
    }
}
