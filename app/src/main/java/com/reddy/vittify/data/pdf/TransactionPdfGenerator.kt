package com.reddy.vittify.data.pdf

import android.content.Context
import com.reddy.vittify.R
import com.reddy.vittify.data.currency.CurrencyConversionService
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.repository.CurrencyRepository
import com.reddy.vittify.presentation.ui.features.settings.pdfreport.PdfGroupingMode
import com.reddy.vittify.presentation.ui.features.settings.pdfreport.PdfSortOrder
import com.reddy.vittify.utils.CurrencyFormatter
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

@Singleton
class TransactionPdfGenerator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val currencyRepository: CurrencyRepository,
    private val currencyConversionService: CurrencyConversionService
) {

    init {
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)
    }

    companion object {
        private const val PAGE_W = 595f
        private const val PAGE_H = 841f
        private val PAGE_SIZE = PDRectangle(PAGE_W, PAGE_H)
        private const val MARGIN = 36f
        private const val CONTENT_W = PAGE_W - MARGIN * 2
        private const val FOOTER_H = 26f
        private const val BOTTOM_LIMIT = MARGIN + FOOTER_H + 8f

        // Refined executive palette (RGB 0..1)
        private val BRAND_NAVY = floatArrayOf(0.098f, 0.137f, 0.247f)      // #19233F
        private val BRAND_ACCENT = floatArrayOf(0.243f, 0.388f, 0.929f)    // #3E63ED
        private val SURFACE_SOFT = floatArrayOf(0.965f, 0.973f, 0.988f)    // #F6F8FC
        private val SURFACE_ALT = floatArrayOf(0.980f, 0.984f, 0.992f)     // #FAFBFC
        private val BORDER_LIGHT = floatArrayOf(0.867f, 0.886f, 0.922f)    // #DDE2EB
        private val TEXT_PRIMARY = floatArrayOf(0.090f, 0.106f, 0.145f)    // #171B25
        private val TEXT_MUTED = floatArrayOf(0.420f, 0.455f, 0.525f)      // #6B7486
        private val INCOME_GREEN = floatArrayOf(0.067f, 0.518f, 0.341f)    // #118457
        private val EXPENSE_CORAL = floatArrayOf(0.804f, 0.220f, 0.204f)   // #CD3834
        private val WHITE = floatArrayOf(1f, 1f, 1f)

        private val CATEGORY_COLORS = listOf(
            floatArrayOf(0.243f, 0.388f, 0.929f),
            floatArrayOf(0.855f, 0.314f, 0.294f),
            floatArrayOf(0.067f, 0.592f, 0.420f),
            floatArrayOf(0.922f, 0.608f, 0.145f),
            floatArrayOf(0.494f, 0.278f, 0.878f),
            floatArrayOf(0.039f, 0.620f, 0.761f),
            floatArrayOf(0.910f, 0.443f, 0.192f),
            floatArrayOf(0.392f, 0.635f, 0.275f)
        )

        private val DT_FORMATTER = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")
        private val DATE_FORMATTER = DateTimeFormatter.ofPattern("dd MMM yyyy")
        private val SHORT_DATE = DateTimeFormatter.ofPattern("dd MMM yy")
        private val TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm")
    }

    private data class FontPair(
        val regular: PDFont,
        val bold: PDFont
    )

    data class AccountSummary(
        val entity: AccountBalanceEntity,
        val openingBalance: BigDecimal,
        val closingBalance: BigDecimal,
        val totalIncome: BigDecimal,
        val totalExpense: BigDecimal,
        val txCount: Int
    )

    private data class StatementEntry(
        val transaction: TransactionEntity,
        val debit: BigDecimal?,
        val credit: BigDecimal?,
        val runningBalance: BigDecimal
    )

    fun generate(
        outputFile: File,
        accounts: List<AccountBalanceEntity>,
        transactions: List<TransactionEntity>,
        startDate: LocalDate,
        endDate: LocalDate,
        reportTitle: String = "Account Statement & Financial Report",
        groupingMode: PdfGroupingMode = PdfGroupingMode.BY_ACCOUNT,
        sortOrder: PdfSortOrder = PdfSortOrder.DESCENDING,
        includeCategoryChart: Boolean = true
    ) {
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)
        val doc = PDDocument()
        try {
            val fonts = loadFonts(doc)
            val baseCurrency = runBlocking { currencyRepository.effectiveBaseCurrencyCode.first() }
            val validTx = transactions.filter { !it.isDeleted && !it.transactionType.isBalanceMarker() }
            val summaries = buildAccountSummaries(accounts, validTx)

            when (groupingMode) {
                PdfGroupingMode.BY_ACCOUNT -> {
                    generateByAccountStatement(
                        doc = doc,
                        fonts = fonts,
                        summaries = summaries,
                        allTransactions = validTx,
                        startDate = startDate,
                        endDate = endDate,
                        reportTitle = reportTitle,
                        sortOrder = sortOrder,
                        baseCurrency = baseCurrency
                    )
                }

                PdfGroupingMode.BY_DATE -> {
                    val sortedTx = when (sortOrder) {
                        PdfSortOrder.ASCENDING -> validTx.sortedBy { it.dateTime }
                        PdfSortOrder.DESCENDING -> validTx.sortedByDescending { it.dateTime }
                    }
                    addOverviewCoverPage(
                        doc = doc,
                        fonts = fonts,
                        summaries = summaries,
                        startDate = startDate,
                        endDate = endDate,
                        title = reportTitle,
                        baseCurrency = baseCurrency
                    )
                    addChronologicalLedgerPages(
                        doc = doc,
                        fonts = fonts,
                        transactions = sortedTx,
                        summaries = summaries,
                        startDate = startDate,
                        endDate = endDate
                    )
                }
            }

            if (includeCategoryChart) {
                val catBreakdown = buildCategoryBreakdown(validTx, accounts, baseCurrency)
                if (catBreakdown.isNotEmpty()) {
                    addCategoryPage(doc, fonts, catBreakdown, startDate, endDate, baseCurrency)
                }
            }

            stampPageFooters(doc, fonts)
            doc.save(outputFile)
        } finally {
            doc.close()
        }
    }

    private fun loadFonts(doc: PDDocument): FontPair {
        return try {
            val regular = context.resources.openRawResource(R.font.sn_pro_regular).use {
                PDType0Font.load(doc, it)
            }
            val bold = context.resources.openRawResource(R.font.sn_pro_bold).use {
                PDType0Font.load(doc, it)
            }
            FontPair(regular = regular, bold = bold)
        } catch (_: Exception) {
            FontPair(regular = PDType1Font.HELVETICA, bold = PDType1Font.HELVETICA_BOLD)
        }
    }

    private fun convertPdfAmount(amount: BigDecimal, fromCurrency: String, toCurrency: String): BigDecimal {
        if (fromCurrency.equals(toCurrency, ignoreCase = true) || amount.compareTo(BigDecimal.ZERO) == 0) {
            return amount
        }
        return runBlocking {
            currencyConversionService.convertAmount(
                amount = amount,
                fromCurrency = fromCurrency,
                toCurrency = toCurrency
            )
        }
    }

    private fun TransactionEntity.effectiveAmountForAccount(acc: AccountBalanceEntity): BigDecimal {
        val raw = if (transactionType == TransactionType.TRANSFER &&
            (toAccountId == acc.id || (toAccountId == null && toAccount == acc.accountLast4)) &&
            targetAmount != null
        ) {
            targetAmount
        } else {
            amount
        }
        return if (!currency.equals(acc.currency, ignoreCase = true) &&
            !(transactionType == TransactionType.TRANSFER && (toAccountId == acc.id || (toAccountId == null && toAccount == acc.accountLast4)) && targetAmount != null)
        ) {
            convertPdfAmount(raw, currency, acc.currency)
        } else {
            raw
        }
    }

    private fun buildAccountSummaries(
        accounts: List<AccountBalanceEntity>,
        transactions: List<TransactionEntity>
    ): List<AccountSummary> = accounts.map { acc ->
        val accTx = transactions.filter { it.belongsTo(acc) }
        var credits = BigDecimal.ZERO
        var debits = BigDecimal.ZERO
        accTx.forEach { tx ->
            val amt = tx.effectiveAmountForAccount(acc)
            when {
                tx.isCreditFor(acc) -> credits += amt
                tx.isDebitFor(acc) -> debits += amt
            }
        }
        val opening = if (acc.isCreditCard) {
            // CC closing = opening + debits(spend) - credits(repayment) => opening = closing - debits + credits
            acc.balance - debits + credits
        } else {
            acc.balance - credits + debits
        }
        AccountSummary(
            entity = acc,
            openingBalance = opening,
            closingBalance = acc.balance,
            totalIncome = credits,
            totalExpense = debits,
            txCount = accTx.size
        )
    }

    private fun buildCategoryBreakdown(
        transactions: List<TransactionEntity>,
        accounts: List<AccountBalanceEntity>,
        baseCurrency: String
    ): Map<String, BigDecimal> {
        val ccAccountIds = accounts.filter { it.isCreditCard }.map { it.id }.toSet()
        val ccLast4s = accounts.filter { it.isCreditCard && it.accountLast4.isNotBlank() }.map { it.accountLast4 }.toSet()
        return transactions
            .filter { tx ->
                tx.transactionType == TransactionType.EXPENSE ||
                    (tx.transactionType == TransactionType.CREDIT &&
                        (tx.accountId in ccAccountIds || tx.fromAccountId in ccAccountIds || tx.fromAccount in ccLast4s))
            }
            .groupBy { it.category.ifBlank { "Others" } }
            .mapValues { (_, list) ->
                list.fold(BigDecimal.ZERO) { s, t -> s + convertPdfAmount(t.amount, t.currency, baseCurrency) }
            }
            .entries.sortedByDescending { it.value }
            .take(8)
            .associate { it.key to it.value }
    }

    // ─── BY_ACCOUNT Bank Statement Mode ─────────────────────────────────────

    private fun generateByAccountStatement(
        doc: PDDocument,
        fonts: FontPair,
        summaries: List<AccountSummary>,
        allTransactions: List<TransactionEntity>,
        startDate: LocalDate,
        endDate: LocalDate,
        reportTitle: String,
        sortOrder: PdfSortOrder,
        baseCurrency: String
    ) {
        var page = PDPage(PAGE_SIZE).also { doc.addPage(it) }
        var cs = PDPageContentStream(doc, page)
        var y = drawDocumentHeader(cs, fonts, reportTitle, startDate, endDate)

        // Overall Totals Strip (converted to baseCurrency, subtracting CC debt from closing total)
        val totalIn = summaries.fold(BigDecimal.ZERO) { s, a -> s + convertPdfAmount(a.totalIncome, a.entity.currency, baseCurrency) }
        val totalOut = summaries.fold(BigDecimal.ZERO) { s, a -> s + convertPdfAmount(a.totalExpense, a.entity.currency, baseCurrency) }
        val totalClosing = summaries.fold(BigDecimal.ZERO) { s, a ->
            val converted = convertPdfAmount(a.closingBalance, a.entity.currency, baseCurrency)
            if (a.entity.isCreditCard) s - converted else s + converted
        }

        y = drawOverallKpiBar(
            cs = cs,
            fonts = fonts,
            yTop = y,
            accountsCount = summaries.size,
            totalTxCount = allTransactions.size,
            totalIn = totalIn,
            totalOut = totalOut,
            totalClosing = totalClosing,
            currency = baseCurrency
        )
        y -= 16f

        fun ensureSpace(neededHeight: Float, repeatHeaderFor: AccountSummary? = null) {
            if (y - neededHeight < BOTTOM_LIMIT) {
                cs.close()
                page = PDPage(PAGE_SIZE).also { doc.addPage(it) }
                cs = PDPageContentStream(doc, page)
                y = drawCompactContinuationHeader(cs, fonts, reportTitle, startDate, endDate)
                if (repeatHeaderFor != null) {
                    y = drawMiniAccountContinuationBanner(cs, fonts, repeatHeaderFor, y)
                    y = drawStatementTableHeader(cs, fonts, y)
                }
            }
        }

        val cols = listOf(
            Col("Date", 62f, Align.LEFT),
            Col("Particulars", 163f, Align.LEFT),
            Col("Category", 88f, Align.LEFT),
            Col("Debit", 70f, Align.RIGHT),
            Col("Credit", 70f, Align.RIGHT),
            Col("Balance", 70f, Align.RIGHT)
        )
        val rowH = 22f

        summaries.forEach { summary ->
            val acc = summary.entity
            val accTxChrono = allTransactions
                .filter { it.belongsTo(acc) }
                .sortedBy { it.dateTime }

            // Compute chronological running balances starting from openingBalance
            var running = summary.openingBalance
            val chronoEntries = accTxChrono.map { tx ->
                val isCred = tx.isCreditFor(acc)
                val isDeb = tx.isDebitFor(acc)
                val amt = tx.effectiveAmountForAccount(acc)
                val creditAmt = if (isCred) amt else null
                val debitAmt = if (isDeb) amt else null
                if (acc.isCreditCard) {
                    if (isDeb) running += amt
                    if (isCred) running -= amt
                } else {
                    if (isCred) running += amt
                    if (isDeb) running -= amt
                }
                StatementEntry(
                    transaction = tx,
                    debit = debitAmt,
                    credit = creditAmt,
                    runningBalance = running
                )
            }

            val displayEntries = when (sortOrder) {
                PdfSortOrder.ASCENDING -> chronoEntries
                PdfSortOrder.DESCENDING -> chronoEntries.reversed()
            }

            // Need space for account header (~72f) + table header (22f) + at least 1 row (22f)
            ensureSpace(120f)
            y = drawAccountStatementHeaderCard(cs, fonts, summary, startDate, endDate, y)
            y -= 6f

            if (displayEntries.isEmpty()) {
                fillRect(cs, MARGIN, y - 24f, CONTENT_W, 24f, SURFACE_ALT)
                drawRectStroke(cs, MARGIN, y - 24f, CONTENT_W, 24f, BORDER_LIGHT, 0.5f)
                drawText(
                    cs = cs,
                    text = "No transactions recorded for this period.",
                    font = fonts.regular,
                    size = 8.5f,
                    x = MARGIN + 10f,
                    y = y - 15f,
                    color = TEXT_MUTED
                )
                y -= 36f
            } else {
                y = drawStatementTableHeader(cs, fonts, y, cols)
                displayEntries.forEachIndexed { idx, entry ->
                    ensureSpace(rowH + 4f, repeatHeaderFor = summary)
                    val isAlt = idx % 2 == 1
                    drawStatementRow(
                        cs = cs,
                        fonts = fonts,
                        entry = entry,
                        currency = acc.currency,
                        cols = cols,
                        yTop = y,
                        rowH = rowH,
                        isAlt = isAlt
                    )
                    y -= rowH
                }
                // Closing balance summary footer line for account
                ensureSpace(24f)
                fillRect(cs, MARGIN, y - 20f, CONTENT_W, 20f, SURFACE_SOFT)
                drawLine(cs, MARGIN, y - 20f, MARGIN + CONTENT_W, y - 20f, BRAND_ACCENT, 0.8f)
                drawText(
                    cs = cs,
                    text = "Closing Balance (${acc.bankName} •••${acc.accountLast4})",
                    font = fonts.bold,
                    size = 8f,
                    x = MARGIN + 8f,
                    y = y - 13f,
                    color = TEXT_PRIMARY
                )
                drawRightAlignedText(
                    cs = cs,
                    text = formatAmt(summary.closingBalance, acc.currency, fonts.bold),
                    font = fonts.bold,
                    size = 8.5f,
                    rightX = MARGIN + CONTENT_W - 8f,
                    y = y - 13f,
                    color = BRAND_NAVY
                )
                y -= 36f
            }
        }

        // Handle any unlinked transactions not matched by any selected account (prevents transfer double-printing)
        val selectedAccountsList = summaries.map { it.entity }
        val unlinked = allTransactions.filter { tx ->
            selectedAccountsList.none { tx.belongsTo(it) }
        }.let { list ->
            when (sortOrder) {
                PdfSortOrder.ASCENDING -> list.sortedBy { it.dateTime }
                PdfSortOrder.DESCENDING -> list.sortedByDescending { it.dateTime }
            }
        }
        if (unlinked.isNotEmpty()) {
            ensureSpace(80f)
            fillRect(cs, MARGIN, y - 24f, CONTENT_W, 24f, SURFACE_SOFT)
            drawText(
                cs = cs,
                text = "Other Unlinked Transactions (${unlinked.size})",
                font = fonts.bold,
                size = 9.5f,
                x = MARGIN + 10f,
                y = y - 15f,
                color = BRAND_NAVY
            )
            y -= 28f
            y = drawStatementTableHeader(cs, fonts, y, cols)
            unlinked.forEachIndexed { idx, tx ->
                ensureSpace(rowH + 4f)
                val isCredit = tx.transactionType == TransactionType.INCOME ||
                    tx.transactionType == TransactionType.CREDIT
                val isDebit = tx.transactionType == TransactionType.EXPENSE ||
                    tx.transactionType == TransactionType.INVESTMENT
                drawStatementRow(
                    cs = cs,
                    fonts = fonts,
                    entry = StatementEntry(
                        transaction = tx,
                        debit = if (isDebit) tx.amount else null,
                        credit = if (isCredit) tx.amount else null,
                        runningBalance = BigDecimal.ZERO
                    ),
                    currency = tx.currency,
                    cols = cols,
                    yTop = y,
                    rowH = rowH,
                    isAlt = idx % 2 == 1,
                    hideBalance = true
                )
                y -= rowH
            }
        }

        cs.close()
    }

    private fun drawAccountStatementHeaderCard(
        cs: PDPageContentStream,
        fonts: FontPair,
        summary: AccountSummary,
        startDate: LocalDate,
        endDate: LocalDate,
        yTop: Float
    ): Float {
        val acc = summary.entity
        val cardH = 66f
        val yBottom = yTop - cardH

        fillRect(cs, MARGIN, yBottom, CONTENT_W, cardH, SURFACE_SOFT)
        fillRect(cs, MARGIN, yBottom, 4f, cardH, BRAND_ACCENT)
        drawRectStroke(cs, MARGIN, yBottom, CONTENT_W, cardH, BORDER_LIGHT, 0.6f)

        val title = acc.accountName?.takeIf { it.isNotBlank() } ?: acc.bankName
        val acctMask = if (acc.isWallet) "Wallet" else "•••• ${acc.accountLast4}"
        drawText(cs, "$title  ($acctMask)", fonts.bold, 11f, MARGIN + 14f, yTop - 18f, BRAND_NAVY)

        val typeBadge = when {
            acc.isCreditCard -> "CREDIT CARD"
            acc.isWallet -> "WALLET"
            else -> "BANK ACCOUNT"
        }
        drawRightAlignedText(
            cs = cs,
            text = "$typeBadge • ${acc.currency} • ${summary.txCount} txns",
            font = fonts.regular,
            size = 7.5f,
            rightX = MARGIN + CONTENT_W - 12f,
            y = yTop - 17f,
            color = TEXT_MUTED
        )

        drawLine(cs, MARGIN + 14f, yTop - 26f, MARGIN + CONTENT_W - 12f, yTop - 26f, BORDER_LIGHT, 0.5f)

        // 4 summary metrics across bottom of card
        val metrics = listOf(
            Triple("Opening Balance", formatAmt(summary.openingBalance, acc.currency, fonts.bold), TEXT_PRIMARY),
            Triple("Total Credits", formatAmt(summary.totalIncome, acc.currency, fonts.bold), INCOME_GREEN),
            Triple("Total Debits", formatAmt(summary.totalExpense, acc.currency, fonts.bold), EXPENSE_CORAL),
            Triple("Closing Balance", formatAmt(summary.closingBalance, acc.currency, fonts.bold), BRAND_NAVY)
        )
        val slotW = (CONTENT_W - 26f) / 4f
        metrics.forEachIndexed { idx, (label, value, color) ->
            val mx = MARGIN + 14f + idx * slotW
            drawText(cs, label, fonts.regular, 7f, mx, yTop - 39f, TEXT_MUTED)
            drawText(cs, value, fonts.bold, 9f, mx, yTop - 53f, color)
        }

        return yBottom
    }

    private fun drawMiniAccountContinuationBanner(
        cs: PDPageContentStream,
        fonts: FontPair,
        summary: AccountSummary,
        yTop: Float
    ): Float {
        val acc = summary.entity
        val h = 22f
        fillRect(cs, MARGIN, yTop - h, CONTENT_W, h, SURFACE_SOFT)
        fillRect(cs, MARGIN, yTop - h, 4f, h, BRAND_ACCENT)
        drawText(
            cs = cs,
            text = "${acc.bankName} (•••• ${acc.accountLast4}) — Continued",
            font = fonts.bold,
            size = 8.5f,
            x = MARGIN + 12f,
            y = yTop - 14f,
            color = BRAND_NAVY
        )
        return yTop - h - 4f
    }

    private fun drawStatementTableHeader(
        cs: PDPageContentStream,
        fonts: FontPair,
        yTop: Float,
        cols: List<Col> = listOf(
            Col("Date", 62f, Align.LEFT),
            Col("Particulars", 163f, Align.LEFT),
            Col("Category", 88f, Align.LEFT),
            Col("Debit", 70f, Align.RIGHT),
            Col("Credit", 70f, Align.RIGHT),
            Col("Balance", 70f, Align.RIGHT)
        )
    ): Float {
        val h = 22f
        val yBottom = yTop - h
        fillRect(cs, MARGIN, yBottom, CONTENT_W, h, BRAND_NAVY)
        var colX = MARGIN
        cols.forEach { col ->
            if (col.align == Align.RIGHT) {
                drawRightAlignedText(cs, col.label, fonts.bold, 7.5f, colX + col.w - 6f, yBottom + 7.5f, WHITE)
            } else {
                drawText(cs, col.label, fonts.bold, 7.5f, colX + 6f, yBottom + 7.5f, WHITE)
            }
            colX += col.w
        }
        return yBottom
    }

    private fun drawStatementRow(
        cs: PDPageContentStream,
        fonts: FontPair,
        entry: StatementEntry,
        currency: String,
        cols: List<Col>,
        yTop: Float,
        rowH: Float,
        isAlt: Boolean,
        hideBalance: Boolean = false
    ) {
        val tx = entry.transaction
        val yBottom = yTop - rowH
        if (isAlt) {
            fillRect(cs, MARGIN, yBottom, CONTENT_W, rowH, SURFACE_ALT)
        }

        val textY = yBottom + 11f
        val subY = yBottom + 3.5f
        var colX = MARGIN

        // Date + Time
        drawText(cs, tx.dateTime.format(SHORT_DATE), fonts.regular, 7.2f, colX + 6f, textY, TEXT_PRIMARY)
        drawText(cs, tx.dateTime.format(TIME_FORMATTER), fonts.regular, 6.2f, colX + 6f, subY, TEXT_MUTED)
        colX += cols[0].w

        // Particulars (Merchant + optional description)
        val merchant = truncateToWidth(tx.merchantName.ifBlank { "Transaction" }, fonts.bold, 7.5f, cols[1].w - 10f)
        drawText(cs, merchant, fonts.bold, 7.5f, colX + 6f, if (tx.description.isNullOrBlank()) yBottom + 7.5f else textY, TEXT_PRIMARY)
        if (!tx.description.isNullOrBlank()) {
            val note = truncateToWidth(tx.description, fonts.regular, 6.2f, cols[1].w - 10f)
            drawText(cs, note, fonts.regular, 6.2f, colX + 6f, subY, TEXT_MUTED)
        }
        colX += cols[1].w

        // Category + Subcategory
        val cat = truncateToWidth(tx.category.ifBlank { "—" }, fonts.regular, 7.2f, cols[2].w - 10f)
        drawText(cs, cat, fonts.regular, 7.2f, colX + 6f, if (tx.subcategory.isNullOrBlank()) yBottom + 7.5f else textY, TEXT_PRIMARY)
        if (!tx.subcategory.isNullOrBlank()) {
            val sub = truncateToWidth(tx.subcategory, fonts.regular, 6.2f, cols[2].w - 10f)
            drawText(cs, sub, fonts.regular, 6.2f, colX + 6f, subY, TEXT_MUTED)
        }
        colX += cols[2].w

        // Debit
        if (entry.debit != null) {
            drawRightAlignedText(cs, formatAmt(entry.debit, currency, fonts.bold), fonts.bold, 7.3f, colX + cols[3].w - 6f, yBottom + 7.5f, EXPENSE_CORAL)
        } else {
            drawRightAlignedText(cs, "—", fonts.regular, 7.3f, colX + cols[3].w - 6f, yBottom + 7.5f, TEXT_MUTED)
        }
        colX += cols[3].w

        // Credit
        if (entry.credit != null) {
            drawRightAlignedText(cs, formatAmt(entry.credit, currency, fonts.bold), fonts.bold, 7.3f, colX + cols[4].w - 6f, yBottom + 7.5f, INCOME_GREEN)
        } else {
            drawRightAlignedText(cs, "—", fonts.regular, 7.3f, colX + cols[4].w - 6f, yBottom + 7.5f, TEXT_MUTED)
        }
        colX += cols[4].w

        // Running Balance
        val balText = if (hideBalance) "—" else formatAmt(entry.runningBalance, currency, fonts.bold)
        drawRightAlignedText(cs, balText, fonts.bold, 7.3f, colX + cols[5].w - 6f, yBottom + 7.5f, TEXT_PRIMARY)

        drawLine(cs, MARGIN, yBottom, MARGIN + CONTENT_W, yBottom, BORDER_LIGHT, 0.35f)
    }

    // ─── BY_DATE Chronological Mode ─────────────────────────────────────────

    private fun addOverviewCoverPage(
        doc: PDDocument,
        fonts: FontPair,
        summaries: List<AccountSummary>,
        startDate: LocalDate,
        endDate: LocalDate,
        title: String,
        baseCurrency: String
    ) {
        val page = PDPage(PAGE_SIZE).also { doc.addPage(it) }
        PDPageContentStream(doc, page).use { cs ->
            var y = drawDocumentHeader(cs, fonts, title, startDate, endDate)

            val totalIncome = summaries.fold(BigDecimal.ZERO) { s, a -> s + convertPdfAmount(a.totalIncome, a.entity.currency, baseCurrency) }
            val totalExpense = summaries.fold(BigDecimal.ZERO) { s, a -> s + convertPdfAmount(a.totalExpense, a.entity.currency, baseCurrency) }
            val totalClosing = summaries.fold(BigDecimal.ZERO) { s, a ->
                val converted = convertPdfAmount(a.closingBalance, a.entity.currency, baseCurrency)
                if (a.entity.isCreditCard) s - converted else s + converted
            }
            val totalTx = summaries.sumOf { it.txCount }

            y = drawOverallKpiBar(cs, fonts, y, summaries.size, totalTx, totalIncome, totalExpense, totalClosing, baseCurrency)
            y -= 20f

            drawText(cs, "ACCOUNT OVERVIEW", fonts.bold, 9f, MARGIN, y, BRAND_ACCENT)
            y -= 6f
            drawLine(cs, MARGIN, y, MARGIN + CONTENT_W, y, BORDER_LIGHT, 0.7f)
            y -= 10f

            val cols = listOf(
                Col("Account", 173f, Align.LEFT),
                Col("Opening", 87f, Align.RIGHT),
                Col("Credits", 87f, Align.RIGHT),
                Col("Debits", 87f, Align.RIGHT),
                Col("Closing", 89f, Align.RIGHT)
            )
            y = drawStatementTableHeader(cs, fonts, y, cols)

            summaries.forEachIndexed { idx, summary ->
                val acc = summary.entity
                val rowH = 26f
                val yBottom = y - rowH
                if (idx % 2 == 1) fillRect(cs, MARGIN, yBottom, CONTENT_W, rowH, SURFACE_ALT)

                var colX = MARGIN
                val name = truncateToWidth(acc.accountName?.takeIf { it.isNotBlank() } ?: acc.bankName, fonts.bold, 8.2f, cols[0].w - 10f)
                val mask = if (acc.isWallet) "Wallet" else "•••• ${acc.accountLast4} • ${summary.txCount} txns"
                drawText(cs, name, fonts.bold, 8.2f, colX + 6f, yBottom + 14f, TEXT_PRIMARY)
                drawText(cs, mask, fonts.regular, 6.8f, colX + 6f, yBottom + 4.5f, TEXT_MUTED)
                colX += cols[0].w

                drawRightAlignedText(cs, formatAmt(summary.openingBalance, acc.currency, fonts.regular), fonts.regular, 8f, colX + cols[1].w - 6f, yBottom + 9.5f, TEXT_PRIMARY)
                colX += cols[1].w
                drawRightAlignedText(cs, formatAmt(summary.totalIncome, acc.currency, fonts.bold), fonts.bold, 8f, colX + cols[2].w - 6f, yBottom + 9.5f, INCOME_GREEN)
                colX += cols[2].w
                drawRightAlignedText(cs, formatAmt(summary.totalExpense, acc.currency, fonts.bold), fonts.bold, 8f, colX + cols[3].w - 6f, yBottom + 9.5f, EXPENSE_CORAL)
                colX += cols[3].w
                drawRightAlignedText(cs, formatAmt(summary.closingBalance, acc.currency, fonts.bold), fonts.bold, 8.2f, colX + cols[4].w - 6f, yBottom + 9.5f, BRAND_NAVY)

                drawLine(cs, MARGIN, yBottom, MARGIN + CONTENT_W, yBottom, BORDER_LIGHT, 0.35f)
                y = yBottom
            }
        }
    }

    private fun addChronologicalLedgerPages(
        doc: PDDocument,
        fonts: FontPair,
        transactions: List<TransactionEntity>,
        summaries: List<AccountSummary>,
        startDate: LocalDate,
        endDate: LocalDate
    ) {
        if (transactions.isEmpty()) return
        val accountsMap = summaries.associate { it.entity.id to it.entity }
        val cols = listOf(
            Col("#", 26f, Align.LEFT),
            Col("Date", 62f, Align.LEFT),
            Col("Particulars", 145f, Align.LEFT),
            Col("Category", 85f, Align.LEFT),
            Col("Account", 81f, Align.LEFT),
            Col("Credit", 62f, Align.RIGHT),
            Col("Debit", 62f, Align.RIGHT)
        )
        val rowH = 22f
        val startYAfterHeader = PAGE_H - MARGIN - 54f
        val rowsPerPage = ((startYAfterHeader - BOTTOM_LIMIT - 22f) / rowH).toInt().coerceAtLeast(1)

        transactions.chunked(rowsPerPage).forEachIndexed { pageIdx, chunk ->
            val page = PDPage(PAGE_SIZE).also { doc.addPage(it) }
            PDPageContentStream(doc, page).use { cs ->
                var y = drawCompactContinuationHeader(cs, fonts, "Transaction Ledger", startDate, endDate)
                y = drawStatementTableHeader(cs, fonts, y, cols)

                chunk.forEachIndexed { rowIdx, tx ->
                    val globalIdx = pageIdx * rowsPerPage + rowIdx + 1
                    val yBottom = y - rowH
                    if (rowIdx % 2 == 1) fillRect(cs, MARGIN, yBottom, CONTENT_W, rowH, SURFACE_ALT)

                    var colX = MARGIN
                    drawText(cs, "$globalIdx", fonts.regular, 7.2f, colX + 6f, yBottom + 8f, TEXT_MUTED)
                    colX += cols[0].w

                    drawText(cs, tx.dateTime.format(SHORT_DATE), fonts.regular, 7.2f, colX + 4f, yBottom + 11f, TEXT_PRIMARY)
                    drawText(cs, tx.dateTime.format(TIME_FORMATTER), fonts.regular, 6.2f, colX + 4f, yBottom + 3.5f, TEXT_MUTED)
                    colX += cols[1].w

                    val merchant = truncateToWidth(tx.merchantName.ifBlank { "Transaction" }, fonts.bold, 7.5f, cols[2].w - 8f)
                    drawText(cs, merchant, fonts.bold, 7.5f, colX + 4f, if (tx.description.isNullOrBlank()) yBottom + 8f else yBottom + 11f, TEXT_PRIMARY)
                    if (!tx.description.isNullOrBlank()) {
                        drawText(cs, truncateToWidth(tx.description, fonts.regular, 6.2f, cols[2].w - 8f), fonts.regular, 6.2f, colX + 4f, yBottom + 3.5f, TEXT_MUTED)
                    }
                    colX += cols[2].w

                    val cat = truncateToWidth(tx.category.ifBlank { "—" }, fonts.regular, 7.2f, cols[3].w - 8f)
                    drawText(cs, cat, fonts.regular, 7.2f, colX + 4f, if (tx.subcategory.isNullOrBlank()) yBottom + 8f else yBottom + 11f, TEXT_PRIMARY)
                    if (!tx.subcategory.isNullOrBlank()) {
                        drawText(cs, truncateToWidth(tx.subcategory, fonts.regular, 6.2f, cols[3].w - 8f), fonts.regular, 6.2f, colX + 4f, yBottom + 3.5f, TEXT_MUTED)
                    }
                    colX += cols[3].w

                    val account = tx.accountId?.let { accountsMap[it] } ?: tx.fromAccountId?.let { accountsMap[it] }
                    val acctLabel = truncateToWidth(account?.bankName ?: "—", fonts.regular, 7f, cols[4].w - 8f)
                    val acctMask = account?.accountLast4?.let { "••$it" } ?: tx.fromAccount?.takeLast(4)?.let { "••$it" } ?: ""
                    drawText(cs, acctLabel, fonts.regular, 7f, colX + 4f, if (acctMask.isBlank()) yBottom + 8f else yBottom + 11f, TEXT_PRIMARY)
                    if (acctMask.isNotBlank()) {
                        drawText(cs, acctMask, fonts.regular, 6.2f, colX + 4f, yBottom + 3.5f, TEXT_MUTED)
                    }
                    colX += cols[4].w

                    val isCreditCard = account?.isCreditCard == true
                    val isIncome = tx.transactionType == TransactionType.INCOME ||
                        (tx.transactionType == TransactionType.CREDIT && !isCreditCard)
                    val isExpense = tx.transactionType == TransactionType.EXPENSE ||
                        (tx.transactionType == TransactionType.CREDIT && isCreditCard) ||
                        tx.transactionType == TransactionType.INVESTMENT

                    if (isIncome) {
                        drawRightAlignedText(cs, formatAmt(tx.amount, tx.currency, fonts.bold), fonts.bold, 7.3f, colX + cols[5].w - 6f, yBottom + 8f, INCOME_GREEN)
                    } else {
                        drawRightAlignedText(cs, "—", fonts.regular, 7.3f, colX + cols[5].w - 6f, yBottom + 8f, TEXT_MUTED)
                    }
                    colX += cols[5].w

                    if (isExpense) {
                        drawRightAlignedText(cs, formatAmt(tx.amount, tx.currency, fonts.bold), fonts.bold, 7.3f, colX + cols[6].w - 6f, yBottom + 8f, EXPENSE_CORAL)
                    } else {
                        drawRightAlignedText(cs, "—", fonts.regular, 7.3f, colX + cols[6].w - 6f, yBottom + 8f, TEXT_MUTED)
                    }

                    drawLine(cs, MARGIN, yBottom, MARGIN + CONTENT_W, yBottom, BORDER_LIGHT, 0.35f)
                    y = yBottom
                }
            }
        }
    }

    // ─── Category Breakdown Page ─────────────────────────────────────────────

    private fun addCategoryPage(
        doc: PDDocument,
        fonts: FontPair,
        breakdown: Map<String, BigDecimal>,
        startDate: LocalDate,
        endDate: LocalDate,
        baseCurrency: String
    ) {
        val page = PDPage(PAGE_SIZE).also { doc.addPage(it) }
        PDPageContentStream(doc, page).use { cs ->
            val yTop = drawCompactContinuationHeader(cs, fonts, "Spending by Category", startDate, endDate)

            val total = breakdown.values.fold(BigDecimal.ZERO) { s, v -> s + v }
            val cx = PAGE_W / 2f
            val r = 110f
            val cy = yTop - r - 28f

            drawPieChart(cs, fonts, breakdown, total, cx, cy, r, baseCurrency)

            val legendY = cy - r - 34f
            drawCategoryLegend(cs, fonts, breakdown, total, MARGIN + 24f, legendY, baseCurrency)
        }
    }

    private fun drawPieChart(
        cs: PDPageContentStream,
        fonts: FontPair,
        breakdown: Map<String, BigDecimal>,
        total: BigDecimal,
        cx: Float,
        cy: Float,
        r: Float,
        baseCurrency: String
    ) {
        if (total <= BigDecimal.ZERO) return
        var startAngle = Math.PI / 2
        breakdown.entries.forEachIndexed { idx, (_, value) ->
            val sweep = (value.toDouble() / total.toDouble()) * 2 * Math.PI
            val color = CATEGORY_COLORS[idx % CATEGORY_COLORS.size]
            drawPieSlice(cs, cx, cy, r, startAngle, sweep, color)
            startAngle += sweep
        }
        fillCircle(cs, cx, cy, r * 0.52f, WHITE)
        drawCenteredText(cs, "Total Spend", fonts.regular, 8f, cx, cy + 7f, TEXT_MUTED)
        drawCenteredText(cs, formatAmt(total, baseCurrency, fonts.bold), fonts.bold, 11f, cx, cy - 8f, BRAND_NAVY)
    }

    private fun drawPieSlice(
        cs: PDPageContentStream,
        cx: Float,
        cy: Float,
        r: Float,
        startAngle: Double,
        sweep: Double,
        color: FloatArray
    ) {
        cs.setNonStrokingColor(color[0], color[1], color[2])
        val steps = (sweep * 24 / Math.PI).toInt().coerceAtLeast(4)
        cs.moveTo(cx, cy)
        for (i in 0..steps) {
            val angle = startAngle + sweep * i / steps
            cs.lineTo((cx + r * cos(angle)).toFloat(), (cy + r * sin(angle)).toFloat())
        }
        cs.closePath()
        cs.fill()
        cs.setStrokingColor(1f, 1f, 1f)
        cs.setLineWidth(1.5f)
        cs.moveTo(cx, cy)
        cs.lineTo((cx + r * cos(startAngle)).toFloat(), (cy + r * sin(startAngle)).toFloat())
        cs.stroke()
    }

    private fun fillCircle(cs: PDPageContentStream, cx: Float, cy: Float, r: Float, color: FloatArray) {
        cs.setNonStrokingColor(color[0], color[1], color[2])
        val k = 0.5523f
        cs.moveTo(cx, cy + r)
        cs.curveTo(cx + k * r, cy + r, cx + r, cy + k * r, cx + r, cy)
        cs.curveTo(cx + r, cy - k * r, cx + k * r, cy - r, cx, cy - r)
        cs.curveTo(cx - k * r, cy - r, cx - r, cy - k * r, cx - r, cy)
        cs.curveTo(cx - r, cy + k * r, cx - k * r, cy + r, cx, cy + r)
        cs.fill()
    }

    private fun drawCategoryLegend(
        cs: PDPageContentStream,
        fonts: FontPair,
        breakdown: Map<String, BigDecimal>,
        total: BigDecimal,
        x: Float,
        y: Float,
        baseCurrency: String
    ) {
        val w = CONTENT_W - 48f
        drawText(cs, "Category Breakdown", fonts.bold, 11f, x, y, BRAND_NAVY)
        drawLine(cs, x, y - 6f, x + w, y - 6f, BORDER_LIGHT, 0.6f)
        var ty = y - 24f
        breakdown.entries.forEachIndexed { idx, (cat, amt) ->
            val color = CATEGORY_COLORS[idx % CATEGORY_COLORS.size]
            fillRect(cs, x, ty - 2f, 10f, 10f, color)
            val pct = if (total > BigDecimal.ZERO) {
                amt.multiply(BigDecimal(100)).divide(total, 1, RoundingMode.HALF_UP)
            } else {
                BigDecimal.ZERO
            }
            drawText(cs, truncateToWidth(cat, fonts.bold, 9f, w * 0.52f), fonts.bold, 9f, x + 16f, ty, TEXT_PRIMARY)
            drawRightAlignedText(
                cs = cs,
                text = "${formatAmt(amt, baseCurrency, fonts.bold)}  ($pct%)",
                font = fonts.regular,
                size = 8.5f,
                rightX = x + w,
                y = ty,
                color = TEXT_PRIMARY
            )
            drawLine(cs, x, ty - 8f, x + w, ty - 8f, BORDER_LIGHT, 0.3f)
            ty -= 22f
        }
    }

    // ─── Shared Executive Headers, KPI Strip & Page Footers ──────────────────

    private fun drawDocumentHeader(
        cs: PDPageContentStream,
        fonts: FontPair,
        title: String,
        startDate: LocalDate,
        endDate: LocalDate
    ): Float {
        fillRect(cs, 0f, PAGE_H - 86f, PAGE_W, 86f, WHITE)
        fillRect(cs, 0f, PAGE_H - 6f, PAGE_W, 6f, BRAND_ACCENT)

        drawText(cs, "VITTIFY", fonts.bold, 19f, MARGIN, PAGE_H - 34f, BRAND_NAVY)
        drawText(cs, "Personal Finance Statement", fonts.regular, 8.5f, MARGIN, PAGE_H - 48f, TEXT_MUTED)

        drawRightAlignedText(cs, title, fonts.bold, 12f, PAGE_W - MARGIN, PAGE_H - 32f, TEXT_PRIMARY)
        val rangeStr = "${startDate.format(DATE_FORMATTER)}  –  ${endDate.format(DATE_FORMATTER)}"
        drawRightAlignedText(cs, rangeStr, fonts.regular, 8.5f, PAGE_W - MARGIN, PAGE_H - 46f, BRAND_ACCENT)
        drawRightAlignedText(cs, "Generated ${LocalDateTime.now().format(DT_FORMATTER)}", fonts.regular, 7.2f, PAGE_W - MARGIN, PAGE_H - 60f, TEXT_MUTED)

        drawLine(cs, MARGIN, PAGE_H - 76f, PAGE_W - MARGIN, PAGE_H - 76f, BORDER_LIGHT, 0.8f)
        return PAGE_H - 92f
    }

    private fun drawCompactContinuationHeader(
        cs: PDPageContentStream,
        fonts: FontPair,
        title: String,
        startDate: LocalDate,
        endDate: LocalDate
    ): Float {
        fillRect(cs, 0f, PAGE_H - 4f, PAGE_W, 4f, BRAND_ACCENT)
        drawText(cs, "VITTIFY  •  $title", fonts.bold, 10f, MARGIN, PAGE_H - 26f, BRAND_NAVY)
        val rangeStr = "${startDate.format(DATE_FORMATTER)} – ${endDate.format(DATE_FORMATTER)}"
        drawRightAlignedText(cs, rangeStr, fonts.regular, 8f, PAGE_W - MARGIN, PAGE_H - 26f, TEXT_MUTED)
        drawLine(cs, MARGIN, PAGE_H - 36f, PAGE_W - MARGIN, PAGE_H - 36f, BORDER_LIGHT, 0.6f)
        return PAGE_H - 48f
    }

    private fun drawOverallKpiBar(
        cs: PDPageContentStream,
        fonts: FontPair,
        yTop: Float,
        accountsCount: Int,
        totalTxCount: Int,
        totalIn: BigDecimal,
        totalOut: BigDecimal,
        totalClosing: BigDecimal,
        currency: String
    ): Float {
        val h = 48f
        val yBottom = yTop - h
        fillRect(cs, MARGIN, yBottom, CONTENT_W, h, BRAND_NAVY)

        val items = listOf(
            Triple("Accounts / Txns", "$accountsCount accts • $totalTxCount txns", WHITE),
            Triple("Total Credits", formatAmt(totalIn, currency, fonts.bold), floatArrayOf(0.51f, 0.93f, 0.72f)),
            Triple("Total Debits", formatAmt(totalOut, currency, fonts.bold), floatArrayOf(1.0f, 0.64f, 0.62f)),
            Triple("Total Balance", formatAmt(totalClosing, currency, fonts.bold), WHITE)
        )
        val slotW = (CONTENT_W - 24f) / 4f
        items.forEachIndexed { idx, (label, value, color) ->
            val x = MARGIN + 12f + idx * slotW
            drawText(cs, label, fonts.regular, 7f, x, yTop - 16f, floatArrayOf(0.75f, 0.80f, 0.92f))
            drawText(cs, value, fonts.bold, 9.5f, x, yTop - 34f, color)
        }
        return yBottom
    }

    private fun stampPageFooters(doc: PDDocument, fonts: FontPair) {
        val totalPages = doc.numberOfPages
        for (i in 0 until totalPages) {
            val page = doc.getPage(i)
            PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                drawLine(cs, MARGIN, FOOTER_H + 6f, PAGE_W - MARGIN, FOOTER_H + 6f, BORDER_LIGHT, 0.5f)
                drawText(
                    cs = cs,
                    text = "Vittify Financial Report • Generated on device",
                    font = fonts.regular,
                    size = 7.2f,
                    x = MARGIN,
                    y = 14f,
                    color = TEXT_MUTED
                )
                drawRightAlignedText(
                    cs = cs,
                    text = "Page ${i + 1} of $totalPages",
                    font = fonts.bold,
                    size = 7.5f,
                    rightX = PAGE_W - MARGIN,
                    y = 14f,
                    color = TEXT_MUTED
                )
            }
        }
    }

    // ─── Account-Transaction Matching Helpers ────────────────────────────────

    private fun haveSameOwnerGroup(accOwner: String, txOwner: String): Boolean {
        val a = accOwner.trim()
        val t = txOwner.trim()
        if (a.isEmpty() || t.isEmpty()) return true
        return a == t
    }

    private fun TransactionEntity.belongsTo(acc: AccountBalanceEntity): Boolean {
        if (!haveSameOwnerGroup(acc.ownerId, ownerId)) return false
        if (transactionType == TransactionType.TRANSFER) {
            if (fromAccountId != null || toAccountId != null) {
                return fromAccountId == acc.id || toAccountId == acc.id
            }
            return fromAccount == acc.accountLast4 || toAccount == acc.accountLast4
        }
        if (accountId != null || fromAccountId != null) {
            return accountId == acc.id || fromAccountId == acc.id
        }
        return false
    }

    private fun TransactionEntity.isCreditFor(acc: AccountBalanceEntity): Boolean = when (transactionType) {
        TransactionType.INCOME -> true
        TransactionType.CREDIT -> !acc.isCreditCard
        TransactionType.TRANSFER -> {
            if (toAccountId != null || fromAccountId != null) {
                toAccountId == acc.id && fromAccountId != acc.id
            } else {
                toAccount == acc.accountLast4 && fromAccount != acc.accountLast4
            }
        }
        else -> false
    }

    private fun TransactionEntity.isDebitFor(acc: AccountBalanceEntity): Boolean = when (transactionType) {
        TransactionType.EXPENSE, TransactionType.INVESTMENT -> true
        TransactionType.CREDIT -> acc.isCreditCard
        TransactionType.TRANSFER -> {
            if (fromAccountId != null || toAccountId != null) {
                fromAccountId == acc.id && toAccountId != acc.id
            } else {
                fromAccount == acc.accountLast4 && toAccount != acc.accountLast4
            }
        }
        else -> false
    }

    // ─── Drawing & Safe Text Helpers ─────────────────────────────────────────

    private enum class Align { LEFT, RIGHT }
    private data class Col(val label: String, val w: Float, val align: Align)

    private fun fillRect(cs: PDPageContentStream, x: Float, y: Float, w: Float, h: Float, color: FloatArray) {
        cs.setNonStrokingColor(color[0], color[1], color[2])
        cs.addRect(x, y, w, h)
        cs.fill()
    }

    private fun drawRectStroke(
        cs: PDPageContentStream,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        color: FloatArray,
        width: Float
    ) {
        cs.setStrokingColor(color[0], color[1], color[2])
        cs.setLineWidth(width)
        cs.addRect(x, y, w, h)
        cs.stroke()
    }

    private fun drawLine(
        cs: PDPageContentStream,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        color: FloatArray,
        width: Float
    ) {
        cs.setStrokingColor(color[0], color[1], color[2])
        cs.setLineWidth(width)
        cs.moveTo(x1, y1)
        cs.lineTo(x2, y2)
        cs.stroke()
    }

    private fun drawText(
        cs: PDPageContentStream,
        text: String,
        font: PDFont,
        size: Float,
        x: Float,
        y: Float,
        color: FloatArray
    ) {
        val safe = sanitizeForFont(text, font)
        if (safe.isEmpty()) return
        runCatching {
            cs.beginText()
            cs.setNonStrokingColor(color[0], color[1], color[2])
            cs.setFont(font, size)
            cs.newLineAtOffset(x, y)
            cs.showText(safe)
            cs.endText()
        }
    }

    private fun drawRightAlignedText(
        cs: PDPageContentStream,
        text: String,
        font: PDFont,
        size: Float,
        rightX: Float,
        y: Float,
        color: FloatArray
    ) {
        val safe = sanitizeForFont(text, font)
        if (safe.isEmpty()) return
        val w = measureWidth(safe, font, size)
        drawText(cs, safe, font, size, rightX - w, y, color)
    }

    private fun drawCenteredText(
        cs: PDPageContentStream,
        text: String,
        font: PDFont,
        size: Float,
        centerX: Float,
        y: Float,
        color: FloatArray
    ) {
        val safe = sanitizeForFont(text, font)
        if (safe.isEmpty()) return
        val w = measureWidth(safe, font, size)
        drawText(cs, safe, font, size, centerX - w / 2f, y, color)
    }

    private fun truncateToWidth(text: String, font: PDFont, size: Float, maxWidth: Float): String {
        val clean = sanitizeForFont(text, font)
        if (clean.isEmpty()) return ""
        if (measureWidth(clean, font, size) <= maxWidth) return clean
        var end = clean.length
        while (end > 1 && measureWidth(clean.substring(0, end) + "…", font, size) > maxWidth) {
            end--
        }
        return clean.substring(0, end) + "…"
    }

    private fun measureWidth(text: String, font: PDFont, size: Float): Float =
        runCatching { font.getStringWidth(text) / 1000f * size }.getOrDefault(text.length * size * 0.5f)

    private fun sanitizeForFont(raw: String, font: PDFont): String {
        val singleLine = raw.replace('\n', ' ').replace('\r', ' ').trim()
        val sb = StringBuilder(singleLine.length)
        for (ch in singleLine) {
            val s = ch.toString()
            val supported = runCatching { font.getStringWidth(s); true }.getOrDefault(false)
            if (supported) {
                sb.append(ch)
            } else if (ch == '₹') {
                sb.append("Rs.")
            } else if (ch == '•') {
                sb.append("-")
            } else if (ch == '–' || ch == '—') {
                sb.append("-")
            } else if (ch == '…') {
                sb.append("...")
            }
        }
        return sb.toString()
    }

    private fun formatAmt(amount: BigDecimal, currency: String, font: PDFont): String {
        val abs = amount.abs().setScale(2, RoundingMode.HALF_UP)
        val rawSym = CurrencyFormatter.getCurrencySymbol(currency)
        val sym = sanitizeForFont(rawSym, font).ifBlank { "$currency " }
        return if (amount < BigDecimal.ZERO) "-$sym${abs.toPlainString()}" else "$sym${abs.toPlainString()}"
    }
}
