package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.arenaDataStore: DataStore<Preferences> by preferencesDataStore(name = "vish_arena_prefs")

class ArenaPreferences(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val ACCEPTED_TERMS = booleanPreferencesKey("accepted_terms")
        val DELIVERED_PUSH_IDS = stringPreferencesKey("delivered_push_ids")
        val PUSH_PROMPTED = booleanPreferencesKey("push_prompted")
        val PRIVATE_CODES = stringPreferencesKey("private_codes")
    }

    val darkThemeFlow: Flow<Boolean> = context.arenaDataStore.data.map { prefs ->
        prefs[Keys.DARK_THEME] ?: true
    }

    val acceptedTermsFlow: Flow<Boolean> = context.arenaDataStore.data.map { prefs ->
        prefs[Keys.ACCEPTED_TERMS] ?: false
    }

    val pushPromptedFlow: Flow<Boolean> = context.arenaDataStore.data.map { prefs ->
        prefs[Keys.PUSH_PROMPTED] ?: false
    }

    val recentSearchesFlow: Flow<List<String>> = context.arenaDataStore.data.map { prefs ->
        val raw = prefs[Keys.RECENT_SEARCHES].orEmpty()
        if (raw.isBlank()) emptyList() else raw.split("||").filter { it.isNotBlank() }
    }

    val deliveredPushIdsFlow: Flow<Set<String>> = context.arenaDataStore.data.map { prefs ->
        val raw = prefs[Keys.DELIVERED_PUSH_IDS].orEmpty()
        if (raw.isBlank()) emptySet() else raw.split("||").filter { it.isNotBlank() }.toSet()
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.arenaDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setAcceptedTerms(accepted: Boolean) {
        context.arenaDataStore.edit { it[Keys.ACCEPTED_TERMS] = accepted }
    }

    suspend fun setPushPrompted(prompted: Boolean) {
        context.arenaDataStore.edit { it[Keys.PUSH_PROMPTED] = prompted }
    }

    suspend fun markPushIdsDelivered(ids: Collection<String>) {
        val cleanIds = ids.map { it.trim().replace("||", "") }.filter { it.isNotBlank() }
        if (cleanIds.isEmpty()) return
        context.arenaDataStore.edit { prefs ->
            val current = prefs[Keys.DELIVERED_PUSH_IDS].orEmpty()
                .split("||")
                .filter { it.isNotBlank() && it !in cleanIds }
            val updated = (cleanIds + current).distinct().take(80)
            prefs[Keys.DELIVERED_PUSH_IDS] = updated.joinToString("||")
        }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim().replace("||", " ")
        if (clean.isBlank()) return
        context.arenaDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES].orEmpty()
                .split("||")
                .filter { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
            val updated = (listOf(clean) + current).take(8)
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString("||")
        }
    }

    suspend fun clearRecentSearches() {
        context.arenaDataStore.edit { it.remove(Keys.RECENT_SEARCHES) }
    }

    suspend fun savePrivateAccessCode(targetId: String, code: String) {
        val cleanId = targetId.trim().replace("||", "").replace("=", "")
        val cleanCode = code.trim().uppercase().replace("||", "").replace("=", "")
        if (cleanId.isBlank() || cleanCode.isBlank()) return
        context.arenaDataStore.edit { prefs ->
            val existing = decodePrivateCodes(prefs[Keys.PRIVATE_CODES].orEmpty()).toMutableMap()
            existing[cleanId] = cleanCode
            val compacted = existing.entries.toList().takeLast(60)
                .joinToString("||") { "${it.key}=${it.value}" }
            prefs[Keys.PRIVATE_CODES] = compacted
        }
    }

    suspend fun getPrivateAccessCode(targetId: String): String? {
        val raw = context.arenaDataStore.data.first()[Keys.PRIVATE_CODES].orEmpty()
        return decodePrivateCodes(raw)[targetId.trim()]
    }

    private fun decodePrivateCodes(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        return raw.split("||").mapNotNull { entry ->
            val idx = entry.indexOf('=')
            if (idx <= 0 || idx >= entry.lastIndex) null
            else entry.substring(0, idx) to entry.substring(idx + 1)
        }.toMap()
    }
}
