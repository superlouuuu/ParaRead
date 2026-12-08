package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import org.json.JSONArray

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val author: String,
    val format: String,
    val filePath: String,
    val coverPath: String? = null,
    val coverResName: String? = null,
    val totalPages: Int,
    val totalParagraphs: Int,
    val currentPageIndex: Int = 0,
    val currentParagraphIndex: Int = 0,
    val completedParagraphs: Int = 0,
    val progressPercent: Float = 0f,
    val lastReadAt: Long = 0L,
    val addedAt: Long = System.currentTimeMillis(),
    val isSample: Boolean = false,
    val totalReadingTimeMs: Long = 0L
)

@Entity(
    tableName = "book_pages",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["bookId"]),
        Index(value = ["bookId", "pageIndex"], unique = true)
    ]
)
data class BookPageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: Long,
    val pageIndex: Int,
    val chapterTitle: String,
    val paragraphsJson: String,
    val paragraphCount: Int,
    val startGlobalParagraphIndex: Int,
    val isImageOnlyPdfPage: Boolean = false
) {
    fun decodeParagraphs(): List<String> {
        return try {
            val array = JSONArray(paragraphsJson)
            List(array.length()) { idx -> array.optString(idx, "") }
                .filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        fun encodeParagraphs(paragraphs: List<String>): String {
            val array = JSONArray()
            paragraphs.forEach { array.put(it) }
            return array.toString()
        }
    }
}

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["bookId"])]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: Long,
    val pageIndex: Int,
    val paragraphIndex: Int,
    val chapterTitle: String,
    val excerpt: String,
    val createdAt: Long = System.currentTimeMillis()
)
