package com.example.data.parser

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import android.util.Xml
import androidx.core.text.HtmlCompat
import com.example.model.ImportedDocument
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.zip.Inflater
import java.util.zip.ZipInputStream

class DocumentImporter {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val primaryPdfModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackPdfModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        languageCode: String
    ): ImportedDocument = withContext(Dispatchers.IO) {
        val fileName = resolveFileName(context, uri)
        val mimeType = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        val ext = fileName.substringAfterLast('.', "").lowercase()

        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            var read: Int
            while (input.read(chunk).also { read = it } != -1) {
                buffer.write(chunk, 0, read)
                if (buffer.size() > 19 * 1024 * 1024) {
                    throw IllegalArgumentException("File exceeds 19 MB import limit.")
                }
            }
            buffer.toByteArray()
        } ?: throw IllegalStateException("Unable to read selected file.")

        val baseTitle = fileName.substringBeforeLast('.').ifBlank { "Imported Book" }.take(180)

        when {
            ext == "epub" || mimeType.contains("epub") -> {
                parseEpub(bytes, baseTitle, languageCode)
            }
            ext == "pdf" || mimeType.contains("pdf") -> {
                parsePdf(bytes, baseTitle, languageCode)
            }
            else -> {
                val rawText = bytes.toString(Charsets.UTF_8)
                buildDocumentFromText(
                    title = baseTitle,
                    author = "Imported TXT",
                    rawText = rawText,
                    languageCode = languageCode,
                    sourceType = "TXT"
                )
            }
        }
    }

    suspend fun importFromWikipediaUrl(
        rawUrl: String,
        fallbackLanguage: String
    ): ImportedDocument = withContext(Dispatchers.IO) {
        val trimmedUrl = rawUrl.trim()
        require(trimmedUrl.startsWith("http://") || trimmedUrl.startsWith("https://")) {
            "Enter a valid https:// Wikipedia or article URL."
        }

        val wikiMatch = Regex(
            "^https?://([a-z]{2,3})(?:\\.m)?\\.wikipedia\\.org/wiki/([^#?]+)",
            RegexOption.IGNORE_CASE
        ).find(trimmedUrl)

        if (wikiMatch != null) {
            val wikiLang = wikiMatch.groupValues[1].lowercase()
            val rawTitle = URLDecoder.decode(wikiMatch.groupValues[2], "UTF-8")
            val encodedTitle = URLEncoder.encode(rawTitle, "UTF-8")
            val apiUrl = "https://$wikiLang.wikipedia.org/w/api.php" +
                "?action=query&prop=extracts&explaintext=1&redirects=1&titles=$encodedTitle&format=json"

            val request = Request.Builder()
                .url(apiUrl)
                .header("User-Agent", "LexiReadAndroid/1.0 (language-learning-reader)")
                .build()

            val body = httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Wikipedia returned HTTP ${response.code}.")
                }
                response.body?.string().orEmpty()
            }

            val root = JSONObject(body)
            val pages = root.getJSONObject("query").getJSONObject("pages")
            val keys = pages.keys()
            if (!keys.hasNext()) {
                throw IllegalStateException("Wikipedia article not found.")
            }
            val pageObj = pages.getJSONObject(keys.next())
            if (pageObj.has("missing")) {
                throw IllegalStateException("Wikipedia article not found.")
            }
            val articleTitle = pageObj.optString("title", rawTitle.replace('_', ' ')).take(180)
            val extract = pageObj.optString("extract", "")
            if (extract.isBlank()) {
                throw IllegalStateException("This Wikipedia page has no readable text extract.")
            }

            return@withContext buildDocumentFromText(
                title = articleTitle,
                author = "Wikipedia ($wikiLang)",
                rawText = extract,
                languageCode = wikiLang.take(12),
                sourceType = "WIKIPEDIA"
            )
        }

        // Generic article URL fallback: fetch HTML and extract clean body text
        val request = Request.Builder()
            .url(trimmedUrl)
            .header("User-Agent", "LexiReadAndroid/1.0 (language-learning-reader)")
            .build()

        val html = httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Article URL returned HTTP ${response.code}.")
            }
            response.body?.string().orEmpty()
        }

        val pageTitle = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.get(1)
            ?.let { stripHtml(it) }
            ?.ifBlank { "Web Article" }
            ?.take(180)
            ?: "Web Article"

        val stripped = stripHtml(
            html.replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
                .replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
        )
        if (stripped.length < 40) {
            throw IllegalStateException("Could not extract readable article text from that URL.")
        }

        buildDocumentFromText(
            title = pageTitle,
            author = "Web Article",
            rawText = stripped,
            languageCode = fallbackLanguage,
            sourceType = "WIKIPEDIA"
        )
    }

    fun buildDocumentFromText(
        title: String,
        author: String,
        rawText: String,
        languageCode: String,
        sourceType: String
    ): ImportedDocument {
        val cleaned = TextChapterizer.cleanImportedText(rawText)
        if (cleaned.isBlank()) {
            throw IllegalStateException("No readable text found in document.")
        }
        val chapters = TextChapterizer.splitIntoMicroChapters(cleaned, title.ifBlank { "Untitled" })
        val totalWords = chapters.sumOf { it.wordCount }
        return ImportedDocument(
            title = title.ifBlank { "Untitled" }.take(200),
            author = author.take(120),
            languageCode = languageCode.lowercase().take(12).ifBlank { "es" },
            sourceType = sourceType,
            chapters = chapters,
            totalWords = totalWords
        )
    }

    private fun parseEpub(
        bytes: ByteArray,
        fallbackTitle: String,
        languageCode: String
    ): ImportedDocument {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val data = zis.readBytes()
                    entries[entry.name.replace('\\', '/')] = data
                }
                entry = zis.nextEntry
            }
        }

        // Locate OPF path via META-INF/container.xml
        val containerBytes = entries["META-INF/container.xml"]
        var opfPath: String? = null
        if (containerBytes != null) {
            opfPath = parseContainerOpfPath(containerBytes)
        }
        if (opfPath == null) {
            opfPath = entries.keys.firstOrNull { it.endsWith(".opf", ignoreCase = true) }
        }

        var bookTitle = fallbackTitle
        var bookAuthor = "EPUB"
        var detectedLang = languageCode
        val spineHtmlTexts = mutableListOf<String>()

        if (opfPath != null && entries.containsKey(opfPath)) {
            val opfDir = opfPath.substringBeforeLast('/', "")
            val parsedOpf = parseOpf(entries.getValue(opfPath))
            if (!parsedOpf.title.isNullOrBlank()) bookTitle = parsedOpf.title.take(200)
            if (!parsedOpf.author.isNullOrBlank()) bookAuthor = parsedOpf.author.take(120)
            if (!parsedOpf.language.isNullOrBlank()) {
                detectedLang = parsedOpf.language.lowercase().substringBefore('-').take(12)
            }

            for (href in parsedOpf.spineHrefs) {
                val decodedHref = runCatching { URLDecoder.decode(href, "UTF-8") }.getOrDefault(href)
                val fullPath = if (opfDir.isEmpty()) decodedHref else "$opfDir/$decodedHref"
                val contentBytes = entries[fullPath] ?: entries[decodedHref]
                if (contentBytes != null) {
                    val plain = stripHtml(contentBytes.toString(Charsets.UTF_8))
                    if (plain.length > 30) {
                        spineHtmlTexts.add(plain)
                    }
                }
            }
        }

        if (spineHtmlTexts.isEmpty()) {
            val htmlEntries = entries.entries
                .filter { (name, _) ->
                    name.endsWith(".xhtml", true) ||
                        name.endsWith(".html", true) ||
                        name.endsWith(".htm", true)
                }
                .sortedBy { it.key }
            for ((_, data) in htmlEntries) {
                val plain = stripHtml(data.toString(Charsets.UTF_8))
                if (plain.length > 30) {
                    spineHtmlTexts.add(plain)
                }
            }
        }

        val combined = spineHtmlTexts.joinToString("\n\n")
        return buildDocumentFromText(
            title = bookTitle,
            author = bookAuthor,
            rawText = combined,
            languageCode = detectedLang,
            sourceType = "EPUB"
        )
    }

    private suspend fun parsePdf(
        bytes: ByteArray,
        fallbackTitle: String,
        languageCode: String
    ): ImportedDocument {
        val localExtracted = extractSimplePdfText(bytes)
        val usableText = if (TextChapterizer.countWords(localExtracted) >= 25) {
            localExtracted
        } else {
            extractPdfWithGemini(bytes)
        }

        return buildDocumentFromText(
            title = fallbackTitle,
            author = "PDF Document",
            rawText = usableText,
            languageCode = languageCode,
            sourceType = "PDF"
        )
    }

    private fun extractSimplePdfText(pdfBytes: ByteArray): String {
        val rawLatin = pdfBytes.toString(Charsets.ISO_8859_1)
        val streams = mutableListOf<String>()
        val streamRegex = Regex("stream\\r?\\n(.*?)\\r?\\nendstream", RegexOption.DOT_MATCHES_ALL)

        for (match in streamRegex.findAll(rawLatin)) {
            val streamBytes = match.groupValues[1].toByteArray(Charsets.ISO_8859_1)
            val inflated = tryInflate(streamBytes) ?: streamBytes
            val content = inflated.toString(Charsets.ISO_8859_1)
            if (content.contains("BT") && (content.contains("Tj") || content.contains("TJ"))) {
                streams.add(content)
            }
        }

        val sb = StringBuilder()
        val tjRegex = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)\\s*Tj")
        val tjArrayRegex = Regex("\\[(.*?)\\]\\s*TJ", RegexOption.DOT_MATCHES_ALL)
        val innerParenRegex = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)")

        for (stream in streams) {
            val lines = stream.split(Regex("\\bET\\b"))
            for (block in lines) {
                if (!block.contains("BT")) continue
                for (m in tjArrayRegex.findAll(block)) {
                    for (inner in innerParenRegex.findAll(m.groupValues[1])) {
                        sb.append(unescapePdfString(inner.groupValues[1]))
                    }
                    sb.append(' ')
                }
                for (m in tjRegex.findAll(block)) {
                    sb.append(unescapePdfString(m.groupValues[1])).append(' ')
                }
                sb.append("\n\n")
            }
        }
        return sb.toString()
    }

    private fun tryInflate(compressed: ByteArray): ByteArray? {
        return try {
            val inflater = Inflater()
            inflater.setInput(compressed)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                if (count == 0) break
                out.write(buf, 0, count)
            }
            inflater.end()
            val result = out.toByteArray()
            if (result.isNotEmpty()) result else null
        } catch (_: Exception) {
            null
        }
    }

    private fun unescapePdfString(s: String): String {
        return s.replace("\\n", "\n")
            .replace("\\r", " ")
            .replace("\\t", " ")
            .replace("\\(", "(")
            .replace("\\)", ")")
            .replace("\\\\", "\\")
    }

    private suspend fun extractPdfWithGemini(pdfBytes: ByteArray): String {
        val prompt = content {
            inlineData(pdfBytes, "application/pdf")
            text(
                "Extract all readable body text from this PDF document verbatim in its original language. " +
                    "Preserve paragraph breaks with blank lines. Omit headers, footers, page numbers, and hyphenated line wraps. " +
                    "Return only the extracted text."
            )
        }
        return try {
            withTimeout(25_000L) {
                val buf = StringBuilder()
                primaryPdfModel.generateContentStream(prompt).collect { chunk ->
                    buf.append(chunk.text.orEmpty())
                }
                buf.toString().ifBlank {
                    throw IllegalStateException("PDF text extraction returned empty content.")
                }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w("DocumentImporter", "Primary PDF extraction timed out; falling back", e)
            withTimeout(35_000L) {
                val buf = StringBuilder()
                fallbackPdfModel.generateContentStream(prompt).collect { chunk ->
                    buf.append(chunk.text.orEmpty())
                }
                buf.toString()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is QuotaExceededException || e is RequestTimeoutException ||
                (e is ServerException && !e.message.orEmpty().contains("403") && !e.message.orEmpty().contains("400"))
            ) {
                withTimeout(35_000L) {
                    val buf = StringBuilder()
                    fallbackPdfModel.generateContentStream(prompt).collect { chunk ->
                        buf.append(chunk.text.orEmpty())
                    }
                    buf.toString()
                }
            } else {
                throw e
            }
        }
    }

    private fun parseContainerOpfPath(containerBytes: ByteArray): String? {
        return try {
            val parser = Xml.newPullParser()
            parser.setInput(ByteArrayInputStream(containerBytes), "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name.equals("rootfile", ignoreCase = true)) {
                    val fullPath = parser.getAttributeValue(null, "full-path")
                    if (!fullPath.isNullOrBlank()) return fullPath
                }
                event = parser.next()
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private data class OpfMetadata(
        val title: String?,
        val author: String?,
        val language: String?,
        val spineHrefs: List<String>
    )

    private fun parseOpf(opfBytes: ByteArray): OpfMetadata {
        var title: String? = null
        var author: String? = null
        var language: String? = null
        val manifest = mutableMapOf<String, String>()
        val spineIds = mutableListOf<String>()

        try {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            parser.setInput(ByteArrayInputStream(opfBytes), "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name.lowercase()) {
                        "title" -> title = parser.nextText().trim()
                        "creator" -> author = parser.nextText().trim()
                        "language" -> language = parser.nextText().trim()
                        "item" -> {
                            val id = parser.getAttributeValue(null, "id")
                            val href = parser.getAttributeValue(null, "href")
                            val mediaType = parser.getAttributeValue(null, "media-type").orEmpty()
                            if (!id.isNullOrBlank() && !href.isNullOrBlank() && mediaType.contains("html")) {
                                manifest[id] = href
                            }
                        }
                        "itemref" -> {
                            val idref = parser.getAttributeValue(null, "idref")
                            if (!idref.isNullOrBlank()) {
                                spineIds.add(idref)
                            }
                        }
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
        }

        val spineHrefs = spineIds.mapNotNull { manifest[it] }.ifEmpty { manifest.values.toList() }
        return OpfMetadata(title, author, language, spineHrefs)
    }

    private fun stripHtml(html: String): String {
        val withParagraphBreaks = html
            .replace(Regex("</(p|div|h1|h2|h3|h4|h5|h6|li|br)[^>]*>", RegexOption.IGNORE_CASE), "\n\n")
        return HtmlCompat.fromHtml(withParagraphBreaks, HtmlCompat.FROM_HTML_MODE_COMPACT)
            .toString()
            .replace('\u00A0', ' ')
            .trim()
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        var name: String? = null
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                name = cursor.getString(idx)
            }
        }
        return name ?: uri.lastPathSegment ?: "Imported Book"
    }
}
