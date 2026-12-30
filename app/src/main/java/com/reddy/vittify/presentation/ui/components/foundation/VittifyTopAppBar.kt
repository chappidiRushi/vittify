package com.reddy.vittify.presentation.ui.components.foundation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.lerp
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.features.sync.LedgerLensPill
import com.reddy.vittify.presentation.ui.features.sync.LocalLedgerLensState
import com.reddy.vittify.presentation.ui.features.sync.resolveIdentityLabel
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Immutable
sealed interface VittifyTopBarMode {
    @Immutable
    data class Standard(
        val title: String,
        val subtitle: String? = null,
        val showBackButton: Boolean = true,
        val navigationIcon: ImageVector? = null,
        val backContentDescription: String = "Back",
        val onBackClick: (() -> Unit)? = null,
        val actions: (@Composable RowScope.() -> Unit)? = null
    ) : VittifyTopBarMode

    @Immutable
    data class CollapsingLarge(
        val title: String,
        val subtitle: String? = null,
        val showBackButton: Boolean = true,
        val navigationIcon: ImageVector? = null,
        val backContentDescription: String = "Back",
        val onBackClick: (() -> Unit)? = null,
        val actions: (@Composable RowScope.() -> Unit)? = null
    ) : VittifyTopBarMode

    @Immutable
    data class HomeSticky(
        val avatarContent: @Composable () -> Unit,
        val greetingContent: @Composable () -> Unit,
        val searchBarContent: @Composable (isCollapsed: Boolean) -> Unit
    ) : VittifyTopBarMode
}

/**
 * Unified top app bar consuming [VittifyTheme] tokens exclusively (zero hardcoded dp offsets or Haze).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VittifyTopAppBar(
    mode: VittifyTopBarMode,
    modifier: Modifier = Modifier,
    scrollBehavior: TopAppBarScrollBehavior? = null
) {
    val ledgerLens = LocalLedgerLensState.current
    val spacing = VittifyTheme.spacing

    when (mode) {
        is VittifyTopBarMode.Standard -> {
            val lensLabel = if (mode.subtitle.isNullOrBlank() && ledgerLens?.showIdentityStamp == true) {
                ledgerLens.resolveIdentityLabel()
            } else {
                null
            }
            TopAppBar(
                modifier = modifier,
                title = {
                    Column {
                        Text(
                            text = mode.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitleText = mode.subtitle?.takeIf { it.isNotBlank() } ?: lensLabel
                        if (!subtitleText.isNullOrBlank()) {
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (mode.showBackButton && mode.onBackClick != null) {
                        VittifyIconButton(
                            icon = mode.navigationIcon ?: Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = mode.backContentDescription,
                            variant = VittifyIconButtonVariant.Tonal,
                            onClick = mode.onBackClick
                        )
                    }
                },
                actions = {
                    mode.actions?.invoke(this)
                    if (ledgerLens != null && ledgerLens.showPill) {
                        LedgerLensPill(
                            state = ledgerLens,
                            modifier = Modifier.padding(end = spacing.tight)
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            )
        }

        is VittifyTopBarMode.CollapsingLarge -> {
            val lensLabel = if (mode.subtitle.isNullOrBlank() && ledgerLens?.showIdentityStamp == true) {
                ledgerLens.resolveIdentityLabel()
            } else {
                null
            }
            LargeTopAppBar(
                modifier = modifier,
                title = {
                    Column {
                        Text(
                            text = mode.title,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitleText = mode.subtitle?.takeIf { it.isNotBlank() } ?: lensLabel
                        if (!subtitleText.isNullOrBlank()) {
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (mode.showBackButton && mode.onBackClick != null) {
                        VittifyIconButton(
                            icon = mode.navigationIcon ?: Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = mode.backContentDescription,
                            variant = VittifyIconButtonVariant.Tonal,
                            onClick = mode.onBackClick
                        )
                    }
                },
                actions = {
                    mode.actions?.invoke(this)
                    if (ledgerLens != null && ledgerLens.showPill) {
                        LedgerLensPill(
                            state = ledgerLens,
                            modifier = Modifier.padding(end = spacing.tight)
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            )
        }

        is VittifyTopBarMode.HomeSticky -> {
            HomeStickyTopAppBar(
                mode = mode,
                scrollBehavior = scrollBehavior,
                modifier = modifier
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeStickyTopAppBar(
    mode: VittifyTopBarMode.HomeSticky,
    scrollBehavior: TopAppBarScrollBehavior?,
    modifier: Modifier = Modifier
) {
    val sizes = VittifyTheme.sizes
    val spacing = VittifyTheme.spacing
    val density = LocalDensity.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val collapsedContentHeight = sizes.topBarCollapsedHeight
    val expandedContentHeight = sizes.topBarExpandedHeight
    val collapsibleDistance = expandedContentHeight - collapsedContentHeight
    val collapsibleDistancePx = with(density) { -collapsibleDistance.toPx() }

    SideEffect {
        val state = scrollBehavior?.state ?: return@SideEffect
        if (state.heightOffsetLimit != collapsibleDistancePx) {
            state.heightOffsetLimit = collapsibleDistancePx
        }
    }

    val fraction = (scrollBehavior?.state?.collapsedFraction ?: 0f).coerceIn(0f, 1f)
    val currentContentHeight = lerp(expandedContentHeight, collapsedContentHeight, fraction)
    val totalHeight = statusBarTop + currentContentHeight
    val bgAlpha = (fraction * 1.5f).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = bgAlpha))
            .padding(top = statusBarTop)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val totalWidth = maxWidth

            val avatarSize = lerp(sizes.avatarMd, sizes.avatarSm, fraction)
            val avatarX = spacing.standard
            val avatarY = lerp(spacing.tight, spacing.compact, fraction)

            Box(
                modifier = Modifier
                    .offset { IntOffset(avatarX.roundToPx(), avatarY.roundToPx()) }
                    .size(avatarSize),
                contentAlignment = Alignment.Center
            ) {
                mode.avatarContent()
            }

            val greetingAlpha = (1f - fraction * 2.5f).coerceIn(0f, 1f)
            if (greetingAlpha > 0.01f) {
                val greetingStartX = spacing.standard + sizes.avatarMd + spacing.compact
                val greetingY = lerp(spacing.tight, -spacing.standard, fraction)
                Row(
                    modifier = Modifier
                        .offset { IntOffset(greetingStartX.roundToPx(), greetingY.roundToPx()) }
                        .width((totalWidth - greetingStartX - spacing.standard).coerceAtLeast(spacing.none))
                        .height(sizes.inputHeight)
                        .alpha(greetingAlpha),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    mode.greetingContent()
                }
            }

            val searchStartX = lerp(spacing.standard, spacing.standard + sizes.avatarSm + spacing.compact, fraction)
            val searchExpandedY = sizes.avatarMd + spacing.standard
            val searchY = lerp(searchExpandedY, spacing.tight, fraction)
            val searchWidth = (totalWidth - searchStartX - spacing.standard).coerceAtLeast(spacing.none)
            val searchHeight = lerp(sizes.inputHeight, sizes.minTouchTarget, fraction)
            val isCollapsed = fraction >= 0.85f

            Box(
                modifier = Modifier
                    .offset { IntOffset(searchStartX.roundToPx(), searchY.roundToPx()) }
                    .width(searchWidth)
                    .height(searchHeight),
                contentAlignment = Alignment.CenterStart
            ) {
                mode.searchBarContent(isCollapsed)
            }
        }
    }
}
