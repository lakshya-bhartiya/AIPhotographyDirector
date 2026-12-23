package com.example.aiphotographydirector.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("prefs")

data class UserPrefs(
    val onboarded: Boolean = false,
    val experience: Int = 0,
    val category: Int = 0,
    val mode: Int = 0,
    val detailed: Boolean = false
)

class PreferencesRepository(private val context: Context) {
    private val onboarded = booleanPreferencesKey("onboarded")
    private val experience = intPreferencesKey("experience")
    private val category = intPreferencesKey("category")
    private val mode = intPreferencesKey("mode")
    private val detailed = booleanPreferencesKey("detailed")

    val prefs = context.dataStore.data.map {
        UserPrefs(it[onboarded] ?: false, it[experience] ?: 0, it[category] ?: 0,
            it[mode] ?: 0, it[detailed] ?: false)
    }

    suspend fun save(p: UserPrefs) {
        context.dataStore.edit {
            it[onboarded] = p.onboarded
            it[experience] = p.experience
            it[category] = p.category
            it[mode] = p.mode
            it[detailed] = p.detailed
        }
    }

    suspend fun clear() {
        context.dataStore.edit { it.clear() }
    }
}
