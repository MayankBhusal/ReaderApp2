package com.example.model

import java.util.Locale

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

enum class ReaderFontOption(
    val id: String,
    val displayName: String,
    val subtitle: String
) {
    AUTO("auto", "Auto (By Language)", "Matches script automatically"),
    LITERATA("literata", "Literata", "Editorial book serif"),
    LORA("lora", "Lora", "Calligraphic serif"),
    MERRIWEATHER("merriweather", "Merriweather", "Warm readable serif"),
    EB_GARAMOND("eb_garamond", "EB Garamond", "Classic print serif"),
    PLUS_JAKARTA_SANS("plus_jakarta", "Plus Jakarta Sans", "Clean modern sans"),
    INTER("inter", "Inter", "Crisp neutral sans"),
    NOTO_NASKH_ARABIC("noto_arabic", "Noto Naskh Arabic", "Arabic · Persian · Urdu"),
    NOTO_SERIF_DEVANAGARI("noto_devanagari", "Noto Serif Devanagari", "Hindi · Sanskrit · Marathi"),
    NOTO_SERIF_HEBREW("noto_hebrew", "Noto Serif Hebrew", "Hebrew · Yiddish"),
    NOTO_SERIF_THAI("noto_thai", "Noto Serif Thai", "Thai script"),
    NOTO_SANS_JP("noto_jp", "Noto Sans JP", "Japanese"),
    NOTO_SANS_KR("noto_kr", "Noto Sans KR", "Korean"),
    NOTO_SANS_SC("noto_sc", "Noto Sans SC", "Chinese");

    companion object {
        fun fromId(id: String?): ReaderFontOption {
            return entries.firstOrNull { it.id == id } ?: AUTO
        }
    }
}

data class ReaderSettings(
    val darkPaper: Boolean = false,
    val fontId: String = ReaderFontOption.AUTO.id,
    val fontSizeSp: Float = 19f
) {
    val fontOption: ReaderFontOption
        get() = ReaderFontOption.fromId(fontId)
}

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

data class LanguageInfo(
    val code: String,
    val displayName: String,
    val nativeName: String,
    val isPopular: Boolean,
    val isRtl: Boolean = false
)

object SupportedLanguage {
    private val POPULAR_ORDER = listOf(
        "es", "fr", "de", "it", "pt", "ja", "ko", "zh", "ar", "hi",
        "ru", "nl", "pl", "tr", "sv", "el", "he", "th", "vi", "id",
        "uk", "cs", "ro", "da", "fi", "no", "hu", "bn", "fa", "ur"
    )

    private val RTL_CODES = setOf(
        "ar", "arc", "azb", "ckb", "dv", "fa", "he", "iw", "ji",
        "ks", "nqo", "ps", "sd", "syr", "ug", "ur", "yi"
    )

    fun isRtl(code: String): Boolean {
        val clean = code.lowercase().trim().substringBefore("-").substringBefore("_")
        return clean in RTL_CODES
    }

    val allLanguages: List<LanguageInfo> by lazy {
        val popularSet = POPULAR_ORDER.toSet()
        val isoCodes = (Locale.getISOLanguages().toList() + POPULAR_ORDER)
            .map { it.lowercase() }
            .distinct()

        val all = isoCodes.mapNotNull { code ->
            val locale = Locale.forLanguageTag(code)
            val engName = locale.getDisplayLanguage(Locale.ENGLISH).trim()
            if (engName.isBlank() || engName.equals(code, ignoreCase = true)) {
                null
            } else {
                val native = locale.getDisplayLanguage(locale).trim().ifBlank { engName }
                LanguageInfo(
                    code = code,
                    displayName = engName.replaceFirstChar { it.uppercase() },
                    nativeName = native.replaceFirstChar { it.uppercase() },
                    isPopular = code in popularSet,
                    isRtl = isRtl(code)
                )
            }
        }

        val popularList = POPULAR_ORDER.mapNotNull { code ->
            all.firstOrNull { it.code == code }
        }
        val restList = all.filterNot { it.code in popularSet }
            .sortedBy { it.displayName }

        popularList + restList
    }

    val popularLanguages: List<LanguageInfo> by lazy {
        allLanguages.filter { it.isPopular }
    }

    fun fromCode(code: String): LanguageInfo {
        val clean = code.lowercase().trim().substringBefore("-").substringBefore("_")
        return allLanguages.firstOrNull { it.code == clean }
            ?: run {
                val resolvedCode = clean.ifBlank { "es" }
                val locale = Locale.forLanguageTag(resolvedCode)
                val eng = locale.getDisplayLanguage(Locale.ENGLISH).ifBlank { "Spanish" }
                LanguageInfo(
                    code = resolvedCode,
                    displayName = eng,
                    nativeName = eng,
                    isPopular = false,
                    isRtl = isRtl(resolvedCode)
                )
            }
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
