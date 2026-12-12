package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.parser.ParagraphNode
import com.example.data.parser.TextChapterizer
import com.example.model.BookDoc
import com.example.model.ChapterDoc
import com.example.model.LearningWordDoc
import com.example.model.ReaderFontOption
import com.example.model.ReaderSettings
import com.example.model.SupportedLanguage
import com.example.model.UiState
import com.example.ui.SentenceSheetState
import com.example.ui.WordTooltipState
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.theme.LocalReaderHighlights
import com.example.ui.theme.resolveReadingFontFamily
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

private const val TAG_TOKEN = "TOKEN"
private const val LONG_PRESS_THRESHOLD_MS = 400L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    book: BookDoc?,
    chaptersState: UiState<List<ChapterDoc>>,
    learningWords: Map<String, LearningWordDoc>,
    readerSettings: ReaderSettings,
    wordTooltip: WordTooltipState?,
    sentenceSheet: SentenceSheetState?,
    isSpeaking: Boolean,
    onSelectChapter: (Int) -> Unit,
    onToggleChapterCompleted: (ChapterDoc) -> Unit,
    onWordSingleTap: (
        word: String,
        normalizedWord: String,
        sentence: String,
        languageCode: String,
        paragraphIndex: Int,
        anchorX: Float,
        anchorTopY: Float,
        anchorBottomY: Float
    ) -> Unit,
    onWordLongPress: (
        sentenceIndex: Int,
        sentence: String,
        tappedWord: String,
        languageCode: String,
        bookId: String,
        bookTitle: String
    ) -> Unit,
    onDismissOverlays: () -> Unit,
    onSpeak: (String, String) -> Unit,
    onStopSpeak: () -> Unit,
    onSaveTooltipWord: (WordTooltipState) -> Unit,
    onSaveSentenceToVocab: () -> Unit,
    onToggleDarkPaper: (Boolean) -> Unit,
    onSelectFont: (String) -> Unit,
    onUpdateFontSize: (Float) -> Unit,
    onChangeBookLanguage: (String) -> Unit,
    onNavigateToLibrary: () -> Unit,
    onNavigateToVocabulary: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (book == null) {
        EmptyReaderView(onNavigateToLibrary = onNavigateToLibrary, modifier = modifier)
        return
    }

    var showTypographySheet by remember { mutableStateOf(false) }
    var showChapterMenu by remember { mutableStateOf(false) }
    var showLanguagePicker by remember { mutableStateOf(false) }

    val chapters = (chaptersState as? UiState.Success)?.data.orEmpty()
    val safeIndex = book.currentChapterIndex.toInt().coerceIn(0, (chapters.size - 1).coerceAtLeast(0))
    val activeChapter = chapters.getOrNull(safeIndex)
    val bookLanguage = remember(book.languageCode) { SupportedLanguage.fromCode(book.languageCode) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Minimal distraction-free top reader bar (replaces bottom nav while reading)
        Surface(
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 0.dp
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onNavigateToLibrary,
                        modifier = Modifier.testTag("reader_back_to_library")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back_to_library),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 4.dp)
                    ) {
                        Text(
                            text = book.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (chapters.isNotEmpty()) {
                                Box {
                                    Row(
                                        modifier = Modifier
                                            .clickable { showChapterMenu = true }
                                            .padding(vertical = 2.dp)
                                            .testTag("chapter_selector_button"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Ch. ${safeIndex + 1}/${chapters.size}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (chapters.size > 1) {
                                            Icon(
                                                imageVector = Icons.Rounded.ExpandMore,
                                                contentDescription = stringResource(R.string.cd_select_chapter),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = showChapterMenu,
                                        onDismissRequest = { showChapterMenu = false }
                                    ) {
                                        chapters.forEachIndexed { idx, ch ->
                                            DropdownMenuItem(
                                                text = {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Text("${idx + 1}. ${ch.title} (${ch.wordCount}w)")
                                                        if (ch.completed) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.CheckCircle,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.tertiary,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                },
                                                onClick = {
                                                    showChapterMenu = false
                                                    onSelectChapter(idx)
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .clickable { showLanguagePicker = true }
                                    .padding(vertical = 2.dp)
                                    .testTag("reader_language_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = stringResource(R.string.cd_change_language),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = bookLanguage.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onNavigateToVocabulary,
                            modifier = Modifier.testTag("reader_open_vocab")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Bookmarks,
                                contentDescription = stringResource(R.string.cd_open_vocabulary),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { onToggleDarkPaper(!readerSettings.darkPaper) },
                            modifier = Modifier.testTag("toggle_theme_button")
                        ) {
                            Icon(
                                imageVector = if (readerSettings.darkPaper) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = stringResource(R.string.cd_toggle_reading_theme),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { showTypographySheet = true },
                            modifier = Modifier.testTag("typography_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FormatSize,
                                contentDescription = stringResource(R.string.cd_reading_appearance),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            }
        }

        // Main Reading Canvas + Anchored Word Tooltip + Sentence Sheet
        when (chaptersState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = chaptersState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            is UiState.Success -> {
                if (activeChapter == null) {
                    EmptyReaderView(onNavigateToLibrary = onNavigateToLibrary)
                } else {
                    ReaderChapterCanvas(
                        book = book,
                        chapter = activeChapter,
                        totalChapters = chapters.size,
                        learningWords = learningWords,
                        readerSettings = readerSettings,
                        wordTooltip = wordTooltip,
                        sentenceSheet = sentenceSheet,
                        isSpeaking = isSpeaking,
                        onSelectChapter = onSelectChapter,
                        onToggleChapterCompleted = { onToggleChapterCompleted(activeChapter) },
                        onWordSingleTap = onWordSingleTap,
                        onWordLongPress = onWordLongPress,
                        onDismissOverlays = onDismissOverlays,
                        onSpeak = onSpeak,
                        onStopSpeak = onStopSpeak,
                        onSaveTooltipWord = onSaveTooltipWord,
                        onSaveSentenceToVocab = onSaveSentenceToVocab,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showTypographySheet) {
        ModalBottomSheet(
            onDismissRequest = { showTypographySheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            ReaderAppearanceSheet(
                settings = readerSettings,
                bookLanguageCode = book.languageCode,
                onToggleDarkPaper = onToggleDarkPaper,
                onSelectFont = onSelectFont,
                onUpdateFontSize = onUpdateFontSize,
                onOpenLanguagePicker = {
                    showTypographySheet = false
                    showLanguagePicker = true
                },
                onClose = { showTypographySheet = false }
            )
        }
    }

    if (showLanguagePicker) {
        LanguagePickerDialog(
            selectedLanguageCode = book.languageCode,
            onSelectLanguage = { lang -> onChangeBookLanguage(lang.code) },
            onDismiss = { showLanguagePicker = false }
        )
    }
}

@Composable
private fun ReaderChapterCanvas(
    book: BookDoc,
    chapter: ChapterDoc,
    totalChapters: Int,
    learningWords: Map<String, LearningWordDoc>,
    readerSettings: ReaderSettings,
    wordTooltip: WordTooltipState?,
    sentenceSheet: SentenceSheetState?,
    isSpeaking: Boolean,
    onSelectChapter: (Int) -> Unit,
    onToggleChapterCompleted: () -> Unit,
    onWordSingleTap: (String, String, String, String, Int, Float, Float, Float) -> Unit,
    onWordLongPress: (Int, String, String, String, String, String) -> Unit,
    onDismissOverlays: () -> Unit,
    onSpeak: (String, String) -> Unit,
    onStopSpeak: () -> Unit,
    onSaveTooltipWord: (WordTooltipState) -> Unit,
    onSaveSentenceToVocab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val paragraphs = remember(chapter.id, chapter.content) {
        TextChapterizer.tokenizeChapterContent(chapter.content)
    }
    val listState = rememberLazyListState()
    var containerBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val isRtlBook = remember(book.languageCode) { SupportedLanguage.isRtl(book.languageCode) }
    val readingDirection = if (isRtlBook) LayoutDirection.Rtl else LayoutDirection.Ltr
    val readingTextDirection = if (isRtlBook) TextDirection.Rtl else TextDirection.ContentOrLtr
    val readingFontFamily = remember(readerSettings.fontId, book.languageCode) {
        resolveReadingFontFamily(readerSettings.fontOption, book.languageCode)
    }
    val readingTextStyle = TextStyle(
        fontFamily = readingFontFamily,
        fontSize = readerSettings.fontSizeSp.sp,
        lineHeight = (readerSettings.fontSizeSp * 1.72f).sp,
        textDirection = readingTextDirection,
        textAlign = TextAlign.Start,
        color = MaterialTheme.colorScheme.onBackground
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { containerBoundsInRoot = it.boundsInRoot() }
            .onSizeChanged { containerSize = it }
    ) {
        val horizontalPad = if (maxWidth >= 700.dp) 40.dp else 20.dp

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = wordTooltip != null || sentenceSheet != null
                ) {
                    onDismissOverlays()
                },
            contentPadding = PaddingValues(
                start = horizontalPad,
                end = horizontalPad,
                top = 20.dp,
                bottom = if (sentenceSheet != null) 250.dp else 48.dp
            ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item(key = "chapter_header_${chapter.id}") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .padding(bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides readingDirection) {
                        Text(
                            text = chapter.title,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = readingFontFamily,
                                textDirection = readingTextDirection,
                                textAlign = TextAlign.Start
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text(
                        text = "${chapter.wordCount} words · Tap a word for meaning · Hold 0.4s for sentence",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(top = 6.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    )
                }
            }

            items(
                items = paragraphs,
                key = { "${chapter.id}_p_${it.paragraphIndex}" }
            ) { paragraph ->
                CompositionLocalProvider(LocalLayoutDirection provides readingDirection) {
                    InteractiveParagraph(
                        paragraph = paragraph,
                        languageCode = book.languageCode,
                        learningWords = learningWords,
                        highlightedSentenceIndex = sentenceSheet?.sentenceIndex,
                        activeTooltipParagraph = wordTooltip?.paragraphIndex,
                        activeTooltipWord = wordTooltip?.normalizedWord,
                        textStyle = readingTextStyle,
                        containerBoundsInRoot = containerBoundsInRoot,
                        onWordSingleTap = onWordSingleTap,
                        onWordLongPress = { sIdx, sentence, tappedWord ->
                            onWordLongPress(
                                sIdx,
                                sentence,
                                tappedWord,
                                book.languageCode,
                                book.id,
                                book.title
                            )
                        },
                        onTapNonWord = onDismissOverlays,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                            .padding(bottom = 18.dp)
                    )
                }
            }

            item(key = "chapter_footer_${chapter.id}") {
                ChapterFooterControls(
                    chapter = chapter,
                    totalChapters = totalChapters,
                    onPrev = { onSelectChapter(chapter.chapterIndex.toInt() - 1) },
                    onNext = { onSelectChapter(chapter.chapterIndex.toInt() + 1) },
                    onToggleCompleted = onToggleChapterCompleted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .padding(top = 12.dp, bottom = 24.dp)
                )
            }
        }

        // Floating Anchored Word Tooltip (Single Tap)
        if (wordTooltip != null) {
            AnchoredWordTooltip(
                tooltip = wordTooltip,
                containerSize = containerSize,
                isSpeaking = isSpeaking,
                onSpeak = { onSpeak(wordTooltip.word, wordTooltip.languageCode) },
                onStopSpeak = onStopSpeak,
                onSaveToVocab = { onSaveTooltipWord(wordTooltip) },
                onDismiss = onDismissOverlays
            )
        }

        // Slide-up Sentence Translation Card (400ms Long Press)
        AnimatedVisibility(
            visible = sentenceSheet != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            if (sentenceSheet != null) {
                SentenceTranslationCard(
                    state = sentenceSheet,
                    isSpeaking = isSpeaking,
                    onSpeakSentence = { onSpeak(sentenceSheet.sentence, sentenceSheet.languageCode) },
                    onStopSpeak = onStopSpeak,
                    onSaveToVocab = onSaveSentenceToVocab,
                    onDismiss = onDismissOverlays,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                )
            }
        }
    }
}

@Composable
private fun InteractiveParagraph(
    paragraph: ParagraphNode,
    languageCode: String,
    learningWords: Map<String, LearningWordDoc>,
    highlightedSentenceIndex: Int?,
    activeTooltipParagraph: Int?,
    activeTooltipWord: String?,
    textStyle: TextStyle,
    containerBoundsInRoot: Rect,
    onWordSingleTap: (String, String, String, String, Int, Float, Float, Float) -> Unit,
    onWordLongPress: (Int, String, String) -> Unit,
    onTapNonWord: () -> Unit,
    modifier: Modifier = Modifier
) {
    val highlights = LocalReaderHighlights.current
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val haptic = LocalHapticFeedback.current
    val langLower = languageCode.lowercase()

    val tokenLookup = remember(paragraph) {
        buildMap {
            for (sentence in paragraph.sentences) {
                for (token in sentence.tokens) {
                    put("${sentence.sentenceIndex}|${token.tokenIndex}", Pair(sentence, token))
                }
            }
        }
    }

    val annotatedText: AnnotatedString = remember(
        paragraph,
        learningWords,
        highlightedSentenceIndex,
        activeTooltipParagraph,
        activeTooltipWord,
        highlights,
        primaryContainer
    ) {
        buildAnnotatedString {
            for ((sPos, sentence) in paragraph.sentences.withIndex()) {
                if (sPos > 0) {
                    if (sentence.sentenceIndex == highlightedSentenceIndex) {
                        pushStyle(SpanStyle(background = highlights.sentenceBackground))
                        append(" ")
                        pop()
                    } else {
                        append(" ")
                    }
                }
                val isSentenceSelected = sentence.sentenceIndex == highlightedSentenceIndex
                for (token in sentence.tokens) {
                    if (token.isWord) {
                        val isLearning = learningWords["$langLower:${token.normalizedWord}"]
                            ?.status == "LEARNING"
                        val isActiveWord = activeTooltipParagraph == paragraph.paragraphIndex &&
                            activeTooltipWord == token.normalizedWord

                        val bgColor = when {
                            isActiveWord -> primaryContainer
                            isSentenceSelected -> highlights.sentenceBackground
                            isLearning -> highlights.learningBackground
                            else -> androidx.compose.ui.graphics.Color.Transparent
                        }

                        val spanStyle = SpanStyle(
                            background = bgColor,
                            color = if (isActiveWord) onPrimaryContainer else textStyle.color,
                            fontWeight = if (isActiveWord) FontWeight.SemiBold else FontWeight.Normal,
                            textDecoration = if (isLearning && !isSentenceSelected) {
                                TextDecoration.Underline
                            } else {
                                TextDecoration.None
                            }
                        )

                        pushStringAnnotation(
                            tag = TAG_TOKEN,
                            annotation = "${sentence.sentenceIndex}|${token.tokenIndex}"
                        )
                        pushStyle(spanStyle)
                        append(token.text)
                        pop()
                        pop()
                    } else {
                        if (isSentenceSelected) {
                            pushStyle(SpanStyle(background = highlights.sentenceBackground))
                            append(token.text)
                            pop()
                        } else {
                            append(token.text)
                        }
                    }
                }
            }
        }
    }

    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var paragraphBoundsInRoot by remember { mutableStateOf(Rect.Zero) }

    Text(
        text = annotatedText,
        style = textStyle,
        onTextLayout = { textLayoutResult = it },
        modifier = modifier
            .onGloballyPositioned { paragraphBoundsInRoot = it.boundsInRoot() }
            .pointerInput(paragraph, languageCode) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    val layout = textLayoutResult ?: return@awaitEachGesture
                    val charOffset = layout.getOffsetForPosition(downPos)
                    val annotation = annotatedText
                        .getStringAnnotations(TAG_TOKEN, charOffset, charOffset)
                        .firstOrNull()
                        ?: annotatedText
                            .getStringAnnotations(
                                TAG_TOKEN,
                                (charOffset - 1).coerceAtLeast(0),
                                charOffset
                            )
                            .firstOrNull()

                    val targetPair = annotation?.let { tokenLookup[it.item] }
                    if (annotation == null || targetPair == null) {
                        val upBeforeTimeout = withTimeoutOrNull(LONG_PRESS_THRESHOLD_MS) {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull false
                                if ((change.position - downPos).getDistance() > touchSlop) {
                                    return@withTimeoutOrNull false
                                }
                                if (change.changedToUpIgnoreConsumed()) {
                                    return@withTimeoutOrNull true
                                }
                            }
                        }
                        if (upBeforeTimeout == true) {
                            onTapNonWord()
                        }
                        return@awaitEachGesture
                    }

                    var movedTooMuch = false
                    var releasedEarly = false

                    val timedOutcome = withTimeoutOrNull(LONG_PRESS_THRESHOLD_MS) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if ((change.position - downPos).getDistance() > touchSlop) {
                                movedTooMuch = true
                                break
                            }
                            if (change.changedToUpIgnoreConsumed()) {
                                change.consume()
                                releasedEarly = true
                                break
                            }
                        }
                    }

                    if (movedTooMuch) {
                        return@awaitEachGesture
                    }

                    val (sentenceNode, token) = targetPair

                    if (releasedEarly && timedOutcome != null) {
                        // Immediate Single Tap (< 400ms, zero double-tap delay)
                        val startBox = layout.getBoundingBox(annotation.start)
                        val endBox = layout.getBoundingBox((annotation.end - 1).coerceAtLeast(annotation.start))
                        val relLeft = paragraphBoundsInRoot.left - containerBoundsInRoot.left
                        val relTop = paragraphBoundsInRoot.top - containerBoundsInRoot.top
                        val wordLeft = minOf(startBox.left, endBox.left)
                        val wordRight = maxOf(startBox.right, endBox.right)
                        val centerX = relLeft + (wordLeft + wordRight) / 2f
                        val topY = relTop + minOf(startBox.top, endBox.top)
                        val bottomY = relTop + maxOf(startBox.bottom, endBox.bottom)

                        onWordSingleTap(
                            token.text,
                            token.normalizedWord,
                            sentenceNode.rawText,
                            languageCode,
                            paragraph.paragraphIndex,
                            centerX,
                            topY,
                            bottomY
                        )
                    } else if (timedOutcome == null) {
                        // 400ms Tap-and-Hold Long Press triggered while finger is still down
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onWordLongPress(
                            sentenceNode.sentenceIndex,
                            sentenceNode.rawText,
                            token.text
                        )
                        // Consume remaining events until pointer release
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (change.changedToUpIgnoreConsumed()) break
                        }
                    }
                }
            }
    )
}

@Composable
private fun AnchoredWordTooltip(
    tooltip: WordTooltipState,
    containerSize: IntSize,
    isSpeaking: Boolean,
    onSpeak: () -> Unit,
    onStopSpeak: () -> Unit,
    onSaveToVocab: () -> Unit,
    onDismiss: () -> Unit
) {
    val highlights = LocalReaderHighlights.current
    val density = LocalDensity.current
    var cardSize by remember { mutableStateOf(IntSize.Zero) }
    val marginPx = with(density) { 12.dp.roundToPx() }
    val gapPx = with(density) { 10.dp.roundToPx() }

    val xOffset = if (containerSize.width > 0 && cardSize.width > 0) {
        (tooltip.anchorX.roundToInt() - cardSize.width / 2)
            .coerceIn(marginPx, (containerSize.width - cardSize.width - marginPx).coerceAtLeast(marginPx))
    } else {
        marginPx
    }

    val yOffset = if (containerSize.height > 0 && cardSize.height > 0) {
        val aboveY = tooltip.anchorTopY.roundToInt() - cardSize.height - gapPx
        val belowY = tooltip.anchorBottomY.roundToInt() + gapPx
        if (aboveY >= marginPx) {
            aboveY
        } else {
            belowY.coerceAtMost((containerSize.height - cardSize.height - marginPx).coerceAtLeast(marginPx))
        }
    } else {
        marginPx
    }

    Card(
        modifier = Modifier
            .offset { IntOffset(xOffset, yOffset) }
            .widthIn(min = 220.dp, max = 310.dp)
            .onSizeChanged { cardSize = it }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { /* Consume click inside tooltip */ }
            .testTag("word_tooltip_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = highlights.tooltipBackground),
        border = BorderStroke(1.dp, highlights.tooltipBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = tooltip.word,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = resolveReadingFontFamily(ReaderFontOption.AUTO, tooltip.languageCode),
                            textDirection = TextDirection.Content
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = { if (isSpeaking) onStopSpeak() else onSpeak() },
                        modifier = Modifier
                            .size(36.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("tooltip_speak_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = stringResource(R.string.cd_pronounce_word),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_tooltip),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            when (val lookup = tooltip.lookupState) {
                is UiState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = stringResource(R.string.looking_up_meaning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is UiState.Error -> {
                    Text(
                        text = lookup.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                is UiState.Success -> {
                    Text(
                        text = lookup.data.meaning,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${lookup.data.lemma} · ${lookup.data.partOfSpeech}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        TextButton(
                            onClick = onSaveToVocab,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("tooltip_save_vocab_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkAdd,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.save_word),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SentenceTranslationCard(
    state: SentenceSheetState,
    isSpeaking: Boolean,
    onSpeakSentence: () -> Unit,
    onStopSpeak: () -> Unit,
    onSaveToVocab: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.testTag("sentence_translation_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.sentence_translation_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { if (isSpeaking) onStopSpeak() else onSpeakSentence() },
                        modifier = Modifier.testTag("sentence_speak_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = stringResource(R.string.cd_read_sentence),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close_sentence_sheet),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            val isRtlSentence = SupportedLanguage.isRtl(state.languageCode)
            CompositionLocalProvider(
                LocalLayoutDirection provides if (isRtlSentence) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                Text(
                    text = state.sentence,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = resolveReadingFontFamily(ReaderFontOption.AUTO, state.languageCode),
                        textDirection = if (isRtlSentence) TextDirection.Rtl else TextDirection.ContentOrLtr,
                        textAlign = TextAlign.Start
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            when (val t = state.translationState) {
                is UiState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = stringResource(R.string.translating_sentence),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is UiState.Error -> {
                    Text(
                        text = t.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                is UiState.Success -> {
                    Text(
                        text = t.data.translation,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (state.saveError != null) {
                Text(
                    text = state.saveError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.tappedWord.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Word: ${state.tappedWord}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Button(
                    onClick = onSaveToVocab,
                    enabled = !state.isSavingVocab && !state.vocabSaved && state.translationState is UiState.Success,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.vocabSaved) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    ),
                    modifier = Modifier.testTag("save_to_vocab_button")
                ) {
                    if (state.isSavingVocab) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (state.vocabSaved) Icons.Rounded.Check else Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.vocabSaved) {
                                stringResource(R.string.saved_to_vocab)
                            } else {
                                stringResource(R.string.save_to_vocab)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterFooterControls(
    chapter: ChapterDoc,
    totalChapters: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggleCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val idx = chapter.chapterIndex.toInt()
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onPrev,
                enabled = idx > 0,
                modifier = Modifier.testTag("prev_chapter_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.prev_chapter))
            }

            FilledTonalButton(
                onClick = onToggleCompleted,
                modifier = Modifier.testTag("mark_chapter_complete_button")
            ) {
                Icon(
                    imageVector = if (chapter.completed) Icons.Rounded.CheckCircle else Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (chapter.completed) stringResource(R.string.chapter_completed)
                    else stringResource(R.string.mark_complete)
                )
            }

            Button(
                onClick = onNext,
                enabled = idx + 1 < totalChapters,
                modifier = Modifier.testTag("next_chapter_button")
            ) {
                Text(stringResource(R.string.next_chapter))
                Spacer(modifier = Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ReaderAppearanceSheet(
    settings: ReaderSettings,
    bookLanguageCode: String,
    onToggleDarkPaper: (Boolean) -> Unit,
    onSelectFont: (String) -> Unit,
    onUpdateFontSize: (Float) -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onClose: () -> Unit
) {
    val activeLanguage = remember(bookLanguageCode) { SupportedLanguage.fromCode(bookLanguageCode) }
    val fontRows = remember { ReaderFontOption.entries.chunked(2) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.reading_appearance),
                style = MaterialTheme.typography.titleLarge
            )
            TextButton(onClick = onClose) {
                Text(stringResource(R.string.done))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(stringResource(R.string.reading_language_label), style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "${activeLanguage.displayName} (${activeLanguage.nativeName})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onOpenLanguagePicker,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("appearance_change_language_button")
            ) {
                Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.change_action))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(stringResource(R.string.dark_paper_mode), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.dark_paper_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = settings.darkPaper,
                onCheckedChange = onToggleDarkPaper,
                modifier = Modifier.testTag("dark_paper_switch")
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(stringResource(R.string.font_size), style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "${settings.fontSizeSp.roundToInt()} sp",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = settings.fontSizeSp,
                onValueChange = onUpdateFontSize,
                valueRange = 15f..26f,
                steps = 10,
                modifier = Modifier.testTag("font_size_slider")
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.font_style), style = MaterialTheme.typography.titleSmall)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fontRows.forEach { rowOptions ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowOptions.forEach { option ->
                            val isSelected = settings.fontOption == option
                            val previewFamily = remember(option, bookLanguageCode) {
                                resolveReadingFontFamily(option, bookLanguageCode)
                            }
                            Surface(
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clickable { onSelectFont(option.id) }
                                    .testTag("font_option_${option.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = option.displayName,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = previewFamily
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = option.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (rowOptions.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyReaderView(
    onNavigateToLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = stringResource(R.string.no_book_selected),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = stringResource(R.string.no_book_selected_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onNavigateToLibrary) {
                Text(stringResource(R.string.go_to_library))
            }
        }
    }
}
