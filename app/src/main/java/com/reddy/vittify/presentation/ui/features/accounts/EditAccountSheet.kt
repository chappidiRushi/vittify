package com.reddy.vittify.presentation.ui.features.accounts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.graphics.toColorInt
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.common.icons.BrandIcons
import com.reddy.vittify.presentation.common.mappers.mapAccountToCardModel
import com.reddy.vittify.presentation.ui.components.CurrencyBottomSheet
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.financial.VittifyAccountCard
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.resolveAccountIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.inputs.VittifyColorPicker
import com.reddy.vittify.presentation.ui.components.inputs.VittifyPickerField
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyConfirmDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifyIconPickerSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifyNumberPadSheet
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import com.reddy.vittify.utils.IconResolutionUtils
import kotlinx.collections.immutable.persistentListOf
import java.math.BigDecimal
import java.time.LocalDateTime

private enum class AccountEditorKind {
    BANK,
    CREDIT_CARD,
    WALLET
}

@Composable
fun EditAccountSheet(
    account: AccountBalanceEntity? = null,
    allAccounts: List<AccountBalanceEntity> = emptyList(),
    defaultCurrency: String = "INR",
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (
        bankName: String,
        balance: BigDecimal,
        accountLast4: String,
        iconResId: Int,
        iconName: String,
        colorHex: String,
        isCreditCard: Boolean,
        isWallet: Boolean,
        creditLimit: BigDecimal?,
        currency: String,
        customId: String?
    ) -> Unit
) {
    AccountEditorContent(
        account = account,
        defaultCurrency = defaultCurrency,
        onDelete = onDelete,
        onSave = onSave
    )
}

/**
 * Shared tokenized account add/edit form used by both [EditAccountSheet] and [AddAccountScreen].
 */
