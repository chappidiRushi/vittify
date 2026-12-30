package com.reddy.vittify.presentation.ui.features.transactions

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.ai.AiPreferencesRepository
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.dao.RecentSubcategoryInfo
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.CategoryType
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.database.entity.SubscriptionState
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionItemEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.nlp.ParsedTransactionDraft
import com.reddy.vittify.data.nlp.ReceiptTransactionParser
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.CategoryRepository
import com.reddy.vittify.data.repository.CurrencyRepository
import com.reddy.vittify.data.repository.MerchantMappingRepository
import com.reddy.vittify.data.repository.SubcategoryRepository
import com.reddy.vittify.data.repository.SubscriptionRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.service.AttachmentService
import com.reddy.vittify.data.sync.P2pSyncPreferencesRepository
import com.reddy.vittify.domain.service.TransactionBalanceService
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.common.icons.CategoryMapping
import com.reddy.vittify.presentation.common.icons.IconProvider
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.toVittifyIconSpec
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.utils.IconResolutionUtils
import com.reddy.vittify.utils.SubscriptionUtils
import com.reddy.vittify.utils.capitalizeFirst
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.math.BigDecimal
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject

private val RECEIPT_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
private val MATCH_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM • hh:mm a")

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TransactionDetailViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val merchantMappingRepository: MerchantMappingRepository,
    private val categoryRepository: CategoryRepository,
    private val subcategoryRepository: SubcategoryRepository,
    private val accountBalanceRepository: AccountBalanceRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val currencyConversionService: CurrencyConversionService,
    private val currencyRepository: CurrencyRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val transactionBalanceService: TransactionBalanceService,
    private val p2pPreferences: P2pSyncPreferencesRepository,
    private val receiptTransactionParser: ReceiptTransactionParser,
    private val aiPreferencesRepository: AiPreferencesRepository,
    private val tagRepository: com.reddy.vittify.data.repository.TagRepository,
    private val personLedgerRepository: com.reddy.vittify.data.repository.PersonLedgerRepository,
    val attachmentService: AttachmentService,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(TransactionDetailUiState())
    val uiState: StateFlow<TransactionDetailUiState> = _uiState.asStateFlow()

    val isAiEnabled: StateFlow<Boolean> = aiPreferencesRepository.isAiEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private val _isScanningReceipt = MutableStateFlow(false)
    val isScanningReceipt: StateFlow<Boolean> = _isScanningReceipt.asStateFlow()

    private val _receiptScanError = MutableStateFlow<String?>(null)
    val receiptScanError: StateFlow<String?> = _receiptScanError.asStateFlow()

    private val _showAiNotConfiguredDialog = MutableStateFlow(false)
    val showAiNotConfiguredDialog: StateFlow<Boolean> = _showAiNotConfiguredDialog.asStateFlow()

    val directFieldEditing: StateFlow<Boolean> = userPreferencesRepository.directFieldEditing
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private val sharedPrefs =
        context.getSharedPreferences("account_prefs", Context.MODE_PRIVATE)

    val categories: StateFlow<List<CategoryEntity>> = _uiState
        .map { state ->
            val transaction = state.editableTransaction ?: state.transaction
            val txType = transaction?.transactionType ?: TransactionType.EXPENSE
            CategoryType.fromTransactionType(txType)
        }
        .distinctUntilChanged()
        .flatMapLatest { catType ->
            if (catType != null) {
                categoryRepository.getCategoriesByType(catType)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val activeOwnerIdFlow = _uiState
        .map { (it.editableTransaction ?: it.transaction)?.ownerId ?: "" }
        .distinctUntilChanged()

    val availableAccounts: StateFlow<List<AccountBalanceEntity>> = combine(
        accountBalanceRepository.getAllLatestBalances().distinctUntilChanged(),
        userPreferencesRepository.preserveAccountOrder.distinctUntilChanged(),
        activeOwnerIdFlow,
        p2pPreferences.partnerAllowsSeeBalancesFlow
    ) { balances, preserveOrder, txnOwnerId, partnerAllowsSeeBalances ->
        val hiddenAccounts = sharedPrefs.getStringSet("hidden_accounts", emptySet()) ?: emptySet()
        val myDeviceId = p2pPreferences.getDeviceId()
        val partnerId = p2pPreferences.getPartnerUserId()
        val isPartnerTxn = com.reddy.vittify.data.sync.model.isPartnerOwnerRecord(txnOwnerId, myDeviceId, partnerId)

        val filtered = balances
            .filter { balance ->
                val key = "${balance.bankName}_${balance.accountLast4}"
                !hiddenAccounts.contains(balance.id) && !hiddenAccounts.contains(key)
            }
            .filter { balance ->
                if (isPartnerTxn) {
                    partnerAllowsSeeBalances &&
                        com.reddy.vittify.data.sync.model.isPartnerOwnerRecord(balance.ownerId, myDeviceId, partnerId)
                } else {
                    com.reddy.vittify.data.sync.model.isLocalOwnerRecord(balance.ownerId, myDeviceId, partnerId)
                }
            }
            .distinctBy { "${it.bankName}_${it.accountLast4}" }

        if (preserveOrder) {
            filtered.sortedWith(compareBy({ it.bankName.lowercase() }, { it.accountLast4 }))
        } else {
            filtered
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val activeAccountKeysFlow = _uiState
        .map { state ->
            val txn = state.editableTransaction ?: state.transaction
            QuadKey(txn?.accountId, txn?.fromAccountId, txn?.fromAccount, txn?.toAccountId to txn?.toAccount)
        }
        .distinctUntilChanged()

    private data class QuadKey(
        val accountId: String?,
        val fromAccountId: String?,
        val fromAccount: String?,
        val toPair: Pair<String?, String?>
    )

    val selectedAccount: StateFlow<AccountBalanceEntity?> = combine(
        activeAccountKeysFlow,
        availableAccounts
    ) { keys, accounts ->
        keys.accountId?.let { id -> accounts.firstOrNull { it.id == id } }
            ?: keys.fromAccountId?.let { id -> accounts.firstOrNull { it.id == id } }
            ?: keys.fromAccount?.let { last4 -> accounts.firstOrNull { it.accountLast4 == last4 } }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val targetAccount: StateFlow<AccountBalanceEntity?> = combine(
        activeAccountKeysFlow,
        availableAccounts
    ) { keys, accounts ->
        val (toId, toLast4) = keys.toPair
        if (toId == null && toLast4 == null) null
        else toId?.let { id -> accounts.firstOrNull { it.id == id } }
            ?: toLast4?.let { last4 -> accounts.firstOrNull { it.accountLast4 == last4 } }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allSubcategories: StateFlow<Map<Long, List<SubcategoryEntity>>> =
        subcategoryRepository.subcategoriesMap

    private val recentlyUsedSubcategoriesFlow: Flow<List<RecentSubcategoryInfo>> =
        transactionRepository.getRecentlyUsedSubcategories(10)

    val recentSubcategories: StateFlow<List<Pair<CategoryEntity, SubcategoryEntity>>> =
        combine(
            categories,
            allSubcategories,
            recentlyUsedSubcategoriesFlow
        ) { catList, subMap, recentInfos ->
            val result = mutableListOf<Pair<CategoryEntity, SubcategoryEntity>>()
            for (info in recentInfos) {
                val cat = catList.find { it.name.equals(info.category, ignoreCase = true) }
                val sub = cat?.let { category ->
                    subMap[category.id]?.find { it.name.equals(info.subcategory, ignoreCase = true) }
                }
                if (cat != null && sub != null) {
                    result.add(Pair(cat, sub))
                }
            }
            result
        }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    private val _editableAttachments = MutableStateFlow<List<String>>(emptyList())
    val editableAttachments: StateFlow<List<String>> = _editableAttachments.asStateFlow()

    private var searchJob: Job? = null
    private var transferRateJob: Job? = null

    init {
        userPreferencesRepository.userPreferences
            .onEach { prefs ->
                _uiState.update {
                    it.copy(
                        isAmoledMode = prefs.isAmoledMode,
                        darkThemeConfig = prefs.isDarkThemeEnabled
                    )
                }
            }
            .launchIn(viewModelScope)

        // Keep precomputed receipt/view display models derived cleanly off the Main thread.
        combine(
            _uiState.map {
                Triple(it.transaction, it.primaryCurrency to it.convertedAmount, it.transactionItems to it.subscription)
            }.distinctUntilChanged(),
            categories,
            allSubcategories
        ) { (txn, currencyPair, extras), cats, subMap ->
            val (primaryCurrency, convertedAmount) = currencyPair
            val (items, subscription) = extras
            buildViewPresentation(txn, primaryCurrency, convertedAmount, items, subscription, cats, subMap)
        }
            .flowOn(Dispatchers.Default)
            .onEach { presentation ->
                _uiState.update { state ->
                    val currentItemIds = state.transactionItems.map { it.id }
                    val presentationItemIds = presentation.receiptItems.map { it.id }
                    val existingTagsById = state.receiptItems.associateBy { it.id }
                    val nextReceiptItems = if (presentationItemIds != currentItemIds) {
                        // Skip stale emission whose item IDs don't match the latest loaded transactionItems
                        state.receiptItems
                    } else {
                        presentation.receiptItems.map { item ->
                            val prev = existingTagsById[item.id]
                            if (prev != null && (prev.peopleNames.isNotEmpty() || prev.tagNames.isNotEmpty())) {
                                item.copy(peopleNames = prev.peopleNames, tagNames = prev.tagNames)
                            } else {
                                item
                            }
                        }.let { kotlinx.collections.immutable.persistentListOf<ReceiptSplitItemDisplay>().addAll(it) }
                    }
                    state.copy(
                        merchantIconSpec = presentation.merchantIconSpec,
                        categoryIconSpec = presentation.categoryIconSpec,
                        subcategoryIconSpec = presentation.subcategoryIconSpec,
                        badgeTone = presentation.badgeTone,
                        amountMoney = presentation.amountMoney,
                        convertedMoney = presentation.convertedMoney,
                        balanceAfterMoney = presentation.balanceAfterMoney,
                        formattedDate = presentation.formattedDate,
                        formattedHour = presentation.formattedHour,
                        formattedMinute = presentation.formattedMinute,
                        isAm = presentation.isAm,
                        formattedNextBillingDate = presentation.formattedNextBillingDate,
                        receiptItems = nextReceiptItems
                    )
                }
            }
            .launchIn(viewModelScope)
    }

    private data class ViewPresentation(
        val merchantIconSpec: VittifyIconSpec? = null,
        val categoryIconSpec: VittifyIconSpec? = null,
        val subcategoryIconSpec: VittifyIconSpec? = null,
        val badgeTone: VittifyBadgeTone = VittifyBadgeTone.NEUTRAL,
        val amountMoney: com.reddy.vittify.presentation.common.core.MoneyDisplay? = null,
        val convertedMoney: com.reddy.vittify.presentation.common.core.MoneyDisplay? = null,
        val balanceAfterMoney: com.reddy.vittify.presentation.common.core.MoneyDisplay? = null,
        val formattedDate: String = "",
        val formattedHour: String = "",
        val formattedMinute: String = "",
        val isAm: Boolean = true,
        val formattedNextBillingDate: String? = null,
        val receiptItems: kotlinx.collections.immutable.ImmutableList<ReceiptSplitItemDisplay> = kotlinx.collections.immutable.persistentListOf()
    )

    private fun buildViewPresentation(
        transaction: TransactionEntity?,
        primaryCurrency: String,
        convertedAmount: BigDecimal?,
        items: List<TransactionItemEntity>,
        subscription: SubscriptionEntity?,
        cats: List<CategoryEntity>,
        subMap: Map<Long, List<SubcategoryEntity>>,
        isCreditCardAccount: Boolean = true
    ): ViewPresentation {
        if (transaction == null) return ViewPresentation()
        val categoryEntity = cats.find { it.name == transaction.category }
        val subcategoryEntity = categoryEntity?.let { cat ->
            subMap[cat.id]?.find { it.name == transaction.subcategory }
        }
        val merchantIconSpec = IconProvider.getIconForTransaction(
            context = context,
            merchantName = transaction.merchantName,
            categoryEntity = categoryEntity,
            subcategoryEntity = subcategoryEntity,
            category = transaction.category,
            subcategory = transaction.subcategory
        ).toVittifyIconSpec()

        val catIconSpec = resolveCategoryOrSubcategoryIcon(
            name = transaction.category,
            iconName = categoryEntity?.iconName,
            iconResId = categoryEntity?.iconResId ?: 0
        )
        val subIconSpec = transaction.subcategory?.let { subName ->
            resolveCategoryOrSubcategoryIcon(
                name = subName,
                iconName = subcategoryEntity?.iconName,
                iconResId = subcategoryEntity?.iconResId ?: 0
            )
        }

        val badgeTone = when (transaction.transactionType) {
            TransactionType.INCOME -> VittifyBadgeTone.GREEN
            TransactionType.EXPENSE -> VittifyBadgeTone.RED
            TransactionType.TRANSFER -> VittifyBadgeTone.PURPLE
            TransactionType.INVESTMENT -> VittifyBadgeTone.CYAN
            TransactionType.CREDIT -> VittifyBadgeTone.ORANGE
            TransactionType.BALANCE_UPDATE,
            TransactionType.INITIAL_BALANCE -> VittifyBadgeTone.BLUE
        }

        val hourInt = if (transaction.dateTime.hour % 12 == 0) 12 else transaction.dateTime.hour % 12
        val receiptItems = items.map { item ->
            val itemCat = cats.find { it.name == item.category }
            val itemIcon = resolveCategoryOrSubcategoryIcon(
                name = item.category,
                iconName = itemCat?.iconName,
                iconResId = itemCat?.iconResId ?: 0
            )
            ReceiptSplitItemDisplay(
                id = item.id,
                name = item.name,
                category = item.category,
                subcategory = item.subcategory,
                iconSpec = itemIcon,
                badgeTone = badgeTone,
                money = MoneyFormatter.format(item.amount, transaction.currency, FinancialTone.NEUTRAL)
            )
        }.toImmutableList()

        return ViewPresentation(
            merchantIconSpec = merchantIconSpec,
            categoryIconSpec = catIconSpec,
            subcategoryIconSpec = subIconSpec,
            badgeTone = badgeTone,
            amountMoney = MoneyFormatter.forTransaction(
                transaction.amount,
                transaction.currency,
                transaction.transactionType,
                explicitSign = if (transaction.transactionType == TransactionType.CREDIT && !isCreditCardAccount) "+" else null
            ),
            convertedMoney = convertedAmount?.takeIf {
                transaction.currency.isNotEmpty() && !transaction.currency.equals(primaryCurrency, ignoreCase = true)
            }?.let { MoneyFormatter.format(it, primaryCurrency, FinancialTone.NEUTRAL) },
            balanceAfterMoney = null,
            formattedDate = transaction.dateTime.format(RECEIPT_DATE_FORMATTER),
            formattedHour = "%02d".format(hourInt),
            formattedMinute = "%02d".format(transaction.dateTime.minute),
            isAm = transaction.dateTime.hour < 12,
            formattedNextBillingDate = if (transaction.isRecurring || transaction.subscriptionId != null) {
                subscription?.nextPaymentDate?.format(RECEIPT_DATE_FORMATTER)
            } else null,
            receiptItems = receiptItems
        )
    }

    private fun resolveCategoryOrSubcategoryIcon(
        name: String,
        iconName: String?,
        iconResId: Int
    ): VittifyIconSpec {
        val resolved = when {
            !iconName.isNullOrEmpty() -> {
                val res = IconResolutionUtils.nameToResId(context, iconName)
                if (res != 0) res else IconResolutionUtils.getSafeResId(context, iconResId, 0)
            }
            iconResId != 0 -> IconResolutionUtils.getSafeResId(context, iconResId, 0)
            else -> CategoryMapping.categories[name]?.iconResId ?: 0
        }
        return if (resolved != 0) {
            VittifyIconSpec.Drawable(resId = resolved, preserveOriginalTint = true)
        } else {
            VittifyIconSpec.Vector(Icons.Rounded.Category)
        }
    }

    fun loadTransaction(transactionId: Long) {
        viewModelScope.launch {
            _uiState.update {
                if (it.transaction?.id == transactionId) it.copy(isInitialLoading = false)
                else it.copy(isInitialLoading = true)
            }
            withContext(Dispatchers.Default) {
                val txnDeferred = async(Dispatchers.IO) { transactionRepository.getTransactionById(transactionId) }
                val itemsDeferred = async(Dispatchers.IO) { transactionRepository.getItemsForTransactionSync(transactionId) }
                val currencyDeferred = async(Dispatchers.IO) { currencyRepository.effectiveBaseCurrencyCode.first() }

                val transaction = txnDeferred.await()
                val items = itemsDeferred.await()
                val primaryCurrency = currencyDeferred.await()

                val accountDeferred = (transaction?.accountId ?: transaction?.fromAccountId)?.let { accId ->
                    async(Dispatchers.IO) { accountBalanceRepository.getAccountById(accId) }
                }
                val convertedDeferred = if (
                    transaction != null &&
                    transaction.currency.isNotEmpty() &&
                    !transaction.currency.equals(primaryCurrency, ignoreCase = true)
                ) {
                    async(Dispatchers.IO) {
                        currencyConversionService.convertAmount(
                            amount = transaction.amount,
                            fromCurrency = transaction.currency,
                            toCurrency = primaryCurrency
                        )
                    }
                } else null
                val myDeviceId = p2pPreferences.getDeviceId()
                val partnerId = p2pPreferences.getPartnerUserId()
                val txIsPartner = transaction != null &&
                    com.reddy.vittify.data.sync.model.isPartnerOwnerRecord(transaction.ownerId, myDeviceId, partnerId)
                val activeSubsDeferred = async(Dispatchers.IO) {
                    subscriptionRepository.getActiveSubscriptionsList().filter { sub ->
                        if (transaction == null) true
                        else if (txIsPartner) sub.ownerId == transaction.ownerId
                        else com.reddy.vittify.data.sync.model.isLocalOwnerRecord(sub.ownerId, myDeviceId, partnerId)
                    }
                }
                val subscriptionDeferred = if (transaction != null && (transaction.isRecurring || transaction.subscriptionId != null)) {
                    async(Dispatchers.IO) {
                        subscriptionRepository.matchTransactionToSubscription(
                            merchantName = transaction.merchantName,
                            amount = transaction.amount,
                            explicitSubscriptionId = transaction.subscriptionId,
                            targetOwnerId = transaction.ownerId
                        )
                    }
                } else null

                val account = accountDeferred?.await()
                val accountIconName = account?.iconName
                val converted = convertedDeferred?.await()
                val activeSubs = activeSubsDeferred.await()
                val subscription = subscriptionDeferred?.await()
                val cats = categories.value
                val subs = allSubcategories.value
                val presentation = buildViewPresentation(
                    transaction = transaction,
                    primaryCurrency = primaryCurrency,
                    convertedAmount = converted,
                    items = items,
                    subscription = subscription,
                    cats = cats,
                    subMap = subs,
                    isCreditCardAccount = account?.isCreditCard ?: true
                )
                val txTagIds = if (transaction != null) tagRepository.getTagIdsForTransactionSync(transaction.id).toSet() else emptySet()
                val itemTagIdsMap = if (transaction != null) tagRepository.getItemTagsMapForTransactionSync(transaction.id) else emptyMap()
                val allTagsList = tagRepository.getAllTagsSync().filter { tag ->
                    tag.id in txTagIds ||
                        if (transaction == null) true
                        else if (txIsPartner) tag.ownerId == transaction.ownerId
                        else com.reddy.vittify.data.sync.model.isLocalOwnerRecord(tag.ownerId, myDeviceId, partnerId)
                }
                val tagsById = allTagsList.associateBy { it.id }
                val assignedPeople = txTagIds.mapNotNull { tagsById[it] }.filter { it.type == com.reddy.vittify.data.database.entity.TagType.PERSON }
                val assignedEventTags = txTagIds.mapNotNull { tagsById[it] }.filter { it.type == com.reddy.vittify.data.database.entity.TagType.TAG }
                val ledgerEntries = if (transaction != null) personLedgerRepository.getEntriesForTransactionSync(transaction.id) else emptyList()
                val enrichedReceiptItems = presentation.receiptItems.map { ri ->
                    val rTags = itemTagIdsMap[ri.id].orEmpty().mapNotNull { tagsById[it] }
                    ri.copy(
                        peopleNames = rTags.filter { it.type == com.reddy.vittify.data.database.entity.TagType.PERSON }.map { it.name },
                        tagNames = rTags.filter { it.type == com.reddy.vittify.data.database.entity.TagType.TAG }.map { it.name }
                    )
                }.let { kotlinx.collections.immutable.persistentListOf<ReceiptSplitItemDisplay>().addAll(it) }

                _uiState.update {
                    it.copy(
                        isInitialLoading = false,
                        transaction = transaction,
                        transactionItems = items,
                        accountIconName = accountIconName,
                        primaryCurrency = primaryCurrency,
                        convertedAmount = converted,
                        subscription = subscription,
                        activeSubscriptions = activeSubs,
                        merchantIconSpec = presentation.merchantIconSpec,
                        categoryIconSpec = presentation.categoryIconSpec,
                        subcategoryIconSpec = presentation.subcategoryIconSpec,
                        badgeTone = presentation.badgeTone,
                        amountMoney = presentation.amountMoney,
                        convertedMoney = presentation.convertedMoney,
                        balanceAfterMoney = presentation.balanceAfterMoney,
                        formattedDate = presentation.formattedDate,
                        formattedHour = presentation.formattedHour,
                        formattedMinute = presentation.formattedMinute,
                        isAm = presentation.isAm,
                        formattedNextBillingDate = presentation.formattedNextBillingDate,
                        receiptItems = enrichedReceiptItems,
                        allTags = allTagsList,
                        assignedPeople = assignedPeople,
                        assignedEventTags = assignedEventTags,
                        ledgerEntries = ledgerEntries
                    )
                }
            }
        }
    }

    private suspend fun findLinkedSubscription(transaction: TransactionEntity) {
        val myDeviceId = p2pPreferences.getDeviceId()
        val partnerId = p2pPreferences.getPartnerUserId()
        val txIsPartner = com.reddy.vittify.data.sync.model.isPartnerOwnerRecord(transaction.ownerId, myDeviceId, partnerId)
        val linked = if (transaction.isRecurring || transaction.subscriptionId != null) {
            withContext(Dispatchers.IO) {
                subscriptionRepository.matchTransactionToSubscription(
                    merchantName = transaction.merchantName,
                    amount = transaction.amount,
                    explicitSubscriptionId = transaction.subscriptionId,
                    targetOwnerId = transaction.ownerId
                )
            }
        } else null
        val activeSubs = withContext(Dispatchers.IO) {
            subscriptionRepository.getActiveSubscriptionsList().filter { sub ->
                if (txIsPartner) sub.ownerId == transaction.ownerId
                else com.reddy.vittify.data.sync.model.isLocalOwnerRecord(sub.ownerId, myDeviceId, partnerId)
            }
        }
        _uiState.update { it.copy(subscription = linked, activeSubscriptions = activeSubs) }
    }

    private suspend fun calculateConvertedAmount(transaction: TransactionEntity) {
        val primaryCurrency = _uiState.value.primaryCurrency
        val converted = if (
            transaction.currency.isNotEmpty() &&
            !transaction.currency.equals(primaryCurrency, ignoreCase = true)
        ) {
            withContext(Dispatchers.IO) {
                currencyConversionService.convertAmount(
                    amount = transaction.amount,
                    fromCurrency = transaction.currency,
                    toCurrency = primaryCurrency
                )
            }
        } else null
        _uiState.update { it.copy(convertedAmount = converted) }
    }

    fun enterEditMode() {
        val currentTransaction = _uiState.value.transaction
        if (currentTransaction != null && !com.reddy.vittify.data.sync.model.canEditOwnerRecord(
                recordOwnerId = currentTransaction.ownerId,
                myDeviceId = p2pPreferences.getDeviceId(),
                partnerDeviceId = p2pPreferences.getPartnerUserId(),
                partnerAllowsEditData = p2pPreferences.isPartnerAllowsEditData()
            )
        ) {
            _uiState.update { it.copy(errorMessage = "Partner has disabled editing shared transactions") }
            return
        }
        val billingCycle = currentTransaction?.billingCycle

        var isCustom = false
        var count = 1
        var unit = "month"
        var endDate: LocalDate? = null

        if (billingCycle?.startsWith("custom_") == true) {
            isCustom = true
            val parts = billingCycle.split("_")
            count = parts.getOrNull(1)?.toIntOrNull() ?: 1
            unit = parts.getOrNull(2) ?: "month"
            val endDateStr = parts.getOrNull(3)
            if (endDateStr != null && endDateStr != "forever") {
                endDate = try { LocalDate.parse(endDateStr) } catch (_: Exception) { null }
            }
        }

        _uiState.update { state ->
            val tagsById = state.allTags.associateBy { it.id }
            val existingDebt = state.ledgerEntries.firstOrNull {
                it.transactionItemId == null &&
                    (it.direction == com.reddy.vittify.data.database.entity.LedgerDirection.LENT ||
                        it.direction == com.reddy.vittify.data.database.entity.LedgerDirection.BORROWED)
            }
            val existingSettle = state.ledgerEntries.firstOrNull {
                it.direction == com.reddy.vittify.data.database.entity.LedgerDirection.SETTLEMENT_RECEIVED ||
                    it.direction == com.reddy.vittify.data.database.entity.LedgerDirection.SETTLEMENT_PAID
            }
            state.copy(
                editableTransaction = state.transaction?.copy(),
                isEditMode = true,
                errorMessage = null,
                editableLinkedSubscription = state.subscription,
                createNewSubscriptionFromEdit = false,
                isCustomCycle = isCustom,
                customCycleCount = count,
                customCycleUnit = unit,
                customCycleEndDate = endDate,
                editableItems = state.transactionItems.map { it.copy() },
                editablePeopleIds = state.assignedPeople.map { it.id }.toSet(),
                editableEventTagIds = state.assignedEventTags.map { it.id }.toSet(),
                editableDebtMode = com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode.fromLedgerDirection(existingDebt?.direction),
                editableSettleWithPersonId = existingSettle?.personTagId,
                editableItemPeopleIds = emptyMap(),
                editableItemEventTagIds = emptyMap(),
                editableItemDebtModes = emptyMap(),
                isTransferLabelAuto = false,
                transferExchangeRate = null,
                transferTargetAmount = currentTransaction?.targetAmount,
                isLoadingTransferRate = false
            )
        }
        updateTransferRateCalculation()
        _uiState.value.transaction?.let { txn ->
            _editableAttachments.value = attachmentService.parseAttachments(txn.attachments)
            viewModelScope.launch {
                val (itemPeople, itemTags, itemDebts) = withContext(Dispatchers.IO) {
                    val items = transactionRepository.getItemsForTransactionSync(txn.id)
                    val tagsById = tagRepository.getAllTagsSync().associateBy { it.id }
                    val itemTagMap = tagRepository.getItemTagsMapForTransactionSync(txn.id)
                    val entries = personLedgerRepository.getEntriesForTransactionSync(txn.id)
                    val pMap = mutableMapOf<Int, Set<Long>>()
                    val tMap = mutableMapOf<Int, Set<Long>>()
                    val dMap = mutableMapOf<Int, com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode>()
                    items.forEachIndexed { idx, item ->
                        val tagIds = itemTagMap[item.id].orEmpty()
                        pMap[idx] = tagIds.filter { tagsById[it]?.type == com.reddy.vittify.data.database.entity.TagType.PERSON }.toSet()
                        tMap[idx] = tagIds.filter { tagsById[it]?.type == com.reddy.vittify.data.database.entity.TagType.TAG }.toSet()
                        val debtEntry = entries.firstOrNull {
                            it.transactionItemId == item.id &&
                                (it.direction == com.reddy.vittify.data.database.entity.LedgerDirection.LENT ||
                                    it.direction == com.reddy.vittify.data.database.entity.LedgerDirection.BORROWED)
                        }
                        dMap[idx] = com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode.fromLedgerDirection(debtEntry?.direction)
                    }
                    Triple(pMap, tMap, dMap)
                }
                _uiState.update {
                    it.copy(
                        editableItemPeopleIds = itemPeople,
                        editableItemEventTagIds = itemTags,
                        editableItemDebtModes = itemDebts
                    )
                }
            }
            viewModelScope.launch {
                val (matches, rows) = withContext(Dispatchers.Default) {
                    val found = transactionRepository.getTransactionsByMerchantContains(
                        txn.merchantName,
                        txn.id
                    )
                    found to mapMatchRows(found)
                }
                _uiState.update {
                    it.copy(
                        existingTransactionCount = matches.size,
                        matchedTransactions = matches,
                        matchedRows = rows,
                        selectedMatchIds = matches.map { m -> m.id }.toSet()
                    )
                }
            }
        }
    }

    private fun mapMatchRows(transactions: List<TransactionEntity>) = transactions.map { tx ->
        MatchPreviewRowUiModel(
            transaction = tx,
            formattedDate = tx.dateTime.format(MATCH_DATE_FORMATTER),
            money = MoneyFormatter.forTransaction(tx.amount, tx.currency, tx.transactionType)
        )
    }.toImmutableList()

    fun exitEditMode() {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                editableTransaction = null,
                isEditMode = false,
                errorMessage = null,
                applyToAllFromMerchant = false,
                updateExistingTransactions = false,
                existingTransactionCount = 0,
                matchedTransactions = emptyList(),
                matchedRows = kotlinx.collections.immutable.persistentListOf(),
                selectedMatchIds = emptySet(),
                matchSearchQuery = "",
                matchSearchResults = emptyList(),
                matchSearchRows = kotlinx.collections.immutable.persistentListOf(),
                editableItems = emptyList(),
                editableLinkedSubscription = null,
                createNewSubscriptionFromEdit = false
            )
        }
        _editableAttachments.value = emptyList()
    }

    fun toggleApplyToAllFromMerchant() {
        _uiState.update { it.copy(applyToAllFromMerchant = !it.applyToAllFromMerchant) }
    }

    fun toggleUpdateExistingTransactions() {
        _uiState.update { it.copy(updateExistingTransactions = !it.updateExistingTransactions) }
    }

    fun showMatchPreviewSheet() {
        _uiState.update { it.copy(showMatchPreviewSheet = true) }
    }

    fun hideMatchPreviewSheet() {
        _uiState.update { it.copy(showMatchPreviewSheet = false) }
    }

    fun toggleMatchSelection(transactionId: Long) {
        val current = _uiState.value.selectedMatchIds
        val updated = if (current.contains(transactionId)) current - transactionId else current + transactionId
        _uiState.update { it.copy(selectedMatchIds = updated) }
    }

    fun selectAllMatches() {
        val allIds = _uiState.value.matchedTransactions.map { it.id }.toSet()
        _uiState.update { it.copy(selectedMatchIds = allIds) }
    }

    fun deselectAllMatches() {
        _uiState.update { it.copy(selectedMatchIds = emptySet()) }
    }

    fun addTransactionToMatchList(transaction: TransactionEntity) {
        val current = _uiState.value.matchedTransactions
        if (current.any { it.id == transaction.id }) return
        val updated = current + transaction
        val row = MatchPreviewRowUiModel(
            transaction = transaction,
            formattedDate = transaction.dateTime.format(MATCH_DATE_FORMATTER),
            money = MoneyFormatter.forTransaction(
                transaction.amount,
                transaction.currency,
                transaction.transactionType
            )
        )
        _uiState.update { state ->
            state.copy(
                matchedTransactions = updated,
                matchedRows = (state.matchedRows + row).toImmutableList(),
                selectedMatchIds = state.selectedMatchIds + transaction.id,
                matchSearchQuery = "",
                matchSearchResults = emptyList(),
                matchSearchRows = kotlinx.collections.immutable.persistentListOf()
            )
        }
    }

    fun updateMatchSearchQuery(query: String) {
        _uiState.update { it.copy(matchSearchQuery = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update {
                it.copy(
                    matchSearchResults = emptyList(),
                    matchSearchRows = kotlinx.collections.immutable.persistentListOf()
                )
            }
            return
        }
        searchJob = viewModelScope.launch {
            delay(250)
            try {
                val (filtered, rows) = withContext(Dispatchers.Default) {
                    val results = transactionRepository.searchTransactionsList(query)
                    val existingIds = _uiState.value.matchedTransactions.map { it.id }.toSet()
                    val currentId = _uiState.value.transaction?.id ?: -1L
                    val list = results.filter { it.id !in existingIds && it.id != currentId }
                    list to mapMatchRows(list)
                }
                _uiState.update {
                    it.copy(
                        matchSearchResults = filtered,
                        matchSearchRows = rows
                    )
                }
            } catch (_: Exception) {
            }
        }
    }

    fun applyToSelectedMatches() {
        val state = _uiState.value
        val category = state.editableTransaction?.category ?: return
        val ids = state.selectedMatchIds
        if (ids.isEmpty()) return

        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val toUpdate = state.matchedTransactions
                        .filter { it.id in ids }
                        .map { it.copy(category = category) }
                    toUpdate.forEach { transactionRepository.updateTransaction(it) }
                }
                _uiState.update { it.copy(showMatchPreviewSheet = false) }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Failed to update transactions: ${e.message}") }
            }
        }
    }

    fun updateMerchantName(name: String) {
        _uiState.update {
            it.copy(
                editableTransaction = it.editableTransaction?.copy(merchantName = name),
                isTransferLabelAuto = false
            )
        }
        validateMerchantName(name)
    }

    fun updateAmount(amountStr: String) {
        if (_uiState.value.editableItems.isNotEmpty()) return
        val amount = amountStr.toBigDecimalOrNull()
        if (amount != null && amount > BigDecimal.ZERO) {
            _uiState.update { it.copy(editableTransaction = it.editableTransaction?.copy(amount = amount), errorMessage = null) }
            updateTransferRateCalculation()
        } else if (amountStr.isNotEmpty()) {
            _uiState.update { it.copy(errorMessage = "Amount must be a positive number") }
        }
    }

    fun updateTransactionType(type: TransactionType) {
        _uiState.update { state ->
            val current = state.editableTransaction
            val switchingToTransfer = type == TransactionType.TRANSFER
            val switchingFromTransfer = current?.transactionType == TransactionType.TRANSFER && !switchingToTransfer
            val autoLabel = if (switchingToTransfer) {
                buildTransferLabel(selectedAccount.value, targetAccount.value)
            } else {
                null
            }
            val nextMerchant = when {
                current == null -> ""
                switchingToTransfer && (current.merchantName.isBlank() || state.isTransferLabelAuto) ->
                    autoLabel ?: current.merchantName
                switchingFromTransfer && state.isTransferLabelAuto -> ""
                else -> current.merchantName
            }
            val nextAuto = when {
                switchingToTransfer && ((current?.merchantName.isNullOrBlank()) || state.isTransferLabelAuto) ->
                    !autoLabel.isNullOrBlank()
                switchingFromTransfer && state.isTransferLabelAuto -> false
                else -> state.isTransferLabelAuto
            }
            val nextCategory = defaultCategoryForType(type, if (switchingToTransfer) current?.toAccount else null)
            val supportsSubscription = type == TransactionType.EXPENSE || type == TransactionType.CREDIT
            state.copy(
                editableTransaction = current?.copy(
                    transactionType = type,
                    category = nextCategory,
                    subcategory = null,
                    merchantName = nextMerchant,
                    toAccount = if (!switchingToTransfer) null else current.toAccount,
                    toAccountId = if (!switchingToTransfer) null else current.toAccountId,
                    targetAmount = if (!switchingToTransfer) null else current.targetAmount,
                    isRecurring = if (supportsSubscription) current.isRecurring else false,
                    subscriptionId = if (supportsSubscription) current.subscriptionId else null,
                    billingCycle = if (supportsSubscription) current.billingCycle else null
                ),
                isTransferLabelAuto = nextAuto,
                editableLinkedSubscription = if (supportsSubscription) state.editableLinkedSubscription else null,
                createNewSubscriptionFromEdit = if (supportsSubscription) state.createNewSubscriptionFromEdit else false,
                isCustomCycle = if (supportsSubscription) state.isCustomCycle else false,
                errorMessage = null
            )
        }
        updateTransferRateCalculation()
    }

    private fun defaultCategoryForType(type: TransactionType, targetLast4: String?): String = when (type) {
        TransactionType.INCOME -> "Salary"
        TransactionType.EXPENSE -> "Miscellaneous"
        TransactionType.CREDIT -> "Credit Bill"
        TransactionType.TRANSFER -> if (targetLast4 == "wallet") "Cash Withdrawal" else "Self Transfer"
        TransactionType.INVESTMENT -> "Investment"
        TransactionType.BALANCE_UPDATE -> "Miscellaneous"
        TransactionType.INITIAL_BALANCE -> "Initial Balance"
    }

    private suspend fun computeTargetAmountForTransfer(
        amount: BigDecimal,
        fromCurrency: String,
        toAccountId: String?,
        toAccountLast4: String?,
        date: LocalDate,
        fallbackAmount: BigDecimal? = null
    ): BigDecimal? {
        val toAcc = if (!toAccountId.isNullOrBlank()) {
            accountBalanceRepository.getAccountById(toAccountId)
        } else {
            toAccountLast4?.ifBlank { null }?.let { accountBalanceRepository.getAccountByLast4(it) }
        }
        return if (toAcc != null && !toAcc.currency.equals(fromCurrency, ignoreCase = true)) {
            currencyConversionService.convertAmountOrNull(
                amount = amount,
                fromCurrency = fromCurrency,
                toCurrency = toAcc.currency,
                date = date
            ) ?: fallbackAmount
        } else {
            amount
        }
    }

    fun addAttachment(path: String) {
        _editableAttachments.update { it + path }
    }

    fun removeAttachment(path: String) {
        _editableAttachments.update { it - path }
        viewModelScope.launch(Dispatchers.IO) {
            attachmentService.deleteAttachment(path)
        }
    }

    fun saveSubcategory(
        categoryId: Long,
        name: String,
        iconResId: Int,
        iconName: String,
        color: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                subcategoryRepository.createSubcategory(
                    categoryId = categoryId,
                    name = name,
                    iconResId = iconResId,
                    iconName = iconName,
                    color = color
                )
            } catch (e: Exception) {
                Log.e("TransactionDetailVM", "Error saving subcategory", e)
            }
        }
    }

    fun updateCategory(category: String, subcategory: String? = null) {
        viewModelScope.launch {
            val useCatAsMerchant = userPreferencesRepository.useCategoryAsMerchant.first()
            _uiState.update { state ->
                val current = state.editableTransaction ?: return@update state
                val effectiveCategory = category.ifEmpty { "Miscellaneous" }
                val effectiveSub = subcategory?.takeIf { it.isNotBlank() }
                val newMerchant = if (useCatAsMerchant && current.transactionType != TransactionType.TRANSFER) {
                    val preferred = effectiveSub ?: effectiveCategory
                    if (preferred.isNotBlank()) preferred else current.merchantName
                } else {
                    current.merchantName
                }
                state.copy(
                    editableTransaction = current.copy(
                        category = effectiveCategory,
                        subcategory = effectiveSub,
                        merchantName = newMerchant
                    )
                )
            }
        }
    }

    fun updateSubcategory(subcategory: String?) {
        viewModelScope.launch {
            val useCatAsMerchant = userPreferencesRepository.useCategoryAsMerchant.first()
            _uiState.update { state ->
                val current = state.editableTransaction ?: return@update state
                val newMerchant = if (useCatAsMerchant && !subcategory.isNullOrBlank()) {
                    subcategory
                } else if (useCatAsMerchant && current.category.isNotBlank()) {
                    current.category
                } else {
                    current.merchantName
                }
                state.copy(
                    editableTransaction = current.copy(
                        subcategory = subcategory,
                        merchantName = newMerchant
                    )
                )
            }
        }
    }

    fun updateDateTime(dateTime: LocalDateTime) {
        _uiState.update { it.copy(editableTransaction = it.editableTransaction?.copy(dateTime = dateTime)) }
        updateTransferRateCalculation()
    }

    fun updateDescription(description: String?) {
        _uiState.update {
            it.copy(
                editableTransaction = it.editableTransaction?.copy(
                    description = if (description.isNullOrEmpty()) null else description
                )
            )
        }
    }

    fun linkToExistingSubscription(subscription: SubscriptionEntity) {
        _uiState.update { state ->
            val current = state.editableTransaction
            state.copy(
                editableTransaction = current?.copy(
                    isRecurring = true,
                    subscriptionId = subscription.id,
                    billingCycle = subscription.billingCycle ?: current.billingCycle ?: "Monthly"
                ),
                editableLinkedSubscription = subscription,
                createNewSubscriptionFromEdit = false,
                isCustomCycle = false
            )
        }
    }

    fun markCreateNewSubscriptionFromEdit(billingCycle: String) {
        _uiState.update { state ->
            val current = state.editableTransaction
            state.copy(
                editableTransaction = current?.copy(
                    isRecurring = true,
                    subscriptionId = null,
                    billingCycle = billingCycle
                ),
                editableLinkedSubscription = null,
                createNewSubscriptionFromEdit = true,
                isCustomCycle = false
            )
        }
    }

    fun markCreateNewSubscriptionCustom(count: Int, unit: String) {
        val safeCount = count.coerceIn(1, 365)
        val encoded = "custom_${safeCount}_${unit}_forever"
        _uiState.update { state ->
            val current = state.editableTransaction
            state.copy(
                editableTransaction = current?.copy(
                    isRecurring = true,
                    subscriptionId = null,
                    billingCycle = encoded
                ),
                editableLinkedSubscription = null,
                createNewSubscriptionFromEdit = true,
                isCustomCycle = true,
                customCycleCount = safeCount,
                customCycleUnit = unit,
                customCycleEndDate = null
            )
        }
    }

    fun unlinkSubscription() {
        _uiState.update { state ->
            state.copy(
                editableTransaction = state.editableTransaction?.copy(
                    isRecurring = false,
                    subscriptionId = null,
                    billingCycle = null
                ),
                editableLinkedSubscription = null,
                createNewSubscriptionFromEdit = false,
                isCustomCycle = false
            )
        }
    }

    fun updateTransactionAccount(account: AccountBalanceEntity?) {
        _uiState.update { state ->
            val current = state.editableTransaction
            val isTransfer = current?.transactionType == TransactionType.TRANSFER
            val autoLabel = if (isTransfer && (current?.merchantName.isNullOrBlank() || state.isTransferLabelAuto)) {
                buildTransferLabel(account, targetAccount.value)
            } else {
                null
            }
            state.copy(
                editableTransaction = current?.copy(
                    accountId = account?.id,
                    fromAccountId = account?.id,
                    fromAccount = account?.accountLast4,
                    currency = account?.currency ?: current.currency,
                    merchantName = autoLabel ?: current.merchantName
                ),
                accountIconName = account?.iconName,
                isTransferLabelAuto = if (autoLabel != null) true else state.isTransferLabelAuto
            )
        }
        updateTransferRateCalculation()
    }

    fun updateTransactionTargetAccount(account: AccountBalanceEntity?) {
        _uiState.update { state ->
            val current = state.editableTransaction
            val isTransfer = current?.transactionType == TransactionType.TRANSFER
            val autoLabel = if (isTransfer && (current?.merchantName.isNullOrBlank() || state.isTransferLabelAuto)) {
                buildTransferLabel(selectedAccount.value, account)
            } else {
                null
            }
            val nextCategory = if (isTransfer) {
                if (account?.accountLast4 == "wallet") "Cash Withdrawal" else "Self Transfer"
            } else {
                current?.category ?: "Miscellaneous"
            }
            state.copy(
                editableTransaction = current?.copy(
                    toAccount = account?.accountLast4,
                    toAccountId = account?.id,
                    category = nextCategory,
                    merchantName = autoLabel ?: current.merchantName
                ),
                isTransferLabelAuto = if (autoLabel != null) true else state.isTransferLabelAuto
            )
        }
        updateTransferRateCalculation()
    }

    fun swapTransferAccounts() {
        val oldSource = selectedAccount.value
        val oldTarget = targetAccount.value
        _uiState.update { state ->
            val current = state.editableTransaction ?: return@update state
            val isTransfer = current.transactionType == TransactionType.TRANSFER
            val autoLabel = if (isTransfer && (current.merchantName.isBlank() || state.isTransferLabelAuto)) {
                buildTransferLabel(oldTarget, oldSource)
            } else {
                null
            }
            state.copy(
                editableTransaction = current.copy(
                    accountId = oldTarget?.id,
                    fromAccountId = oldTarget?.id,
                    fromAccount = oldTarget?.accountLast4,
                    currency = oldTarget?.currency ?: current.currency,
                    toAccountId = oldSource?.id,
                    toAccount = oldSource?.accountLast4,
                    merchantName = autoLabel ?: current.merchantName
                ),
                accountIconName = oldTarget?.iconName,
                isTransferLabelAuto = if (autoLabel != null) true else state.isTransferLabelAuto
            )
        }
        updateTransferRateCalculation()
    }

    private fun buildTransferLabel(
        source: AccountBalanceEntity?,
        target: AccountBalanceEntity?
    ): String? {
        if (source == null || target == null) return null
        val isCashWithdrawal = target.isWallet || target.accountLast4.equals("wallet", ignoreCase = true)
        return if (isCashWithdrawal) {
            "Cash Withdrawal"
        } else {
            "${source.bankName} → ${target.bankName}"
        }
    }

    private fun resolveEditableSourceAccount(txn: TransactionEntity): AccountBalanceEntity? {
        val accounts = availableAccounts.value
        return txn.accountId?.let { id -> accounts.firstOrNull { it.id == id } }
            ?: txn.fromAccountId?.let { id -> accounts.firstOrNull { it.id == id } }
            ?: txn.fromAccount?.let { last4 -> accounts.firstOrNull { it.accountLast4 == last4 } }
            ?: selectedAccount.value
    }

    private fun resolveEditableTargetAccount(txn: TransactionEntity): AccountBalanceEntity? {
        val accounts = availableAccounts.value
        return txn.toAccountId?.let { id -> accounts.firstOrNull { it.id == id } }
            ?: txn.toAccount?.let { last4 -> accounts.firstOrNull { it.accountLast4 == last4 } }
            ?: targetAccount.value
    }

    private fun updateTransferRateCalculation() {
        transferRateJob?.cancel()
        val state = _uiState.value
        val txn = state.editableTransaction
        if (txn == null || txn.transactionType != TransactionType.TRANSFER) {
            _uiState.update { it.copy(transferExchangeRate = null, transferTargetAmount = null, isLoadingTransferRate = false) }
            return
        }
        val fromAcc = resolveEditableSourceAccount(txn)
        val toAcc = resolveEditableTargetAccount(txn)
        if (fromAcc == null || toAcc == null) {
            _uiState.update { it.copy(transferExchangeRate = null, transferTargetAmount = null, isLoadingTransferRate = false) }
            return
        }
        val fromCurrency = fromAcc.currency
        val toCurrency = toAcc.currency
        val amount = txn.amount
        if (fromCurrency.equals(toCurrency, ignoreCase = true)) {
            _uiState.update {
                it.copy(
                    transferExchangeRate = BigDecimal.ONE,
                    transferTargetAmount = amount,
                    isLoadingTransferRate = false
                )
            }
            return
        }
        _uiState.update { it.copy(isLoadingTransferRate = true) }
        val targetDate = txn.dateTime.toLocalDate()
        transferRateJob = viewModelScope.launch {
            try {
                val rate = withContext(Dispatchers.IO) {
                    currencyConversionService.getExchangeRate(
                        fromCurrency = fromCurrency,
                        toCurrency = toCurrency,
                        date = targetDate
                    )
                }
                val calculated = rate?.let { amount.multiply(it).setScale(2, java.math.RoundingMode.HALF_UP) } ?: amount
                _uiState.update {
                    it.copy(
                        transferExchangeRate = rate,
                        transferTargetAmount = calculated,
                        isLoadingTransferRate = false
                    )
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoadingTransferRate = false) }
            }
        }
    }

    fun updateEditableSettleWithPerson(personId: Long?) {
        _uiState.update {
            it.copy(
                editableSettleWithPersonId = personId,
                editableDebtMode = if (personId != null) {
                    com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode.NONE
                } else {
                    it.editableDebtMode
                }
            )
        }
    }

    fun updateEditablePeople(personIds: Set<Long>) {
        _uiState.update { state ->
            state.copy(
                editablePeopleIds = personIds,
                editableDebtMode = if (personIds.isEmpty()) com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode.NONE else state.editableDebtMode,
                editableSettleWithPersonId = state.editableSettleWithPersonId?.takeIf { it in personIds }
            )
        }
    }

    fun updateEditableEventTags(tagIds: Set<Long>) {
        _uiState.update { it.copy(editableEventTagIds = tagIds) }
    }

    fun updateEditableDebtMode(mode: com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode) {
        _uiState.update { it.copy(editableDebtMode = mode, editableSettleWithPersonId = null) }
    }

    fun updateEditableItemPeople(index: Int, personIds: Set<Long>) {
        _uiState.update { state ->
            val pMap = state.editableItemPeopleIds.toMutableMap()
            pMap[index] = personIds
            val dMap = state.editableItemDebtModes.toMutableMap()
            if (personIds.isEmpty()) dMap[index] = com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode.NONE
            state.copy(editableItemPeopleIds = pMap, editableItemDebtModes = dMap)
        }
    }

    fun updateEditableItemEventTags(index: Int, tagIds: Set<Long>) {
        _uiState.update { state ->
            val tMap = state.editableItemEventTagIds.toMutableMap()
            tMap[index] = tagIds
            state.copy(editableItemEventTagIds = tMap)
        }
    }

    fun updateEditableItemDebtMode(index: Int, mode: com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode) {
        _uiState.update { state ->
            val dMap = state.editableItemDebtModes.toMutableMap()
            dMap[index] = mode
            state.copy(editableItemDebtModes = dMap)
        }
    }

    fun quickCreateTag(name: String, type: com.reddy.vittify.data.database.entity.TagType, onCreated: (com.reddy.vittify.data.database.entity.TagEntity) -> Unit) {
        viewModelScope.launch {
            val tag = tagRepository.getOrCreateTag(name, type)
            if (tag != null) {
                val refreshed = tagRepository.getAllTagsSync()
                _uiState.update { it.copy(allTags = refreshed) }
                onCreated(tag)
            }
        }
    }

    fun addEditableItem() {
        val state = _uiState.value
        val currentItems = state.editableItems
        val newIndex = currentItems.size
        val transactionId = state.transaction?.id ?: 0L
        val newItem = TransactionItemEntity(
            transactionId = transactionId,
            name = "",
            amount = BigDecimal.ZERO,
            category = state.editableTransaction?.category ?: "Miscellaneous"
        )
        val pMap = state.editableItemPeopleIds.toMutableMap()
        val tMap = state.editableItemEventTagIds.toMutableMap()
        val dMap = state.editableItemDebtModes.toMutableMap()
        if (state.editablePeopleIds.isNotEmpty() && !pMap.containsKey(newIndex)) pMap[newIndex] = state.editablePeopleIds
        if (state.editableEventTagIds.isNotEmpty() && !tMap.containsKey(newIndex)) tMap[newIndex] = state.editableEventTagIds
        if (state.editableDebtMode != com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode.NONE && !dMap.containsKey(newIndex)) {
            dMap[newIndex] = state.editableDebtMode
        }
        _uiState.update {
            it.copy(
                editableItems = currentItems + newItem,
                editableItemPeopleIds = pMap,
                editableItemEventTagIds = tMap,
                editableItemDebtModes = dMap
            )
        }
    }

    fun updateEditableItem(index: Int, updatedItem: TransactionItemEntity) {
        val currentItems = _uiState.value.editableItems.toMutableList()
        if (index in currentItems.indices) {
            currentItems[index] = updatedItem
            _uiState.update { it.copy(editableItems = currentItems) }
            recalculateTotalFromItems()
        }
    }

    fun removeEditableItem(index: Int) {
        val currentItems = _uiState.value.editableItems.toMutableList()
        if (index in currentItems.indices) {
            currentItems.removeAt(index)
            _uiState.update { state ->
                val currentTxn = state.editableTransaction
                val updatedTxn = when {
                    currentTxn == null -> null
                    currentItems.size == 1 && currentTxn.category == "Split" -> {
                        val remaining = currentItems.first()
                        val fallbackCat = remaining.category.ifBlank {
                            defaultCategoryForType(currentTxn.transactionType, currentTxn.toAccount)
                        }
                        currentTxn.copy(category = fallbackCat, subcategory = remaining.subcategory)
                    }
                    currentItems.isEmpty() && currentTxn.category == "Split" -> {
                        currentTxn.copy(
                            category = defaultCategoryForType(currentTxn.transactionType, currentTxn.toAccount),
                            subcategory = null
                        )
                    }
                    else -> currentTxn
                }
                fun <V> shiftDown(map: Map<Int, V>): Map<Int, V> = buildMap {
                    map.forEach { (k, v) ->
                        when {
                            k < index -> put(k, v)
                            k > index -> put(k - 1, v)
                        }
                    }
                }
                state.copy(
                    editableItems = currentItems,
                    editableTransaction = updatedTxn,
                    editableItemPeopleIds = shiftDown(state.editableItemPeopleIds),
                    editableItemEventTagIds = shiftDown(state.editableItemEventTagIds),
                    editableItemDebtModes = shiftDown(state.editableItemDebtModes)
                )
            }
            recalculateTotalFromItems()
        }
    }

    private fun recalculateTotalFromItems() {
        val items = _uiState.value.editableItems
        if (items.isNotEmpty()) {
            val total = items.fold(BigDecimal.ZERO) { acc, item -> acc + item.amount }
            _uiState.update { it.copy(editableTransaction = it.editableTransaction?.copy(amount = total)) }
        }
    }

    fun saveChanges() {
        val state = _uiState.value
        if (state.isSaving) return
        val baseSave = state.editableTransaction ?: return
        if (!com.reddy.vittify.data.sync.model.canEditOwnerRecord(
                recordOwnerId = baseSave.ownerId,
                myDeviceId = p2pPreferences.getDeviceId(),
                partnerDeviceId = p2pPreferences.getPartnerUserId(),
                partnerAllowsEditData = p2pPreferences.isPartnerAllowsEditData()
            )
        ) {
            _uiState.update { it.copy(errorMessage = "Partner has disabled editing shared transactions") }
            return
        }
        val toSave = if (state.editableItems.isNotEmpty()) {
            if (state.editableItems.any { it.amount <= BigDecimal.ZERO }) {
                _uiState.update { it.copy(errorMessage = "Each split item must have a positive amount") }
                return
            }
            val itemsTotal = state.editableItems.fold(BigDecimal.ZERO) { acc, item -> acc + item.amount }
            baseSave.copy(amount = itemsTotal)
        } else {
            baseSave
        }

        val isTransferSave = toSave.transactionType == TransactionType.TRANSFER
        val effectiveMerchantName = if (isTransferSave && toSave.merchantName.isBlank()) {
            buildTransferLabel(selectedAccount.value, targetAccount.value).orEmpty()
        } else {
            toSave.merchantName
        }

        if (effectiveMerchantName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Title is required") }
            return
        }

        if (toSave.amount <= BigDecimal.ZERO) {
            _uiState.update { it.copy(errorMessage = "Amount must be positive") }
            return
        }

        if (isTransferSave) {
            val sourceId = toSave.fromAccountId ?: toSave.accountId ?: selectedAccount.value?.id
            val targetId = toSave.toAccountId ?: targetAccount.value?.id
            if (sourceId == null && toSave.fromAccount.isNullOrBlank()) {
                _uiState.update { it.copy(errorMessage = "Please select a source account for transfer") }
                return
            }
            if (targetId == null && toSave.toAccount.isNullOrBlank()) {
                _uiState.update { it.copy(errorMessage = "Please select a target account for transfer") }
                return
            }
            val sameAccount = (sourceId != null && targetId != null && sourceId == targetId) ||
                (sourceId == null && targetId == null && !toSave.fromAccount.isNullOrBlank() && toSave.fromAccount == toSave.toAccount)
            if (sameAccount) {
                _uiState.update { it.copy(errorMessage = "Source and target accounts cannot be the same") }
                return
            }
        } else {
            val sourceId = toSave.accountId ?: toSave.fromAccountId ?: selectedAccount.value?.id
            if (availableAccounts.value.isNotEmpty() && sourceId == null && toSave.fromAccount.isNullOrBlank()) {
                _uiState.update { it.copy(errorMessage = "Please select an account") }
                return
            }
            if (state.editableItems.size <= 1 && toSave.category.isBlank()) {
                _uiState.update { it.copy(errorMessage = "Please select a category") }
                return
            }
        }

        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val normalizedTransaction = withContext(Dispatchers.IO) {
                    val finalBillingCycle = if (state.isCustomCycle) {
                        val endDateStr = state.customCycleEndDate?.toString() ?: "forever"
                        "custom_${state.customCycleCount}_${state.customCycleUnit}_$endDateStr"
                    } else toSave.billingCycle

                    val originalTransaction = state.transaction ?: transactionRepository.getTransactionById(toSave.id)
                    val isTransfer = toSave.transactionType == TransactionType.TRANSFER
                    val isExpenseOrCredit = toSave.transactionType == TransactionType.EXPENSE ||
                        toSave.transactionType == TransactionType.CREDIT

                    val finalTargetAmount = if (isTransfer) {
                        val transferInputsChanged = originalTransaction == null ||
                            originalTransaction.transactionType != TransactionType.TRANSFER ||
                            originalTransaction.amount.compareTo(toSave.amount) != 0 ||
                            !originalTransaction.currency.equals(toSave.currency, ignoreCase = true) ||
                            originalTransaction.toAccountId != toSave.toAccountId ||
                            originalTransaction.toAccount != toSave.toAccount

                        if (!transferInputsChanged && originalTransaction.targetAmount != null) {
                            originalTransaction.targetAmount
                        } else {
                            computeTargetAmountForTransfer(
                                amount = toSave.amount,
                                fromCurrency = toSave.currency,
                                toAccountId = toSave.toAccountId,
                                toAccountLast4 = toSave.toAccount,
                                date = toSave.dateTime.toLocalDate(),
                                fallbackAmount = if (!transferInputsChanged) originalTransaction?.targetAmount else null
                            )
                        }
                    } else null

                    val stableUuid = if (toSave.uuid.isBlank()) UUID.randomUUID().toString() else toSave.uuid
                    val finalCategory = when {
                        isTransfer -> if (toSave.toAccount == "wallet") "Cash Withdrawal" else "Self Transfer"
                        state.editableItems.size > 1 -> "Split"
                        else -> toSave.category
                    }
                    val finalSubcategory = if (isTransfer || state.editableItems.size > 1) null else toSave.subcategory
                    val normalizedMerchant = normalizeMerchantName(effectiveMerchantName)

                    var resolvedSubscriptionId = if (isExpenseOrCredit) toSave.subscriptionId else null
                    var resolvedBillingCycle = if (isExpenseOrCredit) finalBillingCycle else null
                    var resolvedIsRecurring = isExpenseOrCredit &&
                        (toSave.isRecurring || resolvedSubscriptionId != null || state.createNewSubscriptionFromEdit)

                    if (isExpenseOrCredit && state.createNewSubscriptionFromEdit) {
                        val bankName = toSave.accountId?.let { id -> accountBalanceRepository.getAccountById(id)?.bankName } ?: "Manual"
                        val txnDate = toSave.dateTime.toLocalDate()
                        val nextPaymentDate = SubscriptionUtils.calculateNextPaymentDate(txnDate, resolvedBillingCycle)
                        val newSub = SubscriptionEntity(
                            merchantName = normalizedMerchant,
                            amount = toSave.amount,
                            nextPaymentDate = nextPaymentDate,
                            lastPaidDate = txnDate,
                            state = SubscriptionState.ACTIVE,
                            bankName = bankName,
                            category = finalCategory,
                            subcategory = finalSubcategory,
                            currency = toSave.currency,
                            billingCycle = resolvedBillingCycle,
                            createdAt = LocalDateTime.now(),
                            updatedAt = LocalDateTime.now()
                        )
                        resolvedSubscriptionId = subscriptionRepository.insertSubscription(newSub)
                        resolvedIsRecurring = true
                    } else if (isExpenseOrCredit && resolvedSubscriptionId != null) {
                        val linkedSub = state.editableLinkedSubscription
                            ?: subscriptionRepository.getSubscriptionById(resolvedSubscriptionId)
                        if (linkedSub != null) {
                            resolvedBillingCycle = linkedSub.billingCycle ?: resolvedBillingCycle
                            resolvedIsRecurring = true
                            subscriptionRepository.updateNextPaymentDateAfterCharge(
                                subscriptionId = linkedSub.id,
                                chargeDate = toSave.dateTime.toLocalDate()
                            )
                        }
                    }

                    val updatedTxn = toSave.copy(
                        category = finalCategory,
                        subcategory = finalSubcategory,
                        merchantName = normalizedMerchant,
                        isRecurring = resolvedIsRecurring,
                        subscriptionId = resolvedSubscriptionId,
                        billingCycle = resolvedBillingCycle,
                        toAccount = if (isTransfer) toSave.toAccount else null,
                        toAccountId = if (isTransfer) toSave.toAccountId else null,
                        targetAmount = finalTargetAmount,
                        updatedAt = LocalDateTime.now(),
                        uuid = stableUuid,
                        attachments = attachmentService.joinAttachments(_editableAttachments.value)
                    )

                    if (originalTransaction != null) {
                        transactionBalanceService.updateTransaction(originalTransaction, updatedTxn)
                    }
                    transactionRepository.updateTransaction(updatedTxn)

                    transactionRepository.deleteItemsForTransaction(updatedTxn.id)
                    if (state.editableItems.isNotEmpty()) {
                        val itemTagIdsByItemId = mutableMapOf<Long, Set<Long>>()
                        val newDebtEntries = mutableListOf<com.reddy.vittify.data.database.entity.PersonLedgerEntryEntity>()
                        state.editableItems.forEachIndexed { idx, item ->
                            val newItemId = transactionRepository.insertTransactionItem(
                                item.copy(id = 0, transactionId = updatedTxn.id)
                            )
                            val pIds = state.editableItemPeopleIds[idx].orEmpty()
                            val tIds = state.editableItemEventTagIds[idx].orEmpty()
                            itemTagIdsByItemId[newItemId] = pIds + tIds
                            val debtDir = (state.editableItemDebtModes[idx] ?: com.reddy.vittify.presentation.ui.features.tags.DebtTrackingMode.NONE).toLedgerDirection()
                            if (debtDir != null && pIds.isNotEmpty() && item.amount > BigDecimal.ZERO) {
                                val count = BigDecimal(pIds.size)
                                val base = item.amount.divide(count, 2, java.math.RoundingMode.DOWN)
                                val rem = item.amount - base.multiply(count)
                                pIds.toList().forEachIndexed { pidx, pid ->
                                    newDebtEntries.add(
                                        com.reddy.vittify.data.database.entity.PersonLedgerEntryEntity(
                                            personTagId = pid,
                                            transactionId = updatedTxn.id,
                                            transactionItemId = newItemId,
                                            direction = debtDir,
                                            amount = if (pidx == 0) base + rem else base,
                                            currency = updatedTxn.currency,
                                            note = item.name.ifBlank { updatedTxn.merchantName },
                                            dateTime = updatedTxn.dateTime,
                                            ownerId = updatedTxn.ownerId
                                        )
                                    )
                                }
                            }
                        }
                        transactionRepository.trackTransactionItemsSnapshot(updatedTxn.id)
                        tagRepository.replaceSplitTransactionTags(updatedTxn.id, itemTagIdsByItemId)
                        personLedgerRepository.replaceDebtEntriesForTransaction(updatedTxn.id, newDebtEntries)
                    } else {
                        transactionRepository.trackTransactionItemsSnapshot(updatedTxn.id)
                        tagRepository.replaceTransactionTags(
                            updatedTxn.id,
                            state.editablePeopleIds + state.editableEventTagIds
                        )
                        val debtDir = state.editableDebtMode.toLedgerDirection()
                        if (debtDir != null && state.editablePeopleIds.isNotEmpty() && updatedTxn.amount > BigDecimal.ZERO) {
                            val count = BigDecimal(state.editablePeopleIds.size)
                            val base = updatedTxn.amount.divide(count, 2, java.math.RoundingMode.DOWN)
                            val rem = updatedTxn.amount - base.multiply(count)
                            val entries = state.editablePeopleIds.toList().mapIndexed { pidx, pid ->
                                com.reddy.vittify.data.database.entity.PersonLedgerEntryEntity(
                                    personTagId = pid,
                                    transactionId = updatedTxn.id,
                                    direction = debtDir,
                                    amount = if (pidx == 0) base + rem else base,
                                    currency = updatedTxn.currency,
                                    note = updatedTxn.description ?: updatedTxn.merchantName,
                                    dateTime = updatedTxn.dateTime,
                                    ownerId = updatedTxn.ownerId
                                )
                            }
                            personLedgerRepository.replaceDebtEntriesForTransaction(updatedTxn.id, entries)
                        } else if (state.editableSettleWithPersonId != null && updatedTxn.amount > BigDecimal.ZERO) {
                            val settleDir = if (updatedTxn.transactionType == TransactionType.INCOME) {
                                com.reddy.vittify.data.database.entity.LedgerDirection.SETTLEMENT_RECEIVED
                            } else {
                                com.reddy.vittify.data.database.entity.LedgerDirection.SETTLEMENT_PAID
                            }
                            val settleEntry = com.reddy.vittify.data.database.entity.PersonLedgerEntryEntity(
                                personTagId = state.editableSettleWithPersonId,
                                transactionId = updatedTxn.id,
                                direction = settleDir,
                                amount = updatedTxn.amount,
                                currency = updatedTxn.currency,
                                note = updatedTxn.description ?: "Settlement",
                                dateTime = updatedTxn.dateTime,
                                ownerId = updatedTxn.ownerId
                            )
                            personLedgerRepository.replaceDebtEntriesForTransaction(updatedTxn.id, listOf(settleEntry))
                        } else {
                            personLedgerRepository.replaceDebtEntriesForTransaction(updatedTxn.id, emptyList())
                        }
                    }

                    if (state.applyToAllFromMerchant) {
                        merchantMappingRepository.setMapping(
                            updatedTxn.merchantName,
                            updatedTxn.category
                        )
                    }

                    if (state.updateExistingTransactions) {
                        transactionRepository.updateCategoryAndSubcategoryForMerchantContains(
                            updatedTxn.merchantName,
                            updatedTxn.category,
                            updatedTxn.subcategory
                        )
                    }
                    updatedTxn
                }

                _uiState.update {
                    it.copy(
                        transaction = normalizedTransaction,
                        saveSuccess = true,
                        isEditMode = false,
                        editableTransaction = null,
                        editableLinkedSubscription = null,
                        createNewSubscriptionFromEdit = false,
                        errorMessage = null,
                        applyToAllFromMerchant = false,
                        updateExistingTransactions = false,
                        existingTransactionCount = 0,
                        matchedTransactions = emptyList(),
                        matchedRows = kotlinx.collections.immutable.persistentListOf(),
                        selectedMatchIds = emptySet(),
                        showMatchPreviewSheet = false
                    )
                }
                findLinkedSubscription(normalizedTransaction)
                loadTransaction(normalizedTransaction.id)
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Failed to save changes: ${e.message}") }
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun cancelEdit() {
        exitEditMode()
    }

    fun quickUpdateCategory(category: String, subcategory: String?) {
        val currentTxn = _uiState.value.transaction ?: return
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    val useCatAsMerchant = userPreferencesRepository.useCategoryAsMerchant.first()
                    val newMerchant = if (useCatAsMerchant) {
                        val preferred = subcategory?.takeIf { it.isNotBlank() } ?: category
                        if (preferred.isNotBlank()) preferred else currentTxn.merchantName
                    } else {
                        currentTxn.merchantName
                    }
                    val next = currentTxn.copy(
                        category = category,
                        subcategory = subcategory,
                        merchantName = newMerchant,
                        uuid = if (currentTxn.uuid.isBlank()) UUID.randomUUID().toString() else currentTxn.uuid,
                        updatedAt = LocalDateTime.now()
                    )
                    transactionRepository.updateTransaction(next)
                    next
                }
                _uiState.update { it.copy(transaction = updated) }
                findLinkedSubscription(updated)
            } catch (_: Exception) {
                _uiState.update { it.copy(errorMessage = "Failed to update category") }
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun quickUpdateMerchant(merchant: String) {
        val currentTxn = _uiState.value.transaction ?: return
        if (merchant.isBlank()) return
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    val next = currentTxn.copy(
                        merchantName = merchant.trim(),
                        uuid = if (currentTxn.uuid.isBlank()) UUID.randomUUID().toString() else currentTxn.uuid,
                        updatedAt = LocalDateTime.now()
                    )
                    transactionRepository.updateTransaction(next)
                    next
                }
                _uiState.update { it.copy(transaction = updated) }
                findLinkedSubscription(updated)
            } catch (_: Exception) {
                _uiState.update { it.copy(errorMessage = "Failed to update merchant") }
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun quickUpdateDate(date: LocalDate) {
        val currentTxn = _uiState.value.transaction ?: return
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    val newDateTime = LocalDateTime.of(date, currentTxn.dateTime.toLocalTime())
                    val next = currentTxn.copy(
                        dateTime = newDateTime,
                        uuid = if (currentTxn.uuid.isBlank()) UUID.randomUUID().toString() else currentTxn.uuid,
                        updatedAt = LocalDateTime.now()
                    )
                    transactionRepository.updateTransaction(next)
                    next.subscriptionId?.let { subId ->
                        subscriptionRepository.updateNextPaymentDateAfterCharge(subId, date)
                    }
                    next
                }
                _uiState.update { it.copy(transaction = updated) }
                findLinkedSubscription(updated)
            } catch (_: Exception) {
                _uiState.update { it.copy(errorMessage = "Failed to update date") }
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun quickUpdateTime(hour: Int, minute: Int) {
        val currentTxn = _uiState.value.transaction ?: return
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    val newDateTime = LocalDateTime.of(currentTxn.dateTime.toLocalDate(), LocalTime.of(hour, minute))
                    val next = currentTxn.copy(
                        dateTime = newDateTime,
                        uuid = if (currentTxn.uuid.isBlank()) UUID.randomUUID().toString() else currentTxn.uuid,
                        updatedAt = LocalDateTime.now()
                    )
                    transactionRepository.updateTransaction(next)
                    next
                }
                _uiState.update { it.copy(transaction = updated) }
            } catch (_: Exception) {
                _uiState.update { it.copy(errorMessage = "Failed to update time") }
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun quickUpdateType(type: TransactionType) {
        val currentTxn = _uiState.value.transaction ?: return
        if (currentTxn.transactionType == type) return

        // Converting a non-transfer into a transfer requires selecting a destination account.
        if (type == TransactionType.TRANSFER) {
            val sourceId = currentTxn.fromAccountId ?: currentTxn.accountId
            val targetId = currentTxn.toAccountId
            val hasDestination = !targetId.isNullOrBlank() || !currentTxn.toAccount.isNullOrBlank()
            val isSameAccount = (sourceId != null && targetId != null && sourceId == targetId) ||
                (sourceId == null && targetId == null && !currentTxn.fromAccount.isNullOrBlank() && currentTxn.fromAccount == currentTxn.toAccount)
            if (!hasDestination || isSameAccount) {
                enterEditMode()
                updateTransactionType(TransactionType.TRANSFER)
                return
            }
        }

        val isTransfer = type == TransactionType.TRANSFER
        val isSplit = _uiState.value.transactionItems.size > 1
        val nextCategory = if (isSplit) "Split" else defaultCategoryForType(type, if (isTransfer) currentTxn.toAccount else null)
        val nextSubcategory: String? = null

        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    val recomputedTargetAmount = if (isTransfer) {
                        computeTargetAmountForTransfer(
                            amount = currentTxn.amount,
                            fromCurrency = currentTxn.currency,
                            toAccountId = currentTxn.toAccountId,
                            toAccountLast4 = currentTxn.toAccount,
                            date = currentTxn.dateTime.toLocalDate(),
                            fallbackAmount = currentTxn.targetAmount
                        )
                    } else null
                    val supportsSub = type == TransactionType.EXPENSE || type == TransactionType.CREDIT
                    val next = currentTxn.copy(
                        transactionType = type,
                        category = nextCategory,
                        subcategory = nextSubcategory,
                        toAccount = if (isTransfer) currentTxn.toAccount else null,
                        toAccountId = if (isTransfer) currentTxn.toAccountId else null,
                        targetAmount = recomputedTargetAmount,
                        isRecurring = if (supportsSub) currentTxn.isRecurring else false,
                        subscriptionId = if (supportsSub) currentTxn.subscriptionId else null,
                        billingCycle = if (supportsSub) currentTxn.billingCycle else null,
                        uuid = if (currentTxn.uuid.isBlank()) UUID.randomUUID().toString() else currentTxn.uuid,
                        updatedAt = LocalDateTime.now()
                    )
                    transactionBalanceService.updateTransaction(currentTxn, next)
                    transactionRepository.updateTransaction(next)
                    next
                }
                _uiState.update { it.copy(transaction = updated) }
                findLinkedSubscription(updated)
            } catch (_: Exception) {
                _uiState.update { it.copy(errorMessage = "Failed to update transaction type") }
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun quickUpdateAccount(account: AccountBalanceEntity?) {
        val currentTxn = _uiState.value.transaction ?: return
        if (account == null) return
        val existingTargetId = currentTxn.toAccountId ?: targetAccount.value?.id
        if (currentTxn.transactionType == TransactionType.TRANSFER && existingTargetId == account.id) {
            _uiState.update { it.copy(errorMessage = "Source and target accounts cannot be the same") }
            return
        }
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    val targetAmount = if (currentTxn.transactionType == TransactionType.TRANSFER) {
                        computeTargetAmountForTransfer(
                            amount = currentTxn.amount,
                            fromCurrency = account.currency,
                            toAccountId = currentTxn.toAccountId,
                            toAccountLast4 = currentTxn.toAccount,
                            date = currentTxn.dateTime.toLocalDate()
                        )
                    } else null
                    val next = currentTxn.copy(
                        accountId = account.id,
                        fromAccountId = account.id,
                        fromAccount = account.accountLast4,
                        currency = account.currency,
                        targetAmount = targetAmount,
                        uuid = if (currentTxn.uuid.isBlank()) UUID.randomUUID().toString() else currentTxn.uuid,
                        updatedAt = LocalDateTime.now()
                    )
                    transactionBalanceService.updateTransaction(currentTxn, next)
                    transactionRepository.updateTransaction(next)
                    next
                }
                _uiState.update {
                    it.copy(
                        transaction = updated,
                        accountIconName = account.iconName
                    )
                }
                calculateConvertedAmount(updated)
                findLinkedSubscription(updated)
            } catch (_: Exception) {
                _uiState.update { it.copy(errorMessage = "Failed to update account") }
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun quickUpdateTargetAccount(account: AccountBalanceEntity?) {
        val currentTxn = _uiState.value.transaction ?: return
        if (account == null) return
        val sourceId = currentTxn.fromAccountId ?: currentTxn.accountId ?: selectedAccount.value?.id
        if (sourceId == account.id) {
            _uiState.update { it.copy(errorMessage = "Source and target accounts cannot be the same") }
            return
        }
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    val targetAmount = computeTargetAmountForTransfer(
                        amount = currentTxn.amount,
                        fromCurrency = currentTxn.currency,
                        toAccountId = account.id,
                        toAccountLast4 = account.accountLast4,
                        date = currentTxn.dateTime.toLocalDate()
                    )
                    val next = currentTxn.copy(
                        toAccountId = account.id,
                        toAccount = account.accountLast4,
                        targetAmount = targetAmount,
                        uuid = if (currentTxn.uuid.isBlank()) UUID.randomUUID().toString() else currentTxn.uuid,
                        updatedAt = LocalDateTime.now()
                    )
                    transactionBalanceService.updateTransaction(currentTxn, next)
                    transactionRepository.updateTransaction(next)
                    next
                }
                _uiState.update { it.copy(transaction = updated) }
                findLinkedSubscription(updated)
            } catch (_: Exception) {
                _uiState.update { it.copy(errorMessage = "Failed to update target account") }
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun clearSaveSuccess() {
        _uiState.update { it.copy(saveSuccess = false) }
    }

    fun clearErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun validateMerchantName(name: String) {
        _uiState.update { it.copy(errorMessage = if (name.isBlank()) "Merchant name is required" else null) }
    }

    private fun normalizeMerchantName(name: String): String {
        val trimmed = name.trim()
        return if (trimmed == trimmed.uppercase()) {
            trimmed.lowercase().split(" ").joinToString(" ") { word -> word.capitalizeFirst() }
        } else {
            trimmed
        }
    }

    fun getReportUrl(): String {
        val txn = _uiState.value.transaction ?: return ""
        val isLocal = com.reddy.vittify.data.sync.model.isLocalOwnerRecord(
            ownerId = txn.ownerId,
            myDeviceId = p2pPreferences.getDeviceId(),
            partnerDeviceId = p2pPreferences.getPartnerUserId()
        )
        val smsBody = if (isLocal) {
            txn.smsBody ?: "Transaction: ${txn.merchantName} - ${txn.amount}"
        } else {
            "[Partner transaction — raw SMS omitted for privacy]"
        }
        val sender = if (isLocal) txn.smsSender ?: "Unknown Sender" else "[Redacted]"
        val bank = txn.accountId?.let { id -> availableAccounts.value.find { it.id == id }?.bankName } ?: "Manual"

        val issueTitle = "[Parsing Issue] ${txn.merchantName} - ${txn.amount}"
        val issueBody = """
            ### Transaction Details
            - **Merchant:** ${txn.merchantName}
            - **Amount:** ${txn.amount} ${txn.currency}
            - **Type:** ${txn.transactionType}
            - **Bank:** $bank
            - **Sender:** $sender

            ### Original SMS
            ```
            $smsBody
            ```

            ### Expected Behavior
            _Describe what was wrong (e.g., wrong category, wrong date, etc.)_
        """.trimIndent()

        val encodedTitle = URLEncoder.encode(issueTitle, "UTF-8")
        val encodedBody = URLEncoder.encode(issueBody, "UTF-8")
        return "https://github.com/chappidiRushi/Vittify/issues/new?title=$encodedTitle&body=$encodedBody"
    }

    fun showDeleteDialog() {
        _uiState.update { it.copy(showDeleteDialog = true) }
    }

    fun hideDeleteDialog() {
        _uiState.update { it.copy(showDeleteDialog = false) }
    }

    fun deleteTransaction() {
        viewModelScope.launch {
            _uiState.value.transaction?.let { txn ->
                if (!com.reddy.vittify.data.sync.model.canDeleteOwnerRecord(
                        recordOwnerId = txn.ownerId,
                        myDeviceId = p2pPreferences.getDeviceId(),
                        partnerDeviceId = p2pPreferences.getPartnerUserId(),
                        partnerAllowsDeleteData = p2pPreferences.isPartnerAllowsDeleteData()
                    )
                ) {
                    _uiState.update {
                        it.copy(
                            showDeleteDialog = false,
                            errorMessage = "Partner has disabled deleting shared transactions"
                        )
                    }
                    return@launch
                }
                _uiState.update { it.copy(isDeleting = true, showDeleteDialog = false) }
                try {
                    withContext(Dispatchers.IO) {
                        transactionRepository.deleteTransaction(txn)
                    }
                    _uiState.update { it.copy(deleteSuccess = true) }
                } catch (_: Exception) {
                    _uiState.update { it.copy(errorMessage = "Failed to delete transaction") }
                } finally {
                    _uiState.update { it.copy(isDeleting = false) }
                }
            }
        }
    }

    fun duplicateTransaction() {
        viewModelScope.launch {
            _uiState.value.transaction?.let { txn ->
                try {
                    val newId = withContext(Dispatchers.IO) {
                        transactionRepository.duplicateTransaction(txn)
                    }
                    if (newId != -1L) {
                        _uiState.update { it.copy(duplicateSuccess = true) }
                    } else {
                        _uiState.update { it.copy(errorMessage = "Balance marker entries cannot be duplicated") }
                    }
                } catch (_: Exception) {
                    _uiState.update { it.copy(errorMessage = "Failed to duplicate transaction") }
                }
            }
        }
    }

    fun clearDuplicateSuccess() {
        _uiState.update { it.copy(duplicateSuccess = false) }
    }

    fun onScanReceiptClicked(onLaunchScanner: () -> Unit) {
        viewModelScope.launch {
            if (receiptTransactionParser.isAiConfigured()) {
                onLaunchScanner()
            } else {
                _showAiNotConfiguredDialog.value = true
            }
        }
    }

    fun processScannedReceipt(uri: Uri) {
        viewModelScope.launch {
            _isScanningReceipt.value = true
            _receiptScanError.value = null
            try {
                val currentId = _uiState.value.editableTransaction?.id ?: _uiState.value.transaction?.id ?: 0L
                val (savedPath, parseResult) = withContext(Dispatchers.IO) {
                    val saved = attachmentService.saveAttachment(uri, currentId)
                    val savedFile = saved?.let { File(context.filesDir, it) }
                    val parsed = receiptTransactionParser.parseReceipt(uri, savedFile)
                    saved to parsed
                }
                parseResult.fold(
                    onSuccess = { draft ->
                        applyReceiptDraft(draft, savedPath)
                        _isScanningReceipt.value = false
                    },
                    onFailure = { error ->
                        Log.e("TransactionDetailVM", "Receipt scan failed", error)
                        if (savedPath != null) {
                            addAttachment(savedPath)
                        }
                        _receiptScanError.value = error.message ?: "Failed to read receipt"
                        _isScanningReceipt.value = false
                    }
                )
            } catch (e: Exception) {
                Log.e("TransactionDetailVM", "Unexpected error scanning receipt", e)
                _receiptScanError.value = e.message ?: "Failed to read receipt"
                _isScanningReceipt.value = false
            }
        }
    }

    fun applyReceiptDraft(draft: ParsedTransactionDraft, attachmentPath: String? = null) {
        val currentTxn = _uiState.value.editableTransaction ?: _uiState.value.transaction ?: return
        val currentId = currentTxn.id

        if (!_uiState.value.isEditMode) {
            enterEditMode()
        }

        val parsedAmount = draft.amount.toBigDecimalOrNull()
        val parsedDate = draft.date ?: currentTxn.dateTime
        val hasMultipleItems = draft.items.size > 1 || draft.category.equals("Split", ignoreCase = true)
        val finalCategory = if (hasMultipleItems) "Split" else draft.category.ifBlank { currentTxn.category }
        val finalSubcategory = if (hasMultipleItems) null else draft.subcategory.takeIf { it.isNotBlank() }

        _uiState.update { state ->
            val cur = state.editableTransaction ?: currentTxn
            state.copy(
                editableTransaction = cur.copy(
                    amount = parsedAmount ?: cur.amount,
                    merchantName = draft.merchant.ifBlank { cur.merchantName },
                    dateTime = parsedDate,
                    transactionType = draft.type,
                    description = if (draft.notes.isNotBlank()) draft.notes else cur.description,
                    category = finalCategory,
                    subcategory = finalSubcategory
                )
            )
        }

        if (draft.bankName.isNotBlank()) {
            viewModelScope.launch {
                val accounts = availableAccounts.filter { it.isNotEmpty() }.first()
                val lowerBank = draft.bankName.lowercase()
                val matched = accounts.firstOrNull { account ->
                    account.customId?.lowercase() == lowerBank ||
                        account.accountLast4.lowercase() == lowerBank ||
                        account.bankName.lowercase().contains(lowerBank) ||
                        lowerBank.contains(account.bankName.lowercase())
                }
                if (matched != null) {
                    updateTransactionAccount(matched)
                }
            }
        }

        if (hasMultipleItems) {
            updateCategory("Split", null)
        } else if (draft.category.isNotBlank()) {
            viewModelScope.launch {
                val availableCats = categoryRepository.getAllCategories().first()
                val cat = availableCats.firstOrNull {
                    it.name.equals(draft.category, ignoreCase = true) ||
                        it.name.contains(draft.category, ignoreCase = true)
                }
                if (cat != null) {
                    val subName = if (draft.subcategory.isNotBlank()) {
                        val subList = subcategoryRepository.getSubcategoriesByCategoryId(cat.id).first()
                        subList.firstOrNull {
                            it.name.equals(draft.subcategory, ignoreCase = true) ||
                                it.name.contains(draft.subcategory, ignoreCase = true)
                        }?.name ?: draft.subcategory
                    } else null
                    updateCategory(cat.name, subName)
                }
            }
        }

        if (draft.items.isNotEmpty()) {
            viewModelScope.launch {
                val availableCats = categoryRepository.getAllCategories().first()
                val convertedItems = draft.items.map { itemDraft ->
                    val cat = availableCats.firstOrNull {
                        it.name.equals(itemDraft.category, ignoreCase = true) ||
                            it.name.contains(itemDraft.category, ignoreCase = true)
                    }
                    val catName = cat?.name ?: itemDraft.category.ifBlank { "Miscellaneous" }
                    val subName = if (cat != null && itemDraft.subcategory.isNotBlank()) {
                        val subList = subcategoryRepository.getSubcategoriesByCategoryId(cat.id).first()
                        subList.firstOrNull {
                            it.name.equals(itemDraft.subcategory, ignoreCase = true) ||
                                it.name.contains(itemDraft.subcategory, ignoreCase = true)
                        }?.name ?: itemDraft.subcategory
                    } else itemDraft.subcategory.ifBlank { null }

                    TransactionItemEntity(
                        transactionId = currentId,
                        name = itemDraft.name,
                        amount = itemDraft.amount.toBigDecimalOrNull() ?: BigDecimal.ZERO,
                        category = catName,
                        subcategory = subName
                    )
                }
                _uiState.update { it.copy(editableItems = convertedItems) }
            }
        }

        if (attachmentPath != null) {
            addAttachment(attachmentPath)
        }
    }

    fun clearReceiptScanError() {
        _receiptScanError.value = null
    }

    fun dismissAiNotConfiguredDialog() {
        _showAiNotConfiguredDialog.value = false
    }
}
