package com.pranay.stgmanager.ui.theme

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {

    LIGHT("Light Mode"),

    DARK("Dark Mode"),

    SYSTEM("System Default")
}

object ThemePreferences {

    private val _mode =
        MutableStateFlow(ThemeMode.DARK)

    val mode = _mode.asStateFlow()

    fun initialize(context: Context) {

        val prefs = context.getSharedPreferences(
            "stg_appearance",
            Context.MODE_PRIVATE
        )

        _mode.value = runCatching {

            ThemeMode.valueOf(
                prefs.getString(
                    "theme_mode",
                    "DARK"
                ) ?: "DARK"
            )

        }.getOrDefault(ThemeMode.DARK)
    }

    fun setMode(
        context: Context,
        mode: ThemeMode
    ) {

        context.getSharedPreferences(
            "stg_appearance",
            Context.MODE_PRIVATE
        ).edit()
            .putString("theme_mode", mode.name)
            .apply()

        _mode.value = mode
    }
}
