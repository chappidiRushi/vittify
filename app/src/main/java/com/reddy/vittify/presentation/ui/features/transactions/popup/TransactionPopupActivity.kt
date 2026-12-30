package com.reddy.vittify.presentation.ui.features.transactions.popup

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.MainActivity
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.common.icons.IconProvider
import com.reddy.vittify.presentation.ui.components.CategorySelectionSheet
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyCheckbox
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.feedback.VittifySkeletonBox
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.financial.resolveAccountIconSpec
import com.reddy.vittify.presentation.ui.components.financial.resolveCategoryIconSpec
import com.reddy.vittify.presentation.ui.components.financial.toVittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.inputs.VittifyPickerField
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.theme.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme as TokenTheme
import com.reddy.vittify.receiver.SmsBroadcastReceiver
import com.reddy.vittify.utils.CurrencyFormatter
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import java.time.format.DateTimeFormatter
import java.util.Locale

private val POPUP_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM, hh:mm a", Locale.getDefault())

private val EDITABLE_TRANSACTION_TYPES = listOf(
    TransactionType.EXPENSE,
    TransactionType.INCOME,
    TransactionType.TRANSFER,
    TransactionType.CREDIT,
    TransactionType.INVESTMENT
)

/**
 * Transparent overlay activity shown when a transaction message arrives while
 * the Transaction Popup preference is enabled.
 */
@AndroidEntryPoint
class TransactionPopupActivity : ComponentActivity() {

    private val viewModel: TransactionPopupViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setFinishOnTouchOutside(true)

        val incomingId = intent.getLongExtra(TransactionPopupViewModel.EXTRA_TRANSACTION_ID, -1L)
        if (incomingId != -1L) {
            viewModel.enqueueTransaction(incomingId)
        }

