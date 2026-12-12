package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "kopaswift_prefs")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class UserAppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val smsRemindersEnabled: Boolean = true,
    val emailRemindersEnabled: Boolean = true,
    val inAppRemindersEnabled: Boolean = true
)

class AppPreferencesRepository(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val smsKey = booleanPreferencesKey("sms_reminders_enabled")
    private val emailKey = booleanPreferencesKey("email_reminders_enabled")
    private val inAppKey = booleanPreferencesKey("in_app_reminders_enabled")

    val preferencesFlow: Flow<UserAppPreferences> = context.dataStore.data.map { prefs ->
        val mode = ThemeMode.entries.firstOrNull { it.name == prefs[themeKey] } ?: ThemeMode.SYSTEM
        UserAppPreferences(
            themeMode = mode,
            smsRemindersEnabled = prefs[smsKey] ?: true,
            emailRemindersEnabled = prefs[emailKey] ?: true,
            inAppRemindersEnabled = prefs[inAppKey] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[themeKey] = mode.name }
    }

    suspend fun setNotificationPreferences(sms: Boolean, email: Boolean, inApp: Boolean) {
        context.dataStore.edit {
            it[smsKey] = sms
            it[emailKey] = email
            it[inAppKey] = inApp
        }
    }
}
