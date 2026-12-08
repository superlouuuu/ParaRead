package com.example.data.parser

import android.os.Build
import android.text.Html
import android.util.Xml
import com.example.data.model.BookFormat
import com.example.data.model.ParsedBook
import com.example.data.model.ParsedPage
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.InputStream
import java.net.URLDecoder
import java.util.UUID
import java.util.zip.ZipFile

object EpubParser {

    private data class OpfMetadata(
        val title: String?,
        val author: String?,
        val coverId: String?,
        val manifest: Map<String, ManifestItem>,
        val spineIds: List<String>
    )

    private data class ManifestItem(
        val id: String,
        val href: String,
        val mediaType: String,
        val properties: String
    )

    fun parse(epubFile: File, fallbackTitle: String, coversDir: File): ParsedBook {
        ZipFile(epubFile).use { zip ->
            val opfPath = findOpfPath(zip)
            val opfBaseDir = opfPath?.substringBeforeLast('/', "") ?: ""
            val opfData = opfPath?.let { path ->
                findEntry(zip, path)?.let { entry ->
                    zip.getInputStream(entry).use { parseOpf(it) }
                }
            }

            val title = opfData?.title?.takeIf { it.isNotBlank() } ?: fallbackTitle
            val author = opfData?.author?.takeIf { it.isNotBlank() } ?: "Không rõ tác giả"

            // Extract cover image if available
            val coverPath = extractCoverImage(zip, opfData, opfBaseDir, coversDir)

            // Collect HTML entries in reading spine order
            val htmlPaths = mutableListOf<String>()
            if (opfData != null && opfData.spineIds.isNotEmpty()) {
                opfData.spineIds.forEach { idRef ->
                    val item = opfData.manifest[idRef]
                    if (item != null && (item.mediaType.contains("html", ignoreCase = true) ||
                                item.href.endsWith(".xhtml", true) ||
                                item.href.endsWith(".html", true) ||
                                item.href.endsWith(".htm", true))
                    ) {
                        htmlPaths += resolvePath(opfBaseDir, item.href)
                    }
                }
            }

            if (htmlPaths.isEmpty()) {
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    val name = entry.name
                    if (!entry.isDirectory &&
                        (name.endsWith(".xhtml", true) || name.endsWith(".html", true) || name.endsWith(".htm", true)) &&
                        !name.contains("nav", ignoreCase = true) &&
                        !name.contains("toc", ignoreCase = true)
                    ) {
                        htmlPaths += name
                    }
                }
                htmlPaths.sort()
            }

            val pages = mutableListOf<ParsedPage>()
            var chapterCounter = 0

            htmlPaths.forEach { path ->
                val entry = findEntry(zip, path) ?: return@forEach
                val html = zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
                val (detectedHeading, paragraphs) = extractParagraphsFromHtml(html)
                if (paragraphs.isEmpty()) return@forEach

                chapterCounter++
                val chapterTitle = detectedHeading?.takeIf { it.isNotBlank() } ?: "Chương $chapterCounter"

                // Segment long chapters into balanced reading pages (~6 paragraphs or ~1500 chars)
                val pageChunks = paginateParagraphs(paragraphs, maxParagraphsPerPage = 7, maxCharsPerPage = 1600)
                pageChunks.forEach { chunk ->
                    pages += ParsedPage(
                        pageIndex = pages.size,
                        chapterTitle = chapterTitle,
                        paragraphs = chunk
                    )
                }
            }

            if (pages.isEmpty()) {
                pages += ParsedPage(
                    pageIndex = 0,
                    chapterTitle = title,
                    paragraphs = listOf("Không tìm thấy nội dung văn bản có thể hiển thị trong tệp EPUB này.")
                )
            }

            return ParsedBook(
                title = title,
                author = author,
                format = BookFormat.EPUB,
                filePath = epubFile.absolutePath,
                coverPath = coverPath,
                pages = pages
            )
        }
    }

    private fun findOpfPath(zip: ZipFile): String? {
        val containerEntry = findEntry(zip, "META-INF/container.xml")
        if (containerEntry != null) {
            try {
                zip.getInputStream(containerEntry).use { stream ->
                    val parser = Xml.newPullParser()
                    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                    parser.setInput(stream, "UTF-8")
                    var event = parser.eventType
                    while (event != XmlPullParser.END_DOCUMENT) {
                        if (event == XmlPullParser.START_TAG && parser.name.endsWith("rootfile")) {
                            val fullPath = parser.getAttributeValue(null, "full-path")
                            if (!fullPath.isNullOrBlank()) return fullPath
                        }
                        event = parser.next()
                    }
                }
            } catch (_: Exception) {
                // Fall back to searching for .opf
            }
        }
        val entries = zip.entries()
        while (entries.hasMoreElements()) {
            val e = entries.nextElement()
            if (e.name.endsWith(".opf", ignoreCase = true)) return e.name
        }
        return null
    }

    private fun parseOpf(stream: InputStream): OpfMetadata {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(stream, "UTF-8")

        var title: String? = null
        var author: String? = null
        var coverId: String? = null
        val manifest = LinkedHashMap<String, ManifestItem>()
        val spineIds = mutableListOf<String>()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                val tag = parser.name.lowercase()
                when {
                    tag == "dc:title" || tag == "title" -> {
                        val text = safeNextText(parser).trim()
                        if (title == null && text.isNotBlank()) title = text
                    }
                    tag == "dc:creator" || tag == "creator" -> {
                        val text = safeNextText(parser).trim()
                        if (author == null && text.isNotBlank()) author = text
                    }
                    tag == "meta" -> {
                        val nameAttr = parser.getAttributeValue(null, "name")
                        val contentAttr = parser.getAttributeValue(null, "content")
                        if (nameAttr.equals("cover", ignoreCase = true) && !contentAttr.isNullOrBlank()) {
                            coverId = contentAttr
                        }
                    }
                    tag == "item" -> {
                        val id = parser.getAttributeValue(null, "id").orEmpty()
                        val href = parser.getAttributeValue(null, "href").orEmpty()
                        val mediaType = parser.getAttributeValue(null, "media-type").orEmpty()
                        val properties = parser.getAttributeValue(null, "properties").orEmpty()
                        if (id.isNotBlank() && href.isNotBlank()) {
                            manifest[id] = ManifestItem(id, href, mediaType, properties)
                        }
                    }
                    tag == "itemref" -> {
                        val idref = parser.getAttributeValue(null, "idref")
                        val linear = parser.getAttributeValue(null, "linear")
                        if (!idref.isNullOrBlank() && !linear.equals("no", ignoreCase = true)) {
                            spineIds += idref
                        }
                    }
                }
            }
            event = parser.next()
        }

        return OpfMetadata(title, author, coverId, manifest, spineIds)
    }

    private fun extractCoverImage(
        zip: ZipFile,
        opfData: OpfMetadata?,
        opfBaseDir: String,
        coversDir: File
    ): String? {
        if (opfData == null) return null
        val coverItem = opfData.coverId?.let { opfData.manifest[it] }
            ?: opfData.manifest.values.firstOrNull { it.properties.contains("cover-image", ignoreCase = true) }
            ?: opfData.manifest.values.firstOrNull {
                it.mediaType.startsWith("image/") &&
                    (it.id.contains("cover", ignoreCase = true) || it.href.contains("cover", ignoreCase = true))
            }
            ?: return null

        val entryPath = resolvePath(opfBaseDir, coverItem.href)
        val entry = findEntry(zip, entryPath) ?: return null

        return try {
            if (!coversDir.exists()) coversDir.mkdirs()
            val ext = coverItem.href.substringAfterLast('.', "jpg").take(4)
            val outFile = File(coversDir, "cover_${UUID.randomUUID()}.$ext")
            zip.getInputStream(entry).use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    private fun extractParagraphsFromHtml(rawHtml: String): Pair<String?, List<String>> {
        // Remove head, script, style, svg blocks
        var cleaned = rawHtml
            .replace(Regex("(?is)<head[^>]*>.*?</head>"), " ")
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), " ")
            .replace(Regex("(?is)<style[^>]*>.*?</style>"), " ")
            .replace(Regex("(?is)<svg[^>]*>.*?</svg>"), " ")

        // Extract first heading if present
        val headingMatch = Regex("(?is)<h[1-3][^>]*>(.*?)</h[1-3]>").find(cleaned)
        val heading = headingMatch?.groupValues?.getOrNull(1)
            ?.let { decodeHtmlText(it) }
            ?.takeIf { it.length in 2..120 }

        // Insert sentinel breaks around block tags so paragraphs stay distinct
        val blockSentinel = "\n<<<PARA>>>\n"
        cleaned = cleaned
            .replace(Regex("(?i)</?(p|div|h[1-6]|li|blockquote|section|article|tr)[^>]*>"), blockSentinel)
            .replace(Regex("(?i)<br\\s*/?>\\s*<br\\s*/?>"), blockSentinel)
            .replace(Regex("(?i)<br\\s*/?>"), " ")

        val rawBlocks = cleaned.split("<<<PARA>>>")
        val paragraphs = mutableListOf<String>()

        rawBlocks.forEach { block ->
            val decoded = decodeHtmlText(block)
            if (decoded.length >= 2) {
                // Split extremely long single blocks into readable sub-paragraphs if needed
                if (decoded.length > 700) {
                    paragraphs.addAll(splitLongBlock(decoded))
                } else {
                    paragraphs += decoded
                }
            }
        }

        // Avoid repeating heading verbatim as the very first paragraph if identical
        if (heading != null && paragraphs.size > 1 && paragraphs.first().equals(heading, ignoreCase = true)) {
            paragraphs.removeAt(0)
        }

        return heading to paragraphs
    }

    private fun decodeHtmlText(htmlFragment: String): String {
        val stripped = htmlFragment.replace(Regex("(?s)<[^>]+>"), " ")
        val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            Html.fromHtml(stripped, Html.FROM_HTML_MODE_LEGACY).toString()
        } else {
            @Suppress("DEPRECATION")
            Html.fromHtml(stripped).toString()
        }
        return decoded
            .replace('\u00A0', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun splitLongBlock(text: String): List<String> {
        val sentences = text.split(Regex("(?<=[.!?…])\\s+"))
        val result = mutableListOf<String>()
        val current = StringBuilder()
        for (sentence in sentences) {
            if (current.length + sentence.length > 420 && current.isNotEmpty()) {
                result += current.toString().trim()
                current.clear()
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(sentence)
        }
        if (current.isNotEmpty()) result += current.toString().trim()
        return result.ifEmpty { listOf(text) }
    }

    private fun paginateParagraphs(
        paragraphs: List<String>,
        maxParagraphsPerPage: Int,
        maxCharsPerPage: Int
    ): List<List<String>> {
        val pages = mutableListOf<List<String>>()
        val current = mutableListOf<String>()
        var charCount = 0

        for (p in paragraphs) {
            if (current.isNotEmpty() &&
                (current.size >= maxParagraphsPerPage || charCount + p.length > maxCharsPerPage)
            ) {
                pages += current.toList()
                current.clear()
                charCount = 0
            }
            current += p
            charCount += p.length
        }
        if (current.isNotEmpty()) pages += current.toList()
        return pages
    }

    private fun resolvePath(baseDir: String, href: String): String {
        val cleanHref = try {
            URLDecoder.decode(href.substringBefore('#'), "UTF-8")
        } catch (_: Exception) {
            href.substringBefore('#')
        }
        val combined = if (baseDir.isBlank()) cleanHref else "$baseDir/$cleanHref"
        val parts = mutableListOf<String>()
        combined.split('/').forEach { segment ->
            when (segment) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
                else -> parts += segment
            }
        }
        return parts.joinToString("/")
    }

    private fun findEntry(zip: ZipFile, path: String) =
        zip.getEntry(path)
            ?: zip.getEntry(path.removePrefix("/"))
            ?: run {
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val e = entries.nextElement()
                    if (e.name.equals(path, ignoreCase = true)) return@run e
                }
                null
            }

    private fun safeNextText(parser: XmlPullParser): String {
        return try {
            parser.nextText() ?: ""
        } catch (_: Exception) {
            ""
        }
    }
}
