package com.reddy.vittify.presentation.common.mappers

import android.content.Context
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.CategoryEntity
import com.reddy.vittify.data.database.entity.SubcategoryEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.sync.ViewMode
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.common.icons.IconProvider
import com.reddy.vittify.presentation.ui.components.financial.TransactionRowUiModel
import com.reddy.vittify.presentation.ui.components.financial.VittifyTransactionBadge
import com.reddy.vittify.presentation.ui.components.financial.toVittifyIconSpec
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import kotlinx.collections.immutable.toImmutableList
import java.math.BigDecimal
import java.time.format.DateTimeFormatter

private val DATE_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM • hh:mm a")
private val TIME_ONLY_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a")

/**
 * Shared UI mapper converting [TransactionEntity] into [TransactionRowUiModel] across Home,
 * Transactions, and upcoming transaction list screens without duplicating badge/subtitle logic.
 */
fun mapTransactionToRowModel(
    context: Context,
    transaction: TransactionEntity,
    categoriesMap: Map<String, CategoryEntity>,
    subcategoriesMap: Map<String, SubcategoryEntity>,
    accountsMap: Map<String, AccountBalanceEntity>,
    convertedAmounts: Map<Long, BigDecimal>,
    splitTransactionIds: Set<Long>,
    baseCurrency: String,
    isCoupleTrackingEnabled: Boolean,
    activeViewMode: ViewMode,
    myUserId: String,
    partnerName: String?,
    showDate: Boolean = true
): TransactionRowUiModel {
    val categoryEntity = categoriesMap[transaction.category]
    val subcategoryEntity = if (categoryEntity != null && transaction.subcategory != null) {
        subcategoriesMap[transaction.subcategory]
    } else {
        null
    }
    val accountEntity = transaction.accountId?.let { accountsMap[it] }
    val resolvedIcon = IconProvider.getIconForTransaction(
        context = context,
        merchantName = transaction.merchantName,
        categoryEntity = categoryEntity,
        subcategoryEntity = subcategoryEntity,
        category = transaction.category,
        subcategory = transaction.subcategory,
        accountIconResId = accountEntity?.iconResId ?: 0,
        accountIconName = accountEntity?.iconName
    ).toVittifyIconSpec()

    val isSplit = splitTransactionIds.contains(transaction.id)
    val isPartner = isCoupleTrackingEnabled &&
        (activeViewMode == ViewMode.COMBINED || activeViewMode == ViewMode.PARTNER) &&
        transaction.ownerId.isNotBlank() &&
        myUserId.isNotBlank() &&
        transaction.ownerId != myUserId

    val badges = buildList {
        if (isSplit) add(VittifyTransactionBadge.Split)
        if (transaction.isRecurring) add(VittifyTransactionBadge.Recurring)
        if (isPartner) add(VittifyTransactionBadge.Partner)
        if (transaction.attachments.isNotBlank()) add(VittifyTransactionBadge.HasAttachment)
    }.toImmutableList()

    val badgeTone = when (transaction.transactionType) {
        TransactionType.INCOME -> VittifyBadgeTone.GREEN
        TransactionType.EXPENSE -> VittifyBadgeTone.RED
        TransactionType.TRANSFER -> VittifyBadgeTone.PURPLE
        TransactionType.INVESTMENT -> VittifyBadgeTone.CYAN
        TransactionType.CREDIT -> VittifyBadgeTone.ORANGE
        TransactionType.BALANCE_UPDATE -> VittifyBadgeTone.BLUE
    }

    val categoryLabel = transaction.subcategory?.takeIf { it.isNotBlank() } ?: transaction.category
    val formatter = if (showDate) DATE_TIME_FORMATTER else TIME_ONLY_FORMATTER
    val timeLabel = transaction.dateTime.format(formatter)
    val subtitle = if (categoryLabel.isNotBlank()) "$categoryLabel • $timeLabel" else timeLabel

    return TransactionRowUiModel(
        id = transaction.id,
        merchantName = transaction.merchantName,
        subtitle = subtitle,
        money = MoneyFormatter.forTransaction(transaction.amount, transaction.currency, transaction.transactionType),
        iconSpec = resolvedIcon,
        badgeTone = badgeTone,
        convertedMoney = convertedAmounts[transaction.id]?.let { converted ->
            MoneyFormatter.forTransaction(converted, baseCurrency, transaction.transactionType)
        },
        balanceAfter = transaction.balanceAfter?.let { balanceAfter ->
            MoneyFormatter.format(balanceAfter, transaction.currency)
        },
        badges = badges,
        partnerLabel = partnerName?.ifBlank { null } ?: "Partner"
    )
}
