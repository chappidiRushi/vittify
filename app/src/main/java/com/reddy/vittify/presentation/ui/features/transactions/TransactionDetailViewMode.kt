package com.reddy.vittify.presentation.ui.features.transactions

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.util.Log
import android.view.View
import android.view.ViewGroup
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.FileProvider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.AccountBalanceEntity
import com.reddy.vittify.data.database.entity.TransactionEntity
import com.reddy.vittify.data.database.entity.TransactionType
import com.reddy.vittify.data.service.AttachmentService
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.components.AttachmentSection
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyHeroBalanceText
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.financial.resolveAccountIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyDashedDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyFoldableSection
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.icons.DocumentText2
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.Messages
import com.reddy.vittify.presentation.ui.icons.VideoTime
import com.reddy.vittify.presentation.ui.icons.Wallet3
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.capitalizeFirst
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@Composable
internal fun TransactionDetailReceiptCard(
    uiState: TransactionDetailUiState,
    transaction: TransactionEntity,
    selectedAccount: AccountBalanceEntity?,
    targetAccount: AccountBalanceEntity?,
    attachmentService: AttachmentService,
    showAttachments: Boolean = true,
    onMerchantClick: (() -> Unit)? = null,
    onDateClick: (() -> Unit)? = null,
    onTimeClick: (() -> Unit)? = null,
    onTypeClick: (() -> Unit)? = null,
    onCategoryClick: (() -> Unit)? = null,
    onAccountClick: (() -> Unit)? = null,
    onTargetAccountClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val alpha = VittifyTheme.alpha
    val context = LocalContext.current

    var isDescriptionExpanded by remember { mutableStateOf(false) }
    var isSmsExpanded by remember { mutableStateOf(false) }

    val isTransfer = transaction.transactionType == TransactionType.TRANSFER
    val sourceLabel = if (isTransfer) {
        selectedAccount?.bankName ?: transaction.fromAccount ?: stringResource(R.string.source)
    } else {
        selectedAccount?.bankName ?: stringResource(R.string.account)
    }
    val sourceLast4 = selectedAccount?.accountLast4 ?: transaction.fromAccount
    val targetLabel = targetAccount?.bankName ?: transaction.toAccount
    val targetLast4 = targetAccount?.accountLast4 ?: transaction.toAccount

    val sourceIconSpec = remember(selectedAccount, context) {
        selectedAccount?.let {
            resolveAccountIconSpec(context, it.bankName, it.accountName, it.iconResId, it.iconName, it.isCreditCard)
        }
    }
    val targetIconSpec = remember(targetAccount, context) {
        targetAccount?.let {
            resolveAccountIconSpec(context, it.bankName, it.accountName, it.iconResId, it.iconName, it.isCreditCard)
        }
    }

    VittifyPlatter(
        modifier = modifier.fillMaxWidth(),
        shape = shapes.hero,
        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        // Header Badge with Merchant Name
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            VittifyDashedDivider(modifier = Modifier.weight(1f))
            Surface(
                shape = shapes.pill,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = VittifyTheme.platterBorder(),
                modifier = Modifier
                    .clip(shapes.pill)
                    .then(if (onMerchantClick != null) Modifier.clickable(onClick = onMerchantClick) else Modifier)
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = spacing.compact,
                        vertical = spacing.micro
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    uiState.merchantIconSpec?.let { spec ->
                        VittifyCategoryBadge(
                            iconSpec = spec,
                            tone = uiState.badgeTone,
                            badgeShape = VittifyBadgeShape.Circle,
                            badgeSize = sizes.iconXl,
                            iconSize = sizes.iconMd
                        )
                    }
                    Text(
                        text = transaction.merchantName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            VittifyDashedDivider(modifier = Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(spacing.standard))

        // Hero Amount Display
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.micro)
        ) {
            Text(
                text = stringResource(R.string.amount),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val heroMoney = uiState.amountMoney ?: remember(transaction) {
                MoneyFormatter.forTransaction(transaction.amount, transaction.currency, transaction.transactionType)
            }
            VittifyHeroBalanceText(money = heroMoney)

            uiState.convertedMoney?.let { converted ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                ) {
                    Text(
                        text = "≈",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    VittifyMoneyText(
                        money = converted,
                        style = MaterialTheme.typography.bodyMedium,
                        showDirection = false,
                        colorOverride = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(spacing.standard))
        VittifyDashedDivider()
        Spacer(modifier = Modifier.height(spacing.standard))

        // Date & Time Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .clip(shapes.small)
                    .then(if (onDateClick != null) Modifier.clickable(onClick = onDateClick) else Modifier)
                    .padding(spacing.micro),
                verticalArrangement = Arrangement.spacedBy(spacing.hairline)
            ) {
                Text(
                    text = stringResource(R.string.date),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = uiState.formattedDate,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier
                    .clip(shapes.small)
                    .then(if (onTimeClick != null) Modifier.clickable(onClick = onTimeClick) else Modifier)
                    .padding(spacing.micro),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.micro)
            ) {
                TimePillBox(text = uiState.formattedHour)
                Text(
                    text = ":",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TimePillBox(text = uiState.formattedMinute)
                VittifyChip(
                    label = stringResource(if (uiState.isAm) R.string.am_lbl else R.string.pm_lbl),
                    variant = VittifyChipVariant.StatusTag,
                    compact = true
                )
            }
        }

        Spacer(modifier = Modifier.height(spacing.tight))
        VittifyHorizontalDivider()

        // Type Row
        ReceiptKeyValueRow(
            label = stringResource(R.string.type),
            value = transaction.transactionType.name.lowercase().capitalizeFirst(),
            onClick = onTypeClick
        )

        // Split Items
        if (uiState.receiptItems.isNotEmpty()) {
            VittifyHorizontalDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = spacing.tight),
                verticalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                Text(
                    text = stringResource(R.string.items_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                uiState.receiptItems.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        VittifyCategoryBadge(
                            iconSpec = item.iconSpec,
                            tone = item.badgeTone,
                            badgeShape = VittifyBadgeShape.Squircle,
                            badgeSize = sizes.iconXl,
                            iconSize = sizes.iconSm
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name.ifBlank { item.category },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val catDesc = listOfNotNull(
                                item.category,
                                item.subcategory,
                                item.peopleNames.takeIf { it.isNotEmpty() }?.joinToString(", "),
                                item.tagNames.takeIf { it.isNotEmpty() }?.joinToString(", ") { "#$it" }
                            ).joinToString(" • ")
                            Text(
                                text = catDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        VittifyMoneyText(
                            money = item.money,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            showDirection = false
                        )
                    }
                }
            }
        }

        VittifyHorizontalDivider()

        // Category & Subcategory
        ReceiptKeyValueRow(
            label = stringResource(R.string.category),
            value = transaction.category,
            badgeSpec = uiState.categoryIconSpec,
            secondaryValue = transaction.subcategory,
            secondaryBadgeSpec = uiState.subcategoryIconSpec,
            onClick = onCategoryClick
        )

        VittifyHorizontalDivider()

        // People (separate row)
        if (uiState.assignedPeople.isNotEmpty()) {
            ReceiptKeyValueRow(
                label = "People",
                value = uiState.assignedPeople.joinToString(", ") { it.name },
                badgeSpec = null
            )
            VittifyHorizontalDivider()
        }

        // Tags (separate row)
        if (uiState.assignedEventTags.isNotEmpty()) {
            ReceiptKeyValueRow(
                label = "Tags",
                value = uiState.assignedEventTags.joinToString(", ") { it.name },
                badgeSpec = null
            )
            VittifyHorizontalDivider()
        }

        // Balance / Debt status row
        if (uiState.ledgerEntries.isNotEmpty()) {
            val tagsById = uiState.allTags.associateBy { it.id }
            val summary = uiState.ledgerEntries.joinToString("\n") { entry ->
                val pName = tagsById[entry.personTagId]?.name ?: "Person"
                val label = when (entry.direction) {
                    com.reddy.vittify.data.database.entity.LedgerDirection.LENT -> "$pName owes"
                    com.reddy.vittify.data.database.entity.LedgerDirection.BORROWED -> "You owe $pName"
                    com.reddy.vittify.data.database.entity.LedgerDirection.SETTLEMENT_RECEIVED -> "$pName repaid"
                    com.reddy.vittify.data.database.entity.LedgerDirection.SETTLEMENT_PAID -> "You repaid $pName"
                }
                "$label ${com.reddy.vittify.utils.CurrencyFormatter.formatCurrency(entry.amount, entry.currency)}"
            }
            ReceiptKeyValueRow(
                label = "Balance",
                value = summary,
                badgeSpec = null
            )
            VittifyHorizontalDivider()
        }

        // Account / Transfer Row
        if (isTransfer) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = spacing.compact),
                verticalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                Text(
                    text = stringResource(R.string.account),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    AccountChipLink(
                        label = listOfNotNull(sourceLabel, sourceLast4?.let { "••$it" }).joinToString(" "),
                        iconSpec = sourceIconSpec,
                        onClick = onAccountClick,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(sizes.iconMd)
                    )
                    AccountChipLink(
                        label = listOfNotNull(
                            targetLabel,
                            targetLast4?.takeIf { it != targetLabel }?.let { "••$it" }
                        ).joinToString(" ").ifBlank { stringResource(R.string.to_destination) },
                        iconSpec = targetIconSpec,
                        onClick = onTargetAccountClick,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            val accountValue = if (!sourceLast4.isNullOrBlank()) "$sourceLabel ••$sourceLast4" else sourceLabel
            ReceiptKeyValueRow(
                label = stringResource(R.string.account),
                value = accountValue,
                badgeSpec = sourceIconSpec,
                onClick = onAccountClick
            )
        }

        // Next Billing Date
        uiState.formattedNextBillingDate?.let { nextDate ->
            VittifyHorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = spacing.compact),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    Icon(
                        imageVector = Iconax.VideoTime,
                        contentDescription = null,
                        modifier = Modifier.size(sizes.iconSm),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.next_billing),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = nextDate,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Expandable Description
        if (!transaction.description.isNullOrBlank()) {
            VittifyHorizontalDivider()
            VittifyFoldableSection(
                title = stringResource(R.string.description),
                leadingIcon = Iconax.DocumentText2,
                expanded = isDescriptionExpanded,
                onToggle = { isDescriptionExpanded = !isDescriptionExpanded },
                modifier = Modifier.padding(vertical = spacing.tight)
            ) {
                Surface(
                    shape = shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = transaction.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(spacing.compact)
                    )
                }
            }
        }

        // Expandable Original SMS
        if (!transaction.smsBody.isNullOrBlank()) {
            VittifyHorizontalDivider()
            VittifyFoldableSection(
                title = stringResource(R.string.original_sms),
                leadingIcon = Iconax.Messages,
                expanded = isSmsExpanded,
                onToggle = { isSmsExpanded = !isSmsExpanded },
                modifier = Modifier.padding(vertical = spacing.tight)
            ) {
                Surface(
                    shape = shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = alpha.surfaceOpacity),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = transaction.smsBody,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(spacing.compact)
                    )
                }
            }
        }

        // View-mode Attachments
        if (showAttachments && transaction.attachments.isNotBlank()) {
            val attachments = remember(transaction.attachments) {
                attachmentService.parseAttachments(transaction.attachments)
            }
            if (attachments.isNotEmpty()) {
                VittifyDashedDivider()
                Spacer(modifier = Modifier.height(spacing.compact))
                AttachmentSection(
                    attachments = attachments,
                    attachmentService = attachmentService,
                    onAddAttachment = {},
                    onRemoveAttachment = {},
                    onAttachmentClick = {},
                    isEditable = false
                )
            }
        }
    }
}

