package com.reddy.vittify.presentation.ui.features.settings.sanitization

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditAccountQuickSheet(
    account: AccountBalanceEntity,
    onDismiss: () -> Unit,
    onSave: (AccountBalanceEntity) -> Unit
) {
    val spacing = VittifyTheme.spacing
    var bankName by remember { mutableStateOf(account.bankName) }
    var last4 by remember { mutableStateOf(account.accountLast4.filter { it.isDigit() }.take(4)) }
    val isValid = bankName.isNotBlank() && last4.length == 4

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        title = "Edit Account Format"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.standard, vertical = spacing.compact),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            VittifyTextField(
                value = bankName,
                onValueChange = { bankName = it },
                label = "Bank / Source Name",
                isRequired = true
            )

            VittifyTextField(
                value = last4,
                onValueChange = { input -> last4 = input.filter { it.isDigit() }.take(4) },
                label = "Account Last 4 Digits",
                placeholder = "e.g. 1234",
                isRequired = true,
                errorText = if (last4.isNotEmpty() && last4.length != 4) "Must be exactly 4 digits" else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )

            VittifyButton(
                text = "Save Changes",
                variant = VittifyButtonVariant.Primary,
                size = VittifyButtonSize.Large,
                state = if (isValid) VittifyButtonState.Default else VittifyButtonState.Disabled,
                onClick = {
                    onSave(account.copy(bankName = bankName.trim(), accountLast4 = last4.trim()))
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoDeleteConfigSheet(
    enabled: Boolean,
    currentDays: Int,
    onDismiss: () -> Unit,
    onSave: (Boolean, Int) -> Unit
) {
    val spacing = VittifyTheme.spacing
    var isEnabled by remember { mutableStateOf(enabled) }
    var days by remember { mutableIntStateOf(currentDays) }

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        title = "Auto-Delete Retention Policy",
        subtitle = "Automatically remove transactions in trash longer than the selected duration."
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.standard, vertical = spacing.compact),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            VittifyPreferenceSwitch(
                title = "Enable Auto-Delete",
                checked = isEnabled,
                onCheckedChange = { isEnabled = it },
                position = ListItemPosition.Single
            )

            if (isEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    Text(
                        text = "Retention Duration",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        listOf(30, 60, 90).forEach { d ->
                            VittifyChip(
                                label = "$d Days",
                                selected = days == d,
                                variant = VittifyChipVariant.Filter,
                                onClick = { days = d }
                            )
                        }
                    }
                }
            }

            VittifyButton(
                text = "Save Policy",
                variant = VittifyButtonVariant.Primary,
                size = VittifyButtonSize.Large,
                onClick = { onSave(isEnabled, days) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
