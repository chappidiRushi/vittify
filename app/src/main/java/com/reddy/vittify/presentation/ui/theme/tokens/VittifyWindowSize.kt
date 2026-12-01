package com.reddy.vittify.presentation.ui.theme.tokens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration

/**
 * Responsive layout width classes matching GEMINI.md Rule 46.
 */
@Immutable
enum class VittifyWindowWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED;

    val isExpanded: Boolean get() = this == EXPANDED
    val isMediumOrLarger: Boolean get() = this != COMPACT
}

val LocalVittifyWindowSize = staticCompositionLocalOf { VittifyWindowWidthClass.COMPACT }

@Composable
fun rememberVittifyWindowWidthClass(): VittifyWindowWidthClass {
    val widthDp = LocalConfiguration.current.screenWidthDp
    return when {
        widthDp < 600 -> VittifyWindowWidthClass.COMPACT
        widthDp < 840 -> VittifyWindowWidthClass.MEDIUM
        else -> VittifyWindowWidthClass.EXPANDED
    }
}
