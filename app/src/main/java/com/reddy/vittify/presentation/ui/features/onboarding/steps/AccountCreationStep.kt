package com.reddy.vittify.presentation.ui.features.onboarding.steps

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CreditScore
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.graphics.toColorInt
import com.reddy.vittify.R
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.components.CurrencyBottomSheet
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.financial.AccountCardUiModel
import com.reddy.vittify.presentation.ui.components.financial.VittifyAccountCard
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.resolveAccountIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyExpressiveHeadline
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTextEffect
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.features.accounts.AccountType
import com.reddy.vittify.presentation.ui.icons.Edit2
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyClickable
import com.reddy.vittify.utils.CurrencyFormatter
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import java.math.BigDecimal

private val ACCOUNT_COLOR_PRESETS = listOf(
    "#33B5E5",
    "#00C853",
    "#7C4DFF",
    "#FF5252",
    "#00B4D8",
    "#FFA000",
    "#E91E63",
    "#263238"
)

/**
 * Step 4: Primary Account Creation with live card preview, sliding type switcher, and unified form platter.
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
    val motion = VittifyTheme.motion

    var showCurrencySheet by remember { mutableStateOf(false) }
    val last4BringIntoViewRequester = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()

    val typeSavings = stringResource(R.string.type_savings)
    val typeCurrent = stringResource(R.string.type_current)
    val typeCredit = stringResource(R.string.type_credit)
    val typeWallet = stringResource(R.string.type_wallet)

    val typeOptions = remember(typeSavings, typeCurrent, typeCredit, typeWallet) {
        persistentListOf(
            VittifySwitcherOption(AccountType.SAVINGS, typeSavings),
            VittifySwitcherOption(AccountType.CURRENT, typeCurrent),
            VittifySwitcherOption(AccountType.CREDIT, typeCredit),
            VittifySwitcherOption(AccountType.WALLET, typeWallet)
        )
    }

    val typeLabel = when (accountType) {
        AccountType.SAVINGS -> typeSavings
        AccountType.CURRENT -> typeCurrent
        AccountType.CREDIT -> typeCredit
        AccountType.WALLET -> typeWallet
    }

    val parsedBalance = remember(balance) {
        balance.toBigDecimalOrNull() ?: BigDecimal.ZERO
    }
    val parsedLimit = remember(creditLimit) {
        creditLimit.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
    }
    val parsedAccentColor = remember(selectedColorHex) {
        try {
            Color(selectedColorHex.toColorInt())
        } catch (_: Exception) {
            null
        }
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
        parsedLimit,
        parsedAccentColor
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
            utilizationProgress = util,
            isPrimary = true,
            isCreditCard = accountType == AccountType.CREDIT,
            isWallet = accountType == AccountType.WALLET,
            accentColor = parsedAccentColor
        )
    }

    val headlineText = stringResource(R.string.account_creation_headline)
    val headlineAccent = stringResource(R.string.account_creation_headline_accent)

    OnboardingStepLayout(
        title = headlineText,
        subtitle = stringResource(R.string.create_account_subtitle),
        modifier = modifier,
        titleContent = {
            VittifyExpressiveHeadline(
                text = headlineText,
                accentText = headlineAccent,
                effect = VittifyTextEffect.WordRise,
                replayKey = "account_headline"
            )
        },
        footer = {
            VittifyButton(
                text = stringResource(R.string.save_and_continue_action),
                onClick = onSaveAndContinue,
                variant = VittifyButtonVariant.Primary,
                size = VittifyButtonSize.Large,
                trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                modifier = Modifier.fillMaxWidth()
            )
            VittifyButton(
                text = stringResource(R.string.skip_for_now),
                onClick = onSkip,
                variant = VittifyButtonVariant.Text,
                size = VittifyButtonSize.Compact,
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        VittifyAccountCard(
            model = previewModel,
            isCompactCarouselTile = false
        )

        AnimatedVisibility(
            visible = !errorMessage.isNullOrBlank(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            errorMessage?.let { error ->
                VittifyInlineBanner(
                    message = error,
                    tone = VittifyBannerTone.Error,
                    icon = Icons.Rounded.ErrorOutline
                )
            }
        }

        VittifySegmentedSwitcher(
            options = typeOptions,
            selected = accountType,
            onSelect = onTypeChange,
            modifier = Modifier.fillMaxWidth()
        )

        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                VittifyTextField(
                    value = accountName,
                    onValueChange = onNameChange,
                    label = stringResource(R.string.account_name_field_label),
                    placeholder = stringResource(R.string.account_name_field_placeholder),
                    leadingIcon = Iconax.Edit2,
                    isRequired = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    )
                )

                VittifyTextField(
                    value = balance,
                    onValueChange = onBalanceChange,
                    label = stringResource(R.string.initial_balance_field_label),
                    placeholder = "0.00",
                    prefix = CurrencyFormatter.getCurrencySymbol(currency),
                    isRequired = true,
                    trailingContent = {
                        VittifyChip(
                            label = "${CurrencyFormatter.getCurrencySymbol(currency)} $currency",
                            variant = VittifyChipVariant.Action,
                            trailingIcon = Icons.Rounded.ArrowDropDown,
                            compact = true,
                            onClick = { showCurrencySheet = true },
                            modifier = Modifier.padding(end = spacing.tight)
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = if (accountType == AccountType.WALLET) ImeAction.Done else ImeAction.Next
                    )
                )

                AnimatedVisibility(
                    visible = accountType != AccountType.WALLET,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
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
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = if (accountType == AccountType.CREDIT) ImeAction.Next else ImeAction.Done
                        ),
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

                AnimatedVisibility(
                    visible = accountType == AccountType.CREDIT,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    VittifyTextField(
                        value = creditLimit,
                        onValueChange = onCreditLimitChange,
                        label = stringResource(R.string.credit_limit_field_label),
                        placeholder = "0.00",
                        leadingIcon = Icons.Rounded.CreditScore,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        )
                    )
                }

                HorizontalDivider(color = VittifyTheme.dividerColor())

                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    Text(
                        text = stringResource(R.string.account_color_palette),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(ACCOUNT_COLOR_PRESETS, key = { it }) { hex ->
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
                                    .vittifyClickable(
                                        pressedScale = motion.iconPressScale,
                                        hapticSelection = true,
                                        role = Role.RadioButton,
                                        onClick = { onColorChange(hex) }
                                    )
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