        setContent {
            VittifyTheme {
                TransactionPopupScreen(
                    viewModel = viewModel,
                    onDismiss = { finish() },
                    onOpenInApp = { transactionId ->
                        val appIntent = Intent(this, MainActivity::class.java).apply {
                            action = SmsBroadcastReceiver.ACTION_EDIT_TRANSACTION
                            putExtra(SmsBroadcastReceiver.EXTRA_TRANSACTION_ID, transactionId)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        startActivity(appIntent)
                        finish()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val newId = intent.getLongExtra(TransactionPopupViewModel.EXTRA_TRANSACTION_ID, -1L)
        if (newId != -1L) {
            viewModel.enqueueTransaction(newId)
        }
    }
}

private enum class PopupSubSheet {
    Category,
    Account,
    TargetAccount,
    Type
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionPopupScreen(
    viewModel: TransactionPopupViewModel,
    onDismiss: () -> Unit,
    onOpenInApp: (Long) -> Unit
) {
    val context = LocalContext.current
    val spacing = TokenTheme.spacing
    val sizes = TokenTheme.sizes
    val shapes = TokenTheme.shapes
    val motion = TokenTheme.motion
    val haptic = rememberAppHapticFeedback()
    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.82f).dp

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val subcategoriesMap by viewModel.subcategoriesMap.collectAsStateWithLifecycle()
    val recentSubcategories by viewModel.recentSubcategories.collectAsStateWithLifecycle()
    val availableAccounts by viewModel.availableAccounts.collectAsStateWithLifecycle()
    val selectedAccount by viewModel.selectedAccount.collectAsStateWithLifecycle()
    val targetAccount by viewModel.targetAccount.collectAsStateWithLifecycle()
    val allTags by viewModel.allTags.collectAsStateWithLifecycle()
    val peopleOptions = remember(allTags) { allTags.filter { it.type == com.reddy.vittify.data.database.entity.TagType.PERSON } }
    val eventTagOptions = remember(allTags) { allTags.filter { it.type == com.reddy.vittify.data.database.entity.TagType.TAG } }

    var activeSubSheet by remember { mutableStateOf<PopupSubSheet?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showPeopleSheet by remember { mutableStateOf(false) }
    var showTagsSheet by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.shouldClose) {
        if (uiState.shouldClose) {
            onDismiss()
        }
    }

    LaunchedEffect(uiState.openInAppTransactionId) {
        uiState.openInAppTransactionId?.let { txId ->
            onOpenInApp(txId)
        }
    }

    val subtitleText = remember(uiState.originalTransaction, uiState.queuePosition, uiState.queueTotal) {
        val dateText = uiState.originalTransaction?.dateTime?.format(POPUP_TIME_FORMATTER)
        val queueText = if (uiState.queueTotal > 1) {
            context.getString(R.string.transaction_popup_queue_format, uiState.queuePosition, uiState.queueTotal)
        } else {
            null
        }
        listOfNotNull(dateText, queueText).joinToString(" • ").ifBlank { null }
    }

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.transaction_popup_title),
        subtitle = subtitleText,
        footerContent = if (!uiState.isLoading && uiState.originalTransaction != null) {
            {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.compact),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VittifyButton(
                        text = stringResource(R.string.transaction_popup_show_in_app),
                        onClick = { viewModel.saveAndShowInApp() },
                        variant = VittifyButtonVariant.Tonal,
                        size = VittifyButtonSize.Large,
                        state = if (uiState.isSaving || uiState.isDeleting) {
                            VittifyButtonState.Disabled
                        } else {
                            VittifyButtonState.Default
                        },
                        leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                        modifier = Modifier.weight(1f)
                    )

                    val saveLabel = if (uiState.hasMoreQueued) {
                        stringResource(R.string.transaction_popup_save_and_next)
                    } else {
                        stringResource(R.string.save)
                    }
                    VittifyButton(
                        text = saveLabel,
                        onClick = {
                            haptic.success()
                            viewModel.saveAndAdvance()
                        },
                        variant = VittifyButtonVariant.Primary,
                        size = VittifyButtonSize.Large,
                        state = when {
                            uiState.isSaving -> VittifyButtonState.Loading
                            uiState.isDeleting -> VittifyButtonState.Disabled
                            else -> VittifyButtonState.Default
                        },
                        modifier = Modifier.weight(1.1f)
                    )
                }
            }
        } else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.standard),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            if (uiState.isLoading || uiState.originalTransaction == null) {
                TransactionPopupSkeleton()
            } else {
                val original = uiState.originalTransaction!!

                TransactionPopupHeroCard(
                    transaction = original,
                    uiState = uiState,
                    categories = categories,
                    onTypeClick = { activeSubSheet = PopupSubSheet.Type },
                    onDiscardClick = { showDiscardDialog = true }
                )

                if (!uiState.errorMessage.isNullOrBlank()) {
                    VittifyInlineBanner(
                        message = uiState.errorMessage!!,
                        tone = VittifyBannerTone.Error
                    )
                }

                VittifyTextField(
                    value = uiState.merchant,
                    onValueChange = viewModel::updateMerchant,
                    label = stringResource(R.string.merchant_label),
                    placeholder = stringResource(R.string.merchant_placeholder),
                    leadingIcon = Icons.Rounded.Storefront,
                    isRequired = true,
                    errorText = uiState.merchantError,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    )
                )

