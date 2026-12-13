package com.reddy.vittify.presentation.ui.features.settings.sanitization

import androidx.compose.runtime.Immutable
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.model.DataHealthAudit
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

enum class SanitizationTab(val title: String) {
    OVERVIEW("Overview"),
    OWNERSHIP("Ownership"),
    ACCOUNTS("Accounts"),
    TRANSACTIONS("Transactions"),
    ARCHIVED("Archived"),
    SYSTEM("System & Junk")
}

@Immutable
data class DataSanitizationUiState(
    val isLoading: Boolean = true,
    val isScanning: Boolean = false,
    val healthAudit: DataHealthAudit = DataHealthAudit(),
    val activeTab: SanitizationTab = SanitizationTab.OVERVIEW,
    val expandedSectionId: String? = null,
    val myDeviceId: String = "",
    val partnerUserId: String? = null,
    val partnerName: String? = null,
    val isCoupleTrackingEnabled: Boolean = false,
    val userMessage: String? = null,
    val errorMessage: String? = null,
    val archivedSearchQuery: String = "",
    val isArchivedSelectionMode: Boolean = false,
    val archivedSelectedIds: ImmutableSet<Long> = persistentSetOf(),
    val archivedTransactions: ImmutableList<TransactionEntity> = persistentListOf(),
    val allArchivedTransactions: ImmutableList<TransactionEntity> = persistentListOf(),
    val autoDeleteArchivedEnabled: Boolean = false,
    val autoDeleteArchivedDays: Int = 30
)
