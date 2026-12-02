package com.reddy.vittify.presentation.ui.components.inputs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale

/**
 * Tokenized search bar supporting both live editable queries and clickable trigger mode (Home).
 */
@Composable
fun VittifySearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search transactions, merchants...",
    leadingIcon: ImageVector = Icons.Rounded.Search,
    trailingContent: (@Composable () -> Unit)? = null,
    shape: Shape = VittifyTheme.shapes.input,
    focusRequester: FocusRequester? = null,
    isCompact: Boolean = false,
    onFocusChange: ((Boolean) -> Unit)? = null,
    onSearch: (() -> Unit)? = null,
    onTriggerClick: (() -> Unit)? = null
) {
    val sizes = VittifyTheme.sizes
    val spacing = VittifyTheme.spacing
    val alpha = VittifyTheme.alpha
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()

    if (onTriggerClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = sizes.minTouchTarget)
                .clip(shape)
                .vittifyPressScale(
                    interactionSource = interactionSource,
                    pressedScale = motion.cardPressScale,
                    reducedMotion = motion.reducedMotion
                )
                .semantics { role = Role.Button }
                .clickable(interactionSource = interactionSource, indication = null) {
                    haptic.click()
                    onTriggerClick()
                },
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = VittifyTheme.platterBorder()
                ?: BorderStroke(sizes.borderThin, MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha.divider))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.standard, vertical = spacing.compact),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(sizes.iconMd)
                )
                Text(
                    text = if (query.isNotBlank()) query else placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (query.isNotBlank()) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha.mutedText)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                trailingContent?.invoke()
            }
        }
        return
    }

    val targetHeight = if (isCompact) sizes.avatarSm + spacing.micro else sizes.inputHeight
    var isFocused by remember { mutableStateOf(false) }
    val containerColor = if (isFocused) {
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = if (isFocused) {
        MaterialTheme.colorScheme.primary.copy(alpha = alpha.focusedBorder)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha.divider)
    }

    TextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        shape = shape,
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha.mutedText),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(sizes.iconMd)
            )
        },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (query.isNotEmpty()) {
                    VittifyIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        variant = VittifyIconButtonVariant.Standard,
                        onClick = { onQueryChange("") }
                    )
                }
                trailingContent?.invoke()
            }
        },
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
        colors = TextFieldDefaults.colors(
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
            unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        ),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = targetHeight)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clip(shape)
            .background(containerColor, shape)
            .border(
                BorderStroke(
                    width = if (isFocused) sizes.borderFocused else sizes.borderThin,
                    color = borderColor
                ),
                shape = shape
            )
            .onFocusChanged {
                isFocused = it.isFocused
                onFocusChange?.invoke(it.isFocused)
            }
    )
}
