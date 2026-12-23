package ru.dstu.schedule.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import ru.dstu.schedule.domain.LessonType

// Warm Limestone + DSTU Cobalt (Light)
val LightBackground = Color(0xFFF7F6F2)
val LightSurface = Color(0xFFF7F6F2)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF1EFE9)
val LightSurfaceContainer = Color(0xFFECE9E2)
val LightSurfaceContainerHigh = Color(0xFFE5E2D9)
val LightSurfaceContainerHighest = Color(0xFFDDDBD1)

val LightPrimary = Color(0xFF1652A8)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFDAE6FA)
val LightOnPrimaryContainer = Color(0xFF092A5E)

val LightSecondary = Color(0xFF4E5D73)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFDCE3EE)
val LightOnSecondaryContainer = Color(0xFF152030)

val LightTertiary = Color(0xFF8C5A14)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFF7E3C6)
val LightOnTertiaryContainer = Color(0xFF331E02)

val LightOnSurface = Color(0xFF181A1F)
val LightOnSurfaceVariant = Color(0xFF535865)
val LightOutline = Color(0xFF8B8E97)
val LightOutlineVariant = Color(0xFFD8D5CC)
val LightError = Color(0xFFB83232)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFF9DEDE)
val LightOnErrorContainer = Color(0xFF4B0B0B)

// Slate Graphite + Luminous Cobalt (Dark)
val DarkBackground = Color(0xFF121417)
val DarkSurface = Color(0xFF121417)
val DarkSurfaceContainerLowest = Color(0xFF0E1013)
val DarkSurfaceContainerLow = Color(0xFF181B20)
val DarkSurfaceContainer = Color(0xFF1E2228)
val DarkSurfaceContainerHigh = Color(0xFF262B33)
val DarkSurfaceContainerHighest = Color(0xFF2E343E)

val DarkPrimary = Color(0xFF9CC0FF)
val DarkOnPrimary = Color(0xFF082859)
val DarkPrimaryContainer = Color(0xFF1B3B6F)
val DarkOnPrimaryContainer = Color(0xFFDCE8FF)

val DarkSecondary = Color(0xFFB4C2D8)
val DarkOnSecondary = Color(0xFF1E2836)
val DarkSecondaryContainer = Color(0xFF2A3342)
val DarkOnSecondaryContainer = Color(0xFFD6DFEC)

val DarkTertiary = Color(0xFFE5B567)
val DarkOnTertiary = Color(0xFF3E2600)
val DarkTertiaryContainer = Color(0xFF4A3410)
val DarkOnTertiaryContainer = Color(0xFFFDE4B8)

val DarkOnSurface = Color(0xFFECEDF0)
val DarkOnSurfaceVariant = Color(0xFFA5ABB8)
val DarkOutline = Color(0xFF7D8492)
val DarkOutlineVariant = Color(0xFF2E343E)
val DarkError = Color(0xFFF28B82)
val DarkOnError = Color(0xFF54110E)
val DarkErrorContainer = Color(0xFF5E201D)
val DarkOnErrorContainer = Color(0xFFF9DEDE)

val DstuLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer
)

val DstuDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer
)

@Immutable
data class LessonTypePalette(
    val lecture: Color,
    val practice: Color,
    val lab: Color,
    val credit: Color,
    val exam: Color,
    val other: Color,
    val mutedText: Color
) {
    fun colorFor(type: LessonType): Color = when (type) {
        LessonType.LECTURE -> lecture
        LessonType.PRACTICE -> practice
        LessonType.LAB -> lab
        LessonType.CREDIT, LessonType.GRADED_CREDIT -> credit
        LessonType.EXAM -> exam
        LessonType.CONSULTATION, LessonType.OTHER -> other
    }
}

val LightLessonTypePalette = LessonTypePalette(
    lecture = Color(0xFF1652A8),
    practice = Color(0xFF9E6210),
    lab = Color(0xFF0F766E),
    credit = Color(0xFF4353B8),
    exam = Color(0xFFB83232),
    other = Color(0xFF535865),
    mutedText = Color(0xFF6E7482)
)

val DarkLessonTypePalette = LessonTypePalette(
    lecture = Color(0xFF8AB4F8),
    practice = Color(0xFFE5B567),
    lab = Color(0xFF5EEAD4),
    credit = Color(0xFFA5B4FC),
    exam = Color(0xFFF28B82),
    other = Color(0xFF9CA3AF),
    mutedText = Color(0xFF7D8492)
)
