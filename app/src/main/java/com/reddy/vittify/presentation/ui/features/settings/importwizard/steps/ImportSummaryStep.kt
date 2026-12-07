package com.reddy.vittify.presentation.ui.features.settings.importwizard.steps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.data.backup.importwizard.ImportSource
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Composable
fun ImportSummaryStep(
    source: ImportSource?,
    accountsCount: Int,
    categoriesCount: Int,
    newCategoriesCount: Int,
    subscriptionsCount: Int,
    transactionsCount: Int,
    onStartImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(spacing.standard),
        verticalArrangement = Arrangement.spacedBy(spacing.standard)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
            Text(
                text = "Import Summary Preview",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Review the selected records ready to be imported into Vittify.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            SummaryKpiPlatter(
                title = "Bank Accounts",
                value = accountsCount.toString(),
                subtitle = "Active balances",
                icon = Icons.Rounded.AccountBalance,
                tone = VittifyBadgeTone.BLUE,
                modifier = Modifier.weight(1f)
            )
            SummaryKpiPlatter(
                title = "Categories",
                value = categoriesCount.toString(),
                subtitle = if (newCategoriesCount > 0) "$newCategoriesCount new" else "All mapped",
                icon = Icons.Rounded.Category,
                tone = VittifyBadgeTone.PURPLE,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            SummaryKpiPlatter(
                title = "Subscriptions",
                value = subscriptionsCount.toString(),
                subtitle = "Recurring mandates",
                icon = Icons.Rounded.Subscriptions,
                tone = VittifyBadgeTone.ORANGE,
                modifier = Modifier.weight(1f)
            )
            SummaryKpiPlatter(
                title = "Transactions",
                value = transactionsCount.toString(),
                subtitle = "Ledger entries",
                icon = Icons.Rounded.ReceiptLong,
                tone = VittifyBadgeTone.GREEN,
                modifier = Modifier.weight(1f)
            )
        }

        VittifyInlineBanner(
            message = "Confirming will wipe current local records and write the selected entries from ${source?.title ?: "backup"}.",
            tone = VittifyBannerTone.Error,
            modifier = Modifier.fillMaxWidth()
        )

        VittifyButton(
            text = "Import $transactionsCount Transactions",
            variant = VittifyButtonVariant.Primary,
            size = VittifyButtonSize.Large,
            leadingIcon = Icons.Rounded.CheckCircle,
            onClick = onStartImport,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SummaryKpiPlatter(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    tone: VittifyBadgeTone,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    VittifyPlatter(
        modifier = modifier,
        shape = shapes.large,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Vector(icon),
                    tone = tone,
                    badgeShape = VittifyBadgeShape.Squircle,
                    badgeSize = sizes.categoryBadge
                )
            }

            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
