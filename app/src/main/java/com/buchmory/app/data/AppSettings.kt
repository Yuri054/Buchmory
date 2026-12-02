package com.buchmory.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) { SYSTEM("System default"), LIGHT("Light"), DARK("Dark") }

/** Small user preferences, kept in SharedPreferences and exposed as flows. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(
        enumValueOrNull<ThemeMode>(prefs.getString(KEY_THEME, null)) ?: ThemeMode.SYSTEM,
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _dynamicColor = MutableStateFlow(prefs.getBoolean(KEY_DYNAMIC, true))
    val dynamicColor: StateFlow<Boolean> = _dynamicColor.asStateFlow()

    private val _searchLanguage = MutableStateFlow(
        enumValueOrNull<SearchLanguage>(prefs.getString(KEY_LANGUAGE, null)) ?: SearchLanguage.ANY,
    )
    val searchLanguage: StateFlow<SearchLanguage> = _searchLanguage.asStateFlow()

    /** Books to finish this year; 0 means no goal. */
    private val _yearlyGoal = MutableStateFlow(prefs.getInt(KEY_GOAL, 0))
    val yearlyGoal: StateFlow<Int> = _yearlyGoal.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString(KEY_THEME, mode.name).apply()
    }

    fun setDynamicColor(enabled: Boolean) {
        _dynamicColor.value = enabled
        prefs.edit().putBoolean(KEY_DYNAMIC, enabled).apply()
    }

    fun setSearchLanguage(language: SearchLanguage) {
        _searchLanguage.value = language
        prefs.edit().putString(KEY_LANGUAGE, language.name).apply()
    }

    fun setYearlyGoal(goal: Int) {
        _yearlyGoal.value = goal.coerceAtLeast(0)
        prefs.edit().putInt(KEY_GOAL, _yearlyGoal.value).apply()
    }

    private companion object {
        const val KEY_THEME = "theme_mode"
        const val KEY_DYNAMIC = "dynamic_color"
        const val KEY_LANGUAGE = "search_language"
        const val KEY_GOAL = "yearly_goal"
    }
}

private inline fun <reified T : Enum<T>> enumValueOrNull(name: String?): T? =
    name?.let { n -> enumValues<T>().firstOrNull { it.name == n } }