@Composable
private fun TimePillBox(text: String) {
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing
    Surface(
        shape = shapes.small,
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = spacing.tight, vertical = spacing.micro)
        )
    }
}

@Composable
private fun ReceiptKeyValueRow(
    label: String,
    value: String,
    badgeSpec: VittifyIconSpec? = null,
    secondaryValue: String? = null,
    secondaryBadgeSpec: VittifyIconSpec? = null,
    onClick: (() -> Unit)? = null
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.small)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = spacing.compact),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            if (badgeSpec != null) {
                VittifyCategoryBadge(
                    iconSpec = badgeSpec,
                    badgeShape = VittifyBadgeShape.Squircle,
                    badgeSize = sizes.iconXl,
                    iconSize = sizes.iconSm
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!secondaryValue.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                    ) {
                        if (secondaryBadgeSpec != null) {
                            VittifyCategoryBadge(
                                iconSpec = secondaryBadgeSpec,
                                badgeShape = VittifyBadgeShape.Circle,
                                badgeSize = sizes.iconMd,
                                iconSize = sizes.iconXs
                            )
                        }
                        Text(
                            text = secondaryValue,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountChipLink(
    label: String,
    iconSpec: VittifyIconSpec?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    Surface(
        shape = shapes.input,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .clip(shapes.input)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.tight, vertical = spacing.tight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.tight)
        ) {
            if (iconSpec != null) {
                VittifyCategoryBadge(
                    iconSpec = iconSpec,
                    badgeShape = VittifyBadgeShape.Circle,
                    badgeSize = sizes.iconLg,
                    iconSize = sizes.iconSm
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@RequiresApi(Build.VERSION_CODES.S)
internal fun captureReceiptToBitmap(
    rootView: View,
    context: Context,
    uiState: TransactionDetailUiState,
    transaction: TransactionEntity,
    selectedAccount: AccountBalanceEntity?,
    targetAccount: AccountBalanceEntity?,
    attachmentService: AttachmentService,
    receiptWidthPx: Int,
    isDarkTheme: Boolean,
    isAmoledMode: Boolean
): Bitmap {
    val composeView = ComposeView(context).apply {
        setContent {
            val colorScheme = if (isDarkTheme) {
                if (isAmoledMode) darkColorScheme() else dynamicDarkColorScheme(context)
            } else {
                dynamicLightColorScheme(context)
            }
            MaterialTheme(colorScheme = colorScheme) {
                TransactionDetailReceiptCard(
                    uiState = uiState,
                    transaction = transaction,
                    selectedAccount = selectedAccount,
                    targetAccount = targetAccount,
                    attachmentService = attachmentService,
                    showAttachments = false
                )
            }
        }
    }

    val decorView = rootView.rootView as? ViewGroup
        ?: return Bitmap.createBitmap(receiptWidthPx, 200, Bitmap.Config.ARGB_8888)

    composeView.visibility = View.INVISIBLE
    decorView.addView(
        composeView,
        ViewGroup.MarginLayoutParams(receiptWidthPx, ViewGroup.LayoutParams.WRAP_CONTENT)
    )
    try {
        composeView.measure(
            View.MeasureSpec.makeMeasureSpec(receiptWidthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val heightPx = composeView.measuredHeight.coerceAtLeast(1)
        composeView.layout(0, 0, receiptWidthPx, heightPx)
        val bitmap = Bitmap.createBitmap(receiptWidthPx, heightPx, Bitmap.Config.ARGB_8888)
        composeView.draw(Canvas(bitmap))
        return bitmap
    } finally {
        decorView.removeView(composeView)
    }
}

internal suspend fun shareReceiptAsPngAsync(
    context: Context,
    bitmap: Bitmap,
    fileName: String
) {
    try {
        val uri = withContext(Dispatchers.IO) {
            val exportDir = File(context.cacheDir, "exports").apply {
                if (!exists()) mkdirs()
            }
            val file = File(exportDir, "$fileName.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.share_receipt))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_receipt)))
    } catch (e: Exception) {
        Log.e("TransactionDetail", "Error sharing receipt", e)
    }
}
