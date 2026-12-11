package com.reddy.vittify.presentation.ui.theme.tokens

import androidx.compose.ui.unit.dp
import com.reddy.vittify.presentation.ui.theme.VittifyShadowTier
import com.reddy.vittify.presentation.ui.theme.resolveDropShadowSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VittifyTokensTest {

    @Test
    fun `reduced motion disables press scale compression`() {
        val normal = createVittifyMotionTokens(reducedMotion = false)
        val reduced = createVittifyMotionTokens(reducedMotion = true)

        assertFalse(normal.reducedMotion)
        assertEquals(0.96f, normal.pressScale)
        assertEquals(0.92f, normal.iconPressScale)

        assertTrue(reduced.reducedMotion)
        assertEquals(1f, reduced.pressScale)
        assertEquals(1f, reduced.iconPressScale)
        assertEquals(1f, reduced.cardPressScale)
    }

    @Test
    fun `spacing tokens clamp scale safely`() {
        val clampedLow = createVittifySpacingTokens(paddingScale = 0.0f)
        assertEquals(0.5f, clampedLow.paddingScale)
        assertEquals(8.dp, clampedLow.scaledStandard)

        val clampedHigh = createVittifySpacingTokens(paddingScale = 5.0f)
        assertEquals(2.0f, clampedHigh.paddingScale)
        assertEquals(32.dp, clampedHigh.scaledStandard)
    }

    @Test
    fun `semantic colors stay distinct between light and dark themes`() {
        val light = createVittifySemanticColors(isDark = false)
        val dark = createVittifySemanticColors(isDark = true)

        assertFalse(light.isDark)
        assertTrue(dark.isDark)
        assertNotEquals(light.income, dark.income)
        assertNotEquals(light.expense, dark.expense)
        assertNotEquals(light.warning, dark.warning)
        assertNotEquals(light.badgePair(VittifyBadgeTone.BLUE), dark.badgePair(VittifyBadgeTone.BLUE))
    }

    @Test
    fun `shape tokens allow sharp 0dp corners and clamp safely`() {
        val sharp = createVittifyShapeTokens(cornerRadiusScale = 0.0f)
        assertEquals(androidx.compose.foundation.shape.RoundedCornerShape(0.dp), sharp.platter)
        assertEquals(androidx.compose.foundation.shape.RoundedCornerShape(0.dp), sharp.button)

        val negativeClamped = createVittifyShapeTokens(cornerRadiusScale = -1.0f)
        assertEquals(androidx.compose.foundation.shape.RoundedCornerShape(0.dp), negativeClamped.platter)

        val maxClamped = createVittifyShapeTokens(cornerRadiusScale = 5.0f)
        assertEquals(androidx.compose.foundation.shape.RoundedCornerShape(56.dp), maxClamped.platter)
    }

    @Test
    fun `drop shadow scales with tier shadowScale and theme contrast`() {
        val subtleLight = resolveDropShadowSpec(VittifyShadowTier.Subtle, isDark = false)
        val standardLight = resolveDropShadowSpec(VittifyShadowTier.Standard, isDark = false)
        val elevatedLight = resolveDropShadowSpec(VittifyShadowTier.Elevated, isDark = false)
        val standardDark = resolveDropShadowSpec(VittifyShadowTier.Standard, isDark = true)
        val disabled = resolveDropShadowSpec(VittifyShadowTier.Standard, isDark = false, shadowScale = 0.0f)

        assertTrue(subtleLight.radius < standardLight.radius)
        assertTrue(standardLight.radius < elevatedLight.radius)
        assertTrue(subtleLight.spread < standardLight.spread)
        assertTrue(standardLight.spread < elevatedLight.spread)
        assertTrue(subtleLight.alpha < standardLight.alpha)
        assertTrue(standardLight.alpha < elevatedLight.alpha)
        assertTrue(standardDark.alpha > standardLight.alpha)
        assertEquals(0f, disabled.alpha)
        assertEquals(0.dp, disabled.radius)
    }
}
