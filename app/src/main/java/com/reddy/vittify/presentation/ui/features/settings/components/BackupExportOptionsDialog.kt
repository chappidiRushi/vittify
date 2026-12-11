package com.reddy.vittify.presentation.ui.features.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.reddy.vittify.R
import com.reddy.vittify.data.backup.BackupConfiguration
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyCheckbox
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Composable
fun BackupExportOptionsDialog(
    onDismiss: () -> Unit,
    onConfirm: (BackupConfiguration) -> Unit
) {
    val spacing = VittifyTheme.spacing

    var includeTransactional by remember { mutableStateOf(true) }
    var includeProfile by remember { mutableStateOf(true) }
    var includeBudgets by remember { mutableStateOf(true) }
    var includePreferences by remember { mutableStateOf(true) }

    val hasAnySelection = includeTransactional || includeProfile || includeBudgets || includePreferences

    VittifyDialog(
        title = stringResource(R.string.export_data),
        message = stringResource(R.string.select_data_to_backup),
        tone = VittifyDialogTone.Info,
        icon = Icons.Rounded.Backup,
        confirmLabel = stringResource(R.string.export),
        dismissLabel = stringResource(R.string.cancel),
        confirmEnabled = hasAnySelection,
        onDismiss = onDismiss,
        onConfirm = {
            onConfirm(
                BackupConfiguration(
                    includeTransactionalData = includeTransactional,
                    includeProfileData = includeProfile,
                    includeBudgets = includeBudgets,
                    includeAppPreferences = includePreferences
                )
            )
        },
        bodyContent = {
            val options = listOf(
                Triple(stringResource(R.string.transactional_data), includeTransactional) { next: Boolean ->
                    includeTransactional = next
                },
                Triple(stringResource(R.string.profile_data), includeProfile) { next: Boolean ->
                    includeProfile = next
                },
                Triple(stringResource(R.string.budgets), includeBudgets) { next: Boolean ->
                    includeBudgets = next
                },
                Triple(stringResource(R.string.app_preferences), includePreferences) { next: Boolean ->
                    includePreferences = next
                }
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)
            ) {
                options.forEachIndexed { index, (label, checked, onToggle) ->
                    VittifyListItem(
                        position = ListItemPosition.from(index, options.size),
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        onClick = { onToggle(!checked) },
                        leading = {
                            VittifyCheckbox(
                                checked = checked,
                                onCheckedChange = null
                            )
                        },
                        headline = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    )
                }
            }
        }
    )
}
