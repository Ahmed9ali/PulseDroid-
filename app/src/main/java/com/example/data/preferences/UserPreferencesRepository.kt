package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pulsemacro_prefs")

enum class ThemeMode(val label: String) {
  SYSTEM("System"),
  LIGHT("Day"),
  DARK("Night"),
}

data class UserPreferences(
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val dynamicColor: Boolean = false,
  val hapticsEnabled: Boolean = true,
  val backgroundEngineEnabled: Boolean = true,
  val shakeSensitivity: Float = 14.5f,
  val onboardingCompleted: Boolean = false,
)

class UserPreferencesRepository(private val context: Context) {
  private object Keys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    val BACKGROUND_ENGINE_ENABLED = booleanPreferencesKey("background_engine_enabled")
    val SHAKE_SENSITIVITY = floatPreferencesKey("shake_sensitivity")
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
  }

  val preferences: Flow<UserPreferences> =
    context.dataStore.data.map { prefs ->
      val theme =
        runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name) }
          .getOrDefault(ThemeMode.SYSTEM)
      UserPreferences(
        themeMode = theme,
        dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
        hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
        backgroundEngineEnabled = prefs[Keys.BACKGROUND_ENGINE_ENABLED] ?: true,
        shakeSensitivity = prefs[Keys.SHAKE_SENSITIVITY] ?: 14.5f,
        onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
      )
    }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setDynamicColor(enabled: Boolean) {
    context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
  }

  suspend fun setHapticsEnabled(enabled: Boolean) {
    context.dataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
  }

  suspend fun setBackgroundEngineEnabled(enabled: Boolean) {
    context.dataStore.edit { it[Keys.BACKGROUND_ENGINE_ENABLED] = enabled }
  }

  suspend fun setShakeSensitivity(sensitivity: Float) {
    context.dataStore.edit { it[Keys.SHAKE_SENSITIVITY] = sensitivity }
  }

  suspend fun setOnboardingCompleted(completed: Boolean) {
    context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
  }
}
