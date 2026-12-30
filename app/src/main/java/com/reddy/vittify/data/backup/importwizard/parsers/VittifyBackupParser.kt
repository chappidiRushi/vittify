package com.reddy.vittify.data.backup.importwizard.parsers

import android.net.Uri
import com.reddy.vittify.data.backup.BackupImporter
import com.reddy.vittify.data.backup.importwizard.CategoryMatchStatus
import com.reddy.vittify.data.backup.importwizard.ImportAccountItem
import com.reddy.vittify.data.backup.importwizard.ImportCategoryItem
import com.reddy.vittify.data.backup.importwizard.ImportSource
import com.reddy.vittify.data.backup.importwizard.ImportSubscriptionItem
import com.reddy.vittify.data.backup.importwizard.ImportTransactionItem
import com.reddy.vittify.data.backup.importwizard.ParsedImportData
import com.reddy.vittify.data.backup.sanitize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VittifyBackupParser @Inject constructor(
    private val backupImporter: BackupImporter
) {
    suspend fun parse(uri: Uri): ParsedImportData = withContext(Dispatchers.IO) {
        val backup = backupImporter.readBackup(uri, extractFiles = false)
            ?: throw IllegalArgumentException("Could not read or parse Vittify backup file")

        val db = backup.database

        // 1. Accounts (preserve full account metadata)
        val accounts = (db.accountBalances ?: emptyList()).map { raw ->
            val acc = raw.sanitize()
            ImportAccountItem(
                id = acc.id,
                originalId = acc.id,
                bankName = acc.bankName,
                accountLast4 = acc.accountLast4,
                accountName = acc.accountName,
                balance = acc.balance,
                currency = acc.currency,
                isCreditCard = acc.isCreditCard,
                isWallet = acc.isWallet,
                creditLimit = acc.creditLimit,
                iconResId = acc.iconResId,
                iconName = acc.iconName,
                customId = acc.customId,
                isSample = acc.isSample,
                timestamp = acc.timestamp,
                createdAt = acc.createdAt,
                updatedAt = acc.updatedAt,
                ownerId = acc.ownerId,
                color = acc.color,
                isSelected = true
            )
        }
        val accountMap = accounts.associateBy { it.id }

        // 2. Categories & Subcategories
        val categories = mutableListOf<ImportCategoryItem>()
        val catMapById = mutableMapOf<Long, com.reddy.vittify.data.database.entity.CategoryEntity>()

        (db.categories ?: emptyList()).forEach { rawCat ->
            val cat = rawCat.sanitize()
            catMapById[cat.id] = cat
            categories.add(
                ImportCategoryItem(
                    id = cat.id,
                    originalId = cat.id.toString(),
                    name = cat.name,
                    isIncome = cat.isIncome,
                    categoryType = cat.categoryType,
                    description = cat.description,
                    iconResId = cat.iconResId,
                    displayOrder = cat.displayOrder,
                    isSystem = cat.isSystem,
                    defaultName = cat.defaultName,
                    defaultColor = cat.defaultColor,
                    defaultIconResId = cat.defaultIconResId,
                    defaultIconName = cat.defaultIconName,
                    defaultDescription = cat.defaultDescription,
                    defaultCategoryType = cat.defaultCategoryType,
                    color = cat.color,
                    iconName = cat.iconName,
                    parentCategoryName = null,
                    matchStatus = CategoryMatchStatus.NEW_CATEGORY,
                    createAsNew = !cat.isSystem,
                    isSelected = true
                )
            )
        }

        (db.subcategories ?: emptyList()).forEach { rawSub ->
            val sub = rawSub.sanitize()
            val parent = catMapById[sub.categoryId] ?: return@forEach
            categories.add(
                ImportCategoryItem(
                    id = sub.id,
                    originalId = sub.id.toString(),
                    name = sub.name,
                    isIncome = parent.isIncome,
                    categoryType = parent.categoryType,
                    iconResId = sub.iconResId,
                    isSystem = sub.isSystem,
                    defaultName = sub.defaultName,
                    defaultColor = sub.defaultColor,
                    defaultIconResId = sub.defaultIconResId,
                    defaultIconName = sub.defaultIconName,
                    color = sub.color,
                    iconName = sub.iconName,
                    parentCategoryName = parent.name,
                    matchStatus = CategoryMatchStatus.NEW_CATEGORY,
                    createAsNew = !sub.isSystem,
                    isSelected = true
                )
            )
        }

        // 3. Subscriptions (preserve full subscription metadata)
        val subscriptions = (db.subscriptions ?: emptyList()).map { rawSub ->
            val sub = rawSub.sanitize()
            ImportSubscriptionItem(
                id = sub.id,
                merchantName = sub.merchantName,
                amount = sub.amount,
                billingCycle = sub.billingCycle ?: "MONTHLY",
                nextPaymentDate = sub.nextPaymentDate,
                categoryName = sub.category,
                subcategory = sub.subcategory,
                bankName = sub.bankName,
                umn = sub.umn,
                smsBody = sub.smsBody,
                lastPaidDate = sub.lastPaidDate,
                state = sub.state,
                isSample = sub.isSample,
                createdAt = sub.createdAt,
                updatedAt = sub.updatedAt,
                ownerId = sub.ownerId,
                currency = sub.currency,
                isSelected = true
            )
        }

        // 4. Transactions (preserve last4s, targetCurrency, and all ledger/SMS/attachment fields)
        val transactions = (db.transactions ?: emptyList()).map { rawTxn ->
            val txn = rawTxn.sanitize()
            val effectiveFromId = txn.fromAccountId?.takeIf { it.isNotBlank() } ?: txn.accountId?.takeIf { it.isNotBlank() }
            val mappedAccount = effectiveFromId?.let { accountMap[it] }
            val mappedToAccount = txn.toAccountId?.takeIf { it.isNotBlank() }?.let { accountMap[it] }
            ImportTransactionItem(
                id = txn.id,
                merchantName = ImportParserUtils.resolveImportedMerchantName(
                    rawMerchant = txn.merchantName,
                    subcategory = txn.subcategory,
                    category = txn.category
                ),
                amount = txn.amount,
                transactionType = txn.transactionType,
                dateTime = txn.dateTime,
                categoryName = txn.category,
                subcategoryName = txn.subcategory,
                originalBankName = mappedAccount?.bankName ?: txn.fromAccount,
                originalAccountLast4 = mappedAccount?.accountLast4 ?: txn.fromAccount.orEmpty(),
                mappedAccountId = mappedAccount?.id ?: effectiveFromId,
                toBankName = mappedToAccount?.bankName ?: txn.toAccount,
                toAccountLast4 = mappedToAccount?.accountLast4 ?: txn.toAccount.orEmpty(),
                mappedToAccountId = mappedToAccount?.id ?: txn.toAccountId,
                targetAmount = txn.targetAmount,
                targetCurrency = mappedToAccount?.currency,
                currency = txn.currency,
                description = txn.description,
                uuid = txn.uuid,
                smsBody = txn.smsBody,
                smsSender = txn.smsSender,
                balanceAfter = txn.balanceAfter,
                reference = txn.reference,
                billingCycle = txn.billingCycle,
                attachments = txn.attachments,
                isRecurring = txn.isRecurring,
                subscriptionId = txn.subscriptionId,
                isDeleted = txn.isDeleted,
                isSample = txn.isSample,
                isDuplicateDismissed = txn.isDuplicateDismissed,
                createdAt = txn.createdAt,
                updatedAt = txn.updatedAt,
                ownerId = txn.ownerId,
                isSelected = true
            )
        }

        ParsedImportData(
            source = ImportSource.VITTIFY,
            accounts = accounts,
            categories = categories,
            subscriptions = subscriptions,
            transactions = transactions,
            rawMetadata = "Vittify Backup v${backup.metadata.appVersion} (${backup.metadata.statistics.totalTransactions} transactions)",
            vittifyBackup = backup
        )
    }
}
