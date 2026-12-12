package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ReaderFontOption
import com.example.model.ReaderSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.readerPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "reader_preferences"
)

class ReaderPreferencesStore(private val context: Context) {
    private val keyDarkPaper = booleanPreferencesKey("dark_paper")
    private val keyFontId = stringPreferencesKey("font_id")
    private val keyFontSizeSp = floatPreferencesKey("font_size_sp")

    val settings: Flow<ReaderSettings> = context.readerPrefsDataStore.data.map { prefs ->
        ReaderSettings(
            darkPaper = prefs[keyDarkPaper] ?: false,
            fontId = prefs[keyFontId] ?: ReaderFontOption.AUTO.id,
            fontSizeSp = (prefs[keyFontSizeSp] ?: 19f).coerceIn(15f, 26f)
        )
    }

    suspend fun setDarkPaper(darkPaper: Boolean) {
        context.readerPrefsDataStore.edit { it[keyDarkPaper] = darkPaper }
    }

    suspend fun setFontId(fontId: String) {
        context.readerPrefsDataStore.edit { it[keyFontId] = fontId }
    }

    suspend fun setFontSizeSp(sizeSp: Float) {
        context.readerPrefsDataStore.edit {
            it[keyFontSizeSp] = sizeSp.coerceIn(15f, 26f)
        }
    }
}
