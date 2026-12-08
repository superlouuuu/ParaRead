package com.example.data.model

enum class BookFormat(val label: String) {
    PDF("PDF"),
    EPUB("EPUB"),
    SAMPLE("MẪU");

    companion object {
        fun fromString(value: String): BookFormat =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: EPUB
    }
}

enum class ReaderThemeMode {
    PAPER,
    DAY,
    NIGHT;

    companion object {
        fun fromString(value: String?): ReaderThemeMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NIGHT
    }
}

data class ReaderPreferences(
    val themeMode: ReaderThemeMode = ReaderThemeMode.NIGHT,
    val fontSizeSp: Float = 19f,
    val lineHeightMultiplier: Float = 1.65f,
    val dimAlpha: Float = 0.16f,
    val spotlightEnabled: Boolean = true
)

data class ParsedPage(
    val pageIndex: Int,
    val chapterTitle: String,
    val paragraphs: List<String>,
    val isImageOnlyPdfPage: Boolean = false
)

data class ParsedBook(
    val title: String,
    val author: String,
    val format: BookFormat,
    val filePath: String,
    val coverPath: String?,
    val pages: List<ParsedPage>
)

data class PageSummary(
    val pageIndex: Int,
    val chapterTitle: String,
    val paragraphCount: Int
)

enum class LibraryFilter {
    ALL,
    READING,
    FINISHED,
    PDF,
    EPUB
}
