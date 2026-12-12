package com.example.data.parser

import com.example.model.ChapterDraft
import java.security.MessageDigest

data class TextToken(
    val text: String,
    val isWord: Boolean,
    val normalizedWord: String,
    val sentenceIndex: Int,
    val tokenIndex: Int
)

data class SentenceNode(
    val sentenceIndex: Int,
    val rawText: String,
    val tokens: List<TextToken>
)

data class ParagraphNode(
    val paragraphIndex: Int,
    val sentences: List<SentenceNode>
)

object TextChapterizer {

    private val HYPHEN_WRAP_REGEX = Regex("([\\p{L}])-[ \\t]*\\r?\\n[ \\t]*([\\p{L}])")
    private val PAGE_NUMBER_LINE_REGEX = Regex(
        "^[ \\t]*(?:[-–—\\[\\(]*\\s*\\d{1,5}\\s*[-–—\\]\\)]*|(?:page|página|pág\\.|seite|p\\.)\\s*\\d{1,5})[ \\t]*$",
        RegexOption.IGNORE_CASE
    )
    private val WORD_REGEX = Regex("[\\p{L}\\p{M}\\p{N}]+(?:['’\\-][\\p{L}\\p{M}\\p{N}]+)*")
    private val TOKEN_SPLIT_REGEX = Regex("([\\p{L}\\p{M}\\p{N}]+(?:['’\\-][\\p{L}\\p{M}\\p{N}]+)*)|([^\\p{L}\\p{M}\\p{N}]+)")

