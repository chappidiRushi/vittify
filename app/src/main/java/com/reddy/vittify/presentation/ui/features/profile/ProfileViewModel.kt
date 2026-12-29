package com.reddy.vittify.presentation.ui.features.profile

import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.CurrencyRepository
import com.reddy.vittify.data.repository.SubscriptionRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.data.sync.engine.P2pSyncEngine
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.utils.ImageUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.math.BigDecimal
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class ProfileViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val transactionRepository: TransactionRepository,
    private val accountBalanceRepository: AccountBalanceRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val currencyRepository: CurrencyRepository,
    private val currencyConversionService: CurrencyConversionService,
    private val p2pSyncEngine: P2pSyncEngine
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileScreenState())
    val state: StateFlow<ProfileScreenState> = _state.asStateFlow()

    init {
        observePreferences()
        observeFinancialSummary()
    }

    private fun observePreferences() {
        userPreferencesRepository.userPreferences
            .onEach { prefs ->
                _state.update {
                    it.copy(
                        userName = prefs.userName,
                        profileImageUri = prefs.profileImageUri?.let(Uri::parse),
                        profileBackgroundColor = Color(prefs.profileBackgroundColor)
                    )
                }
            }
            .launchIn(viewModelScope)
    }

    private data class ProfileFinancialComputation(
        val baseCurrency: String,
        val totalTransactions: Int,
        val netWorth: BigDecimal,
        val totalIncome: BigDecimal,
        val totalExpense: BigDecimal,
        val activeSubscriptions: Int
    )

    private fun observeFinancialSummary() {
        val rawInputs = combine(
            accountBalanceRepository.getAllLatestBalances(),
            transactionRepository.getAllTransactions(),
            subscriptionRepository.getActiveSubscriptions(),
            currencyRepository.effectiveBaseCurrencyCode,
            currencyConversionService.rateChangeTrigger
        ) { balances: List<AccountBalanceEntity>,
            transactions: List<TransactionEntity>,
            subscriptions: List<SubscriptionEntity>,
            baseCurrency: String,
            _: Long ->

            val rateMultiplierCache = HashMap<String, BigDecimal>()
            suspend fun convertCached(amount: BigDecimal, fromCurrency: String): BigDecimal {
                if (fromCurrency.equals(baseCurrency, ignoreCase = true) || amount.compareTo(BigDecimal.ZERO) == 0) {
                    return amount
                }
                val key = fromCurrency.uppercase()
                val unitRate = rateMultiplierCache[key] ?: run {
                    val converted = currencyConversionService.convertAmount(
                        amount = BigDecimal.ONE,
                        fromCurrency = key,
                        toCurrency = baseCurrency
                    )
                    rateMultiplierCache[key] = converted
                    converted
                }
                return amount.multiply(unitRate)
            }

            var netWorth = BigDecimal.ZERO
            for (account in balances) {
                netWorth = netWorth.add(convertCached(account.balance, account.currency))
            }

            val now = LocalDate.now()
            val firstDay = now.withDayOfMonth(1)
            val lastDay = now.withDayOfMonth(now.lengthOfMonth())

            var monthlyIncome = BigDecimal.ZERO
            var monthlyExpense = BigDecimal.ZERO
            for (txn in transactions) {
                val date = txn.dateTime.toLocalDate()
                if (date.isBefore(firstDay) || date.isAfter(lastDay)) continue

                when (txn.transactionType) {
                    TransactionType.INCOME -> {
                        monthlyIncome = monthlyIncome.add(convertCached(txn.amount, txn.currency))
                    }
                    TransactionType.EXPENSE -> {
                        monthlyExpense = monthlyExpense.add(convertCached(txn.amount, txn.currency))
                    }
                    else -> Unit
                }
            }

            ProfileFinancialComputation(
                baseCurrency = baseCurrency,
                totalTransactions = transactions.size,
                netWorth = netWorth,
                totalIncome = monthlyIncome,
                totalExpense = monthlyExpense,
                activeSubscriptions = subscriptions.size
            )
        }.flowOn(Dispatchers.Default)

        rawInputs
            .onEach { computed ->
                val netWorthMoney = MoneyFormatter.format(
                    amount = computed.netWorth,
                    currencyCode = computed.baseCurrency,
                    tone = when {
                        computed.netWorth > BigDecimal.ZERO -> FinancialTone.INCOME
                        computed.netWorth < BigDecimal.ZERO -> FinancialTone.EXPENSE
                        else -> FinancialTone.NEUTRAL
                    }
                )
                val totalIncomeMoney = MoneyFormatter.format(
                    amount = computed.totalIncome,
                    currencyCode = computed.baseCurrency,
                    tone = FinancialTone.INCOME
                )
                val totalExpenseMoney = MoneyFormatter.format(
                    amount = computed.totalExpense,
                    currencyCode = computed.baseCurrency,
                    tone = FinancialTone.EXPENSE
                )

                _state.update { current ->
                    current.copy(
                        totalTransactions = computed.totalTransactions,
                        netWorth = computed.netWorth,
                        totalIncome = computed.totalIncome,
                        totalExpense = computed.totalExpense,
                        netWorthMoney = netWorthMoney,
                        totalIncomeMoney = totalIncomeMoney,
                        totalExpenseMoney = totalExpenseMoney,
                        activeSubscriptions = computed.activeSubscriptions,
                        baseCurrency = computed.baseCurrency,
                        isLoading = false
                    )
                }
            }
            .launchIn(viewModelScope)
    }

    fun toggleEditSheet() {
        _state.update {
            val opening = !it.isEditSheetOpen
            if (opening) {
                it.copy(
                    isEditSheetOpen = true,
                    editState = EditProfileState(
                        editedUserName = it.userName,
                        editedProfileImageUri = it.profileImageUri,
                        editedProfileBackgroundColor = it.profileBackgroundColor,
                        hasChanges = false
                    )
                )
            } else {
                it.copy(isEditSheetOpen = false)
            }
        }
    }

    fun dismissEditSheet() {
        _state.update { it.copy(isEditSheetOpen = false) }
    }

    fun updateEditUserName(name: String) {
        _state.update {
            it.copy(editState = it.editState.copy(editedUserName = name, hasChanges = true))
        }
    }

    fun updateEditProfileImage(uri: Uri?) {
        _state.update {
            it.copy(editState = it.editState.copy(editedProfileImageUri = uri, hasChanges = true))
        }
    }

    fun updateEditProfileBackgroundColor(color: Color) {
        _state.update {
            it.copy(
                editState = it.editState.copy(
                    editedProfileBackgroundColor = color,
                    hasChanges = true
                )
            )
        }
    }

    fun saveProfileChanges() {
        val editState = _state.value.editState
        viewModelScope.launch {
            val profileImagePersistentUri = editState.editedProfileImageUri?.let { uri ->
                withContext(Dispatchers.IO) {
                    ImageUtils.saveImageToInternalStorage(context, uri, "profile")
                }
            }

            userPreferencesRepository.updateUserName(editState.editedUserName.trim())
            userPreferencesRepository.updateProfileImageUri(profileImagePersistentUri?.toString())
            userPreferencesRepository.updateProfileBackgroundColor(
                editState.editedProfileBackgroundColor.toArgb()
            )
            p2pSyncEngine.broadcastProfileUpdate()

            _state.update { it.copy(isEditSheetOpen = false) }
        }
    }
}
