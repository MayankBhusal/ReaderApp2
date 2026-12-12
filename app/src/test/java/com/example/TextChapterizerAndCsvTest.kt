package com.example

import com.example.data.demo.DemoBooks
import com.example.data.parser.TextChapterizer
import com.example.export.CsvExporter
import com.example.model.ReaderFontOption
import com.example.model.SupportedLanguage
import com.example.model.VocabEntryDoc
import com.example.ui.theme.LiterataFontFamily
import com.example.ui.theme.NotoArabicFontFamily
import com.example.ui.theme.NotoJpFontFamily
import com.example.ui.theme.resolveReadingFontFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextChapterizerAndCsvTest {

    @Test
    fun cleanImportedText_removesLineWrapHyphensAndPageNumbers() {
        val raw = """
            En un lu-
            gar de la Mancha.
            
            - 14 -
            
            Page 15
            Vivía un hidalgo.
        """.trimIndent()

        val cleaned = TextChapterizer.cleanImportedText(raw)
        assertTrue(cleaned.contains("lugar de la Mancha."))
        assertFalse(cleaned.contains("14"))
        assertFalse(cleaned.contains("Page 15"))
        assertTrue(cleaned.contains("Vivía un hidalgo."))
    }

    @Test
    fun splitIntoMicroChapters_producesDigestibleChapters() {
        val sentence = "El relojero trabajaba con calma bajo la luz cálida del taller antiguo. "
        val paragraph = sentence.repeat(18) // ~216 words per paragraph
        val longText = (1..8).joinToString("\n\n") { paragraph } // ~1728 words

        val chapters = TextChapterizer.splitIntoMicroChapters(longText, "Test Book")
        assertTrue(chapters.size >= 2)
        chapters.forEach { ch ->
            assertTrue("Chapter ${ch.chapterIndex} wordCount=${ch.wordCount}", ch.wordCount in 400..900)
        }
    }

    @Test
    fun tokenizeChapterContent_preservesSentencesPunctuationAndWords() {
        val content = "¡Hola, Clara! ¿Cómo estás?\n\nTodo bien."
        val paragraphs = TextChapterizer.tokenizeChapterContent(content)
        assertEquals(2, paragraphs.size)
        assertEquals(2, paragraphs[0].sentences.size)
        assertEquals("¡Hola, Clara!", paragraphs[0].sentences[0].rawText)
        val words = paragraphs[0].sentences[0].tokens.filter { it.isWord }.map { it.normalizedWord }
        assertEquals(listOf("hola", "clara"), words)
    }

    @Test
    fun demoBook_buildsNonEmptyChapters() {
        val demo = DemoBooks.createSpanishDemoStory()
        assertEquals("El Relojero de Sevilla", demo.title)
        assertTrue(demo.chapters.size >= 2)
        assertTrue(demo.totalWords > 400)
    }

    @Test
    fun csvExporter_escapesCommasAndQuotesForAnki() {
        val csv = CsvExporter.buildAnkiCsv(
            listOf(
                VocabEntryDoc(
                    id = "1",
                    word = "relojero",
                    lemma = "relojero",
                    partOfSpeech = "noun",
                    meaning = "watchmaker, clockmaker",
                    contextSentence = "Dijo: \"No está roto, Clara\".",
                    sentenceTranslation = "He said: \"It is not broken, Clara\".",
                    bookTitle = "El Relojero",
                    languageCode = "es",
                    masteryStatus = "LEARNING"
                )
            )
        )
        assertTrue(csv.contains("\"watchmaker, clockmaker\""))
        assertTrue(csv.contains("\"Dijo: \"\"No está roto, Clara\"\".\""))
    }

    @Test
    fun supportedLanguages_includesFullWorldCatalog() {
        val all = SupportedLanguage.allLanguages
        assertTrue("Expected >150 ISO languages, got ${all.size}", all.size > 150)
        assertEquals("Spanish", SupportedLanguage.fromCode("es").displayName)
        assertEquals("Swahili", SupportedLanguage.fromCode("sw").displayName)
    }

    @Test
    fun fontResolution_autoMatchesScriptAndRespectsExplicitChoice() {
        assertEquals(NotoArabicFontFamily, resolveReadingFontFamily(ReaderFontOption.AUTO, "ar"))
        assertEquals(NotoJpFontFamily, resolveReadingFontFamily(ReaderFontOption.AUTO, "ja"))
        assertEquals(LiterataFontFamily, resolveReadingFontFamily(ReaderFontOption.AUTO, "es"))
        assertEquals(
            LiterataFontFamily,
            resolveReadingFontFamily(ReaderFontOption.LITERATA, "ja")
        )
    }

    @Test
    fun rtlSupport_detectsRtlLanguagesAndPreservesDiacriticsAndPunctuation() {
        assertTrue(SupportedLanguage.isRtl("ar"))
        assertTrue(SupportedLanguage.isRtl("he"))
        assertTrue(SupportedLanguage.isRtl("fa"))
        assertTrue(SupportedLanguage.isRtl("ur"))
        assertTrue(SupportedLanguage.isRtl("yi"))
        assertFalse(SupportedLanguage.isRtl("es"))

        val arabicParagraph = "مَرْحَبًا، كَيْفَ حَالُكَ؟ أَنَا بِخَيْرٍ."
        val tokenized = TextChapterizer.tokenizeChapterContent(arabicParagraph)
        assertEquals(1, tokenized.size)
        assertEquals(2, tokenized[0].sentences.size)
        assertEquals("مَرْحَبًا، كَيْفَ حَالُكَ؟", tokenized[0].sentences[0].rawText)

        val words = tokenized[0].sentences[0].tokens.filter { it.isWord }.map { it.text }
        assertEquals(listOf("مَرْحَبًا", "كَيْفَ", "حَالُكَ"), words)
    }
}