    fun cleanImportedText(raw: String): String {
        if (raw.isBlank()) return ""
        // 1. Normalize line endings and remove BOM / soft hyphens
        var text = raw.replace("\uFEFF", "")
            .replace("\u00AD", "")
            .replace("\r\n", "\n")
            .replace('\r', '\n')

        // 2. Remove broken line-wrap hyphens across line breaks
        text = HYPHEN_WRAP_REGEX.replace(text) { match ->
            "${match.groupValues[1]}${match.groupValues[2]}"
        }

        // 3. Remove stray page number lines and rebuild paragraphs cleanly
        val lines = text.split("\n")
        val paragraphs = mutableListOf<String>()
        val currentParagraph = StringBuilder()

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) {
                if (currentParagraph.isNotEmpty()) {
                    paragraphs.add(currentParagraph.toString().trim())
                    currentParagraph.clear()
                }
                continue
            }
            if (PAGE_NUMBER_LINE_REGEX.matches(trimmed)) {
                continue
            }
            if (currentParagraph.isNotEmpty()) {
                currentParagraph.append(' ')
            }
            currentParagraph.append(trimmed.replace(Regex("\\s+"), " "))
        }
        if (currentParagraph.isNotEmpty()) {
            paragraphs.add(currentParagraph.toString().trim())
        }

        return paragraphs.joinToString("\n\n")
    }

    fun splitIntoMicroChapters(
        cleanedText: String,
        baseTitle: String,
        targetWords: Int = 650,
        minWords: Int = 500,
        maxWords: Int = 800
    ): List<ChapterDraft> {
        val rawParagraphs = cleanedText
            .split(Regex("\\n{2,}"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (rawParagraphs.isEmpty()) {
            return listOf(ChapterDraft(0, "$baseTitle · Part 1", "", 0))
        }

        // Break abnormally huge single paragraphs on sentence boundaries
        val paragraphs = mutableListOf<String>()
        for (para in rawParagraphs) {
            val wc = countWords(para)
            if (wc <= maxWords) {
                paragraphs.add(para)
            } else {
                val sentences = splitIntoRawSentences(para)
                val chunk = StringBuilder()
                var chunkWords = 0
                for (s in sentences) {
                    val sw = countWords(s)
                    if (chunkWords > 0 && chunkWords + sw > targetWords) {
                        paragraphs.add(chunk.toString().trim())
                        chunk.clear()
                        chunkWords = 0
                    }
                    if (chunk.isNotEmpty()) chunk.append(' ')
                    chunk.append(s)
                    chunkWords += sw
                }
                if (chunk.isNotEmpty()) {
                    paragraphs.add(chunk.toString().trim())
                }
            }
        }

        val drafts = mutableListOf<ChapterDraft>()
        val currentParagraphs = mutableListOf<String>()
        var currentWords = 0

        for ((index, para) in paragraphs.withIndex()) {
            val paraWords = countWords(para)
            val remainingParagraphs = paragraphs.size - index - 1

            if (currentWords >= minWords && currentWords + paraWords > maxWords) {
                drafts.add(
                    buildDraft(
                        chapterIndex = drafts.size,
                        paragraphs = currentParagraphs,
                        wordCount = currentWords
                    )
                )
                currentParagraphs.clear()
                currentWords = 0
            }

            currentParagraphs.add(para)
            currentWords += paraWords

            if (currentWords >= targetWords && remainingParagraphs > 0) {
                val remainingWordsEstimate = paragraphs.drop(index + 1).sumOf { countWords(it) }
                if (remainingWordsEstimate >= minWords / 2) {
                    drafts.add(
                        buildDraft(
                            chapterIndex = drafts.size,
                            paragraphs = currentParagraphs,
                            wordCount = currentWords
                        )
                    )
                    currentParagraphs.clear()
                    currentWords = 0
                }
            }
        }

        if (currentParagraphs.isNotEmpty()) {
            if (drafts.isNotEmpty() && currentWords < 180 && drafts.last().wordCount + currentWords <= 920) {
                val prev = drafts.removeAt(drafts.lastIndex)
                val mergedContent = prev.content + "\n\n" + currentParagraphs.joinToString("\n\n")
                drafts.add(
                    prev.copy(
                        content = mergedContent,
                        wordCount = prev.wordCount + currentWords
                    )
                )
            } else {
                drafts.add(
                    buildDraft(
                        chapterIndex = drafts.size,
                        paragraphs = currentParagraphs,
                        wordCount = currentWords
                    )
                )
            }
        }

        return drafts.mapIndexed { idx, draft ->
            val label = if (drafts.size == 1) baseTitle else "Chapter ${idx + 1}"
            draft.copy(chapterIndex = idx, title = label)
        }
    }

    private fun buildDraft(
        chapterIndex: Int,
        paragraphs: List<String>,
        wordCount: Int
    ): ChapterDraft {
        return ChapterDraft(
            chapterIndex = chapterIndex,
            title = "Chapter ${chapterIndex + 1}",
            content = paragraphs.joinToString("\n\n"),
            wordCount = wordCount
        )
    }

    fun countWords(text: String): Int = WORD_REGEX.findAll(text).count()

    private fun Char.isWordChar(): Boolean {
        if (isLetterOrDigit()) return true
        val type = Character.getType(code)
        return type == Character.NON_SPACING_MARK.toInt() ||
            type == Character.COMBINING_SPACING_MARK.toInt() ||
            type == Character.ENCLOSING_MARK.toInt()
    }

    fun normalizeWord(word: String): String {
        return word.trim()
            .trim { !it.isWordChar() }
            .lowercase()
    }

    fun learningWordDocId(languageCode: String, normalizedWord: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("${languageCode.lowercase()}:$normalizedWord".toByteArray(Charsets.UTF_8))
        val hex = digest.take(12).joinToString("") { "%02x".format(it) }
        val lang = languageCode.lowercase().replace(Regex("[^a-z0-9]"), "").ifEmpty { "xx" }
        return "${lang}_$hex"
    }

    fun tokenizeChapterContent(content: String): List<ParagraphNode> {
        val paragraphs = content.split(Regex("\\n{2,}"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        var globalSentenceIdx = 0
        var globalTokenIdx = 0

        return paragraphs.mapIndexed { pIdx, para ->
            val rawSentences = splitIntoRawSentences(para)
            val sentenceNodes = rawSentences.map { sentenceStr ->
                val sIdx = globalSentenceIdx++
                val tokens = TOKEN_SPLIT_REGEX.findAll(sentenceStr).map { match ->
                    val tokenText = match.value
                    val isWord = match.groups[1] != null
                    val norm = if (isWord) normalizeWord(tokenText) else ""
                    TextToken(
                        text = tokenText,
                        isWord = isWord,
                        normalizedWord = norm,
                        sentenceIndex = sIdx,
                        tokenIndex = globalTokenIdx++
                    )
                }.toList()
                SentenceNode(
                    sentenceIndex = sIdx,
                    rawText = sentenceStr,
                    tokens = tokens
                )
            }
            ParagraphNode(
                paragraphIndex = pIdx,
                sentences = sentenceNodes
            )
        }
    }

    fun splitIntoRawSentences(paragraph: String): List<String> {
        if (paragraph.isBlank()) return emptyList()
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var i = 0
        while (i < paragraph.length) {
            val ch = paragraph[i]
            current.append(ch)
            val isEndPunct = ch == '.' || ch == '!' || ch == '?' ||
                ch == '؟' || ch == '۔' || ch == '।' || ch == '॥' ||
                ch == '。' || ch == '！' || ch == '？'
            if (isEndPunct) {
                // Include trailing closing quotes or brackets
                while (i + 1 < paragraph.length && paragraph[i + 1] in charArrayOf('"', '”', '“', '’', ')', ']', '»', '«')) {
                    i++
                    current.append(paragraph[i])
                }
                val nextIsBoundary = i + 1 >= paragraph.length || paragraph[i + 1].isWhitespace()
                if (nextIsBoundary) {
                    val trimmed = current.toString().trim()
                    if (trimmed.isNotEmpty()) {
                        result.add(trimmed)
                    }
                    current.clear()
                    while (i + 1 < paragraph.length && paragraph[i + 1].isWhitespace()) {
                        i++
                    }
                }
            }
            i++
        }
        val leftover = current.toString().trim()
        if (leftover.isNotEmpty()) {
            result.add(leftover)
        }
        return result
    }
}
