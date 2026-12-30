package com.reddy.vittify.presentation.ui.features.settings.ai

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.data.ai.AiModelTier
import com.reddy.vittify.data.ai.ConnectionTestState
import com.reddy.vittify.presentation.navigation.SettingsDeepLink
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.inputs.VittifyPickerField
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.theme.settingOptionHighlight
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.SecuritySafe
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

private val TESTED_AT_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSettingsScreen(
    modifier: Modifier = Modifier,
    onNavigateBack: () -> Unit,
    targetOptionId: String? = null,
    viewModel: AiSettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion

    val bringIntoViewRequesters = remember {
        mapOf(
            "enable-ai" to BringIntoViewRequester(),
            "api-key" to BringIntoViewRequester(),
            "ai-model" to BringIntoViewRequester()
        )
    }
    var highlightedOptionId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(targetOptionId) {
        targetOptionId?.let { rawId ->
            val id = SettingsDeepLink.normalizeOptionSlug("ai", rawId)
            if ((id == "api-key" || id == "ai-model") && !uiState.isAiEnabled) {
                viewModel.onToggleAiEnabled(true)
            }
            delay(350)
            bringIntoViewRequesters[id]?.bringIntoView()
            highlightedOptionId = id
            delay(2500)
            highlightedOptionId = null
        }
    }

    var showApiKeyVisible by remember { mutableStateOf(false) }
    var showModelPickerSheet by remember { mutableStateOf(false) }

    VittifyScreenScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(R.string.ai_integration_title),
                    showBackButton = true,
                    onBackClick = onNavigateBack
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = paddingValues.calculateTopPadding() + spacing.compact,
                bottom = paddingValues.calculateBottomPadding() + spacing.hero
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.section)
        ) {
            item(key = "disclosure_platter") {
                VittifyPlatter(
                    shape = shapes.hero,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.vittify_intelligence),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            VittifyIconButton(
                                icon = Icons.Rounded.Info,
                                contentDescription = stringResource(R.string.online_model),
                                variant = VittifyIconButtonVariant.Tonal,
                                onClick = { viewModel.onToggleOnlineModelDialog(true) }
                            )
                        }

                        Text(
                            text = stringResource(R.string.vittify_intelligence_disclaimer),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        VittifyButton(
                            text = stringResource(R.string.view_setup_guide),
                            variant = VittifyButtonVariant.Tonal,
                            size = VittifyButtonSize.Compact,
                            leadingIcon = Icons.Rounded.HelpOutline,
                            onClick = { viewModel.onToggleGuideDialog(true) }
                        )
                    }
                }
            }

            item(key = "gemini_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                        VittifyPreferenceSwitch(
                            modifier = Modifier.settingOptionHighlight(
                                id = "enable-ai",
                                requester = bringIntoViewRequesters["enable-ai"],
                                highlightedId = highlightedOptionId,
                                shape = shapes.forListPosition(
                                    if (uiState.isAiEnabled) ListItemPosition.Top else ListItemPosition.Single
                                )
                            ),
                            title = stringResource(R.string.google_gemini),
                            subtitle = stringResource(R.string.online_model),
                            checked = uiState.isAiEnabled,
                            onCheckedChange = viewModel::onToggleAiEnabled,
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.AutoAwesome),
                            badgeTone = VittifyBadgeTone.PURPLE,
                            badgeShape = VittifyBadgeShape.Flower,
                            position = if (uiState.isAiEnabled) ListItemPosition.Top else ListItemPosition.Single
                        )

                        AnimatedVisibility(
                            visible = uiState.isAiEnabled,
                            enter = if (motion.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                            exit = if (motion.reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
                        ) {
                            VittifyListItem(
                                modifier = Modifier.settingOptionHighlight(
                                    id = "ai-model",
                                    requester = bringIntoViewRequesters["ai-model"],
                                    highlightedId = highlightedOptionId,
                                    shape = shapes.forListPosition(ListItemPosition.Bottom)
                                ),
                                position = ListItemPosition.Bottom,
                                leading = {
                                    VittifyCategoryBadge(
                                        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Memory),
                                        tone = VittifyBadgeTone.BLUE,
                                        badgeShape = VittifyBadgeShape.Squircle,
                                        badgeSize = sizes.settingsBadge
                                    )
                                },
                                headline = {
                                    Text(
                                        text = stringResource(R.string.model_selection),
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                supporting = {
                                    Text(
                                        text = uiState.geminiConfig.selectedModel.ifBlank {
                                            stringResource(R.string.select_model)
                                        }
                                    )
                                },
                                trailing = {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = { showModelPickerSheet = true }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = uiState.isAiEnabled,
                        enter = if (motion.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                        exit = if (motion.reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
                    ) {
                        VittifyPlatter(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize()
                                .padding(top = spacing.tight),
                            shape = shapes.hero,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.standard)) {
                                if (uiState.geminiConfig.apiKey.isBlank()) {
                                    VittifyInlineBanner(
                                        modifier = Modifier.clickable {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey"))
                                            context.startActivity(intent)
                                        },
                                        title = stringResource(R.string.missing_api_key),
                                        message = stringResource(R.string.missing_api_key_desc),
                                        tone = VittifyBannerTone.Warning
                                    )
                                }

                                Column(
                                    modifier = Modifier.settingOptionHighlight(
                                        id = "api-key",
                                        requester = bringIntoViewRequesters["api-key"],
                                        highlightedId = highlightedOptionId,
                                        shape = shapes.input
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(spacing.tight)
                                ) {
                                    VittifyTextField(
                                        value = uiState.geminiConfig.apiKey,
                                        onValueChange = viewModel::onApiKeyChanged,
                                        label = stringResource(R.string.api_key_label),
                                        placeholder = "Paste Gemini API key",
                                        leadingIcon = Icons.Rounded.Key,
                                        isRequired = true,
                                        showClearButton = false,
                                        visualTransformation = if (showApiKeyVisible) {
                                            VisualTransformation.None
                                        } else {
                                            PasswordVisualTransformation()
                                        },
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(onDone = {
                                            keyboardController?.hide()
                                            viewModel.onFetchModels()
                                        }),
                                        trailingContent = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (uiState.geminiConfig.apiKey.isNotEmpty()) {
                                                    VittifyIconButton(
                                                        icon = Icons.Rounded.Clear,
                                                        contentDescription = stringResource(R.string.clear_key),
                                                        variant = VittifyIconButtonVariant.Standard,
                                                        onClick = { viewModel.onApiKeyChanged("") }
                                                    )
                                                } else {
                                                    VittifyIconButton(
                                                        icon = Icons.Rounded.ContentPaste,
                                                        contentDescription = stringResource(R.string.paste_from_clipboard),
                                                        variant = VittifyIconButtonVariant.Standard,
                                                        onClick = {
                                                            clipboardManager.getText()?.text?.let { text ->
                                                                viewModel.onApiKeyChanged(text)
                                                            }
                                                        }
                                                    )
                                                }
                                                VittifyIconButton(
                                                    icon = if (showApiKeyVisible) {
                                                        Icons.Rounded.VisibilityOff
                                                    } else {
                                                        Icons.Rounded.Visibility
                                                    },
                                                    contentDescription = "Toggle key visibility",
                                                    variant = VittifyIconButtonVariant.Standard,
                                                    onClick = { showApiKeyVisible = !showApiKeyVisible }
                                                )
                                            }
                                        }
                                    )

                                    VittifyButton(
                                        text = stringResource(R.string.get_api_key),
                                        variant = VittifyButtonVariant.Text,
                                        size = VittifyButtonSize.Compact,
                                        leadingIcon = Icons.Rounded.Key,
                                        trailingIcon = Icons.Rounded.OpenInNew,
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey"))
                                            context.startActivity(intent)
                                        }
                                    )
                                }

                                if (uiState.isFetchingModels) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                                    ) {
                                        VittifyLoadingIndicator()
                                        Text(
                                            text = "Refreshing available models...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (uiState.geminiConfig.selectedModel.isNotBlank()) {
                                    when (uiState.selectedModelTier) {
                                        AiModelTier.RECOMMENDED -> VittifyInlineBanner(
                                            title = stringResource(R.string.model_status_recommended_title),
                                            message = stringResource(R.string.model_status_recommended_desc),
                                            tone = VittifyBannerTone.Success
                                        )
                                        AiModelTier.PRO -> VittifyInlineBanner(
                                            title = stringResource(R.string.model_status_pro_title),
                                            message = stringResource(R.string.model_status_pro_desc),
                                            tone = VittifyBannerTone.Warning
                                        )
                                        AiModelTier.EXPERIMENTAL -> VittifyInlineBanner(
                                            title = stringResource(R.string.model_status_experimental_title),
                                            message = stringResource(R.string.model_status_experimental_desc),
                                            tone = VittifyBannerTone.Info
                                        )
                                        AiModelTier.OTHER -> Unit
                                    }
                                }

                                VittifyButton(
                                    text = stringResource(R.string.test_connection_btn),
                                    variant = VittifyButtonVariant.Primary,
                                    size = VittifyButtonSize.Large,
                                    leadingIcon = Icons.Rounded.Refresh,
                                    state = if (uiState.testState is ConnectionTestState.Testing) {
                                        VittifyButtonState.Loading
                                    } else {
                                        VittifyButtonState.Default
                                    },
                                    onClick = {
                                        keyboardController?.hide()
                                        viewModel.onTestConnection()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                when (val state = uiState.testState) {
                                    is ConnectionTestState.Success -> VittifyInlineBanner(
                                        message = state.message,
                                        tone = VittifyBannerTone.Success
                                    )
                                    is ConnectionTestState.Error -> VittifyInlineBanner(
                                        message = state.message,
                                        tone = VittifyBannerTone.Error
                                    )
                                    else -> Unit
                                }
                            }
                        }
                    }
                }
            }

            item(key = "quick_add_context") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    VittifySectionHeader(title = stringResource(R.string.quick_add_options))

                    Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                        VittifyPreferenceSwitch(
                            title = stringResource(R.string.include_categories),
                            subtitle = stringResource(R.string.include_categories_desc),
                            checked = uiState.geminiConfig.includeCategories,
                            onCheckedChange = viewModel::onToggleIncludeCategories,
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Category),
                            badgeTone = VittifyBadgeTone.ORANGE,
                            badgeShape = VittifyBadgeShape.Squircle,
                            position = ListItemPosition.Top
                        )

                        VittifyPreferenceSwitch(
                            title = stringResource(R.string.include_bank_accounts),
                            subtitle = stringResource(R.string.include_bank_accounts_desc),
                            checked = uiState.geminiConfig.includeBankAccounts,
                            onCheckedChange = viewModel::onToggleIncludeBankAccounts,
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.AccountBalance),
                            badgeTone = VittifyBadgeTone.BLUE,
                            badgeShape = VittifyBadgeShape.Pentagon,
                            position = ListItemPosition.Bottom
                        )
                    }

                    VittifyTextField(
                        value = uiState.geminiConfig.customRules,
                        onValueChange = viewModel::onCustomRulesChanged,
                        label = stringResource(R.string.extra_rules_label),
                        placeholder = stringResource(R.string.extra_rules_hint),
                        singleLine = false,
                        maxLines = 4
                    )
                }
            }

            item(key = "usage_metrics") {
                VittifyPlatter(
                    shape = shapes.hero,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                        VittifySectionHeader(
                            title = stringResource(R.string.usage_metrics),
                            actionLabel = stringResource(R.string.reset_metrics),
                            onActionClick = viewModel::onResetMetrics
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                        ) {
                            MetricStatPlatter(
                                title = stringResource(R.string.total_requests),
                                value = uiState.geminiConfig.totalRequests.toString(),
                                icon = Icons.Rounded.AutoAwesome,
                                modifier = Modifier.weight(1f)
                            )
                            MetricStatPlatter(
                                title = stringResource(R.string.total_tokens),
                                value = formatTokenCount(uiState.geminiConfig.totalTokens),
                                icon = Icons.Rounded.Info,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (uiState.geminiConfig.lastTestedAt > 0L) {
                            val formattedTime = remember(uiState.geminiConfig.lastTestedAt) {
                                Instant.ofEpochMilli(uiState.geminiConfig.lastTestedAt)
                                    .atZone(ZoneId.systemDefault())
                                    .format(TESTED_AT_FORMATTER)
                            }
                            Text(
                                text = "Last verified: $formattedTime",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showModelPickerSheet) {
        ModelSelectionBottomSheet(
            models = uiState.classifiedModels,
            selectedModelId = uiState.geminiConfig.selectedModel,
            onSelectModel = { modelId ->
                viewModel.onModelSelected(modelId)
                showModelPickerSheet = false
            },
            onRefreshModels = { viewModel.onFetchModels() },
            onDismiss = { showModelPickerSheet = false }
        )
    }

    if (uiState.showOnlineModelDialog) {
        VittifyDialog(
            title = stringResource(R.string.online_model_dialog_title),
            message = stringResource(R.string.online_model_dialog_desc),
            tone = VittifyDialogTone.Info,
            icon = Iconax.SecuritySafe,
            confirmLabel = "OK",
            dismissLabel = stringResource(R.string.google_gemini_terms),
            onDismiss = {
                viewModel.onToggleOnlineModelDialog(false)
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://ai.google.dev/terms"))
                context.startActivity(intent)
            },
            onConfirm = { viewModel.onToggleOnlineModelDialog(false) }
        )
    }

    if (uiState.showGuideDialog) {
        VittifyDialog(
            title = stringResource(R.string.api_key_guide_title),
            tone = VittifyDialogTone.Info,
            icon = Icons.Rounded.Key,
            confirmLabel = stringResource(R.string.open_google_ai_studio),
            dismissLabel = "Close",
            onDismiss = { viewModel.onToggleGuideDialog(false) },
            onConfirm = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey"))
                context.startActivity(intent)
            },
            bodyContent = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                    Text(stringResource(R.string.api_key_guide_step1), style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(R.string.api_key_guide_step2), style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(R.string.api_key_guide_step3), style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(R.string.api_key_guide_step4), style = MaterialTheme.typography.bodyMedium)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelSelectionBottomSheet(
    models: kotlinx.collections.immutable.ImmutableList<com.reddy.vittify.data.ai.ClassifiedAiModel>,
    selectedModelId: String,
    onSelectModel: (String) -> Unit,
    onRefreshModels: () -> Unit,
    onDismiss: () -> Unit
) {
    val spacing = VittifyTheme.spacing

    val recommended = remember(models) { models.filter { it.tier == AiModelTier.RECOMMENDED } }
    val pro = remember(models) { models.filter { it.tier == AiModelTier.PRO } }
    val experimental = remember(models) { models.filter { it.tier == AiModelTier.EXPERIMENTAL } }
    val other = remember(models) { models.filter { it.tier == AiModelTier.OTHER } }

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.model_selection),
        footerContent = {
            VittifyButton(
                text = stringResource(R.string.refresh_model_list),
                variant = VittifyButtonVariant.Tonal,
                size = VittifyButtonSize.Medium,
                leadingIcon = Icons.Rounded.Refresh,
                onClick = {
                    onRefreshModels()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        val recommendedLabel = stringResource(R.string.model_tier_recommended)
        val recommendedSub = stringResource(R.string.model_tier_recommended_sub)
        val proLabel = stringResource(R.string.model_tier_pro)
        val proSub = stringResource(R.string.model_tier_pro_sub)
        val experimentalLabel = stringResource(R.string.model_tier_experimental)
        val experimentalSub = stringResource(R.string.model_tier_experimental_sub)
        val otherLabel = stringResource(R.string.model_tier_other)
        val sections = listOf(
            Triple(recommendedLabel, recommendedSub, recommended),
            Triple(proLabel, proSub, pro),
            Triple(experimentalLabel, experimentalSub, experimental),
            Triple(otherLabel, null, other)
        ).filter { it.third.isNotEmpty() }

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                bottom = spacing.comfortable
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {

            sections.forEach { (title, subtitle, list) ->
                item(key = "header_$title") {
                    VittifySectionHeader(
                        title = title,
                        subtitle = subtitle
                    )
                }

                item(key = "items_$title") {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                        list.forEachIndexed { idx, model ->
                            val isSelected = model.id == selectedModelId
                            VittifyListItem(
                                position = ListItemPosition.from(idx, list.size),
                                isHighlighted = isSelected,
                                onClick = { onSelectModel(model.id) },
                                headline = { Text(model.id, fontWeight = FontWeight.SemiBold) },
                                supporting = { Text(model.subtitle) },
                                trailing = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                                    ) {
                                        ModelTierChip(tier = model.tier)
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelTierChip(tier: AiModelTier) {
    val semanticColors = VittifyTheme.colors
    val (labelRes, accent) = when (tier) {
        AiModelTier.RECOMMENDED -> R.string.model_badge_free_tier to semanticColors.income
        AiModelTier.PRO -> R.string.model_badge_pro to semanticColors.warning
        AiModelTier.EXPERIMENTAL -> R.string.model_badge_experimental to semanticColors.transfer
        AiModelTier.OTHER -> R.string.model_selection to MaterialTheme.colorScheme.onSurfaceVariant
    }
    VittifyChip(
        label = stringResource(labelRes),
        selected = tier != AiModelTier.OTHER,
        variant = VittifyChipVariant.StatusTag,
        accentColor = accent,
        compact = true
    )
}

@Composable
private fun MetricStatPlatter(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    VittifyPlatter(
        modifier = modifier,
        shape = shapes.medium,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(sizes.iconXs)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun formatTokenCount(tokens: Long): String {
    return when {
        tokens >= 1_000_000 -> String.format(Locale.getDefault(), "%.1fM", tokens / 1_000_000.0)
        tokens >= 1_000 -> String.format(Locale.getDefault(), "%.1fK", tokens / 1_000.0)
        else -> tokens.toString()
    }
}
