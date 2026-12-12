package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ReaderHighlights(
    val learningBackground: Color,
    val learningUnderline: Color,
    val sentenceBackground: Color,
    val masteredAccent: Color,
    val tooltipBackground: Color,
    val tooltipBorder: Color
)

val LocalReaderHighlights = staticCompositionLocalOf {
    ReaderHighlights(
        learningBackground = LearningHighlightLight,
        learningUnderline = LearningUnderlineLight,
        sentenceBackground = SentenceHighlightLight,
        masteredAccent = SuccessSageLight,
        tooltipBackground = PaperElevated,
        tooltipBorder = PaperOutline
    )
}

private val PaperLightColorScheme = lightColorScheme(
    primary = SlateIndigo,
    onPrimary = Color.White,
    primaryContainer = SlateIndigoLight,
    onPrimaryContainer = SlateIndigoDark,
    secondary = WarmAmber,
    onSecondary = Color.White,
    secondaryContainer = WarmAmberSoft,
    onSecondaryContainer = WarmAmber,
    tertiary = SuccessSageLight,
    background = PaperCream,
    onBackground = PaperCharcoal,
    surface = PaperCream,
    onSurface = PaperCharcoal,
    surfaceVariant = PaperWarmSurface,
    onSurfaceVariant = PaperMutedInk,
    surfaceContainerLowest = PaperElevated,
    surfaceContainerLow = PaperWarmSurface,
    surfaceContainer = PaperWarmSurface,
    surfaceContainerHigh = PaperOutline,
    outline = PaperOutline,
    outlineVariant = PaperOutline,
    error = ErrorCrimsonLight
)

private val PaperDarkColorScheme = darkColorScheme(
    primary = SkySlate,
    onPrimary = SlateIndigoDark,
    primaryContainer = SkySlateContainer,
    onPrimaryContainer = SlateIndigoLight,
    secondary = GoldAmber,
    onSecondary = DarkPaperBg,
    secondaryContainer = DarkPaperElevated,
    onSecondaryContainer = GoldAmber,
    tertiary = SuccessSageDark,
    background = DarkPaperBg,
    onBackground = DarkPaperInk,
    surface = DarkPaperBg,
    onSurface = DarkPaperInk,
    surfaceVariant = DarkPaperSurface,
    onSurfaceVariant = DarkPaperMutedInk,
    surfaceContainerLowest = DarkPaperBg,
    surfaceContainerLow = DarkPaperSurface,
    surfaceContainer = DarkPaperSurface,
    surfaceContainerHigh = DarkPaperElevated,
    outline = DarkPaperOutline,
    outlineVariant = DarkPaperOutline,
    error = ErrorCrimsonDark
)

@Composable
fun LexiReadTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) PaperDarkColorScheme else PaperLightColorScheme
    val highlights = if (darkTheme) {
        ReaderHighlights(
            learningBackground = LearningHighlightDark,
            learningUnderline = LearningUnderlineDark,
            sentenceBackground = SentenceHighlightDark,
            masteredAccent = SuccessSageDark,
            tooltipBackground = DarkPaperElevated,
            tooltipBorder = DarkPaperOutline
        )
    } else {
        ReaderHighlights(
            learningBackground = LearningHighlightLight,
            learningUnderline = LearningUnderlineLight,
            sentenceBackground = SentenceHighlightLight,
            masteredAccent = SuccessSageLight,
            tooltipBackground = PaperElevated,
            tooltipBorder = PaperOutline
        )
    }

    CompositionLocalProvider(LocalReaderHighlights provides highlights) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LexiTypography,
            content = content
        )
    }
}
