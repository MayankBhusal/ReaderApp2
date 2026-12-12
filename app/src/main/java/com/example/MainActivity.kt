package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.TtsManager
import com.example.core.configureAppCheck
import com.example.data.local.AppCacheDatabase
import com.example.data.local.LocalLibraryRepository
import com.example.data.local.ReaderPreferencesStore
import com.example.data.parser.DocumentImporter
import com.example.data.remote.TranslationRepository
import com.example.model.UiState
import com.example.ui.LexiReadViewModel
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.screens.VocabularyScreen
import com.example.ui.theme.LexiReadTheme

enum class AppDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    LIBRARY(
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Rounded.LibraryBooks,
        unselectedIcon = Icons.Outlined.LibraryBooks,
        testTag = "nav_library"
    ),
    READER(
        labelRes = R.string.nav_reader,
        selectedIcon = Icons.AutoMirrored.Rounded.MenuBook,
        unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook,
        testTag = "nav_reader"
    ),
    VOCABULARY(
        labelRes = R.string.nav_vocabulary,
        selectedIcon = Icons.Rounded.Bookmarks,
        unselectedIcon = Icons.Outlined.Bookmarks,
        testTag = "nav_vocabulary"
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase AI operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            LexiReadShell()
        }
    }
}

@Composable
private fun LexiReadShell() {
    val context = LocalContext.current
    val ttsManager = remember(context) { TtsManager(context) }

    DisposableEffect(ttsManager) {
        onDispose { ttsManager.shutdown() }
    }

    val viewModel: LexiReadViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = AppCacheDatabase.getInstance(app)
                LexiReadViewModel(
                    libraryRepository = LocalLibraryRepository(db.libraryDao()),
                    translationRepository = TranslationRepository(db.translationCacheDao()),
                    preferencesStore = ReaderPreferencesStore(app),
                    documentImporter = DocumentImporter(),
                    ttsManager = ttsManager
                )
            }
        }
    )

    val readerSettings by viewModel.readerSettings.collectAsStateWithLifecycle()
    val booksState by viewModel.booksState.collectAsStateWithLifecycle()
    val chaptersState by viewModel.chaptersState.collectAsStateWithLifecycle()
    val selectedBookId by viewModel.selectedBookId.collectAsStateWithLifecycle()
    val learningWords by viewModel.learningWordsMap.collectAsStateWithLifecycle()
    val vocabState by viewModel.vocabState.collectAsStateWithLifecycle()
    val wordTooltip by viewModel.wordTooltipState.collectAsStateWithLifecycle()
    val sentenceSheet by viewModel.sentenceSheetState.collectAsStateWithLifecycle()
    val importStatus by viewModel.importStatus.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    // Launch directly into the pre-loaded demo chapter so reading gestures work immediately
    var currentTab by rememberSaveable { mutableStateOf(AppDestination.READER) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedbackMessage()
        }
    }

    BackHandler(enabled = currentTab != AppDestination.LIBRARY || wordTooltip != null || sentenceSheet != null) {
        if (wordTooltip != null || sentenceSheet != null) {
            viewModel.dismissOverlays()
        } else if (currentTab != AppDestination.LIBRARY) {
            currentTab = AppDestination.LIBRARY
        }
    }

    val books = (booksState as? UiState.Success)?.data.orEmpty()
    val activeBook = remember(books, selectedBookId) {
        books.firstOrNull { it.id == selectedBookId } ?: books.firstOrNull()
    }
    val vocabList = (vocabState as? UiState.Success)?.data.orEmpty()

    LexiReadTheme(darkTheme = readerSettings.darkPaper) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp
            val showNavChrome = currentTab != AppDestination.READER

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail && showNavChrome) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.navigationBarsPadding()
                        ) {
                            AppDestination.entries.forEach { dest ->
                                val selected = currentTab == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && showNavChrome) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .statusBarsPadding()
                                .navigationBarsPadding()
                        ) {
                            AppDestination.entries.forEach { dest ->
                                val selected = currentTab == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }

                    when (currentTab) {
                        AppDestination.LIBRARY -> {
                            LibraryScreen(
                                booksState = booksState,
                                selectedBookId = activeBook?.id,
                                learningWordsCount = learningWords.size,
                                vocabCount = vocabList.size,
                                importStatus = importStatus,
                                onOpenBook = { book ->
                                    viewModel.selectBook(book.id)
                                    currentTab = AppDestination.READER
                                },
                                onDeleteBook = viewModel::deleteBook,
                                onImportFile = { uri, lang ->
                                    viewModel.importFile(context, uri, lang)
                                },
                                onImportWikipediaUrl = viewModel::importWikipediaUrl,
                                onImportRawText = viewModel::importRawText,
                                onResetImportStatus = viewModel::resetImportStatus,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        AppDestination.READER -> {
                            ReaderScreen(
                                book = activeBook,
                                chaptersState = chaptersState,
                                learningWords = learningWords,
                                readerSettings = readerSettings,
                                wordTooltip = wordTooltip,
                                sentenceSheet = sentenceSheet,
                                isSpeaking = isSpeaking,
                                onSelectChapter = { idx ->
                                    activeBook?.let { viewModel.selectChapter(it.id, idx) }
                                },
                                onToggleChapterCompleted = { ch ->
                                    activeBook?.let { viewModel.toggleChapterCompleted(it.id, ch) }
                                },
                                onWordSingleTap = viewModel::onWordSingleTapped,
                                onWordLongPress = viewModel::onWordLongPressed,
                                onDismissOverlays = viewModel::dismissOverlays,
                                onSpeak = viewModel::speak,
                                onStopSpeak = viewModel::stopSpeaking,
                                onSaveTooltipWord = { tooltip ->
                                    activeBook?.let {
                                        viewModel.saveTooltipWordToVocab(tooltip, it.id, it.title)
                                    }
                                },
                                onSaveSentenceToVocab = viewModel::saveCurrentSentenceToVocab,
                                onToggleDarkPaper = viewModel::toggleDarkPaper,
                                onSelectFont = viewModel::selectFont,
                                onUpdateFontSize = viewModel::updateFontSize,
                                onChangeBookLanguage = { langCode ->
                                    activeBook?.let { viewModel.updateBookLanguage(it.id, langCode) }
                                },
                                onNavigateToLibrary = { currentTab = AppDestination.LIBRARY },
                                onNavigateToVocabulary = { currentTab = AppDestination.VOCABULARY },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        AppDestination.VOCABULARY -> {
                            VocabularyScreen(
                                vocabState = vocabState,
                                isSpeaking = isSpeaking,
                                onSpeak = viewModel::speak,
                                onStopSpeak = viewModel::stopSpeaking,
                                onToggleMastery = viewModel::toggleVocabMastery,
                                onDeleteEntry = viewModel::deleteVocabEntry,
                                onExportCsv = { uri ->
                                    viewModel.exportVocabCsv(context, uri)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
