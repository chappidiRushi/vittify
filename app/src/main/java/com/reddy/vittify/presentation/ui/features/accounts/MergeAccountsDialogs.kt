package com.reddy.vittify.presentation.ui.features.accounts

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.resolveAccountIconSpec
import com.reddy.vittify.presentation.ui.components.overlays.VittifyConfirmDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.utils.CurrencyFormatter
import com.reddy.vittify.utils.sumOfBigDecimal
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

enum class BalanceMergeOption {
    SUM,
    MANUAL,
    NONE
}

@Composable
fun MergeAccountSelectionDialog(
    currentAccount: AccountBalanceEntity,
    allAccounts: List<AccountBalanceEntity>,
    onDismiss: () -> Unit,
    onNext: (List<AccountBalanceEntity>) -> Unit
) {
    val context = LocalContext.current
    val availableAccounts = remember(allAccounts, currentAccount) {
        allAccounts.filter {
            it.accountLast4 != currentAccount.accountLast4 || it.bankName != currentAccount.bankName
        }
    }
    val options = remember(availableAccounts, context) {
        availableAccounts.map { account ->
            VittifySelectionOption(
                key = account,
                title = "${account.bankName} ••${account.accountLast4}",
                subtitle = if (account.isCreditCard) context.getString(R.string.credit_card) else null,
                trailingText = MoneyFormatter.format(account.balance, account.currency).formattedFull,
                iconSpec = resolveAccountIconSpec(
                    context = context,
                    bankName = account.bankName,
                    iconResId = account.iconResId,
                    iconName = account.iconName,
                    isCreditCard = account.isCreditCard
                ),
                badgeTone = if (account.isCreditCard) VittifyBadgeTone.ORANGE else VittifyBadgeTone.BLUE
            )
        }.toImmutableList()
    }

    VittifySelectionBottomSheet(
        title = stringResource(R.string.merge_accounts_title),
        subtitle = stringResource(
            R.string.merge_accounts_desc,
            currentAccount.bankName,
            currentAccount.accountLast4
        ),
        options = options,
        selectedKeys = persistentSetOf(),
        multiSelect = true,
        applyButtonLabel = stringResource(R.string.next),
        onMultiSelectApply = { selected ->
            if (selected.isNotEmpty()) {
                onNext(selected.toList())
            }
        },
        onDismiss = onDismiss
    )
}

@Composable
fun MergeBalanceOptionDialog(
    selectedAccounts: List<AccountBalanceEntity>,
    currentAccount: AccountBalanceEntity,
    convertedTotalBalance: java.math.BigDecimal? = null,
    onDismiss: () -> Unit,
    onOptionSelected: (BalanceMergeOption) -> Unit
) {
    val totalBalance = remember(currentAccount, selectedAccounts, convertedTotalBalance) {
        convertedTotalBalance ?: (currentAccount.balance + selectedAccounts.sumOfBigDecimal { it.balance })
    }
    val sumDesc = stringResource(
        R.string.merge_option_sum_desc,
        CurrencyFormatter.formatCurrency(totalBalance, currentAccount.currency)
    )
    val manualDesc = stringResource(R.string.merge_option_manual_desc)
    val noneDesc = stringResource(
        R.string.merge_option_none_desc,
        CurrencyFormatter.formatCurrency(currentAccount.balance, currentAccount.currency)
    )

    val sumTitle = stringResource(R.string.merge_option_sum)
    val manualTitle = stringResource(R.string.merge_option_manual)
    val noneTitle = stringResource(R.string.merge_option_none)

    val options = remember(sumTitle, sumDesc, manualTitle, manualDesc, noneTitle, noneDesc) {
        listOf(
            VittifySelectionOption(
                key = BalanceMergeOption.SUM,
                title = sumTitle,
                subtitle = sumDesc,
                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Calculate),
                badgeTone = VittifyBadgeTone.GREEN
            ),
            VittifySelectionOption(
                key = BalanceMergeOption.MANUAL,
                title = manualTitle,
                subtitle = manualDesc,
                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Edit),
                badgeTone = VittifyBadgeTone.BLUE
            ),
            VittifySelectionOption(
                key = BalanceMergeOption.NONE,
                title = noneTitle,
                subtitle = noneDesc,
                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Close),
                badgeTone = VittifyBadgeTone.NEUTRAL
            )
        ).toImmutableList()
    }

    VittifySelectionBottomSheet(
        title = stringResource(R.string.update_balance_title),
        options = options,
        selectedKeys = persistentSetOf(),
        searchable = false,
        onSingleSelect = onOptionSelected,
        onDismiss = onDismiss
    )
}

@Composable
fun MergeConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    VittifyConfirmDialog(
        title = stringResource(R.string.merge_confirm_title),
        message = stringResource(R.string.merge_confirm_message),
        confirmLabel = stringResource(R.string.merge),
        dismissLabel = stringResource(R.string.cancel),
        icon = Icons.Rounded.WarningAmber,
        tone = VittifyDialogTone.Destructive,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}
