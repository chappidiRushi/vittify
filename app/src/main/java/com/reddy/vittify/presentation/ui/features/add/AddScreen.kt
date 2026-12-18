package com.reddy.vittify.presentation.ui.features.add

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.nlp.ParsedTransactionDraft
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherStyle
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.rememberReceiptScannerLauncher
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.ReceiptItem
import com.reddy.vittify.presentation.ui.icons.ReceiptSearch
import com.reddy.vittify.presentation.ui.icons.Setting2
import com.reddy.vittify.presentation.ui.icons.VideoPlay
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SharedTransitionScope.AddScreen(
    addViewModel: AddViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {},
    animatedVisibilityScope: AnimatedVisibilityScope,
    entryId: String? = null,
    initialTab: Int = 0,
    subscriptionId: Long? = null,
    transactionType: String? = null,
    autoScanReceipt: Boolean = false,
    nlpAmount: String? = null,
    nlpMerchant: String? = null,
    nlpType: String? = null,
    nlpBankName: String? = null,
    nlpNotes: String? = null,
    nlpCategory: String? = null,
    nlpSubcategory: String? = null,
    nlpDate: String? = null,
    onNavigateToTransactionSettings: () -> Unit = {},
    onNavigateToAi: () -> Unit = {}
) {
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion
    val pagerState = rememberPagerState(
        initialPage = initialTab.coerceIn(0, 1),
        pageCount = { 2 }
    )
    val coroutineScope = rememberCoroutineScope()

    val isScanningReceipt by addViewModel.isScanningReceipt.collectAsStateWithLifecycle()
    val receiptScanError by addViewModel.receiptScanError.collectAsStateWithLifecycle()
    val showAiNotConfigured by addViewModel.showAiNotConfiguredDialog.collectAsStateWithLifecycle()
    val isAiEnabled by addViewModel.isAiEnabled.collectAsStateWithLifecycle()

    val launchReceiptScanner = rememberReceiptScannerLauncher { imageUri ->
        addViewModel.processScannedReceipt(imageUri)
    }

    val hasNlpData = nlpAmount != null ||
        nlpMerchant != null ||
        nlpType != null ||
        nlpBankName != null ||
        nlpNotes != null ||
        nlpCategory != null ||
        nlpSubcategory != null ||
        nlpDate != null

    var hasTriggeredAutoScan by rememberSaveable(entryId, autoScanReceipt) { mutableStateOf(false) }
    LaunchedEffect(entryId, autoScanReceipt) {
        if (entryId != null && autoScanReceipt && !hasTriggeredAutoScan) {
            hasTriggeredAutoScan = true
            addViewModel.onScanReceiptClicked {
                launchReceiptScanner()
            }
        }
    }

    LaunchedEffect(
        entryId,
        subscriptionId,
        transactionType,
        nlpAmount,
        nlpMerchant,
        nlpType,
        nlpBankName,
        nlpNotes,
        nlpCategory,
        nlpSubcategory,
        nlpDate
    ) {
        // Skip re-initialization on exit transitions (entryId == null) and same-entry recreations
        // (configuration changes / returning from Settings) so unsaved edits stay intact.
        if (entryId == null || !addViewModel.consumeEntryInitialization(entryId)) {
            return@LaunchedEffect
        }

        if (subscriptionId != null) {
            addViewModel.loadSubscriptionForEdit(subscriptionId)
        }

        if (transactionType != null) {
            try {
                val type = TransactionType.valueOf(transactionType)
                addViewModel.updateTransactionType(type)
            } catch (_: Exception) {
                // Ignore invalid route type strings.
            }
            if (!hasNlpData) {
                addViewModel.ensureInitialized()
            }
        }

        if (hasNlpData) {
            val nlpTxType = nlpType?.let {
                try {
                    TransactionType.valueOf(it)
                } catch (_: Exception) {
                    TransactionType.EXPENSE
                }
            } ?: TransactionType.EXPENSE

            val parsedNlpDate = nlpDate?.let { dateStr ->
                try {
                    LocalDateTime.parse(dateStr)
                } catch (_: Exception) {
                    try {
                        LocalDate.parse(dateStr).atTime(LocalTime.now())
                    } catch (_: Exception) {
                        null
                    }
                }
            }

            val draft = ParsedTransactionDraft(
                amount = nlpAmount.orEmpty(),
                merchant = nlpMerchant.orEmpty(),
                type = nlpTxType,
                bankName = nlpBankName.orEmpty(),
                notes = nlpNotes.orEmpty(),
                category = nlpCategory ?: "Miscellaneous",
                subcategory = nlpSubcategory.orEmpty(),
                date = parsedNlpDate
            )
            addViewModel.prefillFromNlpDraft(draft)
        }
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val isTransitioning = animatedVisibilityScope.transition.let {
        it.currentState != it.targetState
    }

    val transactionTabLabel = stringResource(R.string.transaction)
    val subscriptionTabLabel = stringResource(R.string.subscription)
    val tabOptions = remember(transactionTabLabel, subscriptionTabLabel) {
        persistentListOf(
            VittifySwitcherOption(
                value = 0,
                label = transactionTabLabel,
                icon = Iconax.ReceiptItem
            ),
            VittifySwitcherOption(
                value = 1,
                label = subscriptionTabLabel,
                icon = Iconax.VideoPlay
            )
        )
    }

    Box(
        modifier = Modifier
            .sharedBounds(
                rememberSharedContentState(key = "fab_to_add"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> motion.bouncyRectSpec },
                resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(
                    contentScale = ContentScale.FillBounds,
                    alignment = Alignment.Center
                )
            )
            .skipToLookaheadSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        VittifyScreenScaffold(
            scrollBehavior = scrollBehavior,
            bottomPadding = spacing.none,
            topBar = {
                VittifyTopAppBar(
                    scrollBehavior = scrollBehavior,
                    mode = VittifyTopBarMode.Standard(
                        title = stringResource(R.string.add_new),
                        showBackButton = true,
                        backContentDescription = stringResource(R.string.back),
                        onBackClick = { if (!isTransitioning) onNavigateBack() },
                        actions = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                            ) {
                                if (pagerState.currentPage == 0 && isAiEnabled) {
                                    VittifyIconButton(
                                        icon = Iconax.ReceiptSearch,
                                        contentDescription = stringResource(R.string.scan_receipt),
                                        variant = VittifyIconButtonVariant.Tonal,
                                        tintOverride = MaterialTheme.colorScheme.primary,
                                        onClick = {
                                            if (!isTransitioning) {
                                                addViewModel.onScanReceiptClicked {
                                                    launchReceiptScanner()
                                                }
                                            }
                                        }
                                    )
                                }
                                VittifyIconButton(
                                    icon = Iconax.Setting2,
                                    contentDescription = stringResource(R.string.transaction_settings),
                                    variant = VittifyIconButtonVariant.Standard,
                                    onClick = { if (!isTransitioning) onNavigateToTransactionSettings() }
                                )
                            }
                        }
                    )
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding() + spacing.tight),
                verticalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                VittifySegmentedSwitcher(
                    options = tabOptions,
                    selected = pagerState.currentPage,
                    onSelect = { index ->
                        coroutineScope.launch { pagerState.animateScrollToPage(index) }
                    },
                    style = VittifySwitcherStyle.Standard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.section)
                )

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    userScrollEnabled = !isTransitioning
                ) { page ->
                    when (page) {
                        0 -> TransactionTabContent(
                            viewModel = addViewModel,
                            onSave = onNavigateBack,
                            onScanReceipt = {
                                if (!isTransitioning) {
                                    addViewModel.onScanReceiptClicked {
                                        launchReceiptScanner()
                                    }
                                }
                            },
                            isTransitioning = isTransitioning
                        )
                        1 -> SubscriptionTabContent(
                            viewModel = addViewModel,
                            onSave = onNavigateBack,
                            isTransitioning = isTransitioning
                        )
                    }
                }
            }
        }

        if (isScanningReceipt) {
            VittifyDialog(
                title = stringResource(R.string.analyzing_receipt_title),
                message = stringResource(R.string.analyzing_receipt_desc),
                icon = Iconax.ReceiptSearch,
                tone = VittifyDialogTone.Info,
                confirmLabel = "",
                dismissLabel = "",
                onDismiss = {},
                onConfirm = null
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    VittifyLoadingIndicator()
                }
            }
        }

        if (showAiNotConfigured) {
            VittifyDialog(
                title = stringResource(R.string.ai_not_configured_title),
                message = stringResource(R.string.ai_not_configured_receipt_desc),
                icon = Icons.Rounded.Settings,
                tone = VittifyDialogTone.Info,
                confirmLabel = stringResource(R.string.open_ai_settings),
                dismissLabel = stringResource(R.string.action_cancel),
                onDismiss = addViewModel::dismissAiNotConfiguredDialog,
                onConfirm = {
                    addViewModel.dismissAiNotConfiguredDialog()
                    onNavigateToAi()
                }
            )
        }

        val scanError = receiptScanError
        if (!scanError.isNullOrBlank()) {
            VittifyDialog(
                title = stringResource(R.string.receipt_scan_failed_title),
                message = scanError,
                icon = Icons.Rounded.ErrorOutline,
                tone = VittifyDialogTone.Destructive,
                dismissLabel = stringResource(R.string.ok),
                onDismiss = addViewModel::clearReceiptScanError
            )
        }
    }
}
