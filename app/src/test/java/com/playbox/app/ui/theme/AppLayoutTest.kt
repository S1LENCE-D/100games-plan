package com.playbox.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLayoutTest {
    @Test
    fun compactWidthAlwaysUsesTwoColumns() {
        assertEquals(2, appGridColumns(widthDp = 360, compact = true))
        assertEquals(2, appGridColumns(widthDp = 599, compact = true))
    }

    @Test
    fun gridColumnsScaleAtDocumentedBreakpoints() {
        assertEquals(3, appGridColumns(widthDp = 600, compact = false))
        assertEquals(3, appGridColumns(widthDp = 899, compact = false))
        assertEquals(4, appGridColumns(widthDp = 900, compact = false))
        assertEquals(4, appGridColumns(widthDp = 1199, compact = false))
        assertEquals(5, appGridColumns(widthDp = 1200, compact = false))
    }

    @Test
    fun horizontalPaddingUsesCompactAndExpandedTokens() {
        assertEquals(AppSpacing.lg, appHorizontalPadding(compact = true))
        assertEquals(AppSpacing.xxl, appHorizontalPadding(compact = false))
    }
}
