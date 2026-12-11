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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Composable
fun ImportSuccessStep(
    accountsCount: Int,
    categoriesCount: Int,
    subscriptionsCount: Int,
    transactionsCount: Int,
    onNavigateHome: () -> Unit,
    onNavigateAccounts: () -> Unit,
    onNavigateAudit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(spacing.section),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.section, Alignment.CenterVertically)
    ) {
        VittifyCategoryBadge(
            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.CheckCircle),
            tone = VittifyBadgeTone.GREEN,
            badgeShape = VittifyBadgeShape.Flower,
            badgeSize = sizes.iconXl
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            Text(
                text = "Data Restored Successfully",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Your financial ledger is updated and ready to explore.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        VittifyPlatter(
            modifier = Modifier.fillMaxWidth(),
            shape = shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                MetricRow(label = "Bank Accounts Added", count = accountsCount)
                VittifyHorizontalDivider()
                MetricRow(label = "Categories Configured", count = categoriesCount)
                if (subscriptionsCount > 0) {
                    VittifyHorizontalDivider()
                    MetricRow(label = "Subscriptions Added", count = subscriptionsCount)
                }
                VittifyHorizontalDivider()
                MetricRow(label = "Transactions Imported", count = transactionsCount)
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            VittifyButton(
                text = "Go to Dashboard",
                variant = VittifyButtonVariant.Primary,
                size = VittifyButtonSize.Large,
                leadingIcon = Icons.Rounded.Home,
                onClick = onNavigateHome,
                modifier = Modifier.fillMaxWidth()
            )
            VittifyButton(
                text = "View Bank Accounts",
                variant = VittifyButtonVariant.Tonal,
                size = VittifyButtonSize.Medium,
                onClick = onNavigateAccounts,
                modifier = Modifier.fillMaxWidth()
            )
            VittifyButton(
                text = "Go to Audit Page (Fix Issues)",
                variant = VittifyButtonVariant.Outlined,
                size = VittifyButtonSize.Medium,
                onClick = onNavigateAudit,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun MetricRow(label: String, count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
