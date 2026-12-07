package com.pranay.stgmanager.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(

    primary = Color(0xFFA78BFA),
    onPrimary = Color(0xFF28164A),

    primaryContainer = Color(0xFF30254D),
    onPrimaryContainer = Color(0xFFE9DDFF),

    secondary = Color(0xFF60A5FA),
    onSecondary = Color(0xFF092D59),

    background = Color(0xFF0B0E18),
    onBackground = Color(0xFFF3F4F6),

    surface = Color(0xFF1D2037),
    onSurface = Color(0xFFF3F4F6),

    surfaceVariant = Color(0xFF292C40),
    onSurfaceVariant = Color(0xFFB8BCCB),

    error = Color(0xFFF87171),

    outline = Color(0xFF51546A)
)

private val LightColorScheme = lightColorScheme(

    primary = Color(0xFF6D28D9),
    onPrimary = Color.White,

    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF3B167A),

    secondary = Color(0xFF2563EB),
    onSecondary = Color.White,

    background = Color(0xFFF5F6FA),
    onBackground = Color(0xFF151827),

    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF151827),

    surfaceVariant = Color(0xFFEDEDF5),
    onSurfaceVariant = Color(0xFF52566B),

    error = Color(0xFFB91C1C),

    outline = Color(0xFFB6B8C7)
)

val LocalSTGDarkTheme =
    compositionLocalOf { true }

@Composable
fun STGManagerTheme(

    darkTheme: Boolean = isSystemInDarkTheme(),

    dynamicColor: Boolean = false,

    content: @Composable () -> Unit

) {

    val colors = if (darkTheme)
        DarkColorScheme
    else
        LightColorScheme

    val context = LocalContext.current

    SideEffect {

        val activity = context as? Activity

        activity?.window?.let { window ->

            val controller =
                WindowCompat.getInsetsController(
                    window,
                    window.decorView
                )

            controller.isAppearanceLightStatusBars =
                !darkTheme

            controller.isAppearanceLightNavigationBars =
                !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalSTGDarkTheme provides darkTheme
    ) {

        MaterialTheme(
            colorScheme = colors,
            typography = Typography,
            content = content
        )
    }
}

@Composable
fun AdaptiveColor(
    dark: Color,
    light: Color
): Color {

    return if (LocalSTGDarkTheme.current)
        dark
    else
        light
}
