package com.reddy.vittify.presentation.ui.features.subscriptions

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.graphics.toColorInt
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.common.icons.IconProvider
import com.reddy.vittify.presentation.ui.components.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.feedback.VittifySnackbarHost
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.feedback.VittifyTransactionPlatterSkeleton
import com.reddy.vittify.presentation.ui.components.feedback.VittifyTransactionTotalsSkeleton
import com.reddy.vittify.presentation.ui.components.financial.VittifyBrandAvatar
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatStrip
import com.reddy.vittify.presentation.ui.components.financial.VittifySummaryCard
import com.reddy.vittify.presentation.ui.components.financial.VittifySwipeableRow
import com.reddy.vittify.presentation.ui.components.financial.toVittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyConfirmDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.CurrencyFormatter
import com.reddy.vittify.utils.SubscriptionUtils
import kotlinx.collections.immutable.persistentListOf
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val SUB_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d")
private val SUB_FULL_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SubscriptionsScreen(
    subscriptionsViewModel: SubscriptionsViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {},
    onEditSubscription: (Long) -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedContentScope: AnimatedVisibilityScope? = null
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing

    val uiState by subscriptionsViewModel.uiState.collectAsState()
    val categoriesMap by subscriptionsViewModel.categoriesMap.collectAsState()
    val subcategoriesMap by subscriptionsViewModel.subcategoriesMap.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val lazyListState = rememberLazyListState()

    var subscriptionToDelete by remember { mutableStateOf<SubscriptionEntity?>(null) }

    LaunchedEffect(uiState.lastHiddenSubscription) {
        uiState.lastHiddenSubscription?.let { subscription ->
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.subscription_hidden_format, subscription.merchantName),
                actionLabel = context.getString(R.string.undo),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                subscriptionsViewModel.undoHide()
            }
        }
    }

    subscriptionToDelete?.let { target ->
        VittifyConfirmDialog(
            title = stringResource(R.string.delete_subscription_title),
            message = stringResource(R.string.delete_subscription_confirm, target.merchantName),
            confirmLabel = stringResource(R.string.delete),
            dismissLabel = stringResource(R.string.cancel),
            tone = VittifyDialogTone.Destructive,
            onConfirm = {
                subscriptionsViewModel.hideSubscription(target.id)
                subscriptionToDelete = null
            },
            onDismiss = { subscriptionToDelete = null }
        )
    }

    uiState.selectedSubscription?.let { selected ->
        PaymentStatusBottomSheet(
            subscription = selected,
            categoryEntity = categoriesMap[selected.category],
            subcategoryEntity = selected.subcategory?.let { subcategoriesMap[it] },
            convertedAmount = uiState.convertedAmounts[selected.id],
            targetCurrency = uiState.targetCurrency,
            onDismiss = { subscriptionsViewModel.selectSubscription(null) },
            onMarkAsPaid = { subscriptionsViewModel.markAsPaid(selected) },
            onEdit = {
                subscriptionsViewModel.selectSubscription(null)
                onEditSubscription(selected.id)
            }
        )
    }

    val sharedModifier = if (sharedTransitionScope != null && animatedContentScope != null) {
        with(sharedTransitionScope) {
            Modifier
                .sharedBounds(
                    rememberSharedContentState(key = "upcoming_subscriptions_card"),
                    animatedVisibilityScope = animatedContentScope,
                    boundsTransform = { _, _ ->
                        spring(stiffness = Spring.StiffnessLow, dampingRatio = Spring.DampingRatioLowBouncy)
                    },
                    resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(contentScale = ContentScale.Fit)
                )
                .skipToLookaheadSize()
        }
    } else {
        Modifier
    }

    Box(modifier = Modifier.fillMaxSize().then(sharedModifier)) {
        VittifyScreenScaffold(
            scrollBehavior = scrollBehavior,
            bottomPadding = spacing.none,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            isLoading = uiState.isLoading,
            loadingContent = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = spacing.standard, vertical = spacing.standard),
                    verticalArrangement = Arrangement.spacedBy(spacing.standard)
                ) {
                    VittifyTransactionTotalsSkeleton()
                    VittifyTransactionPlatterSkeleton(count = 4)
                }
            },
            topBar = {
                VittifyTopAppBar(
                    scrollBehavior = scrollBehavior,
                    mode = VittifyTopBarMode.CollapsingLarge(
                        title = stringResource(R.string.subscriptions),
                        onBackClick = onNavigateBack
                    )
                )
            },
            snackbarHost = { VittifySnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = spacing.standard,
                    end = spacing.standard,
                    top = innerPadding.calculateTopPadding() + spacing.tight,
                    bottom = innerPadding.calculateBottomPadding() + spacing.hero
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.standard)
            ) {
                item(key = "summary") {
                    SubscriptionsSummaryHeader(
                        monthlyAmount = uiState.totalMonthlyAmount,
                        yearlyAmount = uiState.totalYearlyAmount,
                        activeCount = uiState.activeSubscriptions.size,
                        currency = uiState.targetCurrency,
                        conversionFailureCount = uiState.conversionFailureCount
                    )
                }

                if (uiState.activeSubscriptions.isEmpty()) {
                    item(key = "empty") {
                        VittifyPlatter {
                            VittifyStateView(
                                mode = VittifyStateMode.Empty,
                                title = stringResource(R.string.no_subscriptions_detected_yet),
                                message = stringResource(R.string.sync_sms_to_detect_subscriptions),
                                icon = Icons.Rounded.Subscriptions
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = uiState.activeSubscriptions,
                        key = { _, sub -> sub.id }
                    ) { index, subscription ->
                        val category = categoriesMap[subscription.category]
                        val subcategory = if (category != null && subscription.subcategory != null) {
                            subcategoriesMap[subscription.subcategory]
                        } else null

                        SwipeableSubscriptionRow(
                            subscription = subscription,
                            categoryEntity = category,
                            subcategoryEntity = subcategory,
                            convertedAmount = uiState.convertedAmounts[subscription.id],
                            targetCurrency = uiState.targetCurrency,
                            position = ListItemPosition.from(index, uiState.activeSubscriptions.size),
                            onDelete = { subscriptionToDelete = subscription },
                            onEdit = { onEditSubscription(subscription.id) },
                            onClick = { subscriptionsViewModel.selectSubscription(subscription) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubscriptionsSummaryHeader(
    monthlyAmount: BigDecimal,
    yearlyAmount: BigDecimal,
    activeCount: Int,
    currency: String,
    conversionFailureCount: Int
) {
    val spacing = VittifyTheme.spacing
    val monthlyLabel = stringResource(R.string.monthly)
    val yearlyLabel = stringResource(R.string.yearly)
    val stats = remember(monthlyAmount, yearlyAmount, currency, monthlyLabel, yearlyLabel) {
        persistentListOf(
            VittifyStatItem(
                label = monthlyLabel,
                money = MoneyFormatter.format(monthlyAmount, currency, FinancialTone.EXPENSE)
            ),
            VittifyStatItem(
                label = yearlyLabel,
                money = MoneyFormatter.format(yearlyAmount, currency, FinancialTone.EXPENSE)
            )
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
        VittifySummaryCard(
            title = stringResource(R.string.total_subscriptions),
            subtitle = stringResource(R.string.active_count_format, activeCount),
            heroAmount = MoneyFormatter.format(monthlyAmount, currency, FinancialTone.EXPENSE),
            headerTrailing = {
                VittifyChip(
                    label = monthlyLabel,
                    variant = VittifyChipVariant.StatusTag,
                    compact = true
                )
            }
        )

        VittifyStatStrip(stats = stats)

        if (conversionFailureCount > 0) {
            VittifyInlineBanner(
                message = stringResource(R.string.conversion_failure_message_format, conversionFailureCount, currency),
                tone = VittifyBannerTone.Error
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SwipeableSubscriptionRow(
    subscription: SubscriptionEntity,
    categoryEntity: CategoryEntity?,
    subcategoryEntity: SubcategoryEntity?,
    convertedAmount: BigDecimal?,
    targetCurrency: String,
    position: ListItemPosition,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val colors = VittifyTheme.colors
    val shape = VittifyTheme.shapes.forListPosition(position)
    val today = remember { LocalDate.now() }

    val iconSpec = remember(subscription.merchantName, categoryEntity, subcategoryEntity) {
        IconProvider.getIconForTransaction(
            context = context,
            merchantName = subscription.merchantName,
            categoryEntity = categoryEntity,
            subcategoryEntity = subcategoryEntity
        ).toVittifyIconSpec()
    }

    val categoryColor = remember(categoryEntity?.color) {
        categoryEntity?.color?.let { runCatching { Color(it.toColorInt()) }.getOrNull() }
    }

    VittifySwipeableRow(
        shape = shape,
        onSwipeLeftDelete = onDelete,
        onSwipeRightAction = onEdit,
        swipeLeftLabel = stringResource(R.string.delete),
        swipeRightLabel = stringResource(R.string.edit),
        swipeRightIcon = Icons.Rounded.Edit
    ) {
        VittifyListItem(
            shapeOverride = shape,
            containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
            onClick = onClick,
            leading = {
                VittifyBrandAvatar(
                    iconSpec = iconSpec,
                    tone = VittifyBadgeTone.ORANGE,
                    contentDescription = subscription.merchantName
                )
            },
            headline = {
                Text(
                    text = subscription.merchantName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            supporting = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.micro),
                    verticalArrangement = Arrangement.spacedBy(spacing.micro)
                ) {
                    subscription.nextPaymentDate?.let { nextDate ->
                        val daysUntilNext = ChronoUnit.DAYS.between(today, nextDate)
                        val lastPaid = subscription.lastPaidDate
                        val isOverdue = nextDate.isBefore(today) &&
                            (lastPaid == null || lastPaid.isBefore(nextDate))
                        val dueLabel = when {
                            isOverdue -> stringResource(R.string.overdue)
                            daysUntilNext == 0L -> stringResource(R.string.due_today)
                            daysUntilNext == 1L -> stringResource(R.string.due_tomorrow)
                            daysUntilNext in 2..7 -> stringResource(R.string.due_in_days_format, daysUntilNext)
                            else -> nextDate.format(SUB_DATE_FMT)
                        }
                        VittifyChip(
                            label = dueLabel,
                            variant = VittifyChipVariant.StatusTag,
                            leadingIcon = Icons.Rounded.CalendarToday,
                            accentColor = if (isOverdue || daysUntilNext <= 3) colors.expense else null,
                            compact = true
                        )
                    }
                    VittifyChip(
                        label = SubscriptionUtils.formatBillingCycle(subscription.billingCycle),
                        variant = VittifyChipVariant.StatusTag,
                        compact = true
                    )
                    categoryEntity?.let { cat ->
                        VittifyChip(
                            label = cat.name,
                            variant = VittifyChipVariant.StatusTag,
                            accentColor = categoryColor,
                            compact = true
                        )
                    }
                }
            },
            trailing = {
                Column(horizontalAlignment = Alignment.End) {
                    VittifyMoneyText(
                        money = MoneyFormatter.format(subscription.amount, subscription.currency, FinancialTone.EXPENSE),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        showDirection = false
                    )
                    if (convertedAmount != null && subscription.currency != targetCurrency) {
                        Text(
                            text = "≈ ${CurrencyFormatter.formatCurrency(convertedAmount, targetCurrency)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentStatusBottomSheet(
    subscription: SubscriptionEntity,
    categoryEntity: CategoryEntity?,
    subcategoryEntity: SubcategoryEntity?,
    convertedAmount: BigDecimal?,
    targetCurrency: String,
    onDismiss: () -> Unit,
    onMarkAsPaid: () -> Unit,
    onEdit: () -> Unit
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val today = remember { LocalDate.now() }
    val nextPayment = subscription.nextPaymentDate
    val lastPaid = subscription.lastPaidDate
    val isOverdue = nextPayment?.isBefore(today) == true &&
        (lastPaid == null || lastPaid.isBefore(nextPayment))

    var showSmsBody by remember { mutableStateOf(false) }

    val iconSpec = remember(subscription.merchantName, categoryEntity, subcategoryEntity) {
        IconProvider.getIconForTransaction(
            context = context,
            merchantName = subscription.merchantName,
            categoryEntity = categoryEntity,
            subcategoryEntity = subcategoryEntity
        ).toVittifyIconSpec()
    }

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.track_payment)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.standard, vertical = spacing.tight),
            verticalArrangement = Arrangement.spacedBy(spacing.standard),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            VittifyPlatter(
                containerColor = VittifyTheme.platterColor(
                    if (isOverdue) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.compact),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VittifyBrandAvatar(
                        iconSpec = iconSpec,
                        tone = if (isOverdue) VittifyBadgeTone.RED else VittifyBadgeTone.ORANGE,
                        size = sizes.fabSize,
                        contentDescription = subscription.merchantName
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.payment_for_format, subscription.merchantName),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        VittifyMoneyText(
                            money = MoneyFormatter.format(subscription.amount, subscription.currency, FinancialTone.EXPENSE),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            showDirection = false
                        )
                        val displayAmount = convertedAmount ?: subscription.amount
                        val displayCurrency = if (convertedAmount != null) targetCurrency else subscription.currency
                        Text(
                            text = SubscriptionUtils.cycleSubtitle(displayAmount, displayCurrency, subscription.billingCycle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        subscription.nextPaymentDate?.let { nextDate ->
                            Text(
                                text = if (isOverdue) {
                                    stringResource(R.string.overdue_since_format, nextDate.format(SUB_FULL_DATE_FMT))
                                } else {
                                    stringResource(R.string.due_on_format, nextDate.format(SUB_FULL_DATE_FMT))
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    VittifyIconButton(
                        icon = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.edit_subscription),
                        onClick = onEdit,
                        variant = VittifyIconButtonVariant.Tonal
                    )
                }
            }

            Text(
                text = stringResource(R.string.is_subscription_paid),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                VittifyButton(
                    text = stringResource(R.string.no),
                    onClick = onDismiss,
                    variant = VittifyButtonVariant.Tonal,
                    modifier = Modifier.weight(1f)
                )
                VittifyButton(
                    text = stringResource(R.string.yes_its_paid),
                    onClick = onMarkAsPaid,
                    variant = VittifyButtonVariant.Primary,
                    modifier = Modifier.weight(1f)
                )
            }

            if (!subscription.smsBody.isNullOrBlank()) {
                TextButton(onClick = { showSmsBody = !showSmsBody }) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = if (showSmsBody) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null
                        )
                        Text(
                            if (showSmsBody) stringResource(R.string.hide_original_message)
                            else stringResource(R.string.show_original_message)
                        )
                    }
                }
                if (showSmsBody) {
                    VittifyPlatter(
                        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            androidx.compose.material3.Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Chat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (subscription.bankName == "Manual Entry") stringResource(R.string.notes)
                                else stringResource(R.string.original_sms),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(spacing.tight))
                        Text(
                            text = subscription.smsBody,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(spacing.standard))
        }
    }
}
