package com.reddy.vittify.presentation.ui.features.onboarding.steps

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.LinkAnnotation
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyExpressiveHeadline
import com.reddy.vittify.presentation.ui.components.foundation.VittifyGroupedList
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTextEffect
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay

/**
 * Shared responsive shell for onboarding steps: scrollable header + body with anchored bottom actions.
 */
@Composable
internal fun OnboardingStepLayout(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    titleContent: (@Composable () -> Unit)? = null,
    centerContent: Boolean = false,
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
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = if (centerContent) Alignment.Center else Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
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
                    if (titleContent != null) {
                        titleContent()
                    } else {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                content()
            }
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

@Immutable
private data class WelcomePillar(
    val icon: ImageVector,
    val tone: VittifyBadgeTone,
    val titleRes: Int,
    val descRes: Int
)

private val welcomePillars = persistentListOf(
    WelcomePillar(
        icon = Icons.AutoMirrored.Rounded.Message,
        tone = VittifyBadgeTone.BLUE,
        titleRes = R.string.welcome_pillar_autotrack_title,
        descRes = R.string.welcome_pillar_autotrack_desc
    ),
    WelcomePillar(
        icon = Icons.Rounded.Lock,
        tone = VittifyBadgeTone.GREEN,
        titleRes = R.string.welcome_pillar_private_title,
        descRes = R.string.welcome_pillar_private_desc
    ),
    WelcomePillar(
        icon = Icons.Rounded.BarChart,
        tone = VittifyBadgeTone.ORANGE,
        titleRes = R.string.welcome_pillar_clarity_title,
        descRes = R.string.welcome_pillar_clarity_desc
    )
)

/**
 * Step 1: Welcome, On-Device Trust Pillars & One-Tap Terms Agreement.
 */
@Composable
fun TermsAndPrivacyStep(
    isAccepted: Boolean = false,
    onAcceptToggle: (Boolean) -> Unit = {},
    onContinue: () -> Unit,
    onViewTerms: () -> Unit = {},
    onViewPrivacy: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion
    val density = LocalDensity.current

    var heroVisible by remember { mutableStateOf(motion.reducedMotion) }
    var listVisible by remember { mutableStateOf(motion.reducedMotion) }
    var footerVisible by remember { mutableStateOf(motion.reducedMotion) }

    LaunchedEffect(motion.reducedMotion) {
        if (motion.reducedMotion) {
            heroVisible = true
            listVisible = true
            footerVisible = true
        } else {
            heroVisible = true
            delay(60L)
            listVisible = true
            delay(60L)
            footerVisible = true
        }
    }

    val heroProgress by animateFloatAsState(
        targetValue = if (heroVisible) 1f else 0f,
        animationSpec = motion.smoothFloatSpec,
        label = "welcome_hero_entrance"
    )
    val listProgress by animateFloatAsState(
        targetValue = if (listVisible) 1f else 0f,
        animationSpec = motion.smoothFloatSpec,
        label = "welcome_pillars_entrance"
    )
    val footerProgress by animateFloatAsState(
        targetValue = if (footerVisible) 1f else 0f,
        animationSpec = motion.smoothFloatSpec,
        label = "welcome_footer_entrance"
    )

    val entranceOffsetPx = with(density) { spacing.compact.toPx() }
    val welcomeTitle = stringResource(R.string.welcome_to_vittify)
    val brandName = stringResource(R.string.vittify_brand_name)

    OnboardingStepLayout(
        title = welcomeTitle,
        subtitle = stringResource(R.string.welcome_subtitle_v2),
        modifier = modifier,
        centerContent = true,
        titleContent = {
            VittifyExpressiveHeadline(
                text = welcomeTitle,
                accentText = brandName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                effect = VittifyTextEffect.StaggeredCharacterWave
            )
        },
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
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                VittifyButton(
                    text = stringResource(R.string.agree_and_get_started),
                    onClick = {
                        if (!isAccepted) onAcceptToggle(true)
                        onContinue()
                    },
                    variant = VittifyButtonVariant.Primary,
                    size = VittifyButtonSize.Large,
                    state = VittifyButtonState.Default,
                    trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                    modifier = Modifier.fillMaxWidth()
                )

                InlineLegalDisclaimer(
                    onViewTerms = onViewTerms,
                    onViewPrivacy = onViewPrivacy
                )
            }
        }
    ) {
        VittifyGroupedList(
            items = welcomePillars,
            modifier = Modifier.graphicsLayer {
                alpha = listProgress
                if (!motion.reducedMotion) {
                    translationY = (1f - listProgress) * entranceOffsetPx
                }
            }
        ) { _, position, pillar ->
            VittifyListItem(
                position = position,
                leading = {
                    VittifyCategoryBadge(
                        iconSpec = VittifyIconSpec.Vector(pillar.icon),
                        tone = pillar.tone,
                        badgeShape = VittifyBadgeShape.Circle
                    )
                },
                headline = {
                    Text(
                        text = stringResource(pillar.titleRes),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                supporting = {
                    Text(
                        text = stringResource(pillar.descRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            )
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
            .size(sizes.avatarLg)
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
private fun InlineLegalDisclaimer(
    onViewTerms: () -> Unit,
    onViewPrivacy: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val linkStyle = TextLinkStyles(
        style = SpanStyle(
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            textDecoration = TextDecoration.Underline
        )
    )

    val termsLabel = stringResource(R.string.terms_of_service)
    val privacyLabel = stringResource(R.string.privacy_policy)
    val fullSentence = stringResource(R.string.terms_agreement_inline, termsLabel, privacyLabel)

    val legalText = remember(fullSentence, termsLabel, privacyLabel, linkStyle) {
        val termsStart = fullSentence.indexOf(termsLabel)
        val privacyStart = fullSentence.indexOf(privacyLabel)

        buildAnnotatedString {
            val spans = buildList {
                if (termsStart >= 0) {
                    add(Triple(termsStart, termsStart + termsLabel.length, "terms" to onViewTerms))
                }
                if (privacyStart >= 0) {
                    add(Triple(privacyStart, privacyStart + privacyLabel.length, "privacy" to onViewPrivacy))
                }
            }.sortedBy { it.first }

            var cursor = 0
            for ((start, end, meta) in spans) {
                if (start > cursor) {
                    append(fullSentence.substring(cursor, start))
                }
                if (start >= cursor) {
                    val (tag, action) = meta
                    withLink(
                        LinkAnnotation.Clickable(
                            tag = tag,
                            styles = linkStyle,
                            linkInteractionListener = { action() }
                        )
                    ) {
                        append(fullSentence.substring(start, end))
                    }
                    cursor = end
                }
            }
            if (cursor < fullSentence.length) {
                append(fullSentence.substring(cursor))
            }
        }
    }

    Text(
        text = legalText,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.tight)
    )
}
