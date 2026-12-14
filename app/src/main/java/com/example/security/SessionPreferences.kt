package com.example.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "discord_bot_studio_prefs"
)

data class SessionState(
    val userId: Long? = null,
    val sessionToken: String? = null,
    val isDarkTheme: Boolean = true,
    val selectedBotId: Long? = null
)

class SessionPreferences(private val context: Context) {
    private object Keys {
        val USER_ID = longPreferencesKey("session_user_id")
        val SESSION_TOKEN = stringPreferencesKey("session_token")
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val SELECTED_BOT_ID = longPreferencesKey("selected_bot_id")
    }

    val sessionFlow: Flow<SessionState> = context.studioDataStore.data.map { prefs ->
        SessionState(
            userId = prefs[Keys.USER_ID],
            sessionToken = prefs[Keys.SESSION_TOKEN],
            isDarkTheme = prefs[Keys.IS_DARK_THEME] ?: true,
            selectedBotId = prefs[Keys.SELECTED_BOT_ID]
        )
    }

    suspend fun saveSession(userId: Long, sessionToken: String) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.USER_ID] = userId
            prefs[Keys.SESSION_TOKEN] = sessionToken
        }
    }

    suspend fun clearSession() {
        context.studioDataStore.edit { prefs ->
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.SESSION_TOKEN)
            prefs.remove(Keys.SELECTED_BOT_ID)
        }
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.IS_DARK_THEME] = isDark
        }
    }

    suspend fun setSelectedBotId(botId: Long?) {
        context.studioDataStore.edit { prefs ->
            if (botId == null) {
                prefs.remove(Keys.SELECTED_BOT_ID)
            } else {
                prefs[Keys.SELECTED_BOT_ID] = botId
            }
        }
    }
}
