package com.reddy.vittify.presentation.ui.features.globalsearch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.common.icons.IconProvider
import com.reddy.vittify.presentation.ui.components.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.financial.resolveAccountIconSpec
import com.reddy.vittify.presentation.ui.components.financial.toVittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.ReceiptSearch
import com.reddy.vittify.presentation.ui.icons.Search
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import java.time.format.DateTimeFormatter

private val SEARCH_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy")

@Composable
fun GlobalSearchResultsOverlay(
    uiState: GlobalSearchUiState,
    onAccountClick: (bankName: String, accountLast4: String) -> Unit,
    onSettingClick: (setting: GlobalSearchSettingItem) -> Unit,
    onTransactionClick: (transactionId: Long) -> Unit,
    onPageClick: (destination: Any) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(VittifyTheme.spacing.none)
) {
    val spacing = VittifyTheme.spacing

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(contentPadding)
    ) {
        when {
            uiState.isSearching -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    VittifyLoadingIndicator()
                }
            }

            uiState.query.isBlank() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = spacing.standard, vertical = spacing.section),
                    contentAlignment = Alignment.Center
                ) {
                    VittifyPlatter(modifier = Modifier.fillMaxWidth()) {
                        VittifyStateView(
                            title = stringResource(R.string.global_search_hint_empty_title),
                            message = stringResource(R.string.global_search_hint_empty_desc),
                            mode = VittifyStateMode.Empty,
                            icon = Iconax.Search
                        )
                    }
                }
            }

            uiState.results.isEmpty -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = spacing.standard, vertical = spacing.section),
                    contentAlignment = Alignment.Center
                ) {
                    VittifyPlatter(modifier = Modifier.fillMaxWidth()) {
                        VittifyStateView(
                            title = stringResource(R.string.global_search_no_results, uiState.query),
                            message = stringResource(R.string.global_search_no_results_tip),
                            mode = VittifyStateMode.Empty,
                            icon = Iconax.ReceiptSearch
                        )
                    }
                }
            }

            else -> {
                SearchResultsList(
                    results = uiState.results,
                    onAccountClick = onAccountClick,
                    onSettingClick = onSettingClick,
                    onTransactionClick = onTransactionClick,
                    onPageClick = onPageClick,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun SearchResultsList(
    results: GlobalSearchGroupedResults,
    onAccountClick: (bankName: String, accountLast4: String) -> Unit,
    onSettingClick: (setting: GlobalSearchSettingItem) -> Unit,
    onTransactionClick: (transactionId: Long) -> Unit,
    onPageClick: (destination: Any) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes

    LazyColumn(
        modifier = modifier.padding(horizontal = spacing.standard),
        verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap),
        contentPadding = PaddingValues(top = spacing.tight, bottom = sizes.bottomBarHeight + spacing.hero)
    ) {
        if (results.accounts.isNotEmpty()) {
            item(key = "header_accounts") {
                VittifySectionHeader(
                    title = "${stringResource(R.string.global_search_accounts)} (${results.accounts.size})"
                )
            }
            itemsIndexed(
                items = results.accounts,
                key = { _, it -> "acc_${it.bankName}_${it.accountLast4}" }
            ) { index, account ->
                GlobalSearchAccountRow(
                    account = account,
                    position = ListItemPosition.from(index, results.accounts.size),
                    onClick = { onAccountClick(account.bankName, account.accountLast4) }
                )
            }
        }

        if (results.transactions.isNotEmpty()) {
            item(key = "header_transactions") {
                VittifySectionHeader(
                    title = "${stringResource(R.string.global_search_transactions)} (${results.transactions.size})",
                    modifier = Modifier.padding(top = spacing.tight)
                )
            }
            itemsIndexed(
                items = results.transactions,
                key = { _, it -> "tx_${it.id}" }
            ) { index, transaction ->
                GlobalSearchTransactionRow(
                    transaction = transaction,
                    position = ListItemPosition.from(index, results.transactions.size),
                    onClick = { onTransactionClick(transaction.id) }
                )
            }
        }

        if (results.settings.isNotEmpty()) {
            item(key = "header_settings") {
                VittifySectionHeader(
                    title = "${stringResource(R.string.global_search_settings)} (${results.settings.size})",
                    modifier = Modifier.padding(top = spacing.tight)
                )
            }
            itemsIndexed(
                items = results.settings,
                key = { _, it -> "setting_${it.id}" }
            ) { index, setting ->
                GlobalSearchSettingRow(
                    setting = setting,
                    position = ListItemPosition.from(index, results.settings.size),
                    onClick = { onSettingClick(setting) }
                )
            }
        }

        if (results.pages.isNotEmpty()) {
            item(key = "header_pages") {
                VittifySectionHeader(
                    title = "${stringResource(R.string.global_search_pages)} (${results.pages.size})",
                    modifier = Modifier.padding(top = spacing.tight)
                )
            }
            itemsIndexed(
                items = results.pages,
                key = { _, it -> "page_${it.id}" }
            ) { index, page ->
                GlobalSearchPageRow(
                    page = page,
                    position = ListItemPosition.from(index, results.pages.size),
                    onClick = { onPageClick(page.destination) }
                )
            }
        }
    }
}

@Composable
private fun GlobalSearchAccountRow(
    account: AccountBalanceEntity,
    position: ListItemPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sizes = VittifyTheme.sizes
    val iconSpec = resolveAccountIconSpec(
        context = context,
        bankName = account.bankName,
        accountName = account.accountName,
        iconResId = account.iconResId,
        iconName = account.iconName,
        isCreditCard = account.isCreditCard
    )
    val badgeTone = when {
        account.isCreditCard -> VittifyBadgeTone.ORANGE
        account.isWallet -> VittifyBadgeTone.PURPLE
        else -> VittifyBadgeTone.BLUE
    }
    val money = MoneyFormatter.format(
        amount = account.balance,
        currencyCode = account.currency,
        tone = if (account.isCreditCard) FinancialTone.CREDIT else FinancialTone.NEUTRAL
    )

    VittifyListItem(
        modifier = modifier,
        position = position,
        onClick = onClick,
        leading = {
            VittifyCategoryBadge(
                iconSpec = iconSpec,
                tone = badgeTone,
                badgeShape = VittifyBadgeShape.Squircle,
                badgeSize = sizes.avatarSm,
                iconSize = sizes.iconMd
            )
        },
        headline = {
            Text(
                text = account.accountName?.takeIf { it.isNotBlank() } ?: account.bankName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supporting = {
            val accountDesc = if (account.isCreditCard) {
                "•••• ${account.accountLast4} • Credit Card"
            } else {
                "•••• ${account.accountLast4}"
            }
            Text(
                text = accountDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailing = {
            VittifyMoneyText(
                money = money,
                showDirection = false,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold
            )
        }
    )
}

@Composable
private fun GlobalSearchTransactionRow(
    transaction: TransactionEntity,
    position: ListItemPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sizes = VittifyTheme.sizes
    val iconSpec = IconProvider.getIconForTransaction(
        context = context,
        merchantName = transaction.merchantName,
        category = transaction.category,
        subcategory = transaction.subcategory
    ).toVittifyIconSpec()
    val badgeTone = when (transaction.transactionType) {
        TransactionType.INCOME -> VittifyBadgeTone.GREEN
        TransactionType.EXPENSE -> VittifyBadgeTone.RED
        TransactionType.TRANSFER -> VittifyBadgeTone.PURPLE
        TransactionType.INVESTMENT -> VittifyBadgeTone.CYAN
        TransactionType.CREDIT -> VittifyBadgeTone.ORANGE
        TransactionType.BALANCE_UPDATE -> VittifyBadgeTone.BLUE
    }
    val dateStr = transaction.dateTime.format(SEARCH_DATE_FORMATTER)
    val categoryPart = transaction.category.ifEmpty { transaction.transactionType.name }
    val money = MoneyFormatter.forTransaction(
        amount = transaction.amount,
        currencyCode = transaction.currency,
        transactionType = transaction.transactionType
    )

    VittifyListItem(
        modifier = modifier,
        position = position,
        onClick = onClick,
        leading = {
            VittifyCategoryBadge(
                iconSpec = iconSpec,
                tone = badgeTone,
                badgeShape = VittifyBadgeShape.Squircle,
                badgeSize = sizes.avatarSm,
                iconSize = sizes.iconMd
            )
        },
        headline = {
            Text(
                text = transaction.merchantName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supporting = {
            Text(
                text = "$categoryPart • $dateStr",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailing = {
            VittifyMoneyText(
                money = money,
                showDirection = true,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    )
}

@Composable
private fun GlobalSearchSettingRow(
    setting: GlobalSearchSettingItem,
    position: ListItemPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sizes = VittifyTheme.sizes
    val alpha = VittifyTheme.alpha

    VittifyListItem(
        modifier = modifier,
        position = position,
        onClick = onClick,
        leading = {
            VittifyCategoryBadge(
                iconSpec = VittifyIconSpec.Vector(setting.iconVector),
                badgeShape = VittifyBadgeShape.Circle,
                badgeSize = sizes.avatarSm,
                iconSize = sizes.iconMd,
                containerColorOverride = setting.iconBg.copy(alpha = alpha.divider),
                contentColorOverride = setting.iconTint
            )
        },
        headline = {
            Text(
                text = setting.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supporting = {
            val subtitleText = if (!setting.parentSection.isNullOrBlank()) {
                "${setting.parentSection} • ${setting.subtitle}"
            } else {
                setting.subtitle
            }
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailing = {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}

@Composable
private fun GlobalSearchPageRow(
    page: GlobalSearchPageItem,
    position: ListItemPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sizes = VittifyTheme.sizes

    VittifyListItem(
        modifier = modifier,
        position = position,
        onClick = onClick,
        leading = {
            VittifyCategoryBadge(
                iconSpec = VittifyIconSpec.Vector(page.iconVector),
                tone = VittifyBadgeTone.BLUE,
                badgeShape = VittifyBadgeShape.Circle,
                badgeSize = sizes.avatarSm,
                iconSize = sizes.iconMd,
                containerColorOverride = MaterialTheme.colorScheme.secondaryContainer,
                contentColorOverride = MaterialTheme.colorScheme.secondary
            )
        },
        headline = {
            Text(
                text = page.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supporting = {
            Text(
                text = page.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailing = {
            VittifyChip(
                label = stringResource(R.string.global_search_page_badge),
                variant = VittifyChipVariant.StatusTag,
                onClick = onClick
            )
        }
    )
}
