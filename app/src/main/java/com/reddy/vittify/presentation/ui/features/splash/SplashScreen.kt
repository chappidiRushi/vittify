package com.reddy.vittify.presentation.ui.features.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.reddy.vittify.R
import com.reddy.vittify.data.preferences.AppIcon
import com.reddy.vittify.presentation.ui.components.foundation.VittifyExpressiveHeadline
import com.reddy.vittify.presentation.ui.components.foundation.VittifySurface
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTextEffect
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.SecuritySafe
import com.reddy.vittify.presentation.ui.theme.VittifyShadowTier
import com.reddy.vittify.presentation.ui.theme.VittifyTheme as AppVittifyTheme
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Immutable
private data class ConstellationNode(
    val xFraction: Float,
    val yFraction: Float,
    val radiusScale: Float,
    val driftX: Float,
    val phase: Float
)

private val SPLASH_CONSTELLATION_NODES = List(12) { index ->
    ConstellationNode(
        xFraction = ((index * 67 + 19) % 92 + 4) / 100f,
        yFraction = ((index * 43 + 13) % 88 + 6) / 100f,
        radiusScale = if (index % 3 == 0) 0.34f else 0.22f,
        driftX = if (index % 2 == 0) 10f else -10f,
        phase = index * 0.72f
    )
}

