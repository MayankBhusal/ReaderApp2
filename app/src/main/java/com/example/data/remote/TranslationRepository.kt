package com.example.data.remote

import android.util.Log
import android.util.LruCache
import com.example.data.local.SentenceCacheEntity
import com.example.data.local.TranslationCacheDao
import com.example.data.local.WordCacheEntity
import com.example.data.parser.TextChapterizer
import com.example.model.SentenceLookupResult
import com.example.model.SupportedLanguage
import com.example.model.WordLookupResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class TranslationRepository(
    private val cacheDao: TranslationCacheDao
) {
    private val wordMemoryCache = LruCache<String, WordLookupResult>(400)
    private val sentenceMemoryCache = LruCache<String, SentenceLookupResult>(200)

    private val wordSchema = Schema.obj(
        properties = mapOf(
            "meaning" to Schema.string(description = "Concise contextual English meaning of the target word inside this sentence (1-8 words)"),
            "lemma" to Schema.string(description = "Dictionary base form (infinitive for verbs, singular masculine for nouns/adjectives) in the source language"),
            "partOfSpeech" to Schema.string(description = "Grammatical part of speech, e.g. noun, verb, adjective, adverb, preposition")
        )
    )

    private val sentenceSchema = Schema.obj(
        properties = mapOf(
            "translation" to Schema.string(description = "Natural, accurate English translation of the full sentence")
        )
    )

    private fun createWordConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = wordSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createSentenceConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = sentenceSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryWordModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = createWordConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackWordModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = createWordConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primarySentenceModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = createSentenceConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackSentenceModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = createSentenceConfig(ThinkingLevel.MINIMAL)
        )
    }

    suspend fun lookupWord(
        word: String,
        sentence: String,
        languageCode: String
    ): WordLookupResult {
        val norm = TextChapterizer.normalizeWord(word).ifBlank { word.lowercase() }
        val key = "${languageCode.lowercase()}|$norm|${sentence.trim().hashCode()}"

        wordMemoryCache.get(key)?.let { return it }

        val cached = withContext(Dispatchers.IO) { cacheDao.getWord(key) }
        if (cached != null) {
            val result = WordLookupResult(
                word = word,
                lemma = cached.lemma,
                partOfSpeech = cached.partOfSpeech,
                meaning = cached.meaning,
                languageCode = cached.languageCode
            )
            wordMemoryCache.put(key, result)
            return result
        }

        val langName = SupportedLanguage.fromCode(languageCode).displayName
        val prompt = """
            Source language: $langName ($languageCode)
            Target word: "$word"
            Containing sentence: "$sentence"
            Provide the contextual English meaning of the target word as used in this exact sentence, its dictionary base form (lemma), and its part of speech.
        """.trimIndent()

        val jsonStr = runWithFallback(
            primary = primaryWordModel,
            fallback = fallbackWordModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonStr.isBlank()) {
            throw IllegalStateException("Translation service returned an empty response.")
        }

        val json = JSONObject(jsonStr)
        val result = WordLookupResult(
            word = word,
            lemma = json.optString("lemma", norm).ifBlank { norm },
            partOfSpeech = json.optString("partOfSpeech", "word").ifBlank { "word" },
            meaning = json.optString("meaning", "").ifBlank {
                throw IllegalStateException("Missing word meaning in response.")
            },
            languageCode = languageCode
        )

        wordMemoryCache.put(key, result)
        withContext(Dispatchers.IO) {
            cacheDao.insertWord(
                WordCacheEntity(
                    cacheKey = key,
                    word = word,
                    lemma = result.lemma,
                    partOfSpeech = result.partOfSpeech,
                    meaning = result.meaning,
                    languageCode = languageCode
                )
            )
        }
        return result
    }

    suspend fun translateSentence(
        sentence: String,
        languageCode: String
    ): SentenceLookupResult {
        val cleanSentence = sentence.trim()
        val key = "${languageCode.lowercase()}|${cleanSentence.hashCode()}"

        sentenceMemoryCache.get(key)?.let { return it }

        val cached = withContext(Dispatchers.IO) { cacheDao.getSentence(key) }
        if (cached != null) {
            val result = SentenceLookupResult(
                sentence = cleanSentence,
                translation = cached.translation,
                languageCode = cached.languageCode
            )
            sentenceMemoryCache.put(key, result)
            return result
        }

        val langName = SupportedLanguage.fromCode(languageCode).displayName
        val prompt = """
            Translate this $langName ($languageCode) sentence into natural, accurate English:
            "$cleanSentence"
        """.trimIndent()

        val jsonStr = runWithFallback(
            primary = primarySentenceModel,
            fallback = fallbackSentenceModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonStr.isBlank()) {
            throw IllegalStateException("Translation service returned an empty response.")
        }

        val json = JSONObject(jsonStr)
        val translation = json.optString("translation", "").ifBlank {
            throw IllegalStateException("Missing sentence translation in response.")
        }

        val result = SentenceLookupResult(
            sentence = cleanSentence,
            translation = translation,
            languageCode = languageCode
        )

        sentenceMemoryCache.put(key, result)
        withContext(Dispatchers.IO) {
            cacheDao.insertSentence(
                SentenceCacheEntity(
                    cacheKey = key,
                    sentence = cleanSentence,
                    translation = translation,
                    languageCode = languageCode
                )
            )
        }
        return result
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out; falling back to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary Gemini model hit transient error; falling back to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private companion object {
        const val TAG = "TranslationRepo"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }
}
