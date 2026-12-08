package com.reddy.vittify.presentation.ui.features.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyConfirmDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import java.math.BigDecimal
import java.time.format.DateTimeFormatter

private val HISTORY_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a")

@Composable
fun HistorySheet(
    bankName: String,
    accountLast4: String,
    balanceHistory: List<AccountBalanceEntity>,
    onDeleteBalance: (String) -> Unit,
    onUpdateBalance: (String, BigDecimal) -> Unit
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val maxListHeight = (LocalConfiguration.current.screenHeightDp * 0.55f).dp
    val accountPrimaryCurrency = remember(balanceHistory, bankName) {
        balanceHistory.firstOrNull()?.currency ?: CurrencyFormatter.getBankBaseCurrency(bankName)
    }

    var editingId by remember { mutableStateOf<String?>(null) }
    var editingValue by remember { mutableStateOf("") }
    var deleteCandidateId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.standard, vertical = spacing.tight),
        verticalArrangement = Arrangement.spacedBy(spacing.compact)
    ) {
        Column {
            Text(
                text = stringResource(R.string.balance_history_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "$bankName ••$accountLast4",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        VittifyInlineBanner(
            message = stringResource(R.string.records_count_latest_balance_note, balanceHistory.size),
            tone = VittifyBannerTone.Info
        )

        if (balanceHistory.isEmpty()) {
            VittifyStateView(
                mode = VittifyStateMode.Empty,
                title = stringResource(R.string.no_balance_history_available),
                message = stringResource(R.string.transactions_appear_here),
                icon = Icons.Rounded.History
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxListHeight),
                verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap),
                contentPadding = PaddingValues(bottom = spacing.hero)
            ) {
                itemsIndexed(balanceHistory, key = { _, item -> item.id }) { index, record ->
                    val isLatest = index == 0
                    val isOnlyRecord = balanceHistory.size == 1
                    val position = ListItemPosition.from(index, balanceHistory.size)

                    VittifyPlatter(
                        shape = VittifyTheme.shapes.forListPosition(position),
                        containerColor = VittifyTheme.platterColor(
                            if (isLatest) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(spacing.micro),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        modifier = Modifier.padding(end = spacing.micro),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = record.timestamp.format(HISTORY_DATE_FORMATTER),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (editingId != record.id && !isOnlyRecord) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.micro)) {
                                        VittifyIconButton(
                                            icon = Icons.Rounded.Edit,
                                            contentDescription = stringResource(R.string.edit),
                                            onClick = {
                                                editingId = record.id
                                                editingValue = record.balance.toPlainString()
                                            },
                                            variant = VittifyIconButtonVariant.Standard,
                                            compactWidth = true
                                        )
                                        VittifyIconButton(
                                            icon = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.delete),
                                            tintOverride = MaterialTheme.colorScheme.error,
                                            onClick = { deleteCandidateId = record.id },
                                            variant = VittifyIconButtonVariant.Standard,
                                            compactWidth = true
                                        )
                                    }
                                }
                            }

                            if (editingId == record.id) {
                                VittifyTextField(
                                    value = editingValue,
                                    onValueChange = { value ->
                                        if (value.isEmpty() || value.matches(Regex("^\\d*\\.?\\d*$"))) {
                                            editingValue = value
                                        }
                                    },
                                    label = stringResource(R.string.new_balance_label),
                                    prefix = CurrencyFormatter.getCurrencySymbol(accountPrimaryCurrency) + " ",
                                    isRequired = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                                ) {
                                    VittifyButton(
                                        text = stringResource(R.string.cancel),
                                        onClick = {
                                            editingId = null
                                            editingValue = ""
                                        },
                                        variant = VittifyButtonVariant.Tonal,
                                        size = VittifyButtonSize.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    VittifyButton(
                                        text = stringResource(R.string.save),
                                        onClick = {
                                            editingValue.toBigDecimalOrNull()?.let { newBalance ->
                                                onUpdateBalance(record.id, newBalance)
                                                editingId = null
                                                editingValue = ""
                                            }
                                        },
                                        state = if (editingValue.toBigDecimalOrNull() != null) {
                                            VittifyButtonState.Default
                                        } else {
                                            VittifyButtonState.Disabled
                                        },
                                        leadingIcon = Icons.Rounded.Check,
                                        variant = VittifyButtonVariant.Primary,
                                        size = VittifyButtonSize.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    VittifyMoneyText(
                                        money = MoneyFormatter.format(
                                            amount = record.balance,
                                            currencyCode = accountPrimaryCurrency,
                                            tone = if (isLatest) FinancialTone.INCOME else FinancialTone.NEUTRAL
                                        ),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        showDirection = false
                                    )
                                    VittifyChip(
                                        label = stringResource(R.string.source_system),
                                        variant = VittifyChipVariant.StatusTag,
                                        compact = true
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteCandidateId?.let { balanceId ->
        VittifyConfirmDialog(
            title = stringResource(R.string.delete_balance_record_title),
            message = stringResource(R.string.delete_balance_record_confirm),
            confirmLabel = stringResource(R.string.delete),
            dismissLabel = stringResource(R.string.cancel),
            tone = VittifyDialogTone.Destructive,
            onConfirm = {
                onDeleteBalance(balanceId)
                deleteCandidateId = null
            },
            onDismiss = { deleteCandidateId = null }
        )
    }
}
