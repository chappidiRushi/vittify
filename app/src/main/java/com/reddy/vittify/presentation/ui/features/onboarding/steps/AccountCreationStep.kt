package com.reddy.vittify.presentation.ui.features.onboarding.steps

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CreditScore
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.graphics.toColorInt
import com.reddy.vittify.R
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.components.CurrencyBottomSheet
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.financial.AccountCardUiModel
import com.reddy.vittify.presentation.ui.components.financial.VittifyAccountCard
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.resolveAccountIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.inputs.VittifyPickerField
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.features.accounts.AccountType
import com.reddy.vittify.presentation.ui.icons.Edit2
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import kotlinx.coroutines.launch
import java.math.BigDecimal

/**
 * Step 4: Primary Account Creation using generic VittifyAccountCard, VittifyTextField, and VittifyChip.
 */
@Composable
fun AccountCreationStep(
    accountType: AccountType,
    accountName: String,
    balance: String,
    currency: String,
    last4: String,
    creditLimit: String,
    selectedColorHex: String,
    selectedIconResId: Int,
    errorMessage: String?,
    onTypeChange: (AccountType) -> Unit,
    onNameChange: (String) -> Unit,
    onBalanceChange: (String) -> Unit,
    onCurrencyChange: (String) -> Unit,
    onLast4Change: (String) -> Unit,
    onCreditLimitChange: (String) -> Unit,
    onColorChange: (String) -> Unit,
    onSaveAndContinue: () -> Unit,
    onSkip: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    var showCurrencySheet by remember { mutableStateOf(false) }
    val last4BringIntoViewRequester = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()

    val presetColors = remember {
        listOf(
            "#33B5E5",
            "#00C853",
            "#7C4DFF",
            "#FF5252",
            "#00B4D8",
            "#FFA000",
            "#E91E63",
            "#263238"
        )
    }

    val typeLabel = when (accountType) {
        AccountType.SAVINGS -> stringResource(R.string.type_savings)
        AccountType.CURRENT -> stringResource(R.string.type_current)
        AccountType.CREDIT -> stringResource(R.string.type_credit)
        AccountType.WALLET -> stringResource(R.string.type_wallet)
    }

    val parsedBalance = remember(balance) {
        balance.toBigDecimalOrNull() ?: BigDecimal.ZERO
    }
    val parsedLimit = remember(creditLimit) {
        creditLimit.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
    }
    val resolvedName = accountName.ifBlank { typeLabel }
    val resolvedIcon = remember(resolvedName, accountType, selectedIconResId) {
        if (selectedIconResId != 0 && selectedIconResId != R.drawable.type_finance_dollar_banknote) {
            VittifyIconSpec.Drawable(resId = selectedIconResId, preserveOriginalTint = true)
        } else {
            resolveAccountIconSpec(
                context = context,
                bankName = resolvedName,
                accountName = resolvedName,
                iconResId = selectedIconResId,
                iconName = null,
                isCreditCard = accountType == AccountType.CREDIT
            )
        }
    }
    val cardTone = if (accountType == AccountType.CREDIT) VittifyBadgeTone.RED else VittifyBadgeTone.BLUE
    val previewModel = remember(
        resolvedName,
        last4,
        typeLabel,
        parsedBalance,
        currency,
        resolvedIcon,
        cardTone,
        accountType,
        parsedLimit
    ) {
        val balanceMoney = MoneyFormatter.format(
            amount = parsedBalance,
            currencyCode = currency,
            tone = if (accountType == AccountType.CREDIT) FinancialTone.CREDIT else FinancialTone.NEUTRAL
        )
        val limitMoney = parsedLimit?.let {
            MoneyFormatter.format(amount = it, currencyCode = currency, tone = FinancialTone.NEUTRAL)
        }
        val util = if (accountType == AccountType.CREDIT && parsedLimit != null && parsedLimit > BigDecimal.ZERO) {
            (parsedBalance.toFloat() / parsedLimit.toFloat()).coerceIn(0f, 1f)
        } else null
        AccountCardUiModel(
            id = "onboarding_preview",
            bankName = resolvedName,
            accountMask = if (accountType != AccountType.WALLET && last4.isNotBlank()) "•••• $last4" else "",
            accountTypeLabel = typeLabel,
            balance = balanceMoney,
            iconSpec = resolvedIcon,
            badgeTone = cardTone,
            creditLimit = limitMoney,
            utilizationProgress = util
        )
    }

    val isFormValid = accountName.isNotBlank() && balance.isNotBlank() &&
        (accountType == AccountType.WALLET || last4.length == 4)

    OnboardingStepLayout(
        title = stringResource(R.string.create_account_title),
        subtitle = stringResource(R.string.create_account_subtitle),
        modifier = modifier,
        footer = {
            VittifyButton(
                text = stringResource(R.string.save_and_continue_action),
                onClick = onSaveAndContinue,
                variant = VittifyButtonVariant.Primary,
                size = VittifyButtonSize.Large,
                state = if (isFormValid) VittifyButtonState.Default else VittifyButtonState.Disabled,
                modifier = Modifier.fillMaxWidth()
            )
            VittifyButton(
                text = stringResource(R.string.skip),
                onClick = onSkip,
                variant = VittifyButtonVariant.Text,
                size = VittifyButtonSize.Medium,
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        VittifyAccountCard(
            model = previewModel,
            isCompactCarouselTile = false
        )

        AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
            errorMessage?.let { error ->
                VittifyInlineBanner(
                    message = error,
                    tone = VittifyBannerTone.Error,
                    icon = Icons.Rounded.ErrorOutline
                )
            }
        }

        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                Text(
                    text = stringResource(R.string.account_type_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(AccountType.entries, key = { it.name }) { type ->
                        val label = when (type) {
                            AccountType.SAVINGS -> stringResource(R.string.type_savings)
                            AccountType.CURRENT -> stringResource(R.string.type_current)
                            AccountType.CREDIT -> stringResource(R.string.type_credit)
                            AccountType.WALLET -> stringResource(R.string.type_wallet)
                        }
                        VittifyChip(
                            label = label,
                            variant = VittifyChipVariant.Filter,
                            selected = accountType == type,
                            compact = true,
                            onClick = { onTypeChange(type) }
                        )
                    }
                }
            }
        }

        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                VittifyTextField(
                    value = accountName,
                    onValueChange = onNameChange,
                    label = stringResource(R.string.account_name_field_label),
                    placeholder = stringResource(R.string.account_name_field_placeholder),
                    leadingIcon = Iconax.Edit2,
                    isRequired = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                )

                VittifyTextField(
                    value = balance,
                    onValueChange = onBalanceChange,
                    label = stringResource(R.string.initial_balance_field_label),
                    placeholder = "0.00",
                    prefix = CurrencyFormatter.getCurrencySymbol(currency),
                    isRequired = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )

                VittifyPickerField(
                    label = stringResource(R.string.currency),
                    value = currency,
                    placeholder = currency,
                    leadingIcon = Icons.Rounded.CurrencyExchange,
                    isRequired = true,
                    onClick = { showCurrencySheet = true }
                )

                if (accountType != AccountType.WALLET) {
                    VittifyTextField(
                        value = last4,
                        onValueChange = { input ->
                            if (input.length <= 4 && input.all { it.isDigit() }) {
                                onLast4Change(input)
                            }
                        },
                        label = stringResource(R.string.last_4_field_label),
                        placeholder = stringResource(R.string.last_4_field_placeholder),
                        leadingIcon = Icons.Rounded.Pin,
                        isRequired = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .bringIntoViewRequester(last4BringIntoViewRequester)
                            .onFocusEvent { focusState ->
                                if (focusState.isFocused) {
                                    coroutineScope.launch {
                                        last4BringIntoViewRequester.bringIntoView()
                                    }
                                }
                            }
                    )
                }

                if (accountType == AccountType.CREDIT) {
                    VittifyTextField(
                        value = creditLimit,
                        onValueChange = onCreditLimitChange,
                        label = stringResource(R.string.credit_limit_field_label),
                        placeholder = "0.00",
                        leadingIcon = Icons.Rounded.CreditScore,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
            }
        }

        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                Text(
                    text = stringResource(R.string.account_color_palette),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(presetColors, key = { it }) { hex ->
                        val isSelected = selectedColorHex.equals(hex, ignoreCase = true)
                        val color = remember(hex) { Color(hex.toColorInt()) }
                        val checkTint = if (color.luminance() > 0.5f) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.inverseOnSurface
                        }

                        Box(
                            modifier = Modifier
                                .size(sizes.avatarSm)
                                .clip(shapes.pill)
                                .background(color)
                                .clickable { onColorChange(hex) }
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            width = sizes.borderSelected,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            shape = shapes.pill
                                        )
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = checkTint,
                                    modifier = Modifier.size(sizes.iconMd)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCurrencySheet) {
        CurrencyBottomSheet(
            selectedCurrency = currency,
            onCurrencySelected = {
                onCurrencyChange(it)
                showCurrencySheet = false
            },
            onDismiss = { showCurrencySheet = false }
        )
    }
}