@Composable
fun AccountEditorContent(
    modifier: Modifier = Modifier,
    account: AccountBalanceEntity? = null,
    defaultCurrency: String = "INR",
    showHeaderTitle: Boolean = true,
    errorBanner: String? = null,
    infoBanner: String? = null,
    onDelete: (() -> Unit)? = null,
    onSave: (
        bankName: String,
        balance: BigDecimal,
        accountLast4: String,
        iconResId: Int,
        iconName: String,
        colorHex: String,
        isCreditCard: Boolean,
        isWallet: Boolean,
        creditLimit: BigDecimal?,
        currency: String,
        customId: String?
    ) -> Unit
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes

    var bankName by remember(account) { mutableStateOf(account?.bankName ?: "") }
    var balance by remember(account) { mutableStateOf(account?.balance ?: BigDecimal.ZERO) }
    var creditLimit by remember(account) { mutableStateOf(account?.creditLimit ?: BigDecimal.ZERO) }
    var isCreditCard by remember(account) { mutableStateOf(account?.isCreditCard ?: false) }
    var isWallet by remember(account) { mutableStateOf(account?.isWallet ?: false) }
    var accountLast4 by remember(account) { mutableStateOf(account?.accountLast4 ?: "") }
    var customId by remember(account) { mutableStateOf(account?.customId ?: "") }
    var selectedCurrency by remember(account, defaultCurrency) {
        mutableStateOf(account?.currency ?: defaultCurrency)
    }
    var iconResId by remember(account) {
        mutableStateOf(
            if (account?.iconResId != null && account.iconResId != 0) account.iconResId
            else R.drawable.type_finance_bank
        )
    }
    var iconName by remember(account) {
        mutableStateOf(account?.iconName ?: IconResolutionUtils.resIdToName(context, iconResId))
    }
    var colorHex by remember(account) { mutableStateOf(account?.color ?: "#33B5E5") }

    var showNumberPad by remember { mutableStateOf(false) }
    var editingCreditLimit by remember { mutableStateOf(false) }
    var showIconSelector by remember { mutableStateOf(false) }
    var showCurrencySheet by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }

    val selectedKind = when {
        isWallet -> AccountEditorKind.WALLET
        isCreditCard -> AccountEditorKind.CREDIT_CARD
        else -> AccountEditorKind.BANK
    }

    val previewEntity = remember(
        bankName,
        balance,
        creditLimit,
        isCreditCard,
        isWallet,
        accountLast4,
        selectedCurrency,
        iconResId,
        iconName,
        colorHex,
        context
    ) {
        AccountBalanceEntity(
            bankName = bankName.ifBlank { context.getString(R.string.preview_bank_name) },
            accountLast4 = accountLast4.ifBlank { "0000" },
            balance = balance,
            timestamp = LocalDateTime.now(),
            isCreditCard = isCreditCard,
            isWallet = isWallet,
            creditLimit = if (isCreditCard) creditLimit else null,
            currency = selectedCurrency,
            iconResId = iconResId,
            iconName = iconName,
            color = colorHex
        )
    }
    val previewCardModel = remember(previewEntity, context) {
        mapAccountToCardModel(context, previewEntity)
    }

    val currencySymbol = remember(selectedCurrency) {
        CurrencyFormatter.getCurrencySymbol(selectedCurrency)
    }

    if (showNumberPad) {
        VittifyNumberPadSheet(
            title = if (editingCreditLimit) {
                stringResource(R.string.enter_credit_limit)
            } else if (account == null) {
                stringResource(R.string.enter_amount)
            } else {
                stringResource(R.string.update_amount)
            },
            initialValue = if (editingCreditLimit) creditLimit.toPlainString() else balance.toPlainString(),
            currencyCode = selectedCurrency,
            currencySymbol = currencySymbol,
            tone = if (isCreditCard && !editingCreditLimit) FinancialTone.CREDIT else FinancialTone.NEUTRAL,
            onDone = { value ->
                val parsed = value.toBigDecimalOrNull() ?: BigDecimal.ZERO
                if (editingCreditLimit) creditLimit = parsed else balance = parsed
            },
            onDismissRequest = { showNumberPad = false }
        )
    }

    if (showIconSelector) {
        VittifyIconPickerSheet(
            selectedIconName = iconName,
            onIconSelected = { name ->
                iconName = name
                iconResId = IconResolutionUtils.nameToResId(context, name)
            },
            onDismissRequest = { showIconSelector = false }
        )
    }

    if (showCurrencySheet) {
        CurrencyBottomSheet(
            selectedCurrency = selectedCurrency,
            onCurrencySelected = { currency ->
                selectedCurrency = currency
                showCurrencySheet = false
            },
            onDismiss = { showCurrencySheet = false }
        )
    }

    if (showDeleteConfirmation) {
        VittifyConfirmDialog(
            title = stringResource(R.string.delete_account_desc),
            message = "Delete ${bankName.ifBlank { "this account" }} (${accountLast4.ifBlank { "account" }})?",
            confirmLabel = stringResource(R.string.delete),
            dismissLabel = stringResource(R.string.cancel),
            tone = VittifyDialogTone.Destructive,
            onConfirm = {
                showDeleteConfirmation = false
                onDelete?.invoke()
            },
            onDismiss = { showDeleteConfirmation = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.standard, vertical = spacing.standard),
        verticalArrangement = Arrangement.spacedBy(spacing.section)
    ) {
        if (showHeaderTitle) {
            Text(
                text = if (account == null) stringResource(R.string.add_account_title) else stringResource(R.string.edit_account_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (!infoBanner.isNullOrBlank()) {
            VittifyInlineBanner(
                message = infoBanner,
                tone = VittifyBannerTone.Info
            )
        }
        if (!errorBanner.isNullOrBlank()) {
            VittifyInlineBanner(
                message = errorBanner,
                tone = VittifyBannerTone.Error
            )
        }

        if (account == null) {
            VittifySegmentedSwitcher(
                options = persistentListOf(
                    VittifySwitcherOption(AccountEditorKind.BANK, stringResource(R.string.type_bank), Icons.Rounded.AccountBalance),
                    VittifySwitcherOption(AccountEditorKind.CREDIT_CARD, stringResource(R.string.type_card), Icons.Rounded.CreditCard),
                    VittifySwitcherOption(AccountEditorKind.WALLET, stringResource(R.string.type_wallet), Icons.Rounded.Wallet)
                ),
                selected = selectedKind,
                onSelect = { kind ->
                    when (kind) {
                        AccountEditorKind.BANK -> {
                            if (isWallet) {
                                bankName = ""
                                accountLast4 = ""
                                iconResId = R.drawable.type_finance_bank
                                iconName = IconResolutionUtils.resIdToName(context, iconResId)
                                colorHex = "#33B5E5"
                            }
                            isCreditCard = false
                            isWallet = false
                        }
                        AccountEditorKind.CREDIT_CARD -> {
                            if (isWallet) {
                                bankName = ""
                                accountLast4 = ""
                            }
                            isCreditCard = true
                            isWallet = false
                        }
                        AccountEditorKind.WALLET -> {
                            isWallet = true
                            isCreditCard = false
                            accountLast4 = "wallet"
                            bankName = "Cash"
                            iconName = "type_finance_dollar_banknote"
                            iconResId = R.drawable.type_finance_dollar_banknote
                            colorHex = "#8BC34A"
                        }
                    }
                }
            )
        }

        VittifyAccountCard(
            model = previewCardModel,
            isCompactCarouselTile = false
        )

        Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.compact),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val badgeBg = runCatching { Color(colorHex.toColorInt()) }
                    .getOrElse { MaterialTheme.colorScheme.primaryContainer }
                Box(
                    modifier = Modifier.clickable { showIconSelector = true },
                    contentAlignment = Alignment.Center
                ) {
                    VittifyCategoryBadge(
                        iconSpec = resolveAccountIconSpec(
                            context = context,
                            bankName = bankName,
                            iconResId = iconResId,
                            iconName = iconName,
                            isCreditCard = isCreditCard
                        ),
                        tone = VittifyBadgeTone.BLUE,
                        badgeShape = VittifyBadgeShape.Squircle,
                        badgeSize = sizes.fabSize,
                        iconSize = sizes.iconXl,
                        containerColorOverride = badgeBg,
                        contentColorOverride = if (badgeBg.luminance() > 0.5f) MaterialTheme.colorScheme.scrim else MaterialTheme.colorScheme.onPrimary
                    )
                }

                VittifyPickerField(
                    label = if (isCreditCard) stringResource(R.string.outstanding_label) else stringResource(R.string.balance_label),
                    value = MoneyFormatter.format(balance, selectedCurrency).formattedFull,
                    placeholder = stringResource(R.string.enter_amount),
                    leadingIcon = Icons.Rounded.Wallet,
                    isRequired = true,
                    onClick = {
                        editingCreditLimit = false
                        showNumberPad = true
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            if (isCreditCard) {
                VittifyPickerField(
                    label = stringResource(R.string.credit_limit_label),
                    value = CurrencyFormatter.formatCurrency(creditLimit, selectedCurrency),
                    placeholder = stringResource(R.string.credit_limit_label),
                    leadingIcon = Icons.Rounded.CreditCard,
                    onClick = {
                        editingCreditLimit = true
                        showNumberPad = true
                    }
                )
                if (creditLimit > BigDecimal.ZERO) {
                    val available = creditLimit - balance
                    val utilization = ((balance.toDouble() / creditLimit.toDouble()) * 100).toInt()
                    VittifyInlineBanner(
                        title = "${stringResource(R.string.label_available)}: ${CurrencyFormatter.formatCurrency(available, selectedCurrency)}",
                        message = stringResource(R.string.utilization_label, utilization),
                        tone = if (utilization > 70) VittifyBannerTone.Warning else VittifyBannerTone.Info
                    )
                }
            }

            VittifyTextField(
                value = bankName,
                onValueChange = { newName ->
                    bankName = newName
                    BrandIcons.getIconResource(newName)?.let { matchedIcon ->
                        iconResId = matchedIcon
                        iconName = IconResolutionUtils.resIdToName(context, matchedIcon)
                        BrandIcons.getBrandColor(newName)?.let { colorHex = it }
                    }
                },
                label = if (isWallet) stringResource(R.string.wallet_name_label) else stringResource(R.string.bank_name_label),
                placeholder = stringResource(R.string.preview_bank_name),
                leadingIcon = Icons.Rounded.Edit,
                isRequired = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
            )

            if (!isWallet) {
                VittifyTextField(
                    value = accountLast4,
                    onValueChange = { input ->
                        if (input.length <= 4 && input.all { it.isDigit() }) {
                            accountLast4 = input
                        }
                    },
                    label = stringResource(R.string.account_number_last_4_label),
                    placeholder = stringResource(R.string.placeholder_last_4_digits),
                    leadingIcon = Icons.Rounded.Pin,
                    isRequired = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }

            VittifyTextField(
                value = customId,
                onValueChange = { customId = it },
                label = stringResource(R.string.custom_account_id_label),
                placeholder = stringResource(R.string.custom_account_id_placeholder),
                leadingIcon = Icons.Rounded.Tag
            )

            VittifyPickerField(
                label = stringResource(R.string.currency_label),
                value = "$selectedCurrency ($currencySymbol)",
                placeholder = stringResource(R.string.select_currency),
                leadingIcon = Icons.Rounded.Language,
                isRequired = true,
                onClick = { showCurrencySheet = true }
            )
        }

        VittifyPlatter {
            val initialColorInt = remember(colorHex) {
                runCatching { colorHex.toColorInt() }.getOrElse { 0xFF33B5E5.toInt() }
            }
            VittifyColorPicker(
                initialColor = initialColorInt,
                onColorChanged = { colorInt ->
                    colorHex = String.format("#%06X", 0xFFFFFF and colorInt)
                }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            if (onDelete != null && account != null) {
                VittifyButton(
                    text = stringResource(R.string.delete),
                    onClick = { showDeleteConfirmation = true },
                    variant = VittifyButtonVariant.Destructive,
                    leadingIcon = Icons.Rounded.DeleteOutline
                )
            }

            VittifyButton(
                text = if (account == null) stringResource(R.string.add_account_title) else stringResource(R.string.save_changes),
                onClick = {
                    onSave(
                        bankName.trim(),
                        balance,
                        accountLast4.trim(),
                        iconResId,
                        iconName,
                        colorHex,
                        isCreditCard,
                        isWallet,
                        if (isCreditCard) creditLimit else null,
                        selectedCurrency,
                        customId.trim().ifBlank { null }
                    )
                },
                state = if (bankName.isNotBlank() && (isWallet || accountLast4.length == 4)) {
                    VittifyButtonState.Default
                } else {
                    VittifyButtonState.Disabled
                },
                variant = VittifyButtonVariant.Primary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(spacing.standard))
    }
}
