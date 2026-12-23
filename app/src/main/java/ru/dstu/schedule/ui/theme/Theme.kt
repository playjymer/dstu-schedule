package ru.dstu.schedule.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

val LocalLessonTypePalette = staticCompositionLocalOf { LightLessonTypePalette }

@Composable
fun DstuScheduleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    useDynamicColors: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        useDynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DstuDarkColorScheme
        else -> DstuLightColorScheme
    }

    val lessonPalette = if (darkTheme) DarkLessonTypePalette else LightLessonTypePalette

    CompositionLocalProvider(
        LocalLessonTypePalette provides lessonPalette
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DstuTypography,
            content = content
        )
    }
}
