package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.i18n.AppLanguage
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appPrefsDataStore by preferencesDataStore(name = "indian_instagram_prefs")

class UserPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
    }

    val themeMode: Flow<AppThemeMode> = context.appPrefsDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: AppThemeMode.LIGHT.name
        enumValues<AppThemeMode>().firstOrNull { it.name == raw } ?: AppThemeMode.LIGHT
    }

    val language: Flow<AppLanguage> = context.appPrefsDataStore.data.map { prefs ->
        val code = prefs[Keys.LANGUAGE] ?: AppLanguage.ENGLISH.code
        AppLanguage.entries.firstOrNull { it.code == code } ?: AppLanguage.ENGLISH
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }
}