                if (uiState.transactionType != TransactionType.TRANSFER) {
                    val matchedCategory = remember(categories, uiState.category) {
                        categories.find { it.name.equals(uiState.category, ignoreCase = true) }
                    }
                    val categoryDisplayValue = remember(uiState.category, uiState.subcategory) {
                        if (!uiState.subcategory.isNullOrBlank()) {
                            "${uiState.category} • ${uiState.subcategory}"
                        } else {
                            uiState.category
                        }
                    }
                    val categoryIconSpec = remember(matchedCategory, uiState.category, uiState.subcategory, uiState.merchant, context) {
                        if (matchedCategory != null) {
                            resolveCategoryIconSpec(
                                context = context,
                                iconName = matchedCategory.iconName,
                                iconResId = matchedCategory.iconResId,
                                fallbackVector = Icons.Rounded.Category
                            )
                        } else {
                            IconProvider.getIconForTransaction(
                                context = context,
                                merchantName = uiState.merchant,
                                category = uiState.category,
                                subcategory = uiState.subcategory
                            ).toVittifyIconSpec()
                        }
                    }

                    VittifyPickerField(
                        label = stringResource(R.string.category),
                        value = categoryDisplayValue,
                        placeholder = stringResource(R.string.category),
                        leadingContent = {
                            VittifyCategoryBadge(
                                iconSpec = categoryIconSpec,
                                badgeSize = sizes.iconXl,
                                iconSize = sizes.iconMd
                            )
                        },
                        onClick = { activeSubSheet = PopupSubSheet.Category }
                    )

                    AnimatedVisibility(
                        visible = uiState.categoryChanged && uiState.merchant.isNotBlank(),
                        enter = if (motion.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                        exit = if (motion.reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.input)
                                .clickable {
                                    viewModel.toggleRememberCategory(!uiState.rememberCategoryForMerchant)
                                }
                                .padding(vertical = spacing.micro),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                        ) {
                            VittifyCheckbox(
                                checked = uiState.rememberCategoryForMerchant,
                                onCheckedChange = viewModel::toggleRememberCategory
                            )
                            Text(
                                text = stringResource(
                                    R.string.transaction_popup_remember_category,
                                    uiState.merchant.trim(),
                                    uiState.category
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                AccountPickerField(
                    label = if (uiState.transactionType == TransactionType.TRANSFER) {
                        stringResource(R.string.transaction_popup_from_account)
                    } else {
                        stringResource(R.string.account)
                    },
                    account = selectedAccount,
                    fallbackLast4 = original.fromAccount,
                    onClick = { activeSubSheet = PopupSubSheet.Account }
                )

                if (uiState.transactionType == TransactionType.TRANSFER) {
                    AccountPickerField(
                        label = stringResource(R.string.transaction_popup_to_account),
                        account = targetAccount,
                        fallbackLast4 = original.toAccount,
                        onClick = { activeSubSheet = PopupSubSheet.TargetAccount }
                    )
                }

                VittifyTextField(
                    value = uiState.description,
                    onValueChange = viewModel::updateDescription,
                    label = stringResource(R.string.description),
                    placeholder = stringResource(R.string.notes_placeholder),
                    leadingIcon = Icons.AutoMirrored.Rounded.Notes,
                    singleLine = false,
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done
                    )
                )

                com.reddy.vittify.presentation.ui.features.tags.TagFieldPickerRow(
                    type = com.reddy.vittify.data.database.entity.TagType.PERSON,
                    allTags = peopleOptions,
                    selectedIds = uiState.selectedPeopleIds,
                    compact = true,
                    onClick = { showPeopleSheet = true }
                )

                com.reddy.vittify.presentation.ui.features.tags.TagFieldPickerRow(
                    type = com.reddy.vittify.data.database.entity.TagType.TAG,
                    allTags = eventTagOptions,
                    selectedIds = uiState.selectedEventTagIds,
                    compact = true,
                    onClick = { showTagsSheet = true }
                )

                if (uiState.selectedPeopleIds.isNotEmpty()) {
                    com.reddy.vittify.presentation.ui.features.tags.DebtTrackingModePicker(
                        selectedMode = uiState.debtTrackingMode,
                        onModeChange = viewModel::updateDebtTrackingMode
                    )
                }

                val smsBody = original.smsBody?.takeIf { it.isNotBlank() }
                if (smsBody != null) {
                    RawSmsPreviewSection(
                        smsBody = smsBody,
                        smsSender = original.smsSender,
                        expanded = uiState.showRawSms,
                        onToggle = viewModel::toggleRawSms
                    )
                }

                Spacer(modifier = Modifier.height(spacing.tight))
            }
        }
    }

    PopupSubSheets(
        activeSubSheet = activeSubSheet,
        uiState = uiState,
        categories = categories,
        subcategoriesMap = subcategoriesMap,
        recentSubcategories = recentSubcategories,
        availableAccounts = availableAccounts,
        selectedAccount = selectedAccount,
        targetAccount = targetAccount,
        onDismiss = { activeSubSheet = null },
        onSelectCategory = { cat, sub ->
            viewModel.updateCategory(cat.name, sub?.name)
            activeSubSheet = null
        },
        onSelectAccount = { acc ->
            viewModel.updateAccount(acc)
            activeSubSheet = null
        },
        onSelectTargetAccount = { acc ->
            viewModel.updateTargetAccount(acc)
            activeSubSheet = null
        },
        onSelectType = { type ->
            viewModel.updateTransactionType(type)
            activeSubSheet = null
        }
    )

    if (showPeopleSheet) {
        com.reddy.vittify.presentation.ui.features.tags.TagMultiSelectBottomSheet(
            type = com.reddy.vittify.data.database.entity.TagType.PERSON,
            options = peopleOptions,
            selectedIds = uiState.selectedPeopleIds,
            onApply = viewModel::updatePeople,
            onQuickCreate = { name, cb ->
                viewModel.quickCreateTag(name, com.reddy.vittify.data.database.entity.TagType.PERSON, cb)
            },
            onDismiss = { showPeopleSheet = false }
        )
    }

    if (showTagsSheet) {
        com.reddy.vittify.presentation.ui.features.tags.TagMultiSelectBottomSheet(
            type = com.reddy.vittify.data.database.entity.TagType.TAG,
            options = eventTagOptions,
            selectedIds = uiState.selectedEventTagIds,
            onApply = viewModel::updateEventTags,
            onQuickCreate = { name, cb ->
                viewModel.quickCreateTag(name, com.reddy.vittify.data.database.entity.TagType.TAG, cb)
            },
            onDismiss = { showTagsSheet = false }
        )
    }

    if (showDiscardDialog) {
        VittifyDialog(
            title = stringResource(R.string.transaction_popup_discard_title),
            message = stringResource(R.string.transaction_popup_discard_desc),
            tone = VittifyDialogTone.Destructive,
            icon = Icons.Rounded.DeleteOutline,
            confirmLabel = stringResource(R.string.transaction_popup_discard_confirm),
            dismissLabel = stringResource(R.string.cancel),
            isConfirmLoading = uiState.isDeleting,
            onConfirm = {
                showDiscardDialog = false
                viewModel.discardCurrentAndAdvance()
            },
            onDismiss = { showDiscardDialog = false }
        )
    }
}

@Composable
private fun TransactionPopupHeroCard(
    transaction: TransactionEntity,
    uiState: TransactionPopupUiState,
    categories: List<CategoryEntity>,
    onTypeClick: () -> Unit,
    onDiscardClick: () -> Unit
) {
    val context = LocalContext.current
    val spacing = TokenTheme.spacing
    val sizes = TokenTheme.sizes
    val shapes = TokenTheme.shapes

    val matchedCategory = remember(categories, uiState.category) {
        categories.find { it.name.equals(uiState.category, ignoreCase = true) }
    }
    val heroIconSpec = remember(matchedCategory, uiState.category, uiState.subcategory, uiState.merchant, uiState.transactionType, context) {
        if (uiState.transactionType == TransactionType.TRANSFER) {
            com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec.Vector(Icons.Rounded.SwapHoriz)
        } else if (matchedCategory != null) {
            resolveCategoryIconSpec(
                context = context,
                iconName = matchedCategory.iconName,
                iconResId = matchedCategory.iconResId,
                fallbackVector = Icons.Rounded.Category
            )
        } else {
            IconProvider.getIconForTransaction(
                context = context,
                merchantName = uiState.merchant,
                category = uiState.category,
                subcategory = uiState.subcategory
            ).toVittifyIconSpec()
        }
    }

    val tone = remember(uiState.transactionType) {
        FinancialTone.fromTransactionType(uiState.transactionType)
    }

    VittifyPlatter(
        shape = shapes.large,
        containerColor = TokenTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
        contentPadding = PaddingValues(spacing.standard)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            VittifyCategoryBadge(
                iconSpec = heroIconSpec,
                badgeSize = sizes.categoryBadge,
                iconSize = sizes.iconLg,
                tone = if (uiState.transactionType == TransactionType.TRANSFER) {
                    VittifyBadgeTone.PURPLE
                } else {
                    VittifyBadgeTone.NEUTRAL
                }
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.micro)
            ) {
                VittifyMoneyText(
                    money = MoneyFormatter.format(
                        amount = transaction.amount,
                        currencyCode = transaction.currency,
                        tone = tone,
                        showDirection = true
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )

                VittifyChip(
                    label = stringResource(uiState.transactionType.labelRes),
                    variant = VittifyChipVariant.StatusTag,
                    accentColor = TokenTheme.colors.colorForTone(tone, MaterialTheme.colorScheme.primary),
                    trailingIcon = Icons.Rounded.ExpandMore,
                    compact = true,
                    onClick = onTypeClick
                )
            }

            VittifyIconButton(
                icon = Icons.Rounded.DeleteOutline,
                contentDescription = stringResource(R.string.delete),
                variant = VittifyIconButtonVariant.Tonal,
                tintOverride = MaterialTheme.colorScheme.error,
                onClick = onDiscardClick
            )
        }
    }
}

