package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.TtsManager
import com.example.data.demo.DemoBooks
import com.example.data.local.LocalLibraryRepository
import com.example.data.local.ReaderPreferencesStore
import com.example.data.parser.DocumentImporter
import com.example.data.parser.TextChapterizer
import com.example.data.remote.TranslationRepository
import com.example.export.CsvExporter
import com.example.model.BookDoc
import com.example.model.ChapterDoc
import com.example.model.LearningWordDoc
import com.example.model.ReaderSettings
import com.example.model.SentenceLookupResult
import com.example.model.UiState
import com.example.model.VocabEntryDoc
import com.example.model.WordLookupResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WordTooltipState(
    val word: String,
    val normalizedWord: String,
    val sentence: String,
    val languageCode: String,
    val paragraphIndex: Int,
    val anchorX: Float,
    val anchorTopY: Float,
    val anchorBottomY: Float,
    val lookupState: UiState<WordLookupResult>
)

data class SentenceSheetState(
    val sentenceIndex: Int,
    val sentence: String,
    val languageCode: String,
    val tappedWord: String,
    val bookId: String,
    val bookTitle: String,
    val translationState: UiState<SentenceLookupResult>,
    val wordDetail: WordLookupResult? = null,
    val isSavingVocab: Boolean = false,
    val vocabSaved: Boolean = false,
    val saveError: String? = null
)

sealed interface ImportStatus {
    data object Idle : ImportStatus
    data class Loading(val message: String) : ImportStatus
    data class Success(val bookId: String, val title: String) : ImportStatus
    data class Error(val message: String) : ImportStatus
}

