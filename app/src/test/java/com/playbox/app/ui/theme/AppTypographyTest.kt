package com.playbox.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class AppTypographyTest {
    @Test
    fun materialTypographyUsesBundledGoogleSansFamily() {
        val styles = listOf(
            AppTypography.displayLarge,
            AppTypography.displayMedium,
            AppTypography.displaySmall,
            AppTypography.headlineLarge,
            AppTypography.headlineMedium,
            AppTypography.headlineSmall,
            AppTypography.titleLarge,
            AppTypography.titleMedium,
            AppTypography.titleSmall,
            AppTypography.bodyLarge,
            AppTypography.bodyMedium,
            AppTypography.bodySmall,
            AppTypography.labelLarge,
            AppTypography.labelMedium,
            AppTypography.labelSmall,
        )
        styles.forEach { style ->
            assertEquals(AppFontFamily, style.fontFamily)
        }
    }

    @Test
    fun gameTextStylesUseBundledGoogleSansFamily() {
        val styles = listOf(
            GameTextStyles.cardRankSmall,
            GameTextStyles.cardRank,
            GameTextStyles.cardSuitSmall,
            GameTextStyles.cardSuit,
            GameTextStyles.jokerSmall,
            GameTextStyles.joker,
            GameTextStyles.cardBackSmall,
            GameTextStyles.cardBack,
            GameTextStyles.unoBackLabel,
            GameTextStyles.unoNumber,
            GameTextStyles.unoAction,
            GameTextStyles.eventSmall,
            GameTextStyles.eventLarge,
            GameTextStyles.battleEventSmall,
            GameTextStyles.battleEventLarge,
            GameTextStyles.klotskiPiece,
            GameTextStyles.klotskiCao,
        )
        styles.forEach { style ->
            assertEquals(AppFontFamily, style.fontFamily)
        }
    }
}