@Composable
private fun AccountPickerField(
    label: String,
    account: AccountBalanceEntity?,
    fallbackLast4: String?,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val sizes = TokenTheme.sizes

    val displayValue = remember(account, fallbackLast4) {
        when {
            account != null -> "${account.bankName} ••${account.accountLast4}"
            !fallbackLast4.isNullOrBlank() -> "••$fallbackLast4"
            else -> null
        }
    }

    val iconSpec = remember(account, context) {
        account?.let {
            resolveAccountIconSpec(
                context = context,
                bankName = it.bankName,
                accountName = it.accountName,
                iconResId = it.iconResId,
                iconName = it.iconName,
                isCreditCard = it.isCreditCard
            )
        }
    }

    VittifyPickerField(
        label = label,
        value = displayValue,
        placeholder = stringResource(R.string.select_account),
        leadingIcon = if (iconSpec == null) Icons.Rounded.AccountBalance else null,
        leadingContent = iconSpec?.let { spec ->
            {
                VittifyCategoryBadge(
                    iconSpec = spec,
                    badgeSize = sizes.iconXl,
                    iconSize = sizes.iconMd
                )
            }
        },
        onClick = onClick
    )
}

@Composable
private fun RawSmsPreviewSection(
    smsBody: String,
    smsSender: String?,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val spacing = TokenTheme.spacing
    val sizes = TokenTheme.sizes
    val shapes = TokenTheme.shapes
    val motion = TokenTheme.motion

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.tight)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shapes.input)
                .clickable(onClick = onToggle)
                .padding(horizontal = spacing.tight, vertical = spacing.tight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            Icon(
                imageVector = Icons.Rounded.Sms,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(sizes.iconSm)
            )
            Text(
                text = if (expanded) {
                    stringResource(R.string.transaction_popup_hide_sms)
                } else {
                    stringResource(R.string.transaction_popup_view_sms)
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(sizes.iconMd)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = if (motion.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
            exit = if (motion.reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
        ) {
            VittifyPlatter(
                shape = shapes.input,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                contentPadding = PaddingValues(spacing.compact)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
                    if (!smsSender.isNullOrBlank()) {
                        Text(
                            text = smsSender,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = smsBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PopupSubSheets(
    activeSubSheet: PopupSubSheet?,
    uiState: TransactionPopupUiState,
    categories: List<CategoryEntity>,
    subcategoriesMap: Map<Long, List<SubcategoryEntity>>,
    recentSubcategories: List<Pair<CategoryEntity, SubcategoryEntity>>,
    availableAccounts: List<AccountBalanceEntity>,
    selectedAccount: AccountBalanceEntity?,
    targetAccount: AccountBalanceEntity?,
    onDismiss: () -> Unit,
    onSelectCategory: (CategoryEntity, SubcategoryEntity?) -> Unit,
    onSelectAccount: (AccountBalanceEntity) -> Unit,
    onSelectTargetAccount: (AccountBalanceEntity) -> Unit,
    onSelectType: (TransactionType) -> Unit
) {
    val context = LocalContext.current
    val spacing = TokenTheme.spacing

    when (activeSubSheet) {
        PopupSubSheet.Category -> {
            VittifyModalBottomSheet(
                onDismissRequest = onDismiss,
                title = stringResource(R.string.category)
            ) {
                CategorySelectionSheet(
                    categories = categories,
                    subcategoriesMap = subcategoriesMap,
                    recentSubcategories = recentSubcategories,
                    onSelectionComplete = onSelectCategory,
                    onDismiss = onDismiss
                )
            }
        }

        PopupSubSheet.Account -> {
            val options = remember(availableAccounts, context) {
                availableAccounts.map { account ->
                    VittifySelectionOption(
                        key = account.id,
                        title = account.bankName,
                        subtitle = "••${account.accountLast4}",
                        trailingText = CurrencyFormatter.formatCurrency(account.balance, account.currency),
                        iconSpec = resolveAccountIconSpec(
                            context,
                            account.bankName,
                            account.accountName,
                            account.iconResId,
                            account.iconName,
                            account.isCreditCard
                        )
                    )
                }.toImmutableList()
            }
            VittifySelectionBottomSheet(
                title = stringResource(R.string.select_account),
                options = options,
                selectedKeys = selectedAccount?.let { persistentSetOf(it.id) } ?: persistentSetOf(),
                searchable = options.size > 6,
                onSingleSelect = { id ->
                    availableAccounts.find { it.id == id }?.let(onSelectAccount)
                },
                onDismiss = onDismiss
            )
        }

        PopupSubSheet.TargetAccount -> {
            val options = remember(availableAccounts, context) {
                availableAccounts.map { account ->
                    VittifySelectionOption(
                        key = account.id,
                        title = account.bankName,
                        subtitle = "••${account.accountLast4}",
                        trailingText = CurrencyFormatter.formatCurrency(account.balance, account.currency),
                        iconSpec = resolveAccountIconSpec(
                            context,
                            account.bankName,
                            account.accountName,
                            account.iconResId,
                            account.iconName,
                            account.isCreditCard
                        )
                    )
                }.toImmutableList()
            }
            VittifySelectionBottomSheet(
                title = stringResource(R.string.select_target_account),
                options = options,
                selectedKeys = targetAccount?.let { persistentSetOf(it.id) } ?: persistentSetOf(),
                searchable = options.size > 6,
                onSingleSelect = { id ->
                    availableAccounts.find { it.id == id }?.let(onSelectTargetAccount)
                },
                onDismiss = onDismiss
            )
        }

        PopupSubSheet.Type -> {
            VittifyModalBottomSheet(
                onDismissRequest = onDismiss,
                title = stringResource(R.string.transaction_popup_select_type)
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.standard, vertical = spacing.compact),
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                    verticalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    EDITABLE_TRANSACTION_TYPES.forEach { type ->
                        val tone = FinancialTone.fromTransactionType(type)
                        VittifyChip(
                            label = stringResource(type.labelRes),
                            selected = uiState.transactionType == type,
                            accentColor = TokenTheme.colors.colorForTone(
                                tone,
                                MaterialTheme.colorScheme.primary
                            ),
                            onClick = { onSelectType(type) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(spacing.standard))
            }
        }

        null -> Unit
    }
}

@Composable
private fun TransactionPopupSkeleton() {
    val spacing = TokenTheme.spacing
    val sizes = TokenTheme.sizes
    val shapes = TokenTheme.shapes

    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
        VittifySkeletonBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(sizes.topBarCollapsedHeight + spacing.compact),
            shape = shapes.large
        )
        repeat(4) {
            VittifySkeletonBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(sizes.inputHeight),
                shape = shapes.input
            )
        }
        Spacer(modifier = Modifier.height(spacing.standard))
    }
}
