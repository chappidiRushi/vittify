package com.reddy.vittify.presentation.ui.theme.tokens

import androidx.compose.ui.unit.dp
import com.reddy.vittify.presentation.ui.theme.VittifyGlassTier
import com.reddy.vittify.presentation.ui.theme.resolveFrostedShadowSpec
import com.reddy.vittify.presentation.ui.theme.resolveFrostedTintAlpha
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
    fun `frosted glass tint alpha preserves legibility and clamps intensity`() {
        val subtleDark = resolveFrostedTintAlpha(
            baseAlpha = 1.0f,
            tier = VittifyGlassTier.Subtle,
            intensity = 0.75f,
            surfaceOpacity = 1.0f,
            isDark = true
        )
        val elevatedLight = resolveFrostedTintAlpha(
            baseAlpha = 1.0f,
            tier = VittifyGlassTier.Elevated,
            intensity = 0.75f,
            surfaceOpacity = 1.0f,
            isDark = false
        )
        assertTrue(subtleDark in 0.60f..0.85f)
        assertTrue(elevatedLight > subtleDark)
        assertTrue(elevatedLight <= 0.96f)

        val customSemantic = resolveFrostedTintAlpha(
            baseAlpha = 0.45f,
            tier = VittifyGlassTier.Standard,
            intensity = 0.75f,
            surfaceOpacity = 1.0f,
            isDark = true
        )
        assertTrue(customSemantic in 0.30f..0.45f)
    }

    @Test
    fun `frosted glass drop shadow scales with tier intensity and theme contrast`() {
        val subtleLight = resolveFrostedShadowSpec(VittifyGlassTier.Subtle, intensity = 0.75f, isDark = false)
        val standardLight = resolveFrostedShadowSpec(VittifyGlassTier.Standard, intensity = 0.75f, isDark = false)
        val elevatedLight = resolveFrostedShadowSpec(VittifyGlassTier.Elevated, intensity = 0.75f, isDark = false)
        val standardDark = resolveFrostedShadowSpec(VittifyGlassTier.Standard, intensity = 0.75f, isDark = true)

        assertTrue(subtleLight.radius < standardLight.radius)
        assertTrue(standardLight.radius < elevatedLight.radius)
        assertTrue(subtleLight.spread < standardLight.spread)
        assertTrue(standardLight.spread < elevatedLight.spread)
        assertTrue(subtleLight.alpha < standardLight.alpha)
        assertTrue(standardLight.alpha < elevatedLight.alpha)
        assertTrue(standardLight.alpha in 0.05f..0.14f)
        assertTrue(standardDark.alpha > standardLight.alpha)
    }
}
