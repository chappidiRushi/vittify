package com.reddy.vittify.data.webcompanion

import android.os.Build
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.AccountBalanceRepository
import com.reddy.vittify.data.repository.CardRepository
import com.reddy.vittify.data.repository.TransactionRepository
import com.reddy.vittify.webcompanion.contract.CompanionOverviewDto
import com.reddy.vittify.webcompanion.contract.WebCompanionGateway
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppWebCompanionGateway @Inject constructor(
    private val accountBalanceRepository: AccountBalanceRepository,
    private val cardRepository: CardRepository,
    private val transactionRepository: TransactionRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
) : WebCompanionGateway {

    override suspend fun getDeviceDisplayName(): String {
        val model = Build.MODEL.orEmpty().trim()
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        return when {
            model.isEmpty() -> "Vittify Android"
            manufacturer.isNotEmpty() && !model.startsWith(manufacturer, ignoreCase = true) ->
                "$manufacturer $model"
            else -> model
        }
    }

    override suspend fun getOverview(): CompanionOverviewDto {
        return CompanionOverviewDto(
            deviceName = getDeviceDisplayName(),
            accountCount = accountBalanceRepository.getAccountCount().first(),
            cardCount = cardRepository.getCardCount(),
            transactionCount = transactionRepository.getTransactionCount().first(),
            primaryCurrency = userPreferencesRepository.baseCurrency.first(),
        )
    }
}
