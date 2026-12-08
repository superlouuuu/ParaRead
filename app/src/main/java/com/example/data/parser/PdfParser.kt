package com.example.data.parser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.example.data.model.BookFormat
import com.example.data.model.ParsedBook
import com.example.data.model.ParsedPage
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.util.UUID

object PdfParser {

    @Volatile
    private var pdfBoxInitialized = false

    private fun ensureInit(context: Context) {
        if (!pdfBoxInitialized) {
            synchronized(this) {
                if (!pdfBoxInitialized) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    pdfBoxInitialized = true
                }
            }
        }
    }

    fun parse(context: Context, pdfFile: File, fallbackTitle: String, coversDir: File): ParsedBook {
        ensureInit(context)

        val coverPath = renderFirstPageCover(pdfFile, coversDir)
        val pages = mutableListOf<ParsedPage>()
        var title = fallbackTitle
        var author = "Tài liệu PDF"

        PDDocument.load(pdfFile).use { document ->
            val info = document.documentInformation
            val metaTitle = info?.title?.trim()
            val metaAuthor = info?.author?.trim()
            if (!metaTitle.isNullOrBlank() && metaTitle.length <= 120) {
                title = metaTitle
            }
            if (!metaAuthor.isNullOrBlank()) {
                author = metaAuthor
            }

            val totalPages = document.numberOfPages
            val stripper = PDFTextStripper().apply {
                sortByPosition = true
                paragraphStart = "\n<<<PDF_PARA>>>"
                lineSeparator = "\n"
            }

            for (pageNum in 1..totalPages) {
                stripper.startPage = pageNum
                stripper.endPage = pageNum
                val rawText = try {
                    stripper.getText(document) ?: ""
                } catch (_: Exception) {
                    ""
                }

                val paragraphs = extractCleanParagraphs(rawText)
                if (paragraphs.isEmpty()) {
                    // Scanned or image-only PDF page: enable visual PDF page spotlight band fallback
                    pages += ParsedPage(
                        pageIndex = pageNum - 1,
                        chapterTitle = "Trang $pageNum",
                        paragraphs = listOf(
                            "Vùng 1 / 5",
                            "Vùng 2 / 5",
                            "Vùng 3 / 5",
                            "Vùng 4 / 5",
                            "Vùng 5 / 5"
                        ),
                        isImageOnlyPdfPage = true
                    )
                } else {
                    pages += ParsedPage(
                        pageIndex = pageNum - 1,
                        chapterTitle = "Trang $pageNum",
                        paragraphs = paragraphs,
                        isImageOnlyPdfPage = false
                    )
                }
            }
        }

        if (pages.isEmpty()) {
            pages += ParsedPage(
                pageIndex = 0,
                chapterTitle = "Trang 1",
                paragraphs = listOf("Không thể đọc nội dung từ tệp PDF này.")
            )
        }

        return ParsedBook(
            title = title,
            author = author,
            format = BookFormat.PDF,
            filePath = pdfFile.absolutePath,
            coverPath = coverPath,
            pages = pages
        )
    }

    fun renderPdfPageBitmap(pdfFilePath: String, pageIndex: Int, targetWidthPx: Int = 1080): Bitmap? {
        val file = File(pdfFilePath)
        if (!file.exists()) return null
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex < 0 || pageIndex >= renderer.pageCount) return null
                    renderer.openPage(pageIndex).use { page ->
                        val scale = targetWidthPx.toFloat() / page.width.coerceAtLeast(1)
                        val width = targetWidthPx.coerceIn(480, 1440)
                        val height = (page.height * scale).toInt().coerceIn(480, 2200)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun renderFirstPageCover(pdfFile: File, coversDir: File): String? {
        return try {
            val bitmap = renderPdfPageBitmap(pdfFile.absolutePath, pageIndex = 0, targetWidthPx = 420)
                ?: return null
            if (!coversDir.exists()) coversDir.mkdirs()
            val outFile = File(coversDir, "pdf_cover_${UUID.randomUUID()}.jpg")
            outFile.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
            }
            bitmap.recycle()
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    private fun extractCleanParagraphs(rawText: String): List<String> {
        val normalized = rawText.replace("\r\n", "\n").replace("\r", "\n")
        if (normalized.isBlank()) return emptyList()

        // Split primarily by PDFBox paragraph marker or blank lines
        val coarseBlocks = normalized
            .split(Regex("(<<<PDF_PARA>>>|\\n\\s*\\n)+"))
            .map { block ->
                val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
                mergeWrappedLines(lines)
            }
            .flatten()
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.length >= 2 }

        // If the PDF had no blank lines and everything merged into 1 huge chunk, split nicely by sentences
        if (coarseBlocks.size == 1 && coarseBlocks.first().length > 550) {
            return splitIntoBalancedParagraphs(coarseBlocks.first())
        }
        return coarseBlocks
    }

    private fun mergeWrappedLines(lines: List<String>): List<String> {
        if (lines.isEmpty()) return emptyList()
        val result = mutableListOf<String>()
        val buffer = StringBuilder()

        for (i in lines.indices) {
            val line = lines[i]
            if (buffer.isEmpty()) {
                buffer.append(line)
            } else {
                val prev = buffer.toString()
                val endsWithHyphen = prev.endsWith("-") && !prev.endsWith(" -")
                if (endsWithHyphen) {
                    buffer.deleteCharAt(buffer.lastIndex)
                    buffer.append(line)
                } else {
                    buffer.append(' ').append(line)
                }
            }

            // Detect likely paragraph break inside a block: short line ending with terminal punctuation
            val endsSentence = line.endsWith(".") || line.endsWith("!") || line.endsWith("?") || line.endsWith("”") || line.endsWith("\"")
            val isShortLine = line.length < 48
            val nextStartsCapital = i + 1 < lines.size && lines[i + 1].firstOrNull()?.isUpperCase() == true
            if (endsSentence && isShortLine && nextStartsCapital && buffer.length > 90) {
                result += buffer.toString().trim()
                buffer.clear()
            }
        }
        if (buffer.isNotEmpty()) {
            result += buffer.toString().trim()
        }
        return result
    }

    private fun splitIntoBalancedParagraphs(text: String): List<String> {
        val sentences = text.split(Regex("(?<=[.!?…])\\s+"))
        val result = mutableListOf<String>()
        val current = StringBuilder()
        for (sentence in sentences) {
            if (current.length + sentence.length > 360 && current.isNotEmpty()) {
                result += current.toString().trim()
                current.clear()
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(sentence)
        }
        if (current.isNotEmpty()) result += current.toString().trim()
        return result.ifEmpty { listOf(text) }
    }
}
