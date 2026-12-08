package com.reddy.vittify.presentation.ui.features.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyDetailHeroSkeleton
import com.reddy.vittify.presentation.ui.components.feedback.VittifyTransactionPlatterSkeleton
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyProfileAvatar
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyStatStrip
import com.reddy.vittify.presentation.ui.components.financial.VittifySummaryCard
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.icons.Edit2
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.theme.VittifyTheme as AppVittifyTheme
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import java.math.BigDecimal
import kotlinx.collections.immutable.persistentListOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onNavigateBack: () -> Unit,
    profileViewModel: ProfileViewModel = hiltViewModel()
) {
    val state by profileViewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        scrollBehavior = scrollBehavior,
        isLoading = state.isLoading,
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(R.string.profile),
                    showBackButton = true,
                    onBackClick = onNavigateBack,
                    actions = {
                        VittifyIconButton(
                            icon = Iconax.Edit2,
                            contentDescription = stringResource(R.string.edit),
                            variant = VittifyIconButtonVariant.Tonal,
                            onClick = profileViewModel::toggleEditSheet
                        )
                    }
                ),
                scrollBehavior = scrollBehavior
            )
        },
        loadingContent = { ProfileLoadingSkeleton() }
    ) { innerPadding ->
        ProfileContent(
            state = state,
            onEditProfile = profileViewModel::toggleEditSheet,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        )
    }

    if (state.isEditSheetOpen) {
        EditProfileSheet(
            editState = state.editState,
            onNameChange = profileViewModel::updateEditUserName,
            onImageChange = profileViewModel::updateEditProfileImage,
            onBackgroundColorChange = profileViewModel::updateEditProfileBackgroundColor,
            onSave = profileViewModel::saveProfileChanges,
            onDismiss = profileViewModel::dismissEditSheet
        )
    }
}

@Composable
private fun ProfileLoadingSkeleton() {
    val spacing = VittifyTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = spacing.standard, vertical = spacing.standard),
        verticalArrangement = Arrangement.spacedBy(spacing.standard)
    ) {
        VittifyDetailHeroSkeleton()
        VittifyTransactionPlatterSkeleton(count = 2)
    }
}

@Composable
private fun ProfileContent(
    state: ProfileScreenState,
    onEditProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    val incomeLabel = stringResource(R.string.income)
    val expenseLabel = stringResource(R.string.expense)
    val monthlyFlowStats = remember(state.totalIncomeMoney, state.totalExpenseMoney, incomeLabel, expenseLabel) {
        persistentListOf(
            VittifyStatItem(label = incomeLabel, money = state.totalIncomeMoney),
            VittifyStatItem(label = expenseLabel, money = state.totalExpenseMoney)
        )
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = spacing.standard,
            end = spacing.standard,
            top = spacing.tight,
            bottom = sizes.bottomBarHeight
        ),
        verticalArrangement = Arrangement.spacedBy(spacing.standard)
    ) {
        item(key = "profile_identity") {
            VittifyPlatter(
                modifier = Modifier.fillMaxWidth(),
                shape = shapes.hero,
                containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
                onClick = onEditProfile
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.compact)
                ) {
                    VittifyProfileAvatar(
                        profileImageUri = state.profileImageUri,
                        backgroundColor = state.profileBackgroundColor,
                        size = sizes.avatarLg,
                        shape = shapes.hero,
                        contentDescription = stringResource(R.string.profile),
                        onClick = onEditProfile
                    )

                    Text(
                        text = state.userName.ifBlank { stringResource(R.string.profile_default_user) },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    VittifyChip(
                        label = stringResource(R.string.transactions_count_format, state.totalTransactions),
                        variant = VittifyChipVariant.StatusTag,
                        leadingIcon = Icons.AutoMirrored.Rounded.ReceiptLong
                    )
                }
            }
        }

        item(key = "profile_financial_header") {
            VittifySectionHeader(title = stringResource(R.string.financial_overview))
        }

        item(key = "profile_net_worth") {
            VittifySummaryCard(
                title = stringResource(R.string.net_worth),
                heroAmount = state.netWorthMoney,
                subtitle = state.baseCurrency
            )
        }

        item(key = "profile_monthly_flow") {
            VittifyStatStrip(stats = monthlyFlowStats)
        }

        item(key = "profile_activity_group") {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                val subscriptionsLabel = if (state.activeSubscriptions == 1) {
                    stringResource(R.string.active_subscriptions_singular)
                } else {
                    stringResource(R.string.active_subscriptions_plural, state.activeSubscriptions)
                }

                VittifyListItem(
                    position = ListItemPosition.Top,
                    onClick = onEditProfile,
                    leading = {
                        VittifyCategoryBadge(
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Edit),
                            tone = VittifyBadgeTone.BLUE,
                            badgeShape = VittifyBadgeShape.Squircle,
                            badgeSize = sizes.categoryBadge,
                            iconSize = sizes.iconMd
                        )
                    },
                    headline = {
                        Text(
                            text = stringResource(R.string.edit_profile),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    supporting = {
                        Text(
                            text = stringResource(R.string.profile_customize_identity_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )

                VittifyListItem(
                    position = ListItemPosition.Bottom,
                    leading = {
                        VittifyCategoryBadge(
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.CalendarMonth),
                            tone = VittifyBadgeTone.ORANGE,
                            badgeShape = VittifyBadgeShape.Squircle,
                            badgeSize = sizes.categoryBadge,
                            iconSize = sizes.iconMd
                        )
                    },
                    headline = {
                        Text(
                            text = stringResource(R.string.upcoming),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    supporting = {
                        Text(
                            text = subscriptionsLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailing = {
                        VittifyChip(
                            label = state.activeSubscriptions.toString(),
                            variant = VittifyChipVariant.StatusTag
                        )
                    }
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfileScreenPreview() {
    AppVittifyTheme {
        ProfileContent(
            state = ProfileScreenState(
                userName = "Rushi",
                totalTransactions = 148,
                netWorth = BigDecimal("482500.75"),
                totalIncome = BigDecimal("85000"),
                totalExpense = BigDecimal("32450"),
                netWorthMoney = MoneyFormatter.format(BigDecimal("482500.75"), "INR", FinancialTone.INCOME),
                totalIncomeMoney = MoneyFormatter.format(BigDecimal("85000"), "INR", FinancialTone.INCOME),
                totalExpenseMoney = MoneyFormatter.format(BigDecimal("32450"), "INR", FinancialTone.EXPENSE),
                activeSubscriptions = 4,
                isLoading = false
            ),
            onEditProfile = {}
        )
    }
}
