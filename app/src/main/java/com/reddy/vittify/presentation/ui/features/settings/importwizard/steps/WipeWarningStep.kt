package com.reddy.vittify.presentation.ui.features.settings.importwizard.steps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.reddy.vittify.data.backup.importwizard.ImportSource
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Composable
fun WipeWarningStep(
    source: ImportSource,
    onProceed: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(spacing.comfortable),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.comfortable, Alignment.CenterVertically)
    ) {
        VittifyCategoryBadge(
            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.WarningAmber),
            tone = VittifyBadgeTone.RED,
            badgeShape = VittifyBadgeShape.Flower,
            badgeSize = sizes.iconXl
        )

        Text(
            text = "Data Wipe Warning",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        VittifyInlineBanner(
            title = "Existing data will be replaced",
            message = "Importing records from ${source.title} will wipe all current transactions, bank accounts, categories, and subscriptions currently stored in Vittify.\n\nYou will be able to preview and choose exactly which entries to restore before anything is committed.",
            tone = VittifyBannerTone.Error,
            modifier = Modifier.fillMaxWidth()
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            VittifyButton(
                text = "Proceed & Choose File",
                variant = VittifyButtonVariant.Destructive,
                size = VittifyButtonSize.Large,
                leadingIcon = Icons.Rounded.FileOpen,
                onClick = onProceed,
                modifier = Modifier.fillMaxWidth()
            )
            VittifyButton(
                text = "Go Back",
                variant = VittifyButtonVariant.Tonal,
                size = VittifyButtonSize.Large,
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
