package com.reddy.vittify.presentation.ui.features.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickAddTutorialDialog(
    onDismiss: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val scrollState = rememberScrollState()

    val examples = remember {
        listOf(
            "paid 500 for milk from ac1 yesterday" to listOf("Expense", "500", "Groceries / Milk", "Account: ac1", "Date: Yesterday"),
            "spent 250 on coffee at Starbucks" to listOf("Expense", "250", "Coffee", "Starbucks"),
            "received 50000 salary to sbi last monday" to listOf("Income", "50,000", "Salary", "Account: SBI", "Date: Last Monday"),
            "transferred 1000 to John via hdfc" to listOf("Transfer", "1,000", "John", "Account: HDFC"),
            "invested 5000 in sip tuesday" to listOf("Investment", "5,000", "SIP", "Date: Tuesday"),
            "150 lunch" to listOf("Expense", "150", "Food & Drinks")
        )
    }

    VittifyDialog(
        title = stringResource(R.string.quick_add_guide_title),
        tone = VittifyDialogTone.Info,
        icon = Icons.Rounded.Lightbulb,
        dismissLabel = stringResource(R.string.quick_add_disclaimer_got_it),
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = sizes.chartHeight * 2)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            VittifyPlatter(
                shape = shapes.badge,
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = VittifyTheme.alpha.scrim),
                border = null,
                contentPadding = PaddingValues(horizontal = spacing.compact, vertical = spacing.tight)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(sizes.iconSm)
                    )
                    Text(
                        text = stringResource(R.string.quick_add_guide_english_badge),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
                Text(
                    text = stringResource(R.string.quick_add_guide_sentence_structure_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.quick_add_guide_sentence_structure_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                VittifyPlatter(
                    shape = shapes.small,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = null,
                    contentPadding = PaddingValues(spacing.compact)
                ) {
                    Text(
                        text = stringResource(R.string.quick_add_guide_structure_pattern),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            VittifyHorizontalDivider()

            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                Text(
                    text = stringResource(R.string.quick_add_guide_examples_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                examples.forEach { (sentence, tags) ->
                    VittifyPlatter(
                        shape = shapes.badge,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = null,
                        contentPadding = PaddingValues(spacing.compact)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FormatQuote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(sizes.iconXxs)
                                )
                                Text(
                                    text = sentence,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(spacing.micro),
                                verticalArrangement = Arrangement.spacedBy(spacing.micro)
                            ) {
                                tags.forEach { tag ->
                                    VittifyChip(
                                        label = tag,
                                        variant = VittifyChipVariant.StatusTag
                                    )
                                }
                            }
                        }
                    }
                }
            }

            VittifyHorizontalDivider()

            GuideSectionCard(
                icon = Icons.Rounded.SwapHoriz,
                title = stringResource(R.string.quick_add_guide_types_title),
                content = listOf(
                    stringResource(R.string.quick_add_guide_types_expense),
                    stringResource(R.string.quick_add_guide_types_income),
                    stringResource(R.string.quick_add_guide_types_transfer),
                    stringResource(R.string.quick_add_guide_types_investment),
                    stringResource(R.string.quick_add_guide_types_credit)
                ).joinToString("\n• ", prefix = "• ")
            )

            GuideSectionCard(
                icon = Icons.Rounded.AccountBalance,
                title = stringResource(R.string.quick_add_guide_accounts_title),
                content = stringResource(R.string.quick_add_guide_accounts_desc)
            )

            GuideSectionCard(
                icon = Icons.Rounded.Category,
                title = stringResource(R.string.quick_add_guide_categories_title),
                content = stringResource(R.string.quick_add_guide_categories_desc)
            )

            GuideSectionCard(
                icon = Icons.Rounded.CalendarToday,
                title = stringResource(R.string.quick_add_guide_dates_title),
                content = stringResource(R.string.quick_add_guide_dates_desc)
            )
        }
    }
}

@Composable
private fun GuideSectionCard(
    icon: ImageVector,
    title: String,
    content: String,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    VittifyPlatter(
        modifier = modifier,
        shape = shapes.badge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        border = null,
        contentPadding = PaddingValues(spacing.compact)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Vector(icon),
                    tone = VittifyBadgeTone.BLUE,
                    badgeShape = VittifyBadgeShape.Circle,
                    badgeSize = sizes.iconLg,
                    iconSize = sizes.iconXxs
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = content,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
