package com.reddy.vittify.presentation.ui.features.onboarding.steps

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyCheckbox
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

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
            verticalArrangement = Arrangement.spacedBy(spacing.tight),
            content = footer
        )
    }
}

/**
 * Step 1: Terms of Service & Privacy Policy Agreement.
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
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    OnboardingStepLayout(
        title = stringResource(R.string.welcome_to_vittify),
        subtitle = stringResource(R.string.welcome_subtitle_v2),
        modifier = modifier,
        topIllustration = {
            Surface(
                modifier = Modifier.size(sizes.emptyIllustration),
                shape = shapes.hero,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = VittifyTheme.elevation.platter
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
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
        },
        footer = {
            VittifyButton(
                text = stringResource(R.string.agree_and_get_started),
                onClick = onContinue,
                variant = VittifyButtonVariant.Primary,
                size = VittifyButtonSize.Large,
                state = if (isAccepted) VittifyButtonState.Default else VittifyButtonState.Disabled,
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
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

                VittifyHorizontalDivider()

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
                        Text(
                            text = stringResource(R.string.exchange_rates_notice_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.exchange_rates_disclaimer),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(spacing.hairline)) {
            VittifyPlatter {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VittifyChip(
                        label = stringResource(R.string.terms_of_service),
                        variant = VittifyChipVariant.Action,
                        leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                        compact = true,
                        onClick = onViewTerms
                    )
                    VittifyChip(
                        label = stringResource(R.string.privacy_policy),
                        variant = VittifyChipVariant.Action,
                        leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                        compact = true,
                        onClick = onViewPrivacy
                    )
                }
            }

            Spacer(modifier = Modifier.height(spacing.tight))

            VittifyListItem(
                position = ListItemPosition.Single,
                onClick = { onAcceptToggle(!isAccepted) },
                leading = {
                    VittifyCheckbox(
                        checked = isAccepted,
                        onCheckedChange = onAcceptToggle
                    )
                },
                headline = {
                    Text(
                        text = stringResource(R.string.terms_agreement_checkbox),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            )
        }
    }
}
