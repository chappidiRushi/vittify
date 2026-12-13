package com.reddy.vittify.presentation.ui.features.onboarding.steps

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.IntSize
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyCheckbox
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.coroutines.delay

/**
 * Shared responsive shell for onboarding steps: scrollable header + body with anchored bottom actions.
 */
@Composable
internal fun OnboardingStepLayout(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    topIllustration: (@Composable () -> Unit)? = null,
    footer: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val spacing = VittifyTheme.spacing

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = spacing.standard)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(top = spacing.tight, bottom = spacing.standard),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            topIllustration?.invoke()

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.micro)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            content()
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = spacing.tight, bottom = spacing.standard),
            verticalArrangement = Arrangement.spacedBy(spacing.compact),
            content = footer
        )
    }
}

/**
 * Step 1: Welcome, On-Device Privacy Trust & Terms Agreement.
 */
@Composable
fun TermsAndPrivacyStep(
    isAccepted: Boolean,
    onAcceptToggle: (Boolean) -> Unit,
    onContinue: () -> Unit,
    onViewTerms: () -> Unit = {},
    onViewPrivacy: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion
    val density = LocalDensity.current

    var isNoticeExpanded by rememberSaveable { mutableStateOf(false) }

    // Non-blocking staggered entrance settled within ~250ms.
    var heroVisible by remember { mutableStateOf(motion.reducedMotion) }
    var platterVisible by remember { mutableStateOf(motion.reducedMotion) }
    var footerVisible by remember { mutableStateOf(motion.reducedMotion) }

    LaunchedEffect(motion.reducedMotion) {
        if (motion.reducedMotion) {
            heroVisible = true
            platterVisible = true
            footerVisible = true
        } else {
            heroVisible = true
            delay(50L)
            platterVisible = true
            delay(55L)
            footerVisible = true
        }
    }

    val heroProgress by animateFloatAsState(
        targetValue = if (heroVisible) 1f else 0f,
        animationSpec = motion.smoothFloatSpec,
        label = "welcome_hero_entrance"
    )
    val platterProgress by animateFloatAsState(
        targetValue = if (platterVisible) 1f else 0f,
        animationSpec = motion.smoothFloatSpec,
        label = "welcome_platter_entrance"
    )
    val footerProgress by animateFloatAsState(
        targetValue = if (footerVisible) 1f else 0f,
        animationSpec = motion.smoothFloatSpec,
        label = "welcome_footer_entrance"
    )

    // Subtle celebratory CTA settle when consent unlocks the primary action.
    val ctaUnlockScale = remember { Animatable(1f) }
    var previousAccepted by remember { mutableStateOf(isAccepted) }
    LaunchedEffect(isAccepted) {
        if (isAccepted && !previousAccepted && !motion.reducedMotion) {
            ctaUnlockScale.snapTo(0.975f)
            ctaUnlockScale.animateTo(1f, animationSpec = motion.snappyFloatSpec)
        }
        previousAccepted = isAccepted
    }

    val entranceOffsetPx = with(density) { spacing.compact.toPx() }
    val contentSizeSpec: FiniteAnimationSpec<IntSize> = remember(motion.reducedMotion) {
        if (motion.reducedMotion) {
            tween(motion.quickDurationMs)
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessLow
            )
        }
    }

    OnboardingStepLayout(
        title = stringResource(R.string.welcome_to_vittify),
        subtitle = stringResource(R.string.welcome_subtitle_v2),
        modifier = modifier,
        topIllustration = {
            WelcomeHeroBadge(
                modifier = Modifier.graphicsLayer {
                    alpha = heroProgress
                    if (!motion.reducedMotion) {
                        val scale = 0.92f + (0.08f * heroProgress)
                        scaleX = scale
                        scaleY = scale
                    }
                }
            )
        },
        footer = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = footerProgress
                        if (!motion.reducedMotion) {
                            translationY = (1f - footerProgress) * entranceOffsetPx
                        }
                    },
                verticalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                TermsConsentCard(
                    isAccepted = isAccepted,
                    onAcceptToggle = onAcceptToggle,
                    onViewTerms = onViewTerms,
                    onViewPrivacy = onViewPrivacy
                )

                VittifyButton(
                    text = stringResource(R.string.agree_and_get_started),
                    onClick = onContinue,
                    variant = VittifyButtonVariant.Primary,
                    size = VittifyButtonSize.Large,
                    state = if (isAccepted) VittifyButtonState.Default else VittifyButtonState.Disabled,
                    trailingIcon = if (isAccepted) Icons.AutoMirrored.Rounded.ArrowForward else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = ctaUnlockScale.value
                            scaleY = ctaUnlockScale.value
                        }
                )
            }
        }
    ) {
        VittifyPlatter(
            modifier = Modifier.graphicsLayer {
                alpha = platterProgress
                if (!motion.reducedMotion) {
                    translationY = (1f - platterProgress) * entranceOffsetPx
                }
            }
        ) {
            Column(
                modifier = Modifier.animateContentSize(animationSpec = contentSizeSpec),
                verticalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                PrivacyPromiseRow()

                VittifyHorizontalDivider()

                ExchangeRateNoticeRow(
                    expanded = isNoticeExpanded,
                    sizeSpec = contentSizeSpec,
                    onToggle = { isNoticeExpanded = !isNoticeExpanded }
                )
            }
        }
    }
}

