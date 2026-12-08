package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.PageSummary
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY CASE WHEN lastReadAt > 0 THEN lastReadAt ELSE addedAt END DESC")
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    fun observeBook(bookId: Long): Flow<BookEntity?>

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    suspend fun getBookById(bookId: Long): BookEntity?

    @Query("SELECT COUNT(*) FROM books")
    suspend fun getBookCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPages(pages: List<BookPageEntity>)

    @Query("SELECT * FROM book_pages WHERE bookId = :bookId AND pageIndex = :pageIndex LIMIT 1")
    suspend fun getPage(bookId: Long, pageIndex: Int): BookPageEntity?

    @Query("SELECT pageIndex, chapterTitle, paragraphCount FROM book_pages WHERE bookId = :bookId ORDER BY pageIndex ASC")
    suspend fun getPageSummaries(bookId: Long): List<PageSummary>

    @Query(
        """
        UPDATE books 
        SET currentPageIndex = :pageIndex,
            currentParagraphIndex = :paragraphIndex,
            completedParagraphs = :completedParagraphs,
            progressPercent = :progressPercent,
            lastReadAt = :lastReadAt
        WHERE id = :bookId
        """
    )
    suspend fun updateReadingProgress(
        bookId: Long,
        pageIndex: Int,
        paragraphIndex: Int,
        completedParagraphs: Int,
        progressPercent: Float,
        lastReadAt: Long
    )

    @Query("UPDATE books SET totalReadingTimeMs = totalReadingTimeMs + :deltaMs WHERE id = :bookId")
    suspend fun addReadingTime(bookId: Long, deltaMs: Long)

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteBookById(bookId: Long)

    @Query("SELECT * FROM bookmarks WHERE bookId = :bookId ORDER BY pageIndex ASC, paragraphIndex ASC")
    fun observeBookmarks(bookId: Long): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE bookId = :bookId AND pageIndex = :pageIndex AND paragraphIndex = :paragraphIndex LIMIT 1")
    suspend fun findBookmark(bookId: Long, pageIndex: Int, paragraphIndex: Int): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Query("DELETE FROM bookmarks WHERE id = :bookmarkId")
    suspend fun deleteBookmarkById(bookmarkId: Long)
}
