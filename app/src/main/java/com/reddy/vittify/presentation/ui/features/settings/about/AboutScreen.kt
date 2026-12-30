package com.reddy.vittify.presentation.ui.features.settings.about

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.BuildConfig
import com.reddy.vittify.R
import com.reddy.vittify.core.Constants
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.features.settings.SettingsViewModel
import com.reddy.vittify.presentation.ui.features.update.UpdateViewModel
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Composable
fun AboutScreen(
    onNavigateBack: () -> Unit,
    onNavigateToLicenses: () -> Unit,
    onNavigateToDeveloper: () -> Unit = {},
    onNavigateToFaq: () -> Unit,
    onNavigateToGuides: () -> Unit,
    onNavigateToPrivacyPolicy: () -> Unit,
    onNavigateToTermsOfService: () -> Unit,
    onNavigateToCredits: () -> Unit,
    showTopBar: Boolean = true,
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    updateViewModel: UpdateViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val databaseVersion by settingsViewModel.databaseVersion.collectAsStateWithLifecycle()
    val updateUiState by updateViewModel.uiState.collectAsStateWithLifecycle()

    val listContent: LazyListScope.() -> Unit = {
        item(key = "app_identity") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = spacing.standard),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                Surface(
                    shape = shapes.hero,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.vittify),
                        contentDescription = stringResource(R.string.vittify_logo_cd),
                        modifier = Modifier
                            .padding(spacing.standard)
                            .size(sizes.emptyIllustration)
                    )
                }
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.version_format, BuildConfig.VERSION_NAME, databaseVersion),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = "developer_row") {
            VittifyListItem(
                position = ListItemPosition.Single,
                isHighlighted = true,
                onClick = {
                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                        data = "mailto:thegodscode@gmail.com".toUri()
                        putExtra(Intent.EXTRA_SUBJECT, "Feedback for Vittify")
                    }
                    context.startActivity(Intent.createChooser(intent, "Send Email"))
                },
                leading = {
                    VittifyCategoryBadge(
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Code),
                        tone = VittifyBadgeTone.BLUE,
                        badgeShape = VittifyBadgeShape.Flower,
                        contentDescription = stringResource(R.string.lead_developer_cd)
                    )
                },
                headline = {
                    Text(
                        text = stringResource(R.string.developed_by),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                },
                supporting = {
                    Text(
                        text = "thegodscode@gmail.com",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailing = {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            )
        }

        item(key = "check_updates") {
            AboutNavigationItem(
                title = if (updateUiState.isChecking) "Checking for updates..." else "Check for updates",
                subtitle = if (BuildConfig.IS_BETA) "Beta track • v${BuildConfig.VERSION_NAME}" else "Stable track • v${BuildConfig.VERSION_NAME}",
                icon = if (BuildConfig.IS_BETA) Icons.Rounded.RocketLaunch else Icons.Rounded.SystemUpdate,
                tone = if (BuildConfig.IS_BETA) VittifyBadgeTone.PURPLE else VittifyBadgeTone.BLUE,
                shape = VittifyBadgeShape.Flower,
                position = ListItemPosition.Single,
                onClick = { updateViewModel.checkForUpdate(isManualCheck = true) }
            )
        }

        item(key = "github_repo") {
            AboutNavigationItem(
                title = stringResource(R.string.github),
                subtitle = "chappidiRushi/vittify",
                icon = Icons.Rounded.Code,
                tone = VittifyBadgeTone.GREEN,
                shape = VittifyBadgeShape.Scallop,
                isExternalLink = true,
                position = ListItemPosition.Single,
                onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Constants.Links.GITHUB_URL.toUri()))
                }
            )
        }

        item(key = "help_resources_group") {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.hairline)) {
                AboutNavigationItem(
                    title = stringResource(R.string.faq),
                    subtitle = stringResource(R.string.faq_desc),
                    icon = Icons.AutoMirrored.Rounded.HelpOutline,
                    tone = VittifyBadgeTone.ORANGE,
                    shape = VittifyBadgeShape.Pentagon,
                    position = ListItemPosition.Top,
                    onClick = onNavigateToFaq
                )
                AboutNavigationItem(
                    title = stringResource(R.string.guides),
                    subtitle = stringResource(R.string.guides_desc),
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    tone = VittifyBadgeTone.PURPLE,
                    shape = VittifyBadgeShape.TiltedOval,
                    position = ListItemPosition.Middle,
                    onClick = onNavigateToGuides
                )
                AboutNavigationItem(
                    title = stringResource(R.string.report_bug),
                    subtitle = stringResource(R.string.report_bug_desc),
                    icon = Icons.Rounded.BugReport,
                    tone = VittifyBadgeTone.RED,
                    shape = VittifyBadgeShape.Flower,
                    isExternalLink = true,
                    position = ListItemPosition.Bottom,
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Constants.Links.REPORT_BUG_URL.toUri()))
                    }
                )
            }
        }

        item(key = "legal_details_group") {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.hairline)) {
                AboutNavigationItem(
                    title = stringResource(R.string.privacy_policy),
                    subtitle = stringResource(R.string.privacy_policy_desc),
                    icon = Icons.Rounded.Security,
                    tone = VittifyBadgeTone.GREEN,
                    shape = VittifyBadgeShape.Clover,
                    position = ListItemPosition.Top,
                    onClick = onNavigateToPrivacyPolicy
                )
                AboutNavigationItem(
                    title = stringResource(R.string.terms_of_service),
                    subtitle = stringResource(R.string.terms_of_service_desc),
                    icon = Icons.Rounded.Description,
                    tone = VittifyBadgeTone.CYAN,
                    shape = VittifyBadgeShape.TiltedOval,
                    position = ListItemPosition.Middle,
                    onClick = onNavigateToTermsOfService
                )
                AboutNavigationItem(
                    title = stringResource(R.string.licenses),
                    subtitle = stringResource(R.string.licenses_desc),
                    icon = Icons.Rounded.Gavel,
                    tone = VittifyBadgeTone.ORANGE,
                    shape = VittifyBadgeShape.Scallop,
                    position = ListItemPosition.Middle,
                    onClick = onNavigateToLicenses
                )
                AboutNavigationItem(
                    title = stringResource(R.string.credits),
                    subtitle = stringResource(R.string.credits_desc),
                    icon = Icons.Rounded.Favorite,
                    tone = VittifyBadgeTone.RED,
                    shape = VittifyBadgeShape.Flower,
                    position = ListItemPosition.Bottom,
                    onClick = onNavigateToCredits
                )
            }
        }

        item(key = "built_with_love") {
            Text(
                text = stringResource(R.string.built_with_love),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.compact)
            )
        }
    }

    if (showTopBar) {
        AboutScaffold(
            title = stringResource(R.string.about),
            onNavigateBack = onNavigateBack,
            content = listContent
        )
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = spacing.compact,
                bottom = spacing.hero
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.compact),
            content = listContent
        )
    }
}

@Composable
private fun AboutNavigationItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tone: VittifyBadgeTone,
    shape: VittifyBadgeShape,
    position: ListItemPosition,
    onClick: () -> Unit,
    isExternalLink: Boolean = false
) {
    VittifyListItem(
        position = position,
        onClick = onClick,
        leading = {
            VittifyCategoryBadge(
                iconSpec = VittifyIconSpec.Vector(icon),
                tone = tone,
                badgeShape = shape
            )
        },
        headline = {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
        },
        supporting = {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailing = {
            Icon(
                imageVector = if (isExternalLink) Icons.AutoMirrored.Rounded.OpenInNew else Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}
