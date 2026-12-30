package com.reddy.vittify.presentation.ui.features.sync

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.R
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.presentation.ui.components.financial.VittifyProfileAvatar
import com.reddy.vittify.presentation.ui.components.foundation.VittifySurface
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDropdownMenu
import com.reddy.vittify.presentation.ui.theme.VittifyShadowTier
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale
import kotlin.math.abs

/**
 * Ambient couple-view state supplied globally by [VittifyAppShell] to ledger screen headers.
 */
@Immutable
data class LedgerLensState(
    val activeViewMode: ViewMode,
    val userName: String,
    val partnerName: String,
    val userProfileImageUri: Uri? = null,
    val userBackgroundColor: Color = Color.Transparent,
    val partnerProfileImageUri: Uri? = null,
    val partnerBackgroundColor: Color = Color.Transparent,
    val isPartnerOnline: Boolean = false,
    val showPill: Boolean = true,
    val showIdentityStamp: Boolean = true,
    val onSelectViewMode: (ViewMode) -> Unit
)

val LocalLedgerLensState = compositionLocalOf<LedgerLensState?> { null }

fun LedgerLensState.resolveIdentityLabel(): String = when (activeViewMode) {
    ViewMode.PERSONAL -> "Viewing $userName's ledger"
    ViewMode.COMBINED -> "Combined • $userName + $partnerName"
    ViewMode.PARTNER -> "Viewing $partnerName's ledger"
}

private val VIEW_MODE_ORDER = listOf(ViewMode.PERSONAL, ViewMode.COMBINED, ViewMode.PARTNER)

private fun stepViewMode(current: ViewMode, delta: Int): ViewMode {
    val index = VIEW_MODE_ORDER.indexOf(current).coerceAtLeast(0)
    val nextIndex = (index + delta + VIEW_MODE_ORDER.size) % VIEW_MODE_ORDER.size
    return VIEW_MODE_ORDER[nextIndex]
}

/**
 * Top-right compact profile lens pill supporting tap-to-open switcher menu and
 * direct horizontal swipe scrubbing between personal, combined, and partner views.
 */
@Composable
fun LedgerLensPill(
    state: LedgerLensState,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()
    val density = LocalDensity.current

    var menuExpanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val chevronRotation by animateFloatAsState(
        targetValue = if (menuExpanded) 180f else 0f,
        animationSpec = motion.snappyFloatSpec,
        label = "lens_chevron_rotation"
    )

    val swipeThresholdPx = with(density) { spacing.section.toPx() }
    var dragAccumulator by remember(state.activeViewMode) { mutableFloatStateOf(0f) }
    var didSwipeInGesture by remember(state.activeViewMode) { mutableStateOf(false) }

    val activeLabel = when (state.activeViewMode) {
        ViewMode.PERSONAL -> state.userName
        ViewMode.COMBINED -> "Both"
        ViewMode.PARTNER -> state.partnerName
    }

    Box(modifier = modifier) {
        VittifySurface(
            modifier = Modifier
                .height(sizes.switcherCompactHeight)
                .vittifyPressScale(
                    interactionSource = interactionSource,
                    pressedScale = motion.pressScale,
                    reducedMotion = motion.reducedMotion
                )
                .pointerInput(state.activeViewMode, swipeThresholdPx) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            dragAccumulator = 0f
                            didSwipeInGesture = false
                        },
                        onDragEnd = {
                            dragAccumulator = 0f
                            didSwipeInGesture = false
                        },
                        onDragCancel = {
                            dragAccumulator = 0f
                            didSwipeInGesture = false
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            if (didSwipeInGesture) return@detectHorizontalDragGestures
                            dragAccumulator += dragAmount
                            if (abs(dragAccumulator) >= swipeThresholdPx) {
                                didSwipeInGesture = true
                                val delta = if (dragAccumulator > 0f) -1 else 1
                                val nextMode = stepViewMode(state.activeViewMode, delta)
                                haptic.selection()
                                state.onSelectViewMode(nextMode)
                            }
                        }
                    )
                }
                .semantics {
                    role = Role.Button
                    contentDescription = "Active ledger: $activeLabel. Tap or swipe to switch."
                },
            shape = shapes.pill,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            shadowTier = VittifyShadowTier.Standard,
            onClick = {
                haptic.click()
                menuExpanded = true
            },
            interactionSource = interactionSource
        ) {
            Row(
                modifier = Modifier.padding(
                    start = spacing.micro,
                    end = spacing.tight,
                    top = spacing.micro,
                    bottom = spacing.micro
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                AnimatedContent(
                    targetState = state.activeViewMode,
                    transitionSpec = {
                        if (motion.reducedMotion) {
                            fadeIn().togetherWith(fadeOut())
                        } else {
                            val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                            (slideInHorizontally { dir * it / 2 } + fadeIn()).togetherWith(
                                slideOutHorizontally { -dir * it / 2 } + fadeOut()
                            )
                        }
                    },
                    label = "lens_pill_content"
                ) { mode ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        LensModeAvatar(
                            mode = mode,
                            state = state
                        )
                        Text(
                            text = when (mode) {
                                ViewMode.PERSONAL -> state.userName
                                ViewMode.COMBINED -> "Both"
                                ViewMode.PARTNER -> state.partnerName
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(sizes.iconSm)
                        .rotate(chevronRotation)
                )
            }
        }

        VittifyDropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false }
        ) {
            Text(
                text = "TAP OR SWIPE PILL TO SWITCH",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    horizontal = spacing.tight,
                    vertical = spacing.micro
                )
            )

            LensMenuOptionRow(
                mode = ViewMode.PERSONAL,
                title = state.userName,
                subtitle = "Personal",
                state = state,
                position = ListItemPosition.Top,
                onClick = {
                    menuExpanded = false
                    haptic.selection()
                    state.onSelectViewMode(ViewMode.PERSONAL)
                }
            )
            LensMenuOptionRow(
                mode = ViewMode.COMBINED,
                title = "Both",
                subtitle = "Combined",
                state = state,
                position = ListItemPosition.Middle,
                onClick = {
                    menuExpanded = false
                    haptic.selection()
                    state.onSelectViewMode(ViewMode.COMBINED)
                }
            )
            LensMenuOptionRow(
                mode = ViewMode.PARTNER,
                title = state.partnerName,
                subtitle = if (state.isPartnerOnline) "Online" else "Offline",
                state = state,
                position = ListItemPosition.Bottom,
                onClick = {
                    menuExpanded = false
                    haptic.selection()
                    state.onSelectViewMode(ViewMode.PARTNER)
                }
            )
        }
    }
}

