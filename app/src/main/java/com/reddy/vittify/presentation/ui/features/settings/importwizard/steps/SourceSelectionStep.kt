package com.reddy.vittify.presentation.ui.features.settings.importwizard.steps

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.data.backup.importwizard.ImportSource
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Composable
fun SourceSelectionStep(
    onSelectSource: (ImportSource) -> Unit,
    onDownloadExcelTemplate: () -> Unit,
    onDownloadCsvTemplate: () -> Unit,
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
                text = "Select Import Source",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Choose the format of your existing financial records to restore or import into Vittify.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SourcePlatter(
            title = "Vittify Backup",
            description = "Restore full ledger, accounts, categories, and settings from a Vittify .json or .zip archive.",
            badgeText = ".JSON / .ZIP",
            icon = Icons.Rounded.FolderZip,
            tone = VittifyBadgeTone.BLUE,
            isBeta = false,
            onClick = { onSelectSource(ImportSource.VITTIFY) }
        )

        SourcePlatter(
            title = "Excel Spreadsheet",
            description = "Import multi-sheet Excel file (.xlsx) with bank accounts, categories, transactions, and subscriptions.",
            badgeText = ".XLSX",
            icon = Icons.Rounded.TableChart,
            tone = VittifyBadgeTone.GREEN,
            isBeta = true,
            onClick = { onSelectSource(ImportSource.EXCEL) },
            action = {
                VittifyButton(
                    text = "Download Sample Excel Template",
                    variant = VittifyButtonVariant.Tonal,
                    size = VittifyButtonSize.Medium,
                    leadingIcon = Icons.Rounded.Download,
                    onClick = onDownloadExcelTemplate,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )

        SourcePlatter(
            title = "Cashew Backup",
            description = "Import wallets, categories, and transactions directly from Cashew backup database.",
            badgeText = ".SQLITE",
            icon = Icons.Rounded.Storage,
            tone = VittifyBadgeTone.ORANGE,
            isBeta = true,
            onClick = { onSelectSource(ImportSource.CASHEW_SQLITE) }
        )

        SourcePlatter(
            title = "Custom CSV",
            description = "Import transactions and accounts from standard comma-separated values (.csv) format.",
            badgeText = ".CSV",
            icon = Icons.Rounded.Description,
            tone = VittifyBadgeTone.PURPLE,
            isBeta = true,
            onClick = { onSelectSource(ImportSource.CSV) },
            action = {
                VittifyButton(
                    text = "Download Sample CSV Template",
                    variant = VittifyButtonVariant.Tonal,
                    size = VittifyButtonSize.Medium,
                    leadingIcon = Icons.Rounded.Download,
                    onClick = onDownloadCsvTemplate,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }
}

@Composable
private fun SourcePlatter(
    title: String,
    description: String,
    badgeText: String,
    icon: ImageVector,
    tone: VittifyBadgeTone,
    isBeta: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    VittifyPlatter(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.large),
        shape = shapes.large,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shapes.medium)
                    .clickable(onClick = onClick)
                    .padding(vertical = spacing.micro),
                horizontalArrangement = Arrangement.spacedBy(spacing.standard),
                verticalAlignment = Alignment.Top
            ) {
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Vector(icon),
                    tone = tone,
                    badgeShape = VittifyBadgeShape.Squircle,
                    badgeSize = sizes.iconLg
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.micro)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        VittifyChip(
                            label = badgeText,
                            selected = false,
                            variant = VittifyChipVariant.StatusTag,
                            compact = true
                        )
                        if (isBeta) {
                            VittifyChip(
                                label = "BETA",
                                selected = true,
                                variant = VittifyChipVariant.StatusTag,
                                compact = true
                            )
                        }
                    }

                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            action?.invoke()
        }
    }
}
