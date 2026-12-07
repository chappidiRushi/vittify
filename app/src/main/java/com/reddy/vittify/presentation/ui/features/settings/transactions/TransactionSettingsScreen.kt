package com.reddy.vittify.presentation.ui.features.settings.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.presentation.navigation.SettingsDeepLink
import com.reddy.vittify.presentation.ui.components.ListItemPosition
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.settingOptionHighlight
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionSettingsScreen(
    onNavigateBack: () -> Unit,
    targetOptionId: String? = null,
    viewModel: TransactionSettingsViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    val bringIntoViewRequesters = remember {
        mapOf(
            "use-category-as-merchant" to BringIntoViewRequester(),
            "use-category-as-merchant-sms" to BringIntoViewRequester(),
            "preserve-account-order" to BringIntoViewRequester(),
            "direct-field-editing" to BringIntoViewRequester()
        )
    }
    var highlightedOptionId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(targetOptionId) {
        targetOptionId?.let { rawId ->
            val id = SettingsDeepLink.normalizeOptionSlug("transactions", rawId)
            delay(300)
            bringIntoViewRequesters[id]?.bringIntoView()
            highlightedOptionId = id
            delay(2500)
            highlightedOptionId = null
        }
    }

    val useCategoryAsMerchant by viewModel.useCategoryAsMerchant.collectAsStateWithLifecycle()
    val useCategoryAsMerchantSms by viewModel.useCategoryAsMerchantSms.collectAsStateWithLifecycle()
    val preserveAccountOrder by viewModel.preserveAccountOrder.collectAsStateWithLifecycle()
    val directFieldEditing by viewModel.directFieldEditing.collectAsStateWithLifecycle()

    VittifyScreenScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        scrollBehavior = scrollBehavior,
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(R.string.transaction_settings),
                    showBackButton = true,
                    onBackClick = onNavigateBack
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(
                    start = spacing.standard,
                    end = spacing.standard,
                    top = spacing.standard,
                    bottom = sizes.bottomBarHeight
                ),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            Text(
                text = stringResource(R.string.transaction_settings_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = spacing.micro)
            )

            Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                VittifyPreferenceSwitch(
                    modifier = Modifier.settingOptionHighlight(
                        id = "use-category-as-merchant",
                        requester = bringIntoViewRequesters["use-category-as-merchant"],
                        highlightedId = highlightedOptionId,
                        shape = shapes.forListPosition(ListItemPosition.Top)
                    ),
                    title = stringResource(R.string.use_category_as_merchant),
                    subtitle = stringResource(R.string.use_category_as_merchant_desc),
                    checked = useCategoryAsMerchant,
                    onCheckedChange = viewModel::setUseCategoryAsMerchant,
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Storefront),
                    badgeTone = VittifyBadgeTone.BLUE,
                    badgeShape = VittifyBadgeShape.Scallop,
                    position = ListItemPosition.Top
                )

                VittifyPreferenceSwitch(
                    modifier = Modifier.settingOptionHighlight(
                        id = "use-category-as-merchant-sms",
                        requester = bringIntoViewRequesters["use-category-as-merchant-sms"],
                        highlightedId = highlightedOptionId,
                        shape = shapes.forListPosition(ListItemPosition.Middle)
                    ),
                    title = stringResource(R.string.use_category_as_merchant_sms),
                    subtitle = stringResource(R.string.use_category_as_merchant_sms_desc),
                    checked = useCategoryAsMerchantSms,
                    onCheckedChange = viewModel::setUseCategoryAsMerchantSms,
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Sms),
                    badgeTone = VittifyBadgeTone.PURPLE,
                    badgeShape = VittifyBadgeShape.Flower,
                    position = ListItemPosition.Middle
                )

                VittifyPreferenceSwitch(
                    modifier = Modifier.settingOptionHighlight(
                        id = "preserve-account-order",
                        requester = bringIntoViewRequesters["preserve-account-order"],
                        highlightedId = highlightedOptionId,
                        shape = shapes.forListPosition(ListItemPosition.Middle)
                    ),
                    title = stringResource(R.string.preserve_account_order),
                    subtitle = stringResource(R.string.preserve_account_order_desc),
                    checked = preserveAccountOrder,
                    onCheckedChange = viewModel::setPreserveAccountOrder,
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.AccountBalance),
                    badgeTone = VittifyBadgeTone.CYAN,
                    badgeShape = VittifyBadgeShape.Pentagon,
                    position = ListItemPosition.Middle
                )

                VittifyPreferenceSwitch(
                    modifier = Modifier.settingOptionHighlight(
                        id = "direct-field-editing",
                        requester = bringIntoViewRequesters["direct-field-editing"],
                        highlightedId = highlightedOptionId,
                        shape = shapes.forListPosition(ListItemPosition.Bottom)
                    ),
                    title = stringResource(R.string.direct_field_editing),
                    subtitle = stringResource(R.string.direct_field_editing_desc),
                    checked = directFieldEditing,
                    onCheckedChange = viewModel::setDirectFieldEditing,
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Edit),
                    badgeTone = VittifyBadgeTone.ORANGE,
                    badgeShape = VittifyBadgeShape.TiltedOval,
                    position = ListItemPosition.Bottom
                )
            }
        }
    }
}
