package com.reddy.vittify.presentation.ui.components.overlays

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DateRangePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.TimePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VittifyDatePickerDialog(
    state: DatePickerState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    confirmLabel: String = "Select",
    dismissLabel: String = "Cancel"
) {
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing

    DatePickerDialog(
        onDismissRequest = onDismiss,
        shape = shapes.dialog,
        colors = DatePickerDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
        ),
        modifier = modifier,
        confirmButton = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.standard, vertical = spacing.tight),
                horizontalArrangement = Arrangement.spacedBy(spacing.hairline)
            ) {
                VittifyButton(
                    text = dismissLabel,
                    onClick = onDismiss,
                    variant = VittifyButtonVariant.Secondary,
                    size = VittifyButtonSize.Medium,
                    shapeOverride = shapes.splitLeft,
                    modifier = Modifier.weight(1f)
                )
                VittifyButton(
                    text = confirmLabel,
                    onClick = onConfirm,
                    variant = VittifyButtonVariant.Primary,
                    size = VittifyButtonSize.Medium,
                    state = if (state.selectedDateMillis != null) VittifyButtonState.Default else VittifyButtonState.Disabled,
                    shapeOverride = shapes.splitRight,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    ) {
        DatePicker(
            state = state,
            colors = DatePickerDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VittifyDateRangePickerDialog(
    onConfirm: (startDate: LocalDate, endDate: LocalDate) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    initialStartDate: LocalDate? = null,
    initialEndDate: LocalDate? = null,
    confirmLabel: String = "Apply",
    dismissLabel: String = "Cancel"
) {
    val shapes = VittifyTheme.shapes
    val spacing = VittifyTheme.spacing
    val millisPerDay = 86_400_000L

    val rangeState = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initialStartDate?.toEpochDay()?.times(millisPerDay),
        initialSelectedEndDateMillis = initialEndDate?.toEpochDay()?.times(millisPerDay)
    )

    val canConfirm = rangeState.selectedStartDateMillis != null && rangeState.selectedEndDateMillis != null

    DatePickerDialog(
        onDismissRequest = onDismiss,
        shape = shapes.dialog,
        colors = DatePickerDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
        ),
        modifier = modifier,
        confirmButton = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.standard, vertical = spacing.tight),
                horizontalArrangement = Arrangement.spacedBy(spacing.hairline)
            ) {
                VittifyButton(
                    text = dismissLabel,
                    onClick = onDismiss,
                    variant = VittifyButtonVariant.Secondary,
                    size = VittifyButtonSize.Medium,
                    shapeOverride = shapes.splitLeft,
                    modifier = Modifier.weight(1f)
                )
                VittifyButton(
                    text = confirmLabel,
                    onClick = {
                        val startMillis = rangeState.selectedStartDateMillis
                        val endMillis = rangeState.selectedEndDateMillis
                        if (startMillis != null && endMillis != null) {
                            val startDate = Instant.ofEpochMilli(startMillis).atZone(ZoneOffset.UTC).toLocalDate()
                            val endDate = Instant.ofEpochMilli(endMillis).atZone(ZoneOffset.UTC).toLocalDate()
                            onConfirm(startDate, endDate)
                        }
                    },
                    variant = VittifyButtonVariant.Primary,
                    size = VittifyButtonSize.Medium,
                    state = if (canConfirm) VittifyButtonState.Default else VittifyButtonState.Disabled,
                    shapeOverride = shapes.splitRight,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    ) {
        DateRangePicker(
            state = rangeState,
            colors = DatePickerDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
            ),
            title = {
                DateRangePickerDefaults.DateRangePickerTitle(
                    displayMode = rangeState.displayMode,
                    modifier = Modifier.padding(horizontal = spacing.standard, vertical = spacing.tight)
                )
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VittifyTimePickerDialog(
    state: TimePickerState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Select time",
    confirmLabel: String = "Confirm",
    dismissLabel: String = "Cancel"
) {
    VittifyDialog(
        title = title,
        icon = Icons.Rounded.Schedule,
        tone = VittifyDialogTone.Info,
        confirmLabel = confirmLabel,
        dismissLabel = dismissLabel,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            TimePicker(
                state = state,
                colors = TimePickerDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            )
        }
    }
}