@Composable
private fun LensModeAvatar(
    mode: ViewMode,
    state: LedgerLensState
) {
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val partnerDotColor = if (state.isPartnerOnline) {
        VittifyTheme.colors.success
    } else {
        MaterialTheme.colorScheme.outline
    }

    when (mode) {
        ViewMode.PERSONAL -> {
            VittifyProfileAvatar(
                profileImageUri = state.userProfileImageUri,
                backgroundColor = state.userBackgroundColor,
                size = sizes.iconLg,
                defaultAvatarRes = R.drawable.avatar_1
            )
        }

        ViewMode.COMBINED -> {
            CoupleOverlapAvatars(
                userProfileImageUri = state.userProfileImageUri,
                userBackgroundColor = state.userBackgroundColor,
                partnerProfileImageUri = state.partnerProfileImageUri,
                partnerBackgroundColor = state.partnerBackgroundColor,
                avatarSize = sizes.iconXs
            )
        }

        ViewMode.PARTNER -> {
            Box(modifier = Modifier.size(sizes.iconLg)) {
                VittifyProfileAvatar(
                    profileImageUri = state.partnerProfileImageUri,
                    backgroundColor = state.partnerBackgroundColor,
                    size = sizes.iconLg,
                    defaultAvatarRes = R.drawable.avatar_2
                )
                Box(
                    modifier = Modifier
                        .size(sizes.statusDot)
                        .align(Alignment.BottomEnd)
                        .clip(shapes.pill)
                        .background(partnerDotColor)
                )
            }
        }
    }
}

@Composable
private fun LensMenuOptionRow(
    mode: ViewMode,
    title: String,
    subtitle: String,
    state: LedgerLensState,
    position: ListItemPosition,
    onClick: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val alpha = VittifyTheme.alpha
    val isSelected = state.activeViewMode == mode
    val rowShape = shapes.forListPosition(position)
    val rowBg = if (isSelected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Surface(
        shape = rowShape,
        color = rowBg,
        modifier = Modifier
            .widthIn(min = sizes.toastMinWidth)
            .clip(rowShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.compact, vertical = spacing.tight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            LensModeAvatar(mode = mode, state = state)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = alpha.mutedText)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.width(spacing.tight))
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(sizes.iconSm)
                )
            }
        }
    }
}
