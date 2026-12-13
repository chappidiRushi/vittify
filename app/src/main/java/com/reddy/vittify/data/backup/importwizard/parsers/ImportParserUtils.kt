package com.reddy.vittify.data.backup.importwizard.parsers

import com.reddy.vittify.data.backup.importwizard.ImportAccountItem
import com.reddy.vittify.data.backup.importwizard.ImportTransactionItem
import com.reddy.vittify.data.database.entity.TransactionType
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal object ImportParserUtils {

    private val MISSING_OR_GENERIC_MERCHANTS = setOf(
        "miscellaneous",
        "misc",
        "unknown",
        "unknown merchant",
        "null",
        "n/a",
        "none",
        "-"
    )

    /**
     * Resolves the merchant name for an imported transaction.
     * When the raw merchant is missing or generic (e.g. "Miscellaneous", "Unknown"),
     * falls back to subcategory first, then category, and finally [fallback].
     */
    fun resolveImportedMerchantName(
        rawMerchant: String?,
        subcategory: String?,
        category: String?,
        fallback: String = "Transaction"
    ): String {
        val trimmedMerchant = rawMerchant?.trim().orEmpty()
        val isMissingOrGeneric = trimmedMerchant.isBlank() ||
            trimmedMerchant.lowercase(Locale.ROOT) in MISSING_OR_GENERIC_MERCHANTS

        if (!isMissingOrGeneric) {
            return trimmedMerchant
        }

        return subcategory?.trim()?.takeIf { it.isNotBlank() }
            ?: category?.trim()?.takeIf { it.isNotBlank() }
            ?: fallback
    }

    private val DATE_FORMATTERS = listOf(
        DateTimeFormatter.ISO_LOCAL_DATE,
        DateTimeFormatter.ofPattern("yyyy/MM/dd"),
        DateTimeFormatter.ofPattern("dd-MM-yyyy"),
        DateTimeFormatter.ofPattern("dd/MM/yyyy"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy"),
        DateTimeFormatter.ofPattern("yyyy-M-d"),
        DateTimeFormatter.ofPattern("d-M-yyyy"),
        DateTimeFormatter.ofPattern("d/M/yyyy")
    )

    private val TIME_FORMATTERS = listOf(
        DateTimeFormatter.ofPattern("H:mm:ss"),
        DateTimeFormatter.ofPattern("H:mm"),
        DateTimeFormatter.ofPattern("HH:mm:ss"),
        DateTimeFormatter.ofPattern("HH:mm")
    )

    fun looksLikeWallet(bankName: String, accountHint: String?): Boolean {
        val combined = "$bankName ${accountHint.orEmpty()}".lowercase(Locale.ROOT)
        return combined.contains("wallet") || combined.contains("cash")
    }

    /**
     * Resolves a canonical AccountBalanceEntity.accountLast4 ("wallet" for cash wallets,
     * explicit 4 digits if present, or deterministic non-colliding 4 digits otherwise).
     */
    fun resolveLast4(
        bankName: String,
        accountHint: String?,
        isWallet: Boolean,
        seedKey: String = "",
        usedNonWalletLast4s: MutableSet<String>? = null
    ): String {
        val hint = accountHint?.trim().orEmpty()
        if (isWallet || hint.equals("wallet", ignoreCase = true)) {
            return "wallet"
        }
        val explicitDigits = when {
            hint.length == 4 && hint.all { it.isDigit() } -> hint
            hint.length > 4 && hint.takeLast(4).all { it.isDigit() } -> hint.takeLast(4)
            else -> null
        }
        if (explicitDigits != null) {
            usedNonWalletLast4s?.add(explicitDigits)
            return explicitDigits
        }

        val seed = "${bankName.trim().lowercase(Locale.ROOT)}|${hint.lowercase(Locale.ROOT)}|$seedKey"
        var codeNum = ((seed.hashCode() and 0x7fffffff) % 9000) + 1000
        if (usedNonWalletLast4s != null) {
            var attempts = 0
            while (usedNonWalletLast4s.contains("%04d".format(Locale.ROOT, codeNum)) && attempts < 9000) {
                codeNum = ((codeNum - 1000 + 1) % 9000) + 1000
                attempts++
            }
        }
        val resolved = "%04d".format(Locale.ROOT, codeNum)
        usedNonWalletLast4s?.add(resolved)
        return resolved
    }

    fun parseFlexibleDateTime(dateStr: String?, timeStr: String?): LocalDateTime {
        val rawDate = dateStr?.trim().orEmpty()
        val rawTime = timeStr?.trim().orEmpty()

        if (rawDate.isBlank()) return LocalDateTime.now()

        // Try direct ISO LocalDateTime first if date cell already holds date+time
        try {
            if (rawDate.contains('T')) return LocalDateTime.parse(rawDate)
        } catch (_: Exception) {
        }

        val datePart = rawDate.substringBefore(' ').substringBefore('T').trim()
        val embeddedTime = rawDate.substringAfter(' ', "").ifBlank {
            rawDate.substringAfter('T', "")
        }.trim()
        val effectiveTime = rawTime.ifBlank { embeddedTime }.ifBlank { "12:00:00" }

        val parsedDate = DATE_FORMATTERS.firstNotNullOfOrNull { fmt ->
            try {
                LocalDate.parse(datePart, fmt)
            } catch (_: Exception) {
                null
            }
        } ?: return LocalDateTime.now()

        val parsedTime = TIME_FORMATTERS.firstNotNullOfOrNull { fmt ->
            try {
                LocalTime.parse(effectiveTime.substringBefore('.'), fmt)
            } catch (_: Exception) {
                null
            }
        } ?: LocalTime.NOON

        return LocalDateTime.of(parsedDate, parsedTime)
    }

    fun findMatchingAccount(
        accounts: List<ImportAccountItem>,
        bankName: String?,
        accountHint: String?
    ): ImportAccountItem? {
        val bank = bankName?.trim().orEmpty()
        val hint = accountHint?.trim().orEmpty()
        if (bank.isBlank() && hint.isBlank()) return null

        val bankMatches = if (bank.isNotBlank()) {
            accounts.filter { it.bankName.equals(bank, ignoreCase = true) }
        } else {
            accounts
        }

        if (hint.isNotBlank()) {
            val exactHint = bankMatches.firstOrNull {
                it.accountLast4.equals(hint, ignoreCase = true) ||
                    it.accountName.equals(hint, ignoreCase = true)
            }
            if (exactHint != null) return exactHint

            if (hint.length >= 4 && hint.takeLast(4).all { it.isDigit() }) {
                val tail = hint.takeLast(4)
                val byTail = bankMatches.firstOrNull { it.accountLast4 == tail }
                if (byTail != null) return byTail
            }
        }

        if (bankMatches.size == 1) return bankMatches.first()
        return bankMatches.firstOrNull()
    }

    fun inferTransferDestination(
        accounts: List<ImportAccountItem>,
        sourceAccount: ImportAccountItem?,
        toBank: String?,
        toAccountHint: String?,
        noteOrMerchant: String?
    ): ImportAccountItem? {
        val direct = findMatchingAccount(accounts, toBank, toAccountHint)
        if (direct != null) return direct

        val text = noteOrMerchant?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (text.isBlank()) return null

        val candidates = accounts.filter { it.id != sourceAccount?.id }
        if (candidates.isEmpty()) return null

        val afterTo = text.substringAfter(" to ", "").trim()
        val searchTexts = listOfNotNull(afterTo.takeIf { it.isNotBlank() }, text)

        for (needle in searchTexts) {
            val matched = candidates.filter { acc ->
                val bankLower = acc.bankName.lowercase(Locale.ROOT)
                val firstWord = bankLower.substringBefore(' ').trim()
                val acronym = acc.bankName.split(" ")
                    .filter { it.isNotBlank() && !it.equals("of", ignoreCase = true) }
                    .map { it.first().lowercaseChar() }
                    .joinToString("")
                needle.contains(bankLower) ||
                    (firstWord.length >= 3 && needle.contains(firstWord)) ||
                    (acronym.length >= 3 && needle.contains(acronym)) ||
                    (acc.accountLast4.length == 4 && needle.contains(acc.accountLast4)) ||
                    (acc.accountName?.let { it.length >= 3 && needle.contains(it.lowercase(Locale.ROOT)) } == true)
            }
            if (matched.size == 1) return matched.first()
        }
        return null
    }

    fun linkTransactionsToAccounts(
        transactions: List<ImportTransactionItem>,
        accounts: List<ImportAccountItem>,
        fallbackToFirstAccount: Boolean = true
    ): List<ImportTransactionItem> {
        return transactions.map { txn ->
            val mappedAcc = findMatchingAccount(accounts, txn.originalBankName, txn.originalAccountLast4)
                ?: if (fallbackToFirstAccount) accounts.firstOrNull() else null

            val resolvedDest = if (txn.transactionType == TransactionType.TRANSFER) {
                inferTransferDestination(
                    accounts = accounts,
                    sourceAccount = mappedAcc,
                    toBank = txn.toBankName,
                    toAccountHint = txn.toAccountLast4,
                    noteOrMerchant = listOfNotNull(txn.description, txn.merchantName).joinToString(" ")
                )
            } else null

            txn.copy(
                mappedAccountId = mappedAcc?.id,
                originalBankName = mappedAcc?.bankName ?: txn.originalBankName,
                originalAccountLast4 = mappedAcc?.accountLast4?.takeIf { it.isNotBlank() } ?: txn.originalAccountLast4?.trim(),
                currency = txn.currency.ifBlank { mappedAcc?.currency ?: "INR" },
                mappedToAccountId = resolvedDest?.id ?: txn.mappedToAccountId,
                toBankName = resolvedDest?.bankName ?: txn.toBankName,
                toAccountLast4 = resolvedDest?.accountLast4 ?: txn.toAccountLast4,
                targetCurrency = resolvedDest?.currency ?: txn.targetCurrency
            )
        }
    }
}
