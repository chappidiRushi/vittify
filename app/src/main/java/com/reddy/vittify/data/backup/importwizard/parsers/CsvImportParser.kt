package com.reddy.vittify.data.backup.importwizard.parsers

import android.content.Context
import android.net.Uri
import android.util.Log
import com.opencsv.CSVReader
import com.reddy.vittify.data.backup.importwizard.CategoryMatchStatus
import com.reddy.vittify.data.backup.importwizard.ImportAccountItem
import com.reddy.vittify.data.backup.importwizard.ImportCategoryItem
import com.reddy.vittify.data.backup.importwizard.ImportSource
import com.reddy.vittify.data.backup.importwizard.ImportTransactionItem
import com.reddy.vittify.data.backup.importwizard.ParsedImportData
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.utils.NanoId
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStreamReader
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CsvImportParser @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "CsvImportParser"
    }

    suspend fun parse(uri: Uri): ParsedImportData = withContext(Dispatchers.IO) {
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Cannot open CSV stream at $uri")

        val accounts = mutableListOf<ImportAccountItem>()
        val categories = mutableListOf<ImportCategoryItem>()
        val transactions = mutableListOf<ImportTransactionItem>()
        val rawAccountKeys = linkedMapOf<Pair<String, String>, Triple<String, String, String>>()
        fun recordAccountKey(bank: String, accHint: String, currency: String) {
            if (bank.isBlank()) return
            val normBank = bank.trim().lowercase(Locale.ROOT)
            val normHint = accHint.trim().lowercase(Locale.ROOT)
            val key = normBank to normHint
            if (!rawAccountKeys.containsKey(key)) {
                rawAccountKeys[key] = Triple(bank.trim(), accHint.trim(), currency.ifBlank { "INR" })
            }
        }

        InputStreamReader(inputStream).use { reader ->
            CSVReader(reader).use { csvReader ->
                val lines = csvReader.readAll()
                if (lines.isEmpty()) return@withContext ParsedImportData(ImportSource.CSV)

                // Header finding: skip any initial comments (starting with #)
                var headerIndex = -1
                var headers: Map<String, Int> = emptyMap()

                for (i in lines.indices) {
                    val firstCol = lines[i].firstOrNull()?.trim() ?: ""
                    if (firstCol.startsWith("#") || firstCol.isBlank()) continue
                    // Found header row
                    headerIndex = i
                    headers = lines[i].mapIndexed { idx, col ->
                        col.trim().lowercase(Locale.ROOT) to idx
                    }.toMap()
                    break
                }

                if (headerIndex == -1 || headerIndex >= lines.size - 1) {
                    return@withContext ParsedImportData(ImportSource.CSV)
                }

                val dateCol = headers["date"] ?: 0
                val timeCol = headers["time"]
                val merchantCol = headers["merchant"] ?: headers["merchant / title"] ?: headers["payee"] ?: headers["title"] ?: 2
                val catCol = headers["category"] ?: 3
                val subcatCol = headers["subcategory"]
                val typeCol = headers["type"] ?: 4
                val amountCol = headers["amount"] ?: 5
                val currencyCol = headers["currency"]
                val bankCol = headers["bank"] ?: 6
                val accCol = headers["account"] ?: 7
                val toBankCol = headers["to bank"] ?: headers["destination bank"]
                val toAccCol = headers["to account"] ?: headers["destination account"]
                val targetAmountCol = headers["target amount"]
                val descCol = headers["description"] ?: headers["note"] ?: 9

                for (rowIdx in (headerIndex + 1) until lines.size) {
                    val row = lines[rowIdx]
                    if (row.isEmpty() || row.all { it.isBlank() } || row[0].trim().startsWith("#")) continue

                    val dateStr = row.getOrNull(dateCol)?.trim() ?: ""
                    val timeStr = timeCol?.let { row.getOrNull(it)?.trim() } ?: "12:00:00"
                    val rawMerchant = row.getOrNull(merchantCol)?.trim() ?: ""
                    val catStr = row.getOrNull(catCol)?.trim()?.ifBlank { "Other" } ?: "Other"
                    val subcatStr = subcatCol?.let { row.getOrNull(it)?.trim() }?.takeIf { it.isNotBlank() }
                    val typeStr = row.getOrNull(typeCol)?.trim()?.uppercase(Locale.ROOT) ?: "EXPENSE"
                    val amountStr = row.getOrNull(amountCol)?.trim()?.replace(",", "") ?: "0"
                    val currencyStr = currencyCol?.let { row.getOrNull(it)?.trim()?.uppercase(Locale.ROOT) }?.takeIf { it.isNotBlank() } ?: "INR"
                    val bankStr = row.getOrNull(bankCol)?.trim() ?: ""
                    val accNumStr = row.getOrNull(accCol)?.trim() ?: ""
                    val toBankStr = toBankCol?.let { row.getOrNull(it)?.trim() }?.takeIf { it.isNotBlank() }
                    val toAccStr = toAccCol?.let { row.getOrNull(it)?.trim() }?.takeIf { it.isNotBlank() }
                    val targetAmt = targetAmountCol?.let { col ->
                        row.getOrNull(col)?.trim()?.replace(",", "")?.takeIf { it.isNotBlank() }?.let {
                            try { BigDecimal(it).abs() } catch (_: Exception) { null }
                        }
                    }
                    val descStr = descCol?.let { row.getOrNull(it)?.trim() }?.takeIf { it.isNotBlank() }

                    val merchant = if (rawMerchant.isNotBlank()) {
                        rawMerchant
                    } else {
                        subcatStr?.takeIf { it.isNotBlank() } ?: catStr.ifBlank { "Transaction" }
                    }

                    val amount = try {
                        BigDecimal(amountStr).abs()
                    } catch (e: Exception) {
                        BigDecimal.ZERO
                    }

                    val dateTime = ImportParserUtils.parseFlexibleDateTime(dateStr, timeStr)

                    val txnType = when {
                        typeStr.contains("INCOME") -> TransactionType.INCOME
                        typeStr.contains("TRANSFER") -> TransactionType.TRANSFER
                        typeStr.contains("CREDIT") -> TransactionType.CREDIT
                        typeStr.contains("INVEST") -> TransactionType.INVESTMENT
                        typeStr.contains("BALANCE") -> TransactionType.BALANCE_UPDATE
                        else -> TransactionType.EXPENSE
                    }

                    recordAccountKey(bankStr, accNumStr, currencyStr)
                    if (!toBankStr.isNullOrBlank()) {
                        recordAccountKey(toBankStr, toAccStr.orEmpty(), currencyStr)
                    }

                    transactions.add(
                        ImportTransactionItem(
                            merchantName = merchant,
                            amount = amount,
                            targetAmount = targetAmt,
                            transactionType = txnType,
                            dateTime = dateTime,
                            categoryName = catStr,
                            subcategoryName = subcatStr,
                            originalBankName = bankStr.ifBlank { null },
                            originalAccountLast4 = accNumStr,
                            toBankName = toBankStr,
                            toAccountLast4 = toAccStr,
                            currency = currencyStr,
                            description = descStr,
                            isSelected = true
                        )
                    )
                }
            }
        }

        // Infer distinct Accounts (preserving same-bank multiple accounts via account hint/last4)
        val usedLast4s = mutableSetOf<String>()
        rawAccountKeys.values.forEach { (bankName, accHint, currency) ->
            val isWallet = ImportParserUtils.looksLikeWallet(bankName, accHint)
            val resolvedLast4 = ImportParserUtils.resolveLast4(
                bankName = bankName,
                accountHint = accHint,
                isWallet = isWallet,
                seedKey = accHint,
                usedNonWalletLast4s = usedLast4s
            )
            accounts.add(
                ImportAccountItem(
                    id = NanoId.generate(),
                    bankName = bankName,
                    accountLast4 = resolvedLast4,
                    accountName = accHint.ifBlank { bankName },
                    balance = BigDecimal.ZERO,
                    currency = currency,
                    isWallet = isWallet,
                    isCreditCard = accHint.contains("cc", ignoreCase = true) || accHint.contains("credit", ignoreCase = true),
                    isSelected = true
                )
            )
        }

        if (accounts.isEmpty()) {
            accounts.add(
                ImportAccountItem(
                    id = NanoId.generate(),
                    bankName = "Primary Account",
                    accountLast4 = ImportParserUtils.resolveLast4("Primary Account", null, isWallet = false, usedNonWalletLast4s = usedLast4s),
                    accountName = "Primary Account",
                    balance = BigDecimal.ZERO,
                    currency = "INR",
                    isSelected = true
                )
            )
        }

        val mappedTransactions = ImportParserUtils.linkTransactionsToAccounts(transactions, accounts)

        // Infer Categories
        val distinctCats = transactions.map { it.categoryName to it.subcategoryName }.distinct()
        distinctCats.forEach { (catName, subcatName) ->
            if (categories.none { it.name.equals(catName, ignoreCase = true) && it.parentCategoryName == null }) {
                categories.add(
                    ImportCategoryItem(
                        name = catName,
                        parentCategoryName = null,
                        matchStatus = CategoryMatchStatus.NEW_CATEGORY,
                        createAsNew = true,
                        isSelected = true
                    )
                )
            }
            if (!subcatName.isNullOrBlank() && categories.none { it.name.equals(subcatName, ignoreCase = true) && it.parentCategoryName.equals(catName, ignoreCase = true) }) {
                categories.add(
                    ImportCategoryItem(
                        name = subcatName,
                        parentCategoryName = catName,
                        matchStatus = CategoryMatchStatus.NEW_CATEGORY,
                        createAsNew = true,
                        isSelected = true
                    )
                )
            }
        }

        Log.d(TAG, "Parsed CSV: ${accounts.size} accounts, ${categories.size} categories, ${mappedTransactions.size} transactions")

        ParsedImportData(
            source = ImportSource.CSV,
            accounts = accounts,
            categories = categories,
            subscriptions = emptyList(),
            transactions = mappedTransactions,
            rawMetadata = "CSV Import (${mappedTransactions.size} transactions)"
        )
    }
}
