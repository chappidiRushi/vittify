package com.reddy.vittify.presentation.effects

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

/**
 * Lightweight replacement for the legacy blur-animated visibility wrapper.
 * Eliminates permanent hardware RenderEffect layers and RenderScript Bitmap allocations
 * while preserving transition behavior for un-migrated screens and honoring reduced motion.
 */
@Deprecated(
    "Use standard AnimatedVisibility with VittifyTheme.motion instead",
    ReplaceWith("AnimatedVisibility(visible = visible, modifier = modifier, enter = enter, exit = exit, content = content)")
)
@Composable
fun BlurredAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    enter: EnterTransition = fadeIn() + scaleIn(),
    exit: ExitTransition = fadeOut() + scaleOut(),
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    val reducedMotion = VittifyTheme.motion.reducedMotion
    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) fadeIn() else enter,
        exit = if (reducedMotion) fadeOut() else exit,
        modifier = modifier,
        content = content
    )
}
