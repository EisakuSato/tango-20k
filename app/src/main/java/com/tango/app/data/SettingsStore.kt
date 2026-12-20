package com.tango.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class GlossMode { SHORT, FULL }

/** Which side of each word is hidden in the list, for self-testing. */
enum class HideMode(val label: String, val shortLabel: String) {
    NONE("すべて表示", "全表示"),
    JAPANESE("日本語を隠す", "和訳隠し"),
    ENGLISH("英語を隠す", "英語隠し"),
}

data class Settings(
    val showVulgar: Boolean = false,
    val glossMode: GlossMode = GlossMode.SHORT,
    val speechRate: Float = 1.0f,
    /** Rank of the word at the top of the list when the app was last used. */
    val lastRank: Int = 1,
    /** Sections (0-based) folded in the word list. */
    val collapsedSections: Set<Int> = emptySet(),
    val hideMode: HideMode = HideMode.NONE,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {
    private object Keys {
        val showVulgar = booleanPreferencesKey("show_vulgar")
        val glossMode = stringPreferencesKey("gloss_mode")
        val speechRate = floatPreferencesKey("speech_rate")
        val lastRank = intPreferencesKey("last_rank")
        val collapsedSections = stringSetPreferencesKey("collapsed_sections")
        val hideMode = stringPreferencesKey("hide_mode")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { it.toSettings() }

    private fun Preferences.toSettings() = Settings(
        showVulgar = this[Keys.showVulgar] ?: false,
        glossMode = this[Keys.glossMode]
            ?.let { runCatching { GlossMode.valueOf(it) }.getOrNull() } ?: GlossMode.SHORT,
        speechRate = this[Keys.speechRate] ?: 1.0f,
        lastRank = this[Keys.lastRank] ?: 1,
        collapsedSections = this[Keys.collapsedSections]
            ?.mapNotNullTo(HashSet()) { it.toIntOrNull() } ?: emptySet(),
        hideMode = this[Keys.hideMode]
            ?.let { runCatching { HideMode.valueOf(it) }.getOrNull() } ?: HideMode.NONE,
    )

    suspend fun setShowVulgar(value: Boolean) = context.dataStore.edit { it[Keys.showVulgar] = value }
    suspend fun setGlossMode(value: GlossMode) = context.dataStore.edit { it[Keys.glossMode] = value.name }
    suspend fun setSpeechRate(value: Float) = context.dataStore.edit { it[Keys.speechRate] = value }
    suspend fun setLastRank(value: Int) = context.dataStore.edit { it[Keys.lastRank] = value }
    suspend fun setHideMode(value: HideMode) = context.dataStore.edit { it[Keys.hideMode] = value.name }

    /** Folds the section if it is open, opens it if it is folded. */
    suspend fun toggleSectionCollapsed(section: Int) = context.dataStore.edit {
        val current = it[Keys.collapsedSections] ?: emptySet()
        val key = section.toString()
        it[Keys.collapsedSections] = if (key in current) current - key else current + key
    }
}
