package com.reddy.vittify.presentation.ui.features.add

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.effects.rememberOverscrollFlingBehavior
import com.reddy.vittify.presentation.ui.components.AttachmentSection
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.inputs.VittifyPickerField
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDatePickerDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyNumberPadSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.icons.DocumentText2
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.VideoPlay
import com.reddy.vittify.presentation.ui.icons.VideoTime
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import com.reddy.vittify.utils.capitalizeFirst
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val SUBSCRIPTION_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionTabContent(
    viewModel: AddViewModel,
    onSave: () -> Unit,
    isTransitioning: Boolean = false
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val motion = VittifyTheme.motion
    val focusManager = LocalFocusManager.current

    val uiState by viewModel.subscriptionUiState.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val subcategories by viewModel.subscriptionSubcategories.collectAsStateWithLifecycle()
    val allSubcategories by viewModel.allSubcategories.collectAsStateWithLifecycle(initialValue = emptyMap())
    val recentSubcategories by viewModel.recentSubcategories.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val subscriptionAttachments by viewModel.subscriptionAttachments.collectAsStateWithLifecycle()

    if (uiState.isInitializing) {
        AddFormSkeleton()
        return
    }

    val selectedCategoryObj = remember(uiState.category, categories) {
        categories.find { it.name == uiState.category }
    }
    val selectedSubcategoryObj = remember(uiState.subcategory, subcategories) {
        subcategories.find { it.name == uiState.subcategory }
    }

    val cycleMonthly = stringResource(R.string.cycle_monthly)
    val cycleQuarterly = stringResource(R.string.cycle_quarterly)
    val cycleSemiAnnual = stringResource(R.string.cycle_semi_annual)
    val cycleAnnual = stringResource(R.string.cycle_annual)
    val cycleWeekly = stringResource(R.string.cycle_weekly)
    val cycleCustom = stringResource(R.string.cycle_custom)
    val billingCycleOptions = remember(
        cycleMonthly,
        cycleQuarterly,
        cycleSemiAnnual,
        cycleAnnual,
        cycleWeekly,
        cycleCustom
    ) {
        listOf(
            cycleMonthly,
            cycleQuarterly,
            cycleSemiAnnual,
            cycleAnnual,
            cycleWeekly,
            cycleCustom
        ).map { cycle ->
            VittifySelectionOption(key = cycle, title = cycle)
        }.toImmutableList()
    }

    val unitOptions = remember {
        persistentListOf("day", "week", "month", "year")
            .map { unit -> VittifySelectionOption(key = unit, title = unit.capitalizeFirst()) }
            .toImmutableList()
    }

    var showNumberPad by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showBillingCycleSheet by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }
    var showCategorySheet by remember { mutableStateOf(false) }
    var showCustomUnitSheet by remember { mutableStateOf(false) }
    var showCustomCountPad by remember { mutableStateOf(false) }
    var showCustomEndDatePicker by remember { mutableStateOf(false) }
    var targetCategoryForSubcategory by remember { mutableStateOf<CategoryEntity?>(null) }

    val scrollState = rememberScrollState()
    val formattedNextDate = remember(uiState.nextPaymentDate) {
        uiState.nextPaymentDate.format(SUBSCRIPTION_DATE_FORMATTER)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(
                    state = scrollState,
                    flingBehavior = rememberOverscrollFlingBehavior { scrollState },
                    enabled = !isTransitioning
                )
                .padding(horizontal = spacing.standard, vertical = spacing.compact),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            uiState.error?.let { errorMsg ->
                VittifyInlineBanner(
                    message = errorMsg,
                    tone = VittifyBannerTone.Error
                )
            }

            VittifyInlineBanner(
                message = stringResource(R.string.subscription_info),
                tone = VittifyBannerTone.Info
            )

            AddHeroAmountCard(
                amount = uiState.amount,
                currencyCode = uiState.currency,
                tone = FinancialTone.EXPENSE,
                label = stringResource(R.string.enter_amount),
                isRequired = true,
                errorText = uiState.amountError,
                onClick = { showNumberPad = true }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.compact),
                verticalAlignment = Alignment.Top
            ) {
                VittifyPickerField(
                    label = stringResource(R.string.billing_cycle_label),
                    value = uiState.billingCycle,
                    placeholder = stringResource(R.string.billing_cycle_label),
                    leadingIcon = Iconax.VideoTime,
                    isRequired = true,
                    errorText = uiState.billingCycleError,
                    onClick = { showBillingCycleSheet = true },
                    modifier = Modifier.weight(1f)
                )

                VittifyPickerField(
                    label = stringResource(R.string.date),
                    value = formattedNextDate,
                    placeholder = formattedNextDate,
                    leadingIcon = Icons.Rounded.CalendarMonth,
                    isRequired = true,
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1f)
                )
            }

            AnimatedVisibility(
                visible = uiState.isCustomCycle,
                enter = if (motion.reducedMotion) fadeIn() else fadeIn() + expandVertically(),
                exit = if (motion.reducedMotion) fadeOut() else fadeOut() + shrinkVertically()
            ) {
                SubscriptionCustomCyclePlatter(
                    count = uiState.customCycleCount,
                    unit = uiState.customCycleUnit,
                    endDate = uiState.customCycleEndDate,
                    onCountClick = { showCustomCountPad = true },
                    onUnitClick = { showCustomUnitSheet = true },
                    onEndDateClick = { showCustomEndDatePicker = true },
                    onClearEndDate = { viewModel.updateSubscriptionCustomCycleEndDate(null) }
                )
            }

            AddAccountPickerField(
                label = stringResource(R.string.select_account),
                accounts = accounts,
                selectedAccount = uiState.selectedAccount,
                onAccountSelected = viewModel::updateSubscriptionAccount,
                onOpenSheet = { showAccountSheet = true }
            )

            AddCategoryAndSubcategoryFields(
                categoryName = uiState.category,
                subcategoryName = uiState.subcategory,
                selectedCategory = selectedCategoryObj,
                selectedSubcategory = selectedSubcategoryObj,
                isSplit = false,
                categoryError = uiState.categoryError,
                onOpenCategorySheet = { showCategorySheet = true }
            )

            VittifyTextField(
                value = uiState.serviceName,
                onValueChange = viewModel::updateSubscriptionService,
                label = stringResource(R.string.service_name_required),
                placeholder = stringResource(R.string.service_name_placeholder),
                leadingIcon = Iconax.VideoPlay,
                isRequired = true,
                errorText = uiState.serviceError,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )

            VittifyTextField(
                value = uiState.notes,
                onValueChange = viewModel::updateSubscriptionNotes,
                label = stringResource(R.string.notes_optional),
                placeholder = stringResource(R.string.notes_placeholder),
                leadingIcon = Iconax.DocumentText2,
                singleLine = false,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
            )

            AttachmentSection(
                attachments = subscriptionAttachments,
                attachmentService = viewModel.attachmentService,
                onAddAttachment = viewModel::addSubscriptionAttachment,
                onRemoveAttachment = viewModel::removeSubscriptionAttachment,
                isEditable = true
            )
        }

        AddStickySaveBar(
            isValid = uiState.isValid,
            isLoading = uiState.isLoading,
            onSaveClick = { viewModel.saveSubscription(onSuccess = onSave) }
        )
    }

    if (showNumberPad) {
        VittifyNumberPadSheet(
            title = stringResource(R.string.enter_amount),
            initialValue = uiState.amount.ifBlank { "0" },
            currencyCode = uiState.currency,
            currencySymbol = CurrencyFormatter.getCurrencySymbol(uiState.currency),
            tone = FinancialTone.EXPENSE,
            doneButtonLabel = stringResource(R.string.confirm),
            onDone = { newAmount ->
                viewModel.updateSubscriptionAmount(newAmount)
                showNumberPad = false
            },
            onDismissRequest = { showNumberPad = false }
        )
    }

    if (showCustomCountPad) {
        VittifyNumberPadSheet(
            title = stringResource(R.string.enter_interval_title),
            initialValue = uiState.customCycleCount.toString(),
            currencyCode = uiState.customCycleUnit.capitalizeFirst(),
            currencySymbol = "",
            tone = FinancialTone.NEUTRAL,
            doneButtonLabel = stringResource(R.string.confirm),
            onDone = { newCount ->
                val count = (newCount.toIntOrNull() ?: 1).coerceAtLeast(1)
                viewModel.updateSubscriptionCustomCycleCount(count)
                showCustomCountPad = false
            },
            onDismissRequest = { showCustomCountPad = false }
        )
    }

    if (showBillingCycleSheet) {
        VittifySelectionBottomSheet(
            title = stringResource(R.string.billing_cycle_label),
            options = billingCycleOptions,
            selectedKeys = persistentSetOf(uiState.billingCycle),
            searchable = false,
            onSingleSelect = viewModel::updateSubscriptionBillingCycle,
            onDismiss = { showBillingCycleSheet = false }
        )
    }

    if (showCustomUnitSheet) {
        VittifySelectionBottomSheet(
            title = stringResource(R.string.repeat_every),
            options = unitOptions,
            selectedKeys = persistentSetOf(uiState.customCycleUnit),
            searchable = false,
            onSingleSelect = viewModel::updateSubscriptionCustomCycleUnit,
            onDismiss = { showCustomUnitSheet = false }
        )
    }

    if (showAccountSheet) {
        AddAccountPickerSheet(
            title = stringResource(R.string.select_account),
            accounts = accounts,
            selectedAccount = uiState.selectedAccount,
            onAccountSelected = { account ->
                viewModel.updateSubscriptionAccount(account)
                showAccountSheet = false
            },
            onDismiss = { showAccountSheet = false }
        )
    }

    AddCategoryAndSubcategoryModals(
        showCategorySheet = showCategorySheet,
        onDismissCategorySheet = { showCategorySheet = false },
        categories = categories,
        subcategoriesMap = allSubcategories,
        recentSubcategories = recentSubcategories,
        onSelectionComplete = { category, subcategory ->
            viewModel.updateSubscriptionCategory(category.name)
            viewModel.updateSubscriptionSubcategory(subcategory?.name)
        },
        targetCategoryForSubcategory = targetCategoryForSubcategory,
        onOpenAddSubcategory = { targetCategoryForSubcategory = it },
        onDismissAddSubcategory = { targetCategoryForSubcategory = null },
        onSaveSubcategory = viewModel::saveSubcategory
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = uiState.nextPaymentDate
                .atStartOfDay()
                .toInstant(ZoneOffset.UTC)
                .toEpochMilli()
        )
        VittifyDatePickerDialog(
            state = datePickerState,
            confirmLabel = stringResource(R.string.confirm),
            dismissLabel = stringResource(R.string.cancel),
            onDismiss = { showDatePicker = false },
            onConfirm = {
                datePickerState.selectedDateMillis?.let(viewModel::updateSubscriptionNextPaymentDate)
                showDatePicker = false
            }
        )
    }

    if (showCustomEndDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = (uiState.customCycleEndDate ?: LocalDate.now())
                .atStartOfDay()
                .toInstant(ZoneOffset.UTC)
                .toEpochMilli()
        )
        VittifyDatePickerDialog(
            state = datePickerState,
            confirmLabel = stringResource(R.string.confirm),
            dismissLabel = stringResource(R.string.cancel),
            onDismiss = { showCustomEndDatePicker = false },
            onConfirm = {
                datePickerState.selectedDateMillis?.let { millis ->
                    val localDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
                    viewModel.updateSubscriptionCustomCycleEndDate(localDate)
                }
                showCustomEndDatePicker = false
            }
        )
    }
}
