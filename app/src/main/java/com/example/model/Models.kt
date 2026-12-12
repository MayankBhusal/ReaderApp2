package com.example.model

data class BookDoc(
    val id: String = "",
    val title: String = "",
    val author: String = "",
    val languageCode: String = "es",
    val sourceType: String = "DEMO",
    val chapterCount: Long = 1L,
    val currentChapterIndex: Long = 0L,
    val totalWords: Long = 0L,
    val demoBook: Boolean = false,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

data class ChapterDoc(
    val id: String = "",
    val bookId: String = "",
    val chapterIndex: Long = 0L,
    val title: String = "",
    val content: String = "",
    val wordCount: Long = 0L,
    val completed: Boolean = false,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

data class LearningWordDoc(
    val id: String = "",
    val normalizedWord: String = "",
    val displayWord: String = "",
    val languageCode: String = "es",
    val status: String = "LEARNING",
    val tapCount: Long = 1L,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

data class VocabEntryDoc(
    val id: String = "",
    val word: String = "",
    val normalizedWord: String = "",
    val lemma: String = "",
    val partOfSpeech: String = "",
    val meaning: String = "",
    val contextSentence: String = "",
    val sentenceTranslation: String = "",
    val bookId: String = "",
    val bookTitle: String = "",
    val languageCode: String = "es",
    val masteryStatus: String = "LEARNING",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

data class WordLookupResult(
    val word: String,
    val lemma: String,
    val partOfSpeech: String,
    val meaning: String,
    val languageCode: String
)

data class SentenceLookupResult(
    val sentence: String,
    val translation: String,
    val languageCode: String
)

data class ReaderSettings(
    val darkPaper: Boolean = false,
    val useSerif: Boolean = true,
    val fontSizeSp: Float = 19f
)

data class ChapterDraft(
    val chapterIndex: Int,
    val title: String,
    val content: String,
    val wordCount: Int
)

data class ImportedDocument(
    val title: String,
    val author: String,
    val languageCode: String,
    val sourceType: String,
    val chapters: List<ChapterDraft>,
    val totalWords: Int
)

enum class SupportedLanguage(val code: String, val displayName: String) {
    SPANISH("es", "Spanish"),
    FRENCH("fr", "French"),
    GERMAN("de", "German"),
    ITALIAN("it", "Italian"),
    PORTUGUESE("pt", "Portuguese"),
    JAPANESE("ja", "Japanese"),
    KOREAN("ko", "Korean"),
    CHINESE("zh", "Chinese"),
    RUSSIAN("ru", "Russian"),
    DUTCH("nl", "Dutch");

    companion object {
        fun fromCode(code: String): SupportedLanguage {
            val clean = code.lowercase().trim().substringBefore("-")
            return entries.firstOrNull { it.code == clean } ?: SPANISH
        }
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
