package com.reddy.vittify.presentation.ui.components.inputs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.theme.VittifyGlassTier
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyFrostedGlass

/**
 * Formats a form field label with a semantic red asterisk (` *`) when [isRequired] is true or
 * when the label already carries a trailing `*`. Prevents duplicate asterisks on legacy labels.
 */
@Composable
fun vittifyRequiredLabel(
    label: String,
    isRequired: Boolean,
    isError: Boolean = false
): AnnotatedString {
    val trimmed = label.trimEnd()
    val hasTrailingStar = trimmed.endsWith("*")
    val showStar = isRequired || hasTrailingStar
    val cleanLabel = if (hasTrailingStar) trimmed.dropLast(1).trimEnd() else label
    val starColor = MaterialTheme.colorScheme.error

    return buildAnnotatedString {
        append(cleanLabel)
        if (showStar && cleanLabel.isNotBlank()) {
            withStyle(
                SpanStyle(
                    color = starColor,
                    fontWeight = FontWeight.SemiBold
                )
            ) {
                append(" *")
            }
        }
    }
}

/**
 * Single tokenized text field replacing scattered OutlinedTextField and TextField usages.
 * Uses filled surfaceContainerHigh/Highest states, 16dp squircle input shape, and inline error state.
 */
@Composable
fun VittifyTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    leadingIcon: ImageVector? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    supportingText: String? = null,
    errorText: String? = null,
    prefix: String? = null,
    suffix: String? = null,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    isRequired: Boolean = false,
    showClearButton: Boolean = true,
    clearContentDescription: String = "Clear text",
    focusRequester: FocusRequester? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None
) {
    val shapes = VittifyTheme.shapes
    val sizes = VittifyTheme.sizes
    val spacing = VittifyTheme.spacing
    val alpha = VittifyTheme.alpha
    var isFocused by remember { mutableStateOf(false) }

    val isError = !errorText.isNullOrBlank()
    val containerColor = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainerLow
        isFocused -> MaterialTheme.colorScheme.surfaceContainerHighest
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = when {
        isError -> MaterialTheme.colorScheme.error
        isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = alpha.focusedBorder)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha.divider)
    }
    val borderWidth = if (isFocused || isError) sizes.borderFocused else sizes.borderThin

    val borderStroke = if (isFocused || isError || !VittifyTheme.current.isFrostedGlassEnabled) {
        BorderStroke(borderWidth, borderColor)
    } else {
        null
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.micro)
    ) {
        if (!label.isNullOrBlank()) {
            Text(
                text = vittifyRequiredLabel(
                    label = label,
                    isRequired = isRequired,
                    isError = isError
                ),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = spacing.micro)
            )
        }

        TextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            readOnly = readOnly,
            singleLine = singleLine,
            maxLines = maxLines,
            isError = isError,
            placeholder = placeholder?.let {
                {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha.mutedText)
                    )
                }
            },
            prefix = prefix?.let { { Text(text = it, style = MaterialTheme.typography.bodyLarge) } },
            suffix = suffix?.let { { Text(text = it, style = MaterialTheme.typography.bodyLarge) } },
            leadingIcon = leadingContent ?: leadingIcon?.let { icon ->
                {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(sizes.iconMd)
                    )
                }
            },
            trailingIcon = when {
                trailingContent != null -> trailingContent
                showClearButton && value.isNotEmpty() && enabled && !readOnly -> {
                    {
                        VittifyIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = clearContentDescription,
                            variant = VittifyIconButtonVariant.Standard,
                            onClick = { onValueChange("") }
                        )
                    }
                }
                else -> null
            },
            shape = shapes.input,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            colors = TextFieldDefaults.colors(
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                disabledTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha.disabled),
                focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
                unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                focusedTrailingIconColor = MaterialTheme.colorScheme.primary,
                unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                errorContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                errorIndicatorColor = Color.Transparent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .vittifyFrostedGlass(
                    shape = shapes.input,
                    containerColor = containerColor,
                    tier = VittifyGlassTier.Standard,
                    border = borderStroke
                )
                .onFocusChanged { isFocused = it.isFocused }
        )

        val helper = errorText ?: supportingText
        if (!helper.isNullOrBlank()) {
            Text(
                text = helper,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = spacing.micro)
            )
        }
    }
}
