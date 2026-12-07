package com.reddy.vittify.presentation.ui.features.settings.customization

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.components.ListItemPosition
import com.reddy.vittify.presentation.ui.components.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.features.globalsearch.GlobalSearchViewModel
import com.reddy.vittify.presentation.ui.icons.Box2
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.ReceiptItem
import com.reddy.vittify.presentation.ui.icons.Setting2
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchSettingsBottomSheet(
    viewModel: GlobalSearchViewModel,
    onDismiss: () -> Unit
) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = shapes.bottomSheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = spacing.standard)
                .padding(bottom = spacing.hero),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = spacing.micro)
            ) {
                Text(
                    text = stringResource(R.string.global_search_settings),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(spacing.micro))
                Text(
                    text = stringResource(R.string.global_search_settings_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
            ) {
                VittifyPreferenceSwitch(
                    title = stringResource(R.string.search_accounts),
                    subtitle = stringResource(R.string.search_accounts_desc),
                    checked = preferences.includeAccounts,
                    onCheckedChange = viewModel::toggleAccounts,
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.AccountBalance),
                    badgeTone = VittifyBadgeTone.RED,
                    position = ListItemPosition.Top
                )

                VittifyPreferenceSwitch(
                    title = stringResource(R.string.search_settings),
                    subtitle = stringResource(R.string.search_settings_desc),
                    checked = preferences.includeSettings,
                    onCheckedChange = viewModel::toggleSettings,
                    iconSpec = VittifyIconSpec.Vector(Iconax.Setting2),
                    badgeTone = VittifyBadgeTone.BLUE,
                    position = ListItemPosition.Middle
                )

                VittifyPreferenceSwitch(
                    title = stringResource(R.string.global_search_transactions),
                    subtitle = stringResource(R.string.search_transactions_desc),
                    checked = preferences.includeTransactions,
                    onCheckedChange = viewModel::toggleTransactions,
                    iconSpec = VittifyIconSpec.Vector(Iconax.ReceiptItem),
                    badgeTone = VittifyBadgeTone.GREEN,
                    position = ListItemPosition.Middle
                )

                VittifyPreferenceSwitch(
                    title = stringResource(R.string.search_pages),
                    subtitle = stringResource(R.string.search_pages_desc),
                    checked = preferences.includePages,
                    onCheckedChange = viewModel::togglePages,
                    iconSpec = VittifyIconSpec.Vector(Iconax.Box2),
                    badgeTone = VittifyBadgeTone.PURPLE,
                    position = ListItemPosition.Bottom
                )
            }

            VittifyListItem(
                position = ListItemPosition.Single,
                leading = {
                    VittifyCategoryBadge(
                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Tune),
                        tone = VittifyBadgeTone.ORANGE,
                        badgeShape = VittifyBadgeShape.Squircle,
                        badgeSize = sizes.avatarSm,
                        iconSize = sizes.iconMd
                    )
                },
                headline = {
                    Text(
                        text = stringResource(R.string.results_per_type),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                },
                supporting = {
                    Text(
                        text = stringResource(R.string.results_per_type_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                    ) {
                        VittifyIconButton(
                            icon = Icons.Rounded.Remove,
                            contentDescription = "Decrease",
                            variant = VittifyIconButtonVariant.Tonal,
                            enabled = preferences.resultsPerType > 1,
                            onClick = {
                                if (preferences.resultsPerType > 1) {
                                    viewModel.updateResultsPerType(preferences.resultsPerType - 1)
                                }
                            }
                        )
                        VittifyChip(
                            label = preferences.resultsPerType.toString(),
                            variant = VittifyChipVariant.StatusTag,
                            accentColor = MaterialTheme.colorScheme.primary
                        )
                        VittifyIconButton(
                            icon = Icons.Rounded.Add,
                            contentDescription = "Increase",
                            variant = VittifyIconButtonVariant.Tonal,
                            enabled = preferences.resultsPerType < 10,
                            onClick = {
                                if (preferences.resultsPerType < 10) {
                                    viewModel.updateResultsPerType(preferences.resultsPerType + 1)
                                }
                            }
                        )
                    }
                }
            )
        }
    }
}
