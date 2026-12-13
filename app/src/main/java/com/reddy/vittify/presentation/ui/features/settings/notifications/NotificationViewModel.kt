package com.reddy.vittify.presentation.ui.features.settings.notifications

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.database.entity.SubscriptionEntity
import com.reddy.vittify.data.manager.NotificationScheduler
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import com.reddy.vittify.data.repository.SubscriptionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val SUBSCRIPTION_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM dd", Locale.getDefault())

private val ALERT_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault())

@Immutable
data class SubscriptionNotificationState(
    val subscription: SubscriptionEntity,
    val isNotificationEnabled: Boolean,
    val formattedNextPaymentDate: String
)

@HiltViewModel
class NotificationViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val notificationScheduler: NotificationScheduler,
    subscriptionRepository: SubscriptionRepository
) : ViewModel() {

    val transactionPopupEnabled: StateFlow<Boolean> = userPreferencesRepository.transactionPopupEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val scanNewTransactionsEnabled: StateFlow<Boolean> = userPreferencesRepository.scanNewTransactionsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val scanNewTransactionsAlertTime: StateFlow<Long> = userPreferencesRepository.scanNewTransactionsAlertTime
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1200L)

    val formattedAlertTime: StateFlow<String> = scanNewTransactionsAlertTime
        .map { minutes ->
            val clamped = minutes.coerceIn(0L, 1439L)
            LocalTime.of((clamped / 60).toInt(), (clamped % 60).toInt()).format(ALERT_TIME_FORMATTER)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "08:00 PM")

    val upcomingNotificationsEnabled: StateFlow<Boolean> = userPreferencesRepository.upcomingNotificationsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val subscriptions: StateFlow<ImmutableList<SubscriptionNotificationState>> = combine(
        subscriptionRepository.getActiveSubscriptions(),
        userPreferencesRepository.disabledSubscriptionNotificationIds
    ) { subscriptions, disabledIds ->
        subscriptions.map { subscription ->
            SubscriptionNotificationState(
                subscription = subscription,
                isNotificationEnabled = !disabledIds.contains(subscription.id.toString()),
                formattedNextPaymentDate = subscription.nextPaymentDate?.format(SUBSCRIPTION_DATE_FORMATTER) ?: "No date"
            )
        }.toImmutableList()
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), persistentListOf())

    fun setTransactionPopupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setTransactionPopupEnabled(enabled)
        }
    }

    fun setScanNewTransactionsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setScanNewTransactionsEnabled(enabled)
            notificationScheduler.scheduleDailyReminder()
        }
    }

    fun setScanNewTransactionsAlertTime(minutes: Long) {
        viewModelScope.launch {
            userPreferencesRepository.setScanNewTransactionsAlertTime(minutes)
            notificationScheduler.scheduleDailyReminder()
        }
    }

    fun setUpcomingNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setUpcomingNotificationsEnabled(enabled)
            notificationScheduler.scheduleDailyReminder()
        }
    }

    fun toggleSubscriptionNotification(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.toggleSubscriptionNotification(id, enabled)
        }
    }
}
