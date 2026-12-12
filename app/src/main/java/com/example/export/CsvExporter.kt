package com.example.export

import android.content.Context
import android.net.Uri
import com.example.model.VocabEntryDoc

object CsvExporter {

    fun buildAnkiCsv(entries: List<VocabEntryDoc>): String {
        val sb = StringBuilder()
        sb.appendLine("Word,Lemma,Part of Speech,Meaning,Context Sentence,Sentence Translation,Book Title,Language,Status")
        for (item in entries) {
            val row = listOf(
                item.word,
                item.lemma,
                item.partOfSpeech,
                item.meaning,
                item.contextSentence,
                item.sentenceTranslation,
                item.bookTitle,
                item.languageCode,
                item.masteryStatus
            ).joinToString(",") { escapeCsvField(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }

    fun writeCsvToUri(context: Context, uri: Uri, entries: List<VocabEntryDoc>): Result<Unit> {
        return try {
            val csvContent = buildAnkiCsv(entries)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(csvContent.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Unable to open destination file for CSV export.")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun escapeCsvField(value: String): String {
        val clean = value.replace("\r\n", " ").replace('\n', ' ')
        val needsQuotes = clean.contains(',') || clean.contains('"') || clean.contains('\n')
        return if (needsQuotes) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}