@OptIn(ExperimentalCoroutinesApi::class)
class LexiReadViewModel(
    private val libraryRepository: LocalLibraryRepository,
    private val translationRepository: TranslationRepository,
    private val preferencesStore: ReaderPreferencesStore,
    private val documentImporter: DocumentImporter,
    private val ttsManager: TtsManager
) : ViewModel() {

    private val _selectedBookId = MutableStateFlow<String?>(null)
    val selectedBookId: StateFlow<String?> = _selectedBookId.asStateFlow()

    private var demoSeedRequested = false

    val readerSettings: StateFlow<ReaderSettings> = preferencesStore.settings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = ReaderSettings()
        )

    val isSpeaking: StateFlow<Boolean> = ttsManager.isSpeaking

    val booksState: StateFlow<UiState<List<BookDoc>>> = libraryRepository.observeBooks()
        .onEach { books ->
            if (books.isEmpty() && !demoSeedRequested) {
                demoSeedRequested = true
                seedDemoBookIfNeeded()
            } else if (books.isNotEmpty() && _selectedBookId.value == null) {
                _selectedBookId.value = books.first().id
            }
        }
        .map<List<BookDoc>, UiState<List<BookDoc>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing books", error)
            emit(UiState.Error(error.message ?: "Failed to load your library."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val chaptersState: StateFlow<UiState<List<ChapterDoc>>> = _selectedBookId
        .flatMapLatest { bookId ->
            if (bookId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                libraryRepository.observeChapters(bookId)
                    .map<List<ChapterDoc>, UiState<List<ChapterDoc>>> { UiState.Success(it) }
                    .catch { error ->
                        if (error is CancellationException) throw error
                        Log.w(TAG, "Error observing chapters", error)
                        emit(UiState.Error(error.message ?: "Failed to load chapters."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val learningWordsMap: StateFlow<Map<String, LearningWordDoc>> =
        libraryRepository.observeLearningWords()
            .map { list ->
                list.associateBy { "${it.languageCode.lowercase()}:${it.normalizedWord.lowercase()}" }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing learning words", error)
                emit(emptyMap())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = emptyMap()
            )

    val vocabState: StateFlow<UiState<List<VocabEntryDoc>>> = libraryRepository.observeVocab()
        .map<List<VocabEntryDoc>, UiState<List<VocabEntryDoc>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing vocab", error)
            emit(UiState.Error(error.message ?: "Failed to load vocabulary."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    private val _wordTooltipState = MutableStateFlow<WordTooltipState?>(null)
    val wordTooltipState: StateFlow<WordTooltipState?> = _wordTooltipState.asStateFlow()

    private val _sentenceSheetState = MutableStateFlow<SentenceSheetState?>(null)
    val sentenceSheetState: StateFlow<SentenceSheetState?> = _sentenceSheetState.asStateFlow()

    private val _importStatus = MutableStateFlow<ImportStatus>(ImportStatus.Idle)
    val importStatus: StateFlow<ImportStatus> = _importStatus.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private var wordLookupJob: Job? = null
    private var sentenceLookupJob: Job? = null

    private fun seedDemoBookIfNeeded() {
        viewModelScope.launch {
            if (!libraryRepository.hasBooks()) {
                val demo = DemoBooks.createSpanishDemoStory()
                libraryRepository.saveImportedBook(demo, isDemo = true)
                    .onSuccess { newId ->
                        if (_selectedBookId.value == null) {
                            _selectedBookId.value = newId
                        }
                    }
                    .onFailure { err ->
                        Log.w(TAG, "Failed to seed demo story", err)
                    }
            }
        }
    }

    fun selectBook(bookId: String) {
        _selectedBookId.value = bookId
        dismissOverlays()
    }

    fun selectChapter(bookId: String, chapterIndex: Int) {
        dismissOverlays()
        viewModelScope.launch {
            libraryRepository.updateCurrentChapterIndex(bookId, chapterIndex)
        }
    }

    fun toggleChapterCompleted(bookId: String, chapter: ChapterDoc) {
        viewModelScope.launch {
            libraryRepository.markChapterCompleted(bookId, chapter.id, !chapter.completed)
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Failed to update chapter progress."
                }
        }
    }

    fun deleteBook(bookId: String) {
        viewModelScope.launch {
            libraryRepository.deleteBook(bookId)
                .onSuccess {
                    if (_selectedBookId.value == bookId) {
                        _selectedBookId.value = null
                    }
                    _feedbackMessage.value = "Book removed from library."
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Failed to delete book."
                }
        }
    }

    fun onWordSingleTapped(
        word: String,
        normalizedWord: String,
        sentence: String,
        languageCode: String,
        paragraphIndex: Int,
        anchorX: Float,
        anchorTopY: Float,
        anchorBottomY: Float
    ) {
        _sentenceSheetState.value = null
        wordLookupJob?.cancel()

        _wordTooltipState.value = WordTooltipState(
            word = word,
            normalizedWord = normalizedWord,
            sentence = sentence,
            languageCode = languageCode,
            paragraphIndex = paragraphIndex,
            anchorX = anchorX,
            anchorTopY = anchorTopY,
            anchorBottomY = anchorBottomY,
            lookupState = UiState.Loading
        )

        viewModelScope.launch {
            libraryRepository.markWordAsLearning(word, languageCode)
        }

        wordLookupJob = viewModelScope.launch {
            try {
                val result = translationRepository.lookupWord(word, sentence, languageCode)
                _wordTooltipState.value = _wordTooltipState.value?.copy(
                    lookupState = UiState.Success(result)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Word lookup failed", e)
                _wordTooltipState.value = _wordTooltipState.value?.copy(
                    lookupState = UiState.Error(e.localizedMessage ?: "Translation failed.")
                )
            }
        }
    }

    fun onWordLongPressed(
        sentenceIndex: Int,
        sentence: String,
        tappedWord: String,
        languageCode: String,
        bookId: String,
        bookTitle: String
    ) {
        _wordTooltipState.value = null
        sentenceLookupJob?.cancel()

        _sentenceSheetState.value = SentenceSheetState(
            sentenceIndex = sentenceIndex,
            sentence = sentence,
            languageCode = languageCode,
            tappedWord = tappedWord,
            bookId = bookId,
            bookTitle = bookTitle,
            translationState = UiState.Loading
        )

        sentenceLookupJob = viewModelScope.launch {
            try {
                val sentenceResult = translationRepository.translateSentence(sentence, languageCode)
                _sentenceSheetState.value = _sentenceSheetState.value?.copy(
                    translationState = UiState.Success(sentenceResult)
                )

                if (tappedWord.isNotBlank()) {
                    val wordInfo = runCatching {
                        translationRepository.lookupWord(tappedWord, sentence, languageCode)
                    }.getOrNull()
                    if (wordInfo != null) {
                        _sentenceSheetState.value = _sentenceSheetState.value?.copy(
                            wordDetail = wordInfo
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Sentence translation failed", e)
                _sentenceSheetState.value = _sentenceSheetState.value?.copy(
                    translationState = UiState.Error(e.localizedMessage ?: "Sentence translation failed.")
                )
            }
        }
    }

    fun saveCurrentSentenceToVocab() {
        val sheet = _sentenceSheetState.value ?: return
        if (sheet.isSavingVocab || sheet.vocabSaved) return

        val sentenceTranslation = (sheet.translationState as? UiState.Success)?.data?.translation.orEmpty()
        val targetWord = sheet.tappedWord.ifBlank {
            TextChapterizer.normalizeWord(sheet.sentence.split(" ").firstOrNull().orEmpty())
        }
        val wordDetail = sheet.wordDetail

        _sentenceSheetState.value = sheet.copy(isSavingVocab = true, saveError = null)

        viewModelScope.launch {
            val resolvedWordInfo = wordDetail ?: runCatching {
                translationRepository.lookupWord(targetWord, sheet.sentence, sheet.languageCode)
            }.getOrNull()

            libraryRepository.saveVocabEntry(
                word = targetWord,
                lemma = resolvedWordInfo?.lemma ?: TextChapterizer.normalizeWord(targetWord),
                partOfSpeech = resolvedWordInfo?.partOfSpeech ?: "phrase",
                meaning = resolvedWordInfo?.meaning ?: sentenceTranslation.ifBlank { "Saved context" },
                contextSentence = sheet.sentence,
                sentenceTranslation = sentenceTranslation,
                bookId = sheet.bookId,
                bookTitle = sheet.bookTitle,
                languageCode = sheet.languageCode
            ).onSuccess {
                _sentenceSheetState.value = _sentenceSheetState.value?.copy(
                    isSavingVocab = false,
                    vocabSaved = true
                )
                libraryRepository.markWordAsLearning(targetWord, sheet.languageCode)
            }.onFailure { err ->
                _sentenceSheetState.value = _sentenceSheetState.value?.copy(
                    isSavingVocab = false,
                    saveError = err.localizedMessage ?: "Failed to save vocabulary."
                )
            }
        }
    }

    fun saveTooltipWordToVocab(tooltip: WordTooltipState, bookId: String, bookTitle: String) {
        val lookup = (tooltip.lookupState as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val sentenceTrans = runCatching {
                translationRepository.translateSentence(tooltip.sentence, tooltip.languageCode).translation
            }.getOrDefault("")

            libraryRepository.saveVocabEntry(
                word = tooltip.word,
                lemma = lookup.lemma,
                partOfSpeech = lookup.partOfSpeech,
                meaning = lookup.meaning,
                contextSentence = tooltip.sentence,
                sentenceTranslation = sentenceTrans,
                bookId = bookId,
                bookTitle = bookTitle,
                languageCode = tooltip.languageCode
            ).onSuccess {
                _feedbackMessage.value = "Saved \"${tooltip.word}\" to Vocabulary."
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Could not save vocabulary."
            }
        }
    }

    fun dismissOverlays() {
        wordLookupJob?.cancel()
        sentenceLookupJob?.cancel()
        _wordTooltipState.value = null
        _sentenceSheetState.value = null
    }

    fun speak(text: String, languageCode: String) {
        ttsManager.speak(text, languageCode)
    }

    fun stopSpeaking() {
        ttsManager.stop()
    }

    fun toggleDarkPaper(dark: Boolean) {
        viewModelScope.launch { preferencesStore.setDarkPaper(dark) }
    }

    fun selectFont(fontId: String) {
        viewModelScope.launch { preferencesStore.setFontId(fontId) }
    }

    fun updateFontSize(sizeSp: Float) {
        viewModelScope.launch { preferencesStore.setFontSizeSp(sizeSp) }
    }

    fun updateBookLanguage(bookId: String, languageCode: String) {
        dismissOverlays()
        viewModelScope.launch {
            libraryRepository.updateBookLanguage(bookId, languageCode)
                .onSuccess {
                    val langName = com.example.model.SupportedLanguage.fromCode(languageCode).displayName
                    _feedbackMessage.value = "Reading language set to $langName."
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Failed to update language."
                }
        }
    }

    fun importFile(context: Context, uri: Uri, languageCode: String) {
        viewModelScope.launch {
            _importStatus.value = ImportStatus.Loading("Parsing & chapterizing file...")
            try {
                val doc = documentImporter.importFromUri(context, uri, languageCode)
                libraryRepository.saveImportedBook(doc, isDemo = false)
                    .onSuccess { bookId ->
                        _selectedBookId.value = bookId
                        _importStatus.value = ImportStatus.Success(bookId, doc.title)
                    }
                    .onFailure { err ->
                        _importStatus.value = ImportStatus.Error(err.localizedMessage ?: "Failed to save book.")
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "File import failed", e)
                _importStatus.value = ImportStatus.Error(e.localizedMessage ?: "Could not parse selected file.")
            }
        }
    }

    fun importWikipediaUrl(url: String, fallbackLanguage: String) {
        viewModelScope.launch {
            _importStatus.value = ImportStatus.Loading("Fetching & chapterizing article...")
            try {
                val doc = documentImporter.importFromWikipediaUrl(url, fallbackLanguage)
                libraryRepository.saveImportedBook(doc, isDemo = false)
                    .onSuccess { bookId ->
                        _selectedBookId.value = bookId
                        _importStatus.value = ImportStatus.Success(bookId, doc.title)
                    }
                    .onFailure { err ->
                        _importStatus.value = ImportStatus.Error(err.localizedMessage ?: "Failed to save article.")
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "URL import failed", e)
                _importStatus.value = ImportStatus.Error(e.localizedMessage ?: "Failed to import URL.")
            }
        }
    }

    fun importRawText(title: String, rawText: String, languageCode: String) {
        viewModelScope.launch {
            _importStatus.value = ImportStatus.Loading("Splitting into micro-chapters...")
            try {
                val doc = documentImporter.buildDocumentFromText(
                    title = title,
                    author = "Pasted Text",
                    rawText = rawText,
                    languageCode = languageCode,
                    sourceType = "TEXT"
                )
                libraryRepository.saveImportedBook(doc, isDemo = false)
                    .onSuccess { bookId ->
                        _selectedBookId.value = bookId
                        _importStatus.value = ImportStatus.Success(bookId, doc.title)
                    }
                    .onFailure { err ->
                        _importStatus.value = ImportStatus.Error(err.localizedMessage ?: "Failed to save text.")
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _importStatus.value = ImportStatus.Error(e.localizedMessage ?: "Invalid text input.")
            }
        }
    }

    fun resetImportStatus() {
        _importStatus.value = ImportStatus.Idle
    }

    fun toggleVocabMastery(entry: VocabEntryDoc) {
        viewModelScope.launch {
            val nextMastered = entry.masteryStatus != "MASTERED"
            libraryRepository.updateVocabMastery(entry.id, nextMastered)
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Failed to update mastery."
                }
        }
    }

    fun deleteVocabEntry(vocabId: String) {
        viewModelScope.launch {
            libraryRepository.deleteVocabEntry(vocabId)
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Failed to delete entry."
                }
        }
    }

    fun exportVocabCsv(context: Context, uri: Uri) {
        val entries = (vocabState.value as? UiState.Success)?.data.orEmpty()
        if (entries.isEmpty()) {
            _feedbackMessage.value = "No saved vocabulary to export."
            return
        }
        CsvExporter.writeCsvToUri(context, uri, entries)
            .onSuccess {
                _feedbackMessage.value = "Exported ${entries.size} cards to CSV for Anki."
            }
            .onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "CSV export failed."
            }
    }

    fun clearFeedbackMessage() {
        _feedbackMessage.value = null
    }

    private companion object {
        const val TAG = "LexiReadVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
