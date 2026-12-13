package com.reddy.vittify.presentation.ui.features.settings.webhooks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import com.reddy.vittify.R
import com.reddy.vittify.data.webhook.WebhookScheduledTime
import com.reddy.vittify.data.webhook.WebhookSettings
import com.reddy.vittify.data.webhook.WebhookSyncMode
import com.reddy.vittify.data.webhook.WebhookValidation
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitch
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyTimePickerDialog
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.persistentListOf

private val MIN_INTERVAL_HOURS = WebhookValidation.MIN_INTERVAL_HOURS
private val MAX_INTERVAL_HOURS = WebhookValidation.MAX_INTERVAL_HOURS

@Composable
internal fun WebhookSyncSettingsCard(
    settings: WebhookSettings,
    onSettingsChange: (WebhookSettings) -> Unit
) {
    val spacing = VittifyTheme.spacing
    val modeOptions = persistentListOf(
        VittifySwitcherOption(WebhookSyncMode.INTERVAL, stringResource(R.string.sync_mode_interval)),
        VittifySwitcherOption(WebhookSyncMode.SCHEDULED, stringResource(R.string.sync_mode_scheduled))
    )

    VittifyPlatter {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
            VittifySegmentedSwitcher(
                options = modeOptions,
                selected = settings.syncMode,
                onSelect = { newMode ->
                    onSettingsChange(settings.copy(syncMode = newMode))
                },
                modifier = Modifier.fillMaxWidth()
            )

            when (settings.syncMode) {
                WebhookSyncMode.INTERVAL -> IntervalSyncEditor(
                    initialHours = settings.intervalHours,
                    onHoursChange = { hours ->
                        onSettingsChange(settings.copy(intervalHours = hours))
                    }
                )

                WebhookSyncMode.SCHEDULED -> ScheduledTimesEditor(
                    times = settings.scheduledTimes,
                    onTimesChange = { updated ->
                        onSettingsChange(settings.copy(scheduledTimes = updated))
                    }
                )
            }
        }
    }
}

@Composable
private fun IntervalSyncEditor(
    initialHours: Int,
    onHoursChange: (Int) -> Unit
) {
    val spacing = VittifyTheme.spacing
    var intervalText by remember(initialHours) {
        mutableStateOf(initialHours.coerceIn(MIN_INTERVAL_HOURS, MAX_INTERVAL_HOURS).toString())
    }
    val parsed = intervalText.toIntOrNull()
    val errorText = if (intervalText.isNotEmpty() && (parsed == null || parsed !in MIN_INTERVAL_HOURS..MAX_INTERVAL_HOURS)) {
        stringResource(R.string.webhook_interval_desc_format, MIN_INTERVAL_HOURS, MAX_INTERVAL_HOURS)
    } else {
        null
    }

    Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
        Text(
            text = stringResource(R.string.webhook_interval_desc_format, MIN_INTERVAL_HOURS, MAX_INTERVAL_HOURS),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        VittifyTextField(
            value = intervalText,
            onValueChange = { input ->
                val filtered = input.filter { it.isDigit() }.take(3)
                intervalText = filtered
                val hours = filtered.toIntOrNull()
                if (hours != null && hours in MIN_INTERVAL_HOURS..MAX_INTERVAL_HOURS) {
                    onHoursChange(hours)
                }
            },
            label = stringResource(R.string.webhook_interval_every),
            suffix = stringResource(R.string.hours_unit),
            errorText = errorText,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            showClearButton = false
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduledTimesEditor(
    times: List<WebhookScheduledTime>,
    onTimesChange: (List<WebhookScheduledTime>) -> Unit
) {
    val spacing = VittifyTheme.spacing
    var showTimePicker by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
        Text(
            text = stringResource(R.string.webhook_scheduled_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (times.isEmpty()) {
            Text(
                text = stringResource(R.string.webhook_no_times),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.hairline)) {
                times.forEachIndexed { index, scheduledTime ->
                    ScheduledTimeRow(
                        time = scheduledTime,
                        position = ListItemPosition.from(index, times.size),
                        onToggle = { enabled ->
                            onTimesChange(
                                times.map { if (it.id == scheduledTime.id) it.copy(enabled = enabled) else it }
                            )
                        },
                        onRemove = {
                            onTimesChange(times.filterNot { it.id == scheduledTime.id })
                        }
                    )
                }
            }
        }

        VittifyButton(
            text = stringResource(R.string.add_schedule_time),
            onClick = { showTimePicker = true },
            variant = VittifyButtonVariant.Tonal,
            size = VittifyButtonSize.Medium,
            leadingIcon = Icons.Rounded.Add,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = 9,
            initialMinute = 0,
            is24Hour = true
        )
        VittifyTimePickerDialog(
            state = timePickerState,
            title = stringResource(R.string.pick_a_time),
            confirmLabel = stringResource(R.string.ok),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = {
                val added = WebhookScheduledTime(
                    hour = timePickerState.hour,
                    minute = timePickerState.minute,
                    enabled = true
                )
                val deduplicated = times.none { it.hour == added.hour && it.minute == added.minute }
                if (deduplicated) {
                    onTimesChange((times + added).sortedWith(compareBy({ it.hour }, { it.minute })))
                }
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false }
        )
    }
}

@Composable
private fun ScheduledTimeRow(
    time: WebhookScheduledTime,
    position: ListItemPosition,
    onToggle: (Boolean) -> Unit,
    onRemove: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val semanticColors = VittifyTheme.colors
    val enabledStr = stringResource(R.string.enabled)
    val disabledStr = stringResource(R.string.disabled)
    val removeScheduleStr = stringResource(R.string.webhook_remove_schedule_content_desc, time.displayTime())
    val rowDesc = stringResource(
        R.string.webhook_schedule_content_desc,
        time.displayTime(),
        if (time.enabled) enabledStr else disabledStr
    )

    VittifyListItem(
        position = position,
        modifier = Modifier.semantics { contentDescription = rowDesc },
        onClick = { onToggle(!time.enabled) },
        leading = {
            VittifyCategoryBadge(
                iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Schedule),
                tone = if (time.enabled) VittifyBadgeTone.BLUE else VittifyBadgeTone.NEUTRAL
            )
        },
        headline = {
            Text(
                text = time.displayTime(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        },
        trailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.micro)
            ) {
                VittifyIconButton(
                    icon = Icons.Rounded.Delete,
                    contentDescription = removeScheduleStr,
                    onClick = onRemove,
                    tintOverride = semanticColors.expense,
                    compactWidth = true
                )
                VittifySwitch(
                    checked = time.enabled,
                    onCheckedChange = onToggle
                )
            }
        }
    )
}
