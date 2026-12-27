package com.senabar.pos.ui.theme

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.senaThemeDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "sena_bar_theme_preferences"
)

class ThemePreferences(private val context: Context) {
  private val darkModeKey = booleanPreferencesKey("is_dark_mode")

  // Default = Light theme (false)
  val isDarkMode: Flow<Boolean> = context.senaThemeDataStore.data.map { prefs ->
    prefs[darkModeKey] ?: false
  }

  suspend fun setDarkMode(enabled: Boolean) {
    context.senaThemeDataStore.edit { prefs ->
      prefs[darkModeKey] = enabled
    }
  }
}
