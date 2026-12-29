package com.reddy.vittify.presentation.ui.theme.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Immutable component dimension, icon size, border, and layout constraint tokens.
 * Prevents magic `.dp` literals in generic components.
 */
@Immutable
data class VittifySizeTokens(
    // Touch targets & Interactive heights
    val minTouchTarget: Dp = 48.dp,
    val buttonLargeHeight: Dp = 56.dp,
    val buttonMediumHeight: Dp = 48.dp,
    val buttonCompactHeight: Dp = 40.dp,
    val inputHeight: Dp = 52.dp,
    val chipHeight: Dp = 32.dp,
    val switcherHeight: Dp = 48.dp,
    val switcherCompactHeight: Dp = 36.dp,
    val listItemMinHeight: Dp = 56.dp,
    val checkboxVisual: Dp = 24.dp,
    val sliderHeight: Dp = 40.dp,
    val progressTrackHeight: Dp = 8.dp,

    // App Bars & FABs
    val topBarCollapsedHeight: Dp = 64.dp,
    val topBarExpandedHeight: Dp = 132.dp,
    val bottomBarHeight: Dp = 80.dp,
    val fabSize: Dp = 56.dp,
    val smallFabSize: Dp = 48.dp,

    // Icons, Badges & Avatars
    val iconXxs: Dp = 14.dp,
    val iconXs: Dp = 16.dp,
    val iconSm: Dp = 18.dp,
    val iconMd: Dp = 20.dp,
    val iconLg: Dp = 24.dp,
    val iconXl: Dp = 32.dp,
    val emptyIllustration: Dp = 96.dp,
    val categoryBadge: Dp = 44.dp,
    val settingsBadge: Dp = 48.dp,
    val avatarSm: Dp = 40.dp,
    val avatarMd: Dp = 48.dp,
    val avatarLg: Dp = 88.dp,
    val avatarInnerLg: Dp = 76.dp,
    val avatarMicro: Dp = 18.dp,
    val statusDot: Dp = 7.dp,
    val toastBadge: Dp = 28.dp,

    // Chrome, Dividers & Borders
    val dragHandleWidth: Dp = 32.dp,
    val dragHandleHeight: Dp = 4.dp,
    val dragHandlePressedWidth: Dp = 44.dp,
    val dragHandlePressedHeight: Dp = 5.5.dp,
    val dividerThickness: Dp = 1.dp,
    val hairlineThickness: Dp = 0.5.dp,
    val borderThin: Dp = 1.dp,
    val borderFocused: Dp = 1.5.dp,
    val borderSelected: Dp = 2.dp,
    val stepPillHeight: Dp = 6.dp,

    // Adaptive Layout & Containers
    val maxContentWidth: Dp = 640.dp,
    val dialogMaxWidth: Dp = 480.dp,
    val toastMinWidth: Dp = 200.dp,
    val toastMaxWidth: Dp = 400.dp,
    val carouselCardWidth: Dp = 260.dp,
    val carouselCardHeight: Dp = 140.dp,
    val totalsSkeletonHeight: Dp = 110.dp,
    val swipeActionWidth: Dp = 88.dp,
    val gridMinCellWidth: Dp = 148.dp,

    // Skeletons, Charts & Dividers
    val skeletonLineSm: Dp = 12.dp,
    val skeletonLineMd: Dp = 16.dp,
    val skeletonLineLg: Dp = 22.dp,
    val skeletonWidthSm: Dp = 64.dp,
    val skeletonWidthMd: Dp = 104.dp,
    val skeletonWidthLg: Dp = 148.dp,
    val chartHeight: Dp = 200.dp,
    val chartStrokeWidth: Dp = 2.5.dp,
    val chartDotRadius: Dp = 4.dp,
    val heatmapCellSize: Dp = 12.dp,
    val heatmapCellGap: Dp = 3.dp,
    val dashLength: Dp = 6.dp,
    val dashGap: Dp = 4.dp,
    val barWidth: Dp = 28.dp,
    val barSpacing: Dp = 10.dp,
    val donutChartSize: Dp = 148.dp,
    val donutStrokeWidth: Dp = 20.dp,
    val legendDotSize: Dp = 10.dp,
    val receiptCaptureWidth: Dp = 360.dp
)
