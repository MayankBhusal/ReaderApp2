package com.example.data.local

import com.example.data.parser.TextChapterizer
import com.example.model.BookDoc
import com.example.model.ChapterDoc
import com.example.model.ImportedDocument
import com.example.model.LearningWordDoc
import com.example.model.VocabEntryDoc
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class LocalLibraryRepository(
    private val libraryDao: LibraryDao
) {
    fun observeBooks(): Flow<List<BookDoc>> = libraryDao.observeBooks().map { rows ->
        rows.map { it.toModel() }
    }

    fun observeChapters(bookId: String): Flow<List<ChapterDoc>> = libraryDao.observeChapters(bookId).map { rows ->
        rows.map { it.toModel() }
    }

    fun observeLearningWords(): Flow<List<LearningWordDoc>> = libraryDao.observeLearningWords().map { rows ->
        rows.map { it.toModel() }
    }

    fun observeVocab(): Flow<List<VocabEntryDoc>> = libraryDao.observeVocabEntries().map { rows ->
        rows.map { it.toModel() }
    }

    suspend fun hasBooks(): Boolean = libraryDao.getBookCount() > 0

    suspend fun saveImportedBook(
        document: ImportedDocument,
        isDemo: Boolean = false
    ): Result<String> {
        return try {
            val now = System.currentTimeMillis()
            val bookId = if (isDemo) "demo_el_relojero" else UUID.randomUUID().toString()
            val chapters = document.chapters.take(500)
            require(chapters.isNotEmpty()) { "Book must contain at least one chapter." }

            val bookEntity = BookEntity(
                id = bookId,
                title = document.title.trim().take(200).ifBlank { "Untitled" },
                author = document.author.trim().take(120),
                languageCode = document.languageCode.trim().lowercase().take(12).ifBlank { "es" },
                sourceType = document.sourceType,
                chapterCount = chapters.size.toLong(),
                currentChapterIndex = 0L,
                totalWords = document.totalWords.toLong().coerceAtLeast(0L),
                demoBook = isDemo,
                createdAtMillis = now,
                updatedAtMillis = now
            )

            val chapterEntities = chapters.map { ch ->
                ChapterEntity(
                    id = "${bookId}_ch_${ch.chapterIndex}",
                    bookId = bookId,
                    chapterIndex = ch.chapterIndex.toLong(),
                    title = ch.title.trim().take(200).ifBlank { "Chapter ${ch.chapterIndex + 1}" },
                    content = ch.content.ifBlank { "(Empty chapter)" },
                    wordCount = ch.wordCount.toLong().coerceAtLeast(0L),
                    completed = false,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            }

            libraryDao.insertBookWithChapters(bookEntity, chapterEntities)
            Result.success(bookId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateCurrentChapterIndex(bookId: String, chapterIndex: Int): Result<Unit> {
        return try {
            libraryDao.updateCurrentChapterIndex(
                bookId = bookId,
                chapterIndex = chapterIndex.toLong().coerceAtLeast(0L),
                updatedAt = System.currentTimeMillis()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateBookLanguage(bookId: String, languageCode: String): Result<Unit> {
        return try {
            libraryDao.updateBookLanguage(
                bookId = bookId,
                languageCode = languageCode.trim().lowercase().take(12).ifBlank { "es" },
                updatedAt = System.currentTimeMillis()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markChapterCompleted(bookId: String, chapterId: String, completed: Boolean): Result<Unit> {
        return try {
            libraryDao.updateChapterCompleted(
                bookId = bookId,
                chapterId = chapterId,
                completed = completed,
                updatedAt = System.currentTimeMillis()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteBook(bookId: String): Result<Unit> {
        return try {
            libraryDao.deleteBookById(bookId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markWordAsLearning(word: String, languageCode: String): Result<Unit> {
        val norm = TextChapterizer.normalizeWord(word)
        if (norm.isBlank()) return Result.success(Unit)
        val safeLang = languageCode.lowercase().take(12).ifBlank { "es" }
        val docId = TextChapterizer.learningWordDocId(safeLang, norm)
        return try {
            val now = System.currentTimeMillis()
            val existing = libraryDao.getLearningWord(docId)
            val entity = if (existing != null) {
                existing.copy(
                    displayWord = word.trim().take(100),
                    tapCount = existing.tapCount + 1L,
                    updatedAtMillis = now
                )
            } else {
                LearningWordEntity(
                    id = docId,
                    normalizedWord = norm.take(100),
                    displayWord = word.trim().take(100),
                    languageCode = safeLang,
                    status = "LEARNING",
                    tapCount = 1L,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            }
            libraryDao.upsertLearningWord(entity)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveVocabEntry(
        word: String,
        lemma: String,
        partOfSpeech: String,
        meaning: String,
        contextSentence: String,
        sentenceTranslation: String,
        bookId: String,
        bookTitle: String,
        languageCode: String
    ): Result<Unit> {
        val norm = TextChapterizer.normalizeWord(word).ifBlank { word.lowercase().take(100) }
        val safeLang = languageCode.lowercase().take(12).ifBlank { "es" }
        return try {
            val now = System.currentTimeMillis()
            libraryDao.insertVocabEntry(
                VocabEntryEntity(
                    id = UUID.randomUUID().toString(),
                    word = word.trim().take(100).ifBlank { norm },
                    normalizedWord = norm.take(100),
                    lemma = lemma.trim().take(100),
                    partOfSpeech = partOfSpeech.trim().take(50),
                    meaning = meaning.trim().take(500).ifBlank { "Saved expression" },
                    contextSentence = contextSentence.trim().take(2000),
                    sentenceTranslation = sentenceTranslation.trim().take(2000),
                    bookId = bookId.take(128),
                    bookTitle = bookTitle.trim().take(200),
                    languageCode = safeLang,
                    masteryStatus = "LEARNING",
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateVocabMastery(vocabId: String, mastered: Boolean): Result<Unit> {
        return try {
            libraryDao.updateVocabMastery(
                vocabId = vocabId,
                status = if (mastered) "MASTERED" else "LEARNING",
                updatedAt = System.currentTimeMillis()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteVocabEntry(vocabId: String): Result<Unit> {
        return try {
            libraryDao.deleteVocabById(vocabId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun BookEntity.toModel() = BookDoc(
        id = id,
        title = title,
        author = author,
        languageCode = languageCode,
        sourceType = sourceType,
        chapterCount = chapterCount,
        currentChapterIndex = currentChapterIndex,
        totalWords = totalWords,
        demoBook = demoBook,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    private fun ChapterEntity.toModel() = ChapterDoc(
        id = id,
        bookId = bookId,
        chapterIndex = chapterIndex,
        title = title,
        content = content,
        wordCount = wordCount,
        completed = completed,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    private fun LearningWordEntity.toModel() = LearningWordDoc(
        id = id,
        normalizedWord = normalizedWord,
        displayWord = displayWord,
        languageCode = languageCode,
        status = status,
        tapCount = tapCount,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    private fun VocabEntryEntity.toModel() = VocabEntryDoc(
        id = id,
        word = word,
        normalizedWord = normalizedWord,
        lemma = lemma,
        partOfSpeech = partOfSpeech,
        meaning = meaning,
        contextSentence = contextSentence,
        sentenceTranslation = sentenceTranslation,
        bookId = bookId,
        bookTitle = bookTitle,
        languageCode = languageCode,
        masteryStatus = masteryStatus,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}
