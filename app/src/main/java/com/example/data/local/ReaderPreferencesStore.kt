package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ReaderPreferences
import com.example.data.model.ReaderThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.readerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lumenread_preferences"
)

class ReaderPreferencesStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("reader_theme_mode")
        val FONT_SIZE_SP = floatPreferencesKey("reader_font_size_sp")
        val LINE_HEIGHT_MULT = floatPreferencesKey("reader_line_height_mult")
        val DIM_ALPHA = floatPreferencesKey("reader_dim_alpha")
        val SPOTLIGHT_ENABLED = booleanPreferencesKey("reader_spotlight_enabled")
        val SAMPLES_SEEDED = booleanPreferencesKey("samples_seeded_v1")
    }

    val preferencesFlow: Flow<ReaderPreferences> = context.readerDataStore.data.map { prefs ->
        ReaderPreferences(
            themeMode = ReaderThemeMode.fromString(prefs[Keys.THEME_MODE]),
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 19f).coerceIn(15f, 26f),
            lineHeightMultiplier = (prefs[Keys.LINE_HEIGHT_MULT] ?: 1.65f).coerceIn(1.35f, 2.0f),
            dimAlpha = (prefs[Keys.DIM_ALPHA] ?: 0.16f).coerceIn(0.06f, 0.40f),
            spotlightEnabled = prefs[Keys.SPOTLIGHT_ENABLED] ?: true
        )
    }

    suspend fun updateTheme(mode: ReaderThemeMode) {
        context.readerDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateFontSize(sizeSp: Float) {
        context.readerDataStore.edit { it[Keys.FONT_SIZE_SP] = sizeSp.coerceIn(15f, 26f) }
    }

    suspend fun updateLineHeight(multiplier: Float) {
        context.readerDataStore.edit { it[Keys.LINE_HEIGHT_MULT] = multiplier.coerceIn(1.35f, 2.0f) }
    }

    suspend fun updateDimAlpha(alpha: Float) {
        context.readerDataStore.edit { it[Keys.DIM_ALPHA] = alpha.coerceIn(0.06f, 0.40f) }
    }

    suspend fun updateSpotlightEnabled(enabled: Boolean) {
        context.readerDataStore.edit { it[Keys.SPOTLIGHT_ENABLED] = enabled }
    }

    suspend fun hasSeededSamples(): Boolean {
        return context.readerDataStore.data.map { it[Keys.SAMPLES_SEEDED] ?: false }.first()
    }

    suspend fun markSamplesSeeded() {
        context.readerDataStore.edit { it[Keys.SAMPLES_SEEDED] = true }
    }
}
