package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.AppDatabase
import com.example.data.local.BookDao
import com.example.data.local.BookEntity
import com.example.data.local.BookPageEntity
import com.example.data.local.BookmarkEntity
import com.example.data.local.ReaderPreferencesStore
import com.example.data.model.PageSummary
import com.example.data.model.ReaderPreferences
import com.example.data.model.ReaderThemeMode
import com.example.data.parser.EpubParser
import com.example.data.parser.PdfParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class BookRepository(
    private val context: Context,
    private val bookDao: BookDao = AppDatabase.getInstance(context).bookDao(),
    private val prefsStore: ReaderPreferencesStore = ReaderPreferencesStore(context)
) {

    val allBooks: Flow<List<BookEntity>> = bookDao.observeAllBooks()
    val readerPreferences: Flow<ReaderPreferences> = prefsStore.preferencesFlow

    suspend fun ensureSampleBooksSeeded() = withContext(Dispatchers.IO) {
        if (!prefsStore.hasSeededSamples()) {
            SampleBooksSeeder.seedIfEmpty(bookDao)
            prefsStore.markSamplesSeeded()
        }
    }

    fun observeBook(bookId: Long): Flow<BookEntity?> = bookDao.observeBook(bookId)

    suspend fun getBookById(bookId: Long): BookEntity? = withContext(Dispatchers.IO) {
        bookDao.getBookById(bookId)
    }

    suspend fun getPage(bookId: Long, pageIndex: Int): BookPageEntity? = withContext(Dispatchers.IO) {
        bookDao.getPage(bookId, pageIndex)
    }

    suspend fun getPageSummaries(bookId: Long): List<PageSummary> = withContext(Dispatchers.IO) {
        bookDao.getPageSummaries(bookId)
    }

    fun observeBookmarks(bookId: Long): Flow<List<BookmarkEntity>> = bookDao.observeBookmarks(bookId)

    suspend fun toggleBookmark(
        bookId: Long,
        pageIndex: Int,
        paragraphIndex: Int,
        chapterTitle: String,
        paragraphText: String
    ): Boolean = withContext(Dispatchers.IO) {
        val existing = bookDao.findBookmark(bookId, pageIndex, paragraphIndex)
        if (existing != null) {
            bookDao.deleteBookmarkById(existing.id)
            false
        } else {
            val excerpt = paragraphText.trim().take(120)
            bookDao.insertBookmark(
                BookmarkEntity(
                    bookId = bookId,
                    pageIndex = pageIndex,
                    paragraphIndex = paragraphIndex,
                    chapterTitle = chapterTitle,
                    excerpt = excerpt
                )
            )
            true
        }
    }

    suspend fun deleteBookmark(bookmarkId: Long) = withContext(Dispatchers.IO) {
        bookDao.deleteBookmarkById(bookmarkId)
    }

    suspend fun updateReadingProgress(
        bookId: Long,
        pageIndex: Int,
        paragraphIndex: Int,
        globalParagraphPosition: Int,
        totalParagraphs: Int
    ) = withContext(Dispatchers.IO) {
        val safeTotal = totalParagraphs.coerceAtLeast(1)
        val completed = (globalParagraphPosition + 1).coerceIn(1, safeTotal)
        val percent = (completed.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
        bookDao.updateReadingProgress(
            bookId = bookId,
            pageIndex = pageIndex,
            paragraphIndex = paragraphIndex,
            completedParagraphs = completed,
            progressPercent = percent,
            lastReadAt = System.currentTimeMillis()
        )
    }

    suspend fun addReadingTime(bookId: Long, deltaMs: Long) = withContext(Dispatchers.IO) {
        if (deltaMs > 1_000L) {
            bookDao.addReadingTime(bookId, deltaMs)
        }
    }

    suspend fun deleteBook(book: BookEntity) = withContext(Dispatchers.IO) {
        bookDao.deleteBookById(book.id)
        if (book.filePath.isNotBlank()) {
            runCatching { File(book.filePath).delete() }
        }
        if (!book.coverPath.isNullOrBlank()) {
            runCatching { File(book.coverPath).delete() }
        }
    }

    suspend fun importDocument(uri: Uri): Result<BookEntity> = withContext(Dispatchers.IO) {
        try {
            val contentResolver = context.contentResolver
            val displayName = queryFileName(uri) ?: "Tài liệu mới"
            val mimeType = contentResolver.getType(uri).orEmpty().lowercase()

            val booksDir = File(context.filesDir, "books").apply { if (!exists()) mkdirs() }
            val coversDir = File(context.filesDir, "covers").apply { if (!exists()) mkdirs() }

            val extension = when {
                displayName.endsWith(".pdf", ignoreCase = true) || mimeType.contains("pdf") -> "pdf"
                displayName.endsWith(".epub", ignoreCase = true) || mimeType.contains("epub") -> "epub"
                else -> detectExtensionFromHeader(uri)
            } ?: return@withContext Result.failure(
                IllegalArgumentException("Chỉ hỗ trợ tệp PDF hoặc EPUB.")
            )

            val localFile = File(booksDir, "book_${UUID.randomUUID()}.$extension")
            contentResolver.openInputStream(uri)?.use { input ->
                localFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext Result.failure(
                IllegalStateException("Không thể mở tệp đã chọn.")
            )

            val fallbackTitle = displayName
                .substringBeforeLast('.')
                .replace('_', ' ')
                .replace('-', ' ')
                .trim()
                .ifBlank { "Sách mới" }

            val parsed = when (extension) {
                "pdf" -> PdfParser.parse(context, localFile, fallbackTitle, coversDir)
                "epub" -> EpubParser.parse(localFile, fallbackTitle, coversDir)
                else -> throw IllegalArgumentException("Định dạng không được hỗ trợ.")
            }

            val totalParagraphs = parsed.pages.sumOf { it.paragraphs.size }.coerceAtLeast(1)
            val entity = BookEntity(
                title = parsed.title,
                author = parsed.author,
                format = parsed.format.name,
                filePath = parsed.filePath,
                coverPath = parsed.coverPath,
                totalPages = parsed.pages.size,
                totalParagraphs = totalParagraphs,
                addedAt = System.currentTimeMillis(),
                isSample = false
            )
            val newId = bookDao.insertBook(entity)

            var runningParagraphIndex = 0
            val pageEntities = parsed.pages.map { page ->
                val pageEntity = BookPageEntity(
                    bookId = newId,
                    pageIndex = page.pageIndex,
                    chapterTitle = page.chapterTitle,
                    paragraphsJson = BookPageEntity.encodeParagraphs(page.paragraphs),
                    paragraphCount = page.paragraphs.size,
                    startGlobalParagraphIndex = runningParagraphIndex,
                    isImageOnlyPdfPage = page.isImageOnlyPdfPage
                )
                runningParagraphIndex += page.paragraphs.size
                pageEntity
            }
            bookDao.insertPages(pageEntities)

            Result.success(entity.copy(id = newId))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun queryFileName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        } catch (_: Exception) {
            uri.lastPathSegment
        }
    }

    private fun detectExtensionFromHeader(uri: Uri): String? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val header = ByteArray(4)
                val read = stream.read(header)
                if (read >= 4) {
                    val str = String(header, Charsets.US_ASCII)
                    when {
                        str.startsWith("%PDF") -> "pdf"
                        header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() -> "epub"
                        else -> null
                    }
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun updateTheme(mode: ReaderThemeMode) = prefsStore.updateTheme(mode)
    suspend fun updateFontSize(sizeSp: Float) = prefsStore.updateFontSize(sizeSp)
    suspend fun updateLineHeight(multiplier: Float) = prefsStore.updateLineHeight(multiplier)
    suspend fun updateDimAlpha(alpha: Float) = prefsStore.updateDimAlpha(alpha)
    suspend fun updateSpotlightEnabled(enabled: Boolean) = prefsStore.updateSpotlightEnabled(enabled)
}