@Composable
private fun WelcomeHeroBadge(modifier: Modifier = Modifier) {
    val sizes = VittifyTheme.sizes
    val alpha = VittifyTheme.alpha
    val haloColor = MaterialTheme.colorScheme.primary.copy(alpha = alpha.badgeContainer)

    Box(
        modifier = modifier
            .size(sizes.emptyIllustration)
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(haloColor, Color.Transparent)
                ),
                shape = VittifyTheme.shapes.pill
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.vittify),
            contentDescription = stringResource(R.string.app_logo),
            modifier = Modifier.size(sizes.avatarInnerLg),
            contentScale = ContentScale.Fit
        )
    }
}

@Composable
private fun PrivacyPromiseRow() {
    val spacing = VittifyTheme.spacing

    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing.compact),
        verticalAlignment = Alignment.Top
    ) {
        VittifyCategoryBadge(
            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Shield),
            tone = VittifyBadgeTone.BLUE,
            badgeShape = VittifyBadgeShape.Circle
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.micro)
        ) {
            Text(
                text = stringResource(R.string.privacy_manifesto_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.privacy_manifesto_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ExchangeRateNoticeRow(
    expanded: Boolean,
    sizeSpec: FiniteAnimationSpec<IntSize>,
    onToggle: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = motion.snappyFloatSpec,
        label = "exchange_notice_chevron"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.input)
            .defaultMinSize(minHeight = sizes.minTouchTarget)
            .clickable(role = Role.Button) {
                haptic.selection()
                onToggle()
            }
            .padding(vertical = spacing.micro),
        verticalArrangement = Arrangement.spacedBy(spacing.tight)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.compact),
            verticalAlignment = Alignment.Top
        ) {
            VittifyCategoryBadge(
                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.CurrencyExchange),
                tone = VittifyBadgeTone.PURPLE,
                badgeShape = VittifyBadgeShape.Circle
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.micro)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.exchange_rates_notice_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )

                    Surface(
                        shape = shapes.pill,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = spacing.tight,
                                vertical = spacing.micro
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                        ) {
                            Text(
                                text = stringResource(
                                    if (expanded) R.string.hide_details else R.string.details_label
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(sizes.iconXs)
                                    .rotate(chevronRotation)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = !expanded,
                    enter = fadeIn(motion.quickTweenFloatSpec),
                    exit = fadeOut(motion.quickTweenFloatSpec)
                ) {
                    Text(
                        text = stringResource(R.string.exchange_rates_notice_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AnimatedVisibility(
                    visible = expanded,
                    enter = if (motion.reducedMotion) {
                        fadeIn(motion.quickTweenFloatSpec)
                    } else {
                        expandVertically(sizeSpec) + fadeIn(motion.quickTweenFloatSpec)
                    },
                    exit = if (motion.reducedMotion) {
                        fadeOut(motion.quickTweenFloatSpec)
                    } else {
                        shrinkVertically(sizeSpec) + fadeOut(motion.quickTweenFloatSpec)
                    }
                ) {
                    Text(
                        text = stringResource(R.string.exchange_rates_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TermsConsentCard(
    isAccepted: Boolean,
    onAcceptToggle: (Boolean) -> Unit,
    onViewTerms: () -> Unit,
    onViewPrivacy: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val alpha = VittifyTheme.alpha
    val haptic = rememberAppHapticFeedback()

    val containerColor by animateColorAsState(
        targetValue = if (isAccepted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = alpha.hairlineDivider)
        } else {
            VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer)
        },
        animationSpec = motion.snappyColorSpec,
        label = "consent_card_container"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isAccepted) {
            MaterialTheme.colorScheme.primary.copy(alpha = alpha.focusedBorder)
        } else {
            Color.Transparent
        },
        animationSpec = motion.snappyColorSpec,
        label = "consent_card_border"
    )

    val linkStyle = TextLinkStyles(
        style = SpanStyle(
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            textDecoration = TextDecoration.Underline
        )
    )

    val prefix = stringResource(R.string.terms_agreement_prefix)
    val termsLabel = stringResource(R.string.terms_of_service)
    val connector = stringResource(R.string.terms_agreement_connector)
    val privacyLabel = stringResource(R.string.privacy_policy)
    val suffix = stringResource(R.string.terms_agreement_suffix)

    val consentText = remember(prefix, termsLabel, connector, privacyLabel, suffix, linkStyle) {
        buildAnnotatedString {
            append(prefix)
            withLink(
                LinkAnnotation.Clickable(
                    tag = "terms",
                    styles = linkStyle,
                    linkInteractionListener = { onViewTerms() }
                )
            ) {
                append(termsLabel)
            }
            append(connector)
            withLink(
                LinkAnnotation.Clickable(
                    tag = "privacy",
                    styles = linkStyle,
                    linkInteractionListener = { onViewPrivacy() }
                )
            ) {
                append(privacyLabel)
            }
            append(suffix)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = sizes.listItemMinHeight)
            .clip(shapes.large)
            .clickable(role = Role.Checkbox) {
                haptic.selection()
                onAcceptToggle(!isAccepted)
            },
        shape = shapes.large,
        color = containerColor,
        border = if (isAccepted) BorderStroke(sizes.borderThin, borderColor) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.compact, vertical = spacing.tight),
            horizontalArrangement = Arrangement.spacedBy(spacing.tight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VittifyCheckbox(
                checked = isAccepted,
                onCheckedChange = onAcceptToggle,
                shape = shapes.small
            )
            Text(
                text = consentText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
