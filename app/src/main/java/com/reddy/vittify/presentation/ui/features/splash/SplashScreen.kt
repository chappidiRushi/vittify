package com.reddy.vittify.presentation.ui.features.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.reddy.vittify.R
import com.reddy.vittify.data.preferences.AppIcon
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.SecuritySafe
import com.reddy.vittify.presentation.ui.theme.VittifyTheme as AppVittifyTheme
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Immutable
private data class AmbientSparkle(
    val initialX: Float,
    val initialY: Float,
    val radiusScale: Float,
    val speedY: Float,
    val driftX: Float,
    val phase: Float,
    val maxAlpha: Float,
    val isPrimary: Boolean
)

private val AMBIENT_SPARKLES = List(16) { index ->
    AmbientSparkle(
        initialX = ((index * 61 + 17) % 100) / 100f,
        initialY = ((index * 37 + 11) % 100) / 100f,
        radiusScale = if (index % 3 == 0) 0.50f else 0.30f,
        speedY = 0.08f + (index % 5) * 0.03f,
        driftX = if (index % 2 == 0) 14f else -14f,
        phase = index * 0.65f,
        maxAlpha = 0.14f + (index % 4) * 0.06f,
        isPrimary = index % 3 != 0
    )
}

@Composable
fun SplashScreen(
    currentAppIcon: AppIcon = AppIcon.ORIGINAL,
    onSplashFinished: () -> Unit
) {
    val density = LocalDensity.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val alpha = VittifyTheme.alpha
    val elevation = VittifyTheme.elevation
    val motion = VittifyTheme.motion
    val reducedMotion = motion.reducedMotion

    val logoScale = remember { Animatable(if (reducedMotion) 1f else 0.32f) }
    val logoAlpha = remember { Animatable(0f) }
    val logoRotationZ = remember { Animatable(if (reducedMotion) 0f else -14f) }
    val logoRotationX = remember { Animatable(if (reducedMotion) 0f else 16f) }
    val logoRotationY = remember { Animatable(if (reducedMotion) 0f else -14f) }
    val shimmerProgress = remember { Animatable(0f) }

    val titleAlpha = remember { Animatable(0f) }
    val titleOffsetY = remember { Animatable(if (reducedMotion) 0f else 32f) }
    val titleScale = remember { Animatable(if (reducedMotion) 1f else 0.90f) }

    val subtitleAlpha = remember { Animatable(0f) }
    val subtitleOffsetY = remember { Animatable(if (reducedMotion) 0f else 22f) }

    val badgeAlpha = remember { Animatable(0f) }
    val badgeOffsetY = remember { Animatable(if (reducedMotion) 0f else 28f) }

    val infiniteTransition = if (!reducedMotion) {
        rememberInfiniteTransition(label = "splash_ambient")
    } else {
        null
    }

    val auraScale by infiniteTransition?.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.30f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_pulse"
    ) ?: remember { mutableStateOf(1f) }

    val auraAlpha by infiniteTransition?.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.70f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_alpha"
    ) ?: remember { mutableStateOf(0.45f) }

    val ripplePulse by infiniteTransition?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple_pulse"
    ) ?: remember { mutableStateOf(0f) }

    val idleLevitationY by infiniteTransition?.animateFloat(
        initialValue = -3.5f,
        targetValue = 3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idle_levitation"
    ) ?: remember { mutableStateOf(0f) }

    val idleScale by infiniteTransition?.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.018f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idle_scale"
    ) ?: remember { mutableStateOf(1f) }

    val particleProgress by infiniteTransition?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(7500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_progress"
    ) ?: remember { mutableStateOf(0f) }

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

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            launch { logoAlpha.animateTo(1f, motion.quickTweenFloatSpec) }
            launch { titleAlpha.animateTo(1f, motion.quickTweenFloatSpec) }
            launch { subtitleAlpha.animateTo(1f, motion.quickTweenFloatSpec) }
            launch { badgeAlpha.animateTo(1f, motion.quickTweenFloatSpec) }
            delay(650)
            finishSplash()
            return@LaunchedEffect
        }

        launch {
            logoAlpha.animateTo(1f, tween(durationMillis = 320, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            logoRotationZ.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.62f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            logoRotationX.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.65f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            logoRotationY.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.65f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }

        launch {
            delay(360)
            shimmerProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing)
            )
        }

        delay(130)
        launch {
            titleAlpha.animateTo(1f, tween(durationMillis = 380, easing = FastOutSlowInEasing))
        }
        launch {
            titleOffsetY.animateTo(0f, motion.snappyFloatSpec)
        }
        launch {
            titleScale.animateTo(1f, motion.snappyFloatSpec)
        }

        delay(80)
        launch {
            subtitleAlpha.animateTo(1f, tween(durationMillis = 380, easing = FastOutSlowInEasing))
        }
        launch {
            subtitleOffsetY.animateTo(0f, motion.smoothFloatSpec)
        }

        delay(80)
        launch {
            badgeAlpha.animateTo(1f, tween(durationMillis = 400, easing = FastOutSlowInEasing))
        }
        launch {
            badgeOffsetY.animateTo(0f, motion.snappyFloatSpec)
        }

        delay(1250)
        finishSplash()
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val highlightColor = MaterialTheme.colorScheme.onPrimary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                finishSplash()
            }
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        if (!reducedMotion) {
            val baseSparkleRadiusPx = with(density) { spacing.tight.toPx() }
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { this.alpha = logoAlpha.value }
            ) {
                AMBIENT_SPARKLES.forEach { sparkle ->
                    val yProgress = ((sparkle.initialY - particleProgress * sparkle.speedY * 5f) % 1f + 1f) % 1f
                    val xOffset = sparkle.driftX * sin(particleProgress * 2f * PI.toFloat() + sparkle.phase)
                    val x = sparkle.initialX * size.width + xOffset
                    val y = yProgress * size.height
                    val alphaFactor = sin(yProgress * PI.toFloat()).coerceIn(0f, 1f)
                    val color = if (sparkle.isPrimary) primaryColor else tertiaryColor
                    drawCircle(
                        color = color.copy(alpha = sparkle.maxAlpha * alphaFactor),
                        radius = sparkle.radiusScale * baseSparkleRadiusPx,
                        center = Offset(x, y)
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = spacing.hero)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(sizes.donutChartSize)
            ) {
                // Ambient radial glow behind the logo platter
                Box(
                    modifier = Modifier
                        .size(sizes.emptyIllustration + spacing.hero)
                        .scale(auraScale)
                        .alpha(auraAlpha * logoAlpha.value)
                        .clip(shapes.hero)
                        .drawWithCache {
                            val auraBrush = Brush.radialGradient(
                                colors = listOf(
                                    primaryColor.copy(alpha = alpha.focusedBorder),
                                    secondaryColor.copy(alpha = alpha.divider),
                                    tertiaryColor.copy(alpha = alpha.badgeContainer),
                                    Color.Transparent
                                )
                            )
                            onDrawBehind {
                                drawRect(brush = auraBrush)
                            }
                        }
                )

                // Concentric squircle sonic ripple waves (skipped under reduced motion)
                if (!reducedMotion) {
                    listOf(ripplePulse, (ripplePulse + 0.5f) % 1f).forEach { progress ->
                        val waveScale = 1.0f + progress * 0.70f
                        val waveAlpha = (1f - progress) * alpha.divider * logoAlpha.value
                        Surface(
                            modifier = Modifier
                                .size(sizes.skeletonWidthMd)
                                .scale(waveScale)
                                .alpha(waveAlpha),
                            shape = shapes.hero,
                            color = Color.Transparent,
                            border = BorderStroke(
                                width = sizes.borderFocused,
                                color = primaryColor.copy(alpha = waveAlpha)
                            )
                        ) {}
                    }
                }

                // Hero app icon platter
                Surface(
                    modifier = Modifier
                        .size(sizes.skeletonWidthMd)
                        .shadow(
                            elevation = elevation.dialog,
                            shape = shapes.hero,
                            ambientColor = primaryColor.copy(alpha = alpha.divider),
                            spotColor = primaryColor.copy(alpha = alpha.focusedBorder)
                        )
                        .graphicsLayer {
                            scaleX = logoScale.value * idleScale
                            scaleY = logoScale.value * idleScale
                            rotationZ = logoRotationZ.value
                            rotationX = logoRotationX.value
                            rotationY = logoRotationY.value
                            translationY = idleLevitationY * density.density
                            this.alpha = logoAlpha.value
                            cameraDistance = 16f * density.density
                        },
                    shape = shapes.hero,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = VittifyTheme.platterBorder(
                        strokeColor = primaryColor.copy(alpha = alpha.divider)
                    ) ?: BorderStroke(
                        width = sizes.borderFocused,
                        brush = remember(primaryColor, secondaryColor, highlightColor) {
                            Brush.linearGradient(
                                colors = listOf(
                                    primaryColor.copy(alpha = alpha.focusedBorder),
                                    highlightColor.copy(alpha = alpha.divider),
                                    secondaryColor.copy(alpha = alpha.divider)
                                )
                            )
                        }
                    )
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
                                    highlightColor.copy(alpha = alpha.focusedBorder),
                                    highlightColor.copy(alpha = alpha.badgeContainer),
                                    Color.Transparent
                                )
                                onDrawWithContent {
                                    drawContent()
                                    val progress = shimmerProgress.value
                                    if (!reducedMotion && progress in 0.001f..0.999f) {
                                        val w = size.width
                                        val start = -w + progress * (3f * w)
                                        val beam = w * 0.7f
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

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.graphicsLayer {
                        translationY = titleOffsetY.value
                        scaleX = titleScale.value
                        scaleY = titleScale.value
                        this.alpha = titleAlpha.value
                    }
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Box(
                        modifier = Modifier
                            .padding(start = spacing.micro, top = spacing.compact)
                            .size(spacing.tight)
                            .background(
                                color = primaryColor,
                                shape = shapes.pill
                            )
                    )
                }

                Spacer(modifier = Modifier.height(spacing.tight))

                Text(
                    text = stringResource(R.string.splash_tagline),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha.mutedText),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.graphicsLayer {
                        translationY = subtitleOffsetY.value
                        this.alpha = subtitleAlpha.value
                    }
                )
            }
        }

        // Bottom privacy & trust pill
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = spacing.hero)
                .graphicsLayer {
                    translationY = badgeOffsetY.value
                    this.alpha = badgeAlpha.value
                },
            shape = shapes.pill,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(
                width = sizes.borderThin,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha.divider)
            ),
            shadowElevation = elevation.floatingBar
        ) {
            Row(
                modifier = Modifier.padding(horizontal = spacing.standard, vertical = spacing.tight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SplashScreenPreview() {
    AppVittifyTheme {
        SplashScreen(onSplashFinished = {})
    }
}
