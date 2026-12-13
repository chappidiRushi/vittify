package com.reddy.vittify.presentation.ui.features.settings.webhooks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.reddy.vittify.R
import com.reddy.vittify.data.database.entity.WebhookDataType
import com.reddy.vittify.data.database.entity.WebhookRangePreset
import com.reddy.vittify.data.webhook.WebhookHeader
import com.reddy.vittify.data.webhook.WebhookProfileDraft
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.financial.VittifyPreferenceSwitch
import com.reddy.vittify.presentation.ui.components.inputs.VittifyPickerField
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDatePickerDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DATE_FIELD_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WebhookEditorScreen(
    profileId: String?,
    onNavigateBack: () -> Unit,
    viewModel: WebhooksViewModel = hiltViewModel()
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val semanticColors = VittifyTheme.colors
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var draft by remember { mutableStateOf<WebhookProfileDraft?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }

    LaunchedEffect(profileId) {
        draft = viewModel.loadDraft(profileId)
    }

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = if (profileId == null) stringResource(R.string.new_webhook) else stringResource(R.string.edit_webhook),
                    showBackButton = true,
                    onBackClick = onNavigateBack
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { contentPadding ->
        val activeDraft = draft
        if (activeDraft == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentAlignment = Alignment.Center
            ) {
                VittifyLoadingIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentPadding = PaddingValues(
                    start = spacing.standard,
                    end = spacing.standard,
                    top = spacing.compact,
                    bottom = (sizes.fabSize + spacing.hero)
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.standard)
            ) {
                errorMessage?.let { error ->
                    item(key = "error_banner") {
                        VittifyInlineBanner(
                            message = error,
                            tone = VittifyBannerTone.Error,
                            onDismiss = { errorMessage = null }
                        )
                    }
                }

                item(key = "endpoint_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                        VittifySectionHeader(title = stringResource(R.string.webhook_endpoint_section))
                        VittifyPlatter {
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                                VittifyTextField(
                                    value = activeDraft.name,
                                    onValueChange = { draft = activeDraft.copy(name = it) },
                                    label = stringResource(R.string.webhook_name_label),
                                    placeholder = "e.g., Personal Notion DB",
                                    leadingIcon = Icons.Rounded.Label,
                                    isRequired = true,
                                    singleLine = true
                                )
                                VittifyTextField(
                                    value = activeDraft.url,
                                    onValueChange = { draft = activeDraft.copy(url = it) },
                                    label = stringResource(R.string.webhook_url_label),
                                    placeholder = "https://example.com/webhook",
                                    leadingIcon = Icons.Rounded.Http,
                                    isRequired = true,
                                    singleLine = true
                                )
                                VittifyPreferenceSwitch(
                                    title = stringResource(R.string.enabled),
                                    checked = activeDraft.enabled,
                                    onCheckedChange = { draft = activeDraft.copy(enabled = it) }
                                )
                            }
                        }
                    }
                }

                item(key = "data_types_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                        VittifySectionHeader(title = stringResource(R.string.webhook_data_types_section))
                        VittifyPlatter {
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                                Text(
                                    text = stringResource(R.string.webhook_data_types_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                                    verticalArrangement = Arrangement.spacedBy(spacing.tight),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    WebhookDataType.entries.forEach { dataType ->
                                        val selected = dataType in activeDraft.dataTypes
                                        val label = when (dataType) {
                                            WebhookDataType.SUMMARY -> stringResource(R.string.datatype_summary)
                                            WebhookDataType.TRANSACTIONS -> stringResource(R.string.datatype_transactions)
                                            WebhookDataType.BUDGETS -> stringResource(R.string.datatype_budgets)
                                            WebhookDataType.ACCOUNTS -> stringResource(R.string.datatype_accounts)
                                            WebhookDataType.SUBSCRIPTIONS -> stringResource(R.string.datatype_subscriptions)
                                        }
                                        VittifyChip(
                                            label = label,
                                            selected = selected,
                                            variant = VittifyChipVariant.Filter,
                                            compact = true,
                                            onClick = {
                                                val updated = if (selected) {
                                                    activeDraft.dataTypes - dataType
                                                } else {
                                                    activeDraft.dataTypes + dataType
                                                }
                                                draft = activeDraft.copy(dataTypes = updated)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "time_range_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                        VittifySectionHeader(title = stringResource(R.string.webhook_time_range_section))
                        VittifyPlatter {
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                                    verticalArrangement = Arrangement.spacedBy(spacing.tight),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    WebhookRangePreset.entries.forEach { preset ->
                                        val label = when (preset) {
                                            WebhookRangePreset.SINCE_LAST_SUCCESS -> stringResource(R.string.range_since_last_success)
                                            WebhookRangePreset.TODAY -> stringResource(R.string.range_today)
                                            WebhookRangePreset.CURRENT_WEEK -> stringResource(R.string.range_current_week)
                                            WebhookRangePreset.CURRENT_MONTH -> stringResource(R.string.range_current_month)
                                            WebhookRangePreset.PREVIOUS_MONTH -> stringResource(R.string.range_previous_month)
                                            WebhookRangePreset.LAST_30_DAYS -> stringResource(R.string.range_last_30_days_lower)
                                            WebhookRangePreset.CUSTOM -> stringResource(R.string.range_custom)
                                        }
                                        VittifyChip(
                                            label = label,
                                            selected = activeDraft.rangePreset == preset,
                                            variant = VittifyChipVariant.Filter,
                                            compact = true,
                                            onClick = {
                                                draft = activeDraft.copy(rangePreset = preset)
                                            }
                                        )
                                    }
                                }

                                if (activeDraft.rangePreset == WebhookRangePreset.CUSTOM) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                                    ) {
                                        VittifyPickerField(
                                            label = stringResource(R.string.starts),
                                            value = activeDraft.customStart?.format(DATE_FIELD_FORMATTER),
                                            placeholder = stringResource(R.string.pick_a_date),
                                            leadingIcon = Icons.Rounded.CalendarToday,
                                            isRequired = true,
                                            onClick = { pickingStartDate = true },
                                            modifier = Modifier.weight(1f)
                                        )
                                        VittifyPickerField(
                                            label = stringResource(R.string.ends),
                                            value = activeDraft.customEnd?.format(DATE_FIELD_FORMATTER),
                                            placeholder = stringResource(R.string.pick_a_date),
                                            leadingIcon = Icons.Rounded.CalendarToday,
                                            isRequired = true,
                                            onClick = { pickingEndDate = true },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "headers_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                        VittifySectionHeader(
                            title = stringResource(R.string.webhook_optional_headers),
                            trailingContent = {
                                VittifyButton(
                                    text = stringResource(R.string.add),
                                    onClick = {
                                        draft = activeDraft.copy(
                                            headers = activeDraft.headers + WebhookHeader(key = "", value = "")
                                        )
                                    },
                                    variant = VittifyButtonVariant.Tonal,
                                    size = VittifyButtonSize.Compact,
                                    leadingIcon = Icons.Rounded.Add
                                )
                            }
                        )
                        if (activeDraft.headers.isNotEmpty()) {
                            VittifyPlatter {
                                Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                                    activeDraft.headers.forEachIndexed { index, header ->
                                        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.header_index_format, index + 1),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                VittifyIconButton(
                                                    icon = Icons.Rounded.Delete,
                                                    contentDescription = stringResource(R.string.remove_header),
                                                    onClick = {
                                                        draft = activeDraft.copy(
                                                            headers = activeDraft.headers.filterIndexed { i, _ -> i != index }
                                                        )
                                                    },
                                                    tintOverride = semanticColors.expense,
                                                    compactWidth = true
                                                )
                                            }
                                            VittifyTextField(
                                                value = header.key,
                                                onValueChange = { nextKey ->
                                                    draft = activeDraft.copy(
                                                        headers = activeDraft.headers.mapIndexed { i, item ->
                                                            if (i == index) item.copy(key = nextKey) else item
                                                        }
                                                    )
                                                },
                                                label = stringResource(R.string.header_name_label),
                                                singleLine = true
                                            )
                                            VittifyTextField(
                                                value = header.value,
                                                onValueChange = { nextVal ->
                                                    draft = activeDraft.copy(
                                                        headers = activeDraft.headers.mapIndexed { i, item ->
                                                            if (i == index) item.copy(value = nextVal) else item
                                                        }
                                                    )
                                                },
                                                label = stringResource(R.string.header_value_label),
                                                singleLine = true
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "actions_footer") {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                        VittifyButton(
                            text = stringResource(R.string.save_webhook),
                            onClick = {
                                errorMessage = null
                                viewModel.saveProfile(
                                    draft = activeDraft,
                                    onSaved = { onNavigateBack() },
                                    onError = { msg -> errorMessage = msg }
                                )
                            },
                            variant = VittifyButtonVariant.Primary,
                            size = VittifyButtonSize.Large,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (profileId != null) {
                            VittifyButton(
                                text = stringResource(R.string.delete_webhook),
                                onClick = { showDeleteConfirm = true },
                                variant = VittifyButtonVariant.Destructive,
                                size = VittifyButtonSize.Medium,
                                leadingIcon = Icons.Rounded.Delete,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (pickingStartDate) {
                val dateState = rememberDatePickerState(
                    initialSelectedDateMillis = activeDraft.customStart?.toInstant(ZoneOffset.UTC)?.toEpochMilli()
                )
                VittifyDatePickerDialog(
                    state = dateState,
                    onConfirm = {
                        dateState.selectedDateMillis?.let { millis ->
                            val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            draft = activeDraft.copy(customStart = date.atStartOfDay())
                        }
                        pickingStartDate = false
                    },
                    onDismiss = { pickingStartDate = false }
                )
            }

            if (pickingEndDate) {
                val dateState = rememberDatePickerState(
                    initialSelectedDateMillis = activeDraft.customEnd?.toInstant(ZoneOffset.UTC)?.toEpochMilli()
                )
                VittifyDatePickerDialog(
                    state = dateState,
                    onConfirm = {
                        dateState.selectedDateMillis?.let { millis ->
                            val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            draft = activeDraft.copy(customEnd = LocalDateTime.of(date, LocalTime.of(23, 59, 59)))
                        }
                        pickingEndDate = false
                    },
                    onDismiss = { pickingEndDate = false }
                )
            }

            if (showDeleteConfirm && profileId != null) {
                VittifyDialog(
                    title = stringResource(R.string.delete_webhook_confirm_title),
                    message = stringResource(R.string.delete_webhook_confirm_desc),
                    icon = Icons.Rounded.Delete,
                    tone = VittifyDialogTone.Destructive,
                    confirmLabel = stringResource(R.string.delete),
                    dismissLabel = stringResource(R.string.cancel),
                    onConfirm = {
                        viewModel.deleteProfile(profileId)
                        showDeleteConfirm = false
                        onNavigateBack()
                    },
                    onDismiss = { showDeleteConfirm = false }
                )
            }
        }
    }
}