@Composable
fun SplashScreen(
    currentAppIcon: AppIcon = AppIcon.ORIGINAL,
    isReturningUser: Boolean = false,
    onSplashFinished: () -> Unit
) {
    val density = LocalDensity.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val alpha = VittifyTheme.alpha
    val motion = VittifyTheme.motion
    val reducedMotion = motion.reducedMotion
    val showConstellation = VittifyTheme.current.isPlayfulBackground && !reducedMotion

    val platterProgress = remember(reducedMotion) { Animatable(if (reducedMotion) 1f else 0f) }
    val haloProgress = remember(reducedMotion) { Animatable(if (reducedMotion) 1f else 0f) }
    val shimmerProgress = remember { Animatable(0f) }
    val captionProgress = remember(reducedMotion) { Animatable(if (reducedMotion) 1f else 0f) }
    val constellationAlpha = remember { Animatable(0f) }

    val constellationShift by if (showConstellation) {
        rememberInfiniteTransition(label = "splash_constellation").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "constellation_phase"
        )
    } else {
        remember { mutableStateOf(0f) }
    }

    val logoRes = remember(currentAppIcon) {
        when (currentAppIcon) {
            AppIcon.ORIGINAL -> R.drawable.vittify_original
            AppIcon.ANARCHY -> R.drawable.vittify_anarchy
            AppIcon.ZENITH -> R.drawable.vittify_zenith
            AppIcon.MONOCHROME -> R.drawable.vittify_pastel
            AppIcon.COMIC -> R.drawable.vittify_comic
        }
    }

    var hasFinished by remember { mutableStateOf(false) }
    val finishSplash by rememberUpdatedState {
        if (!hasFinished) {
            hasFinished = true
            onSplashFinished()
        }
    }

    val headlineDelayMs = when {
        reducedMotion -> 0L
        isReturningUser -> 120L
        else -> 190L
    }

    LaunchedEffect(reducedMotion, isReturningUser) {
        if (reducedMotion) {
            platterProgress.snapTo(1f)
            haloProgress.snapTo(1f)
            captionProgress.snapTo(0f)
            captionProgress.animateTo(1f, tween(durationMillis = 160, easing = FastOutSlowInEasing))
            delay(300L)
            finishSplash()
            return@LaunchedEffect
        }

        if (showConstellation) {
            launch {
                constellationAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                )
            }
        }

        // Beat 1: Platter settles from near-center scale into lockup position
        launch {
            delay(if (isReturningUser) 40L else 70L)
            platterProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = if (isReturningUser) 560f else 420f
                )
            )
        }
        launch {
            delay(if (isReturningUser) 40L else 70L)
            haloProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(if (isReturningUser) 100L else 170L)
            shimmerProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (isReturningUser) 280 else 400,
                    easing = FastOutSlowInEasing
                )
            )
        }

        // Beat 2: Quiet tagline & bottom privacy caption enter just after the wordmark wave starts
        launch {
            delay(if (isReturningUser) 210L else 310L)
            captionProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
        }

        // Beat 3: Total hold before morph exit into Home, Onboarding, or AppLock
        delay(if (isReturningUser) 540L else 850L)
        finishSplash()
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val highlightColor = MaterialTheme.colorScheme.onPrimary
    val platterTravelPx = with(density) { spacing.compact.toPx() }
    val captionTravelPx = with(density) { spacing.tight.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { finishSplash() }
            }
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        if (showConstellation) {
            val baseNodeRadiusPx = with(density) { spacing.tight.toPx() }
            val lineWidthPx = with(density) { sizes.dividerThickness.toPx() }
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { this.alpha = constellationAlpha.value }
            ) {
                val thresholdSq = (size.minDimension * 0.28f) * (size.minDimension * 0.28f)
                val points = Array(SPLASH_CONSTELLATION_NODES.size) { idx ->
                    val node = SPLASH_CONSTELLATION_NODES[idx]
                    val xDrift = node.driftX * sin(constellationShift * 2f * PI.toFloat() + node.phase)
                    Offset(
                        x = node.xFraction * size.width + xDrift,
                        y = node.yFraction * size.height
                    )
                }

                for (i in points.indices) {
                    for (j in i + 1 until points.size) {
                        val dx = points[i].x - points[j].x
                        val dy = points[i].y - points[j].y
                        if (dx * dx + dy * dy < thresholdSq) {
                            drawLine(
                                color = primaryColor.copy(alpha = alpha.badgeContainer * 0.65f),
                                start = points[i],
                                end = points[j],
                                strokeWidth = lineWidthPx
                            )
                        }
                    }
                }

                points.forEachIndexed { idx, point ->
                    drawCircle(
                        color = primaryColor.copy(alpha = alpha.divider * 0.85f),
                        radius = SPLASH_CONSTELLATION_NODES[idx].radiusScale * baseNodeRadiusPx,
                        center = point
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = spacing.expressive)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(sizes.donutChartSize)
            ) {
                // Single subtle primary ambient glow behind the icon platter
                Box(
                    modifier = Modifier
                        .size(sizes.donutChartSize)
                        .graphicsLayer {
                            val p = haloProgress.value
                            val s = 0.85f + (0.15f * p)
                            scaleX = s
                            scaleY = s
                            this.alpha = p
                        }
                        .clip(shapes.hero)
                        .drawWithCache {
                            val haloBrush = Brush.radialGradient(
                                colors = listOf(
                                    primaryColor.copy(alpha = alpha.divider * 0.75f),
                                    Color.Transparent
                                )
                            )
                            onDrawBehind {
                                drawRect(brush = haloBrush)
                            }
                        }
                )

                // Elevated squircle hero platter using centralized shadow & tonal fill
                VittifySurface(
                    shape = shapes.hero,
                    shadowTier = VittifyShadowTier.Elevated,
                    modifier = Modifier
                        .size(sizes.skeletonWidthMd)
                        .graphicsLayer {
                            val p = platterProgress.value
                            val scale = 0.92f + (0.08f * p)
                            scaleX = scale
                            scaleY = scale
                            translationY = (1f - p) * platterTravelPx
                        }
                ) {
                    Image(
                        painter = painterResource(logoRes),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(shapes.hero)
                            .drawWithCache {
                                val sheenColors = listOf(
                                    Color.Transparent,
                                    highlightColor.copy(alpha = alpha.badgeContainer),
                                    highlightColor.copy(alpha = alpha.divider),
                                    highlightColor.copy(alpha = alpha.badgeContainer),
                                    Color.Transparent
                                )
                                onDrawWithContent {
                                    drawContent()
                                    val progress = shimmerProgress.value
                                    if (!reducedMotion && progress in 0.001f..0.999f) {
                                        val w = size.width
                                        val start = -w + progress * (3f * w)
                                        val beam = w * 0.65f
                                        drawRect(
                                            brush = Brush.linearGradient(
                                                colors = sheenColors,
                                                start = Offset(start, start),
                                                end = Offset(start + beam, start + beam)
                                            ),
                                            blendMode = BlendMode.SrcAtop
                                        )
                                    }
                                }
                            }
                    )
                }
            }

            Spacer(modifier = Modifier.height(spacing.section))

            VittifyExpressiveHeadline(
                text = stringResource(R.string.app_name),
                accentText = "ify",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold,
                effect = VittifyTextEffect.StaggeredCharacterWave,
                initialDelayMs = headlineDelayMs
            )

            Spacer(modifier = Modifier.height(spacing.tight))

            Text(
                text = stringResource(R.string.splash_tagline),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha.mutedText),
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    val p = captionProgress.value
                    this.alpha = p
                    translationY = (1f - p) * captionTravelPx
                }
            )
        }

        // Quiet borderless privacy caption anchored above the navigation bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.tight),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = spacing.standard, vertical = spacing.hero)
                .graphicsLayer {
                    val p = captionProgress.value
                    this.alpha = p
                    translationY = (1f - p) * captionTravelPx
                }
        ) {
            Icon(
                imageVector = Iconax.SecuritySafe,
                contentDescription = null,
                tint = primaryColor,
                modifier = Modifier.size(sizes.iconXs)
            )
            Text(
                text = stringResource(R.string.splash_privacy_badge),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha.mutedText),
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SplashScreenPreview() {
    AppVittifyTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            SplashScreen(onSplashFinished = {})
        }
    }
}
