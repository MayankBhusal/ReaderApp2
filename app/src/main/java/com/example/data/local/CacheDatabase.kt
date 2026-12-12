package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "word_translation_cache")
data class WordCacheEntity(
    @PrimaryKey val cacheKey: String,
    val word: String,
    val lemma: String,
    val partOfSpeech: String,
    val meaning: String,
    val languageCode: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "sentence_translation_cache")
data class SentenceCacheEntity(
    @PrimaryKey val cacheKey: String,
    val sentence: String,
    val translation: String,
    val languageCode: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String,
    val languageCode: String,
    val sourceType: String,
    val chapterCount: Long,
    val currentChapterIndex: Long,
    val totalWords: Long,
    val demoBook: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(
    tableName = "chapters",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["bookId"])]
)
data class ChapterEntity(
    @PrimaryKey val id: String,
    val bookId: String,
    val chapterIndex: Long,
    val title: String,
    val content: String,
    val wordCount: Long,
    val completed: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "learning_words")
data class LearningWordEntity(
    @PrimaryKey val id: String,
    val normalizedWord: String,
    val displayWord: String,
    val languageCode: String,
    val status: String,
    val tapCount: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "vocab_entries")
data class VocabEntryEntity(
    @PrimaryKey val id: String,
    val word: String,
    val normalizedWord: String,
    val lemma: String,
    val partOfSpeech: String,
    val meaning: String,
    val contextSentence: String,
    val sentenceTranslation: String,
    val bookId: String,
    val bookTitle: String,
    val languageCode: String,
    val masteryStatus: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Dao
interface TranslationCacheDao {
    @Query("SELECT * FROM word_translation_cache WHERE cacheKey = :key LIMIT 1")
    suspend fun getWord(key: String): WordCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWord(entity: WordCacheEntity)

    @Query("SELECT * FROM sentence_translation_cache WHERE cacheKey = :key LIMIT 1")
    suspend fun getSentence(key: String): SentenceCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSentence(entity: SentenceCacheEntity)
}

@Dao
interface LibraryDao {
    @Query("SELECT * FROM books ORDER BY updatedAtMillis DESC")
    fun observeBooks(): Flow<List<BookEntity>>

    @Query("SELECT COUNT(*) FROM books")
    suspend fun getBookCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChapters(chapters: List<ChapterEntity>)

    @Transaction
    suspend fun insertBookWithChapters(book: BookEntity, chapters: List<ChapterEntity>) {
        insertBook(book)
        insertChapters(chapters)
    }

    @Query("UPDATE books SET currentChapterIndex = :chapterIndex, updatedAtMillis = :updatedAt WHERE id = :bookId")
    suspend fun updateCurrentChapterIndex(bookId: String, chapterIndex: Long, updatedAt: Long)

    @Query("UPDATE books SET languageCode = :languageCode, updatedAtMillis = :updatedAt WHERE id = :bookId")
    suspend fun updateBookLanguage(bookId: String, languageCode: String, updatedAt: Long)

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteBookById(bookId: String)

    @Query("SELECT * FROM chapters WHERE bookId = :bookId ORDER BY chapterIndex ASC")
    fun observeChapters(bookId: String): Flow<List<ChapterEntity>>

    @Query("UPDATE chapters SET completed = :completed, updatedAtMillis = :updatedAt WHERE id = :chapterId AND bookId = :bookId")
    suspend fun updateChapterCompleted(bookId: String, chapterId: String, completed: Boolean, updatedAt: Long)

    @Query("SELECT * FROM learning_words")
    fun observeLearningWords(): Flow<List<LearningWordEntity>>

    @Query("SELECT * FROM learning_words WHERE id = :id LIMIT 1")
    suspend fun getLearningWord(id: String): LearningWordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLearningWord(word: LearningWordEntity)

    @Query("SELECT * FROM vocab_entries ORDER BY createdAtMillis DESC")
    fun observeVocabEntries(): Flow<List<VocabEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVocabEntry(entry: VocabEntryEntity)

    @Query("UPDATE vocab_entries SET masteryStatus = :status, updatedAtMillis = :updatedAt WHERE id = :vocabId")
    suspend fun updateVocabMastery(vocabId: String, status: String, updatedAt: Long)

    @Query("DELETE FROM vocab_entries WHERE id = :vocabId")
    suspend fun deleteVocabById(vocabId: String)
}

@Database(
    entities = [
        WordCacheEntity::class,
        SentenceCacheEntity::class,
        BookEntity::class,
        ChapterEntity::class,
        LearningWordEntity::class,
        VocabEntryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppCacheDatabase : RoomDatabase() {
    abstract fun translationCacheDao(): TranslationCacheDao
    abstract fun libraryDao(): LibraryDao

    companion object {
        @Volatile
        private var INSTANCE: AppCacheDatabase? = null

        fun getInstance(context: Context): AppCacheDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppCacheDatabase::class.java,
                    "lexiread_local.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
