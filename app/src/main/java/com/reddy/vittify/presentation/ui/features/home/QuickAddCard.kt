package com.reddy.vittify.presentation.ui.features.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.R
import com.reddy.vittify.data.nlp.NlpParsingMode
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyCircularProgress
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

/**
 * Progressive-disclosure Quick Add platter following GEMINI.md Rule 39:
 * renders as a calm single-line prompt when collapsed and spring-expands when focused or active.
 */
@Composable
fun QuickAddCard(
    isProcessing: Boolean,
    parsingMode: NlpParsingMode? = null,
    errorMessage: String? = null,
    onNavigateToAiSettings: () -> Unit = {},
    onDismissError: () -> Unit = {},
    onParseOffline: ((String) -> Unit)? = null,
    onSubmit: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val alpha = VittifyTheme.alpha

    var inputText by remember { mutableStateOf("") }
    var isExpanded by remember { mutableStateOf(false) }
    var showGuideDialog by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    val hasText = inputText.isNotBlank()
    val hasError = !errorMessage.isNullOrBlank()
    val shouldShowExpanded = isExpanded || hasText || isProcessing || hasError

    VittifyPlatter(
        modifier = modifier.padding(horizontal = spacing.scaledStandard),
        shape = shapes.hero,
        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
        onClick = if (!shouldShowExpanded) {
            { isExpanded = true }
        } else {
            null
        }
    ) {
        if (!shouldShowExpanded) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Vector(Icons.Rounded.AutoAwesome),
                    tone = VittifyBadgeTone.BLUE,
                    badgeShape = VittifyBadgeShape.Circle,
                    badgeSize = sizes.avatarSm,
                    iconSize = sizes.iconMd
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.quick_add_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                VittifyIconButton(
                    icon = Icons.Rounded.Info,
                    contentDescription = stringResource(R.string.quick_add_disclaimer_cd),
                    variant = VittifyIconButtonVariant.Standard,
                    onClick = { showGuideDialog = true }
                )
            }
        }

        AnimatedVisibility(
            visible = shouldShowExpanded,
            enter = if (motion.reducedMotion) fadeIn() else fadeIn() + expandVertically(),
            exit = if (motion.reducedMotion) fadeOut() else fadeOut() + shrinkVertically()
        ) {
            LaunchedEffect(isExpanded) {
                if (isExpanded) {
                    runCatching { focusRequester.requestFocus() }
                    keyboardController?.show()
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                    ) {
                        VittifyCategoryBadge(
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.AutoAwesome),
                            tone = VittifyBadgeTone.BLUE,
                            badgeShape = VittifyBadgeShape.Circle,
                            badgeSize = sizes.avatarSm,
                            iconSize = sizes.iconSm
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.quick_add_title),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.quick_add_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VittifyIconButton(
                            icon = Icons.Rounded.Info,
                            contentDescription = stringResource(R.string.quick_add_disclaimer_cd),
                            variant = VittifyIconButtonVariant.Standard,
                            onClick = { showGuideDialog = true }
                        )
                        if (!hasText && !isProcessing && !hasError) {
                            VittifyIconButton(
                                icon = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = stringResource(R.string.close),
                                variant = VittifyIconButtonVariant.Standard,
                                onClick = { isExpanded = false }
                            )
                        }
                    }
                }

                VittifyTextField(
                    value = inputText,
                    onValueChange = {
                        inputText = it
                        if (hasError) onDismissError()
                    },
                    placeholder = stringResource(R.string.quick_add_placeholder),
                    enabled = !isProcessing,
                    showClearButton = false,
                    focusRequester = focusRequester,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (hasText && !isProcessing) onSubmit(inputText)
                        }
                    ),
                    trailingContent = {
                        when {
                            isProcessing -> VittifyCircularProgress(modifier = Modifier.size(sizes.iconMd))
                            hasText -> Row(verticalAlignment = Alignment.CenterVertically) {
                                VittifyIconButton(
                                    icon = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.quick_add_clear_cd),
                                    variant = VittifyIconButtonVariant.Standard,
                                    onClick = {
                                        inputText = ""
                                        if (hasError) onDismissError()
                                    }
                                )
                                VittifyIconButton(
                                    icon = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = stringResource(R.string.quick_add_parse_cd),
                                    variant = VittifyIconButtonVariant.Tonal,
                                    tintOverride = MaterialTheme.colorScheme.primary,
                                    onClick = { onSubmit(inputText) }
                                )
                            }
                        }
                    }
                )

                if (isProcessing) {
                    val labelText = when (parsingMode) {
                        NlpParsingMode.AI -> stringResource(R.string.quick_add_parsing_ai)
                        NlpParsingMode.REGEX -> stringResource(R.string.quick_add_parsing_regex)
                        null -> stringResource(R.string.quick_add_parsing)
                    }
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (hasError) {
                    VittifyInlineBanner(
                        message = errorMessage.orEmpty(),
                        tone = VittifyBannerTone.Error,
                        onDismiss = onDismissError,
                        actions = {
                            if (onParseOffline != null && hasText) {
                                VittifyButton(
                                    text = stringResource(R.string.quick_add_use_offline),
                                    onClick = { onParseOffline(inputText) },
                                    variant = VittifyButtonVariant.Text,
                                    size = VittifyButtonSize.Compact
                                )
                            }
                            VittifyButton(
                                text = stringResource(R.string.change_model),
                                onClick = onNavigateToAiSettings,
                                variant = VittifyButtonVariant.Destructive,
                                size = VittifyButtonSize.Compact,
                                leadingIcon = Icons.Rounded.Settings
                            )
                        }
                    )
                }
            }
        }
    }

    if (showGuideDialog) {
        QuickAddTutorialDialog(onDismiss = { showGuideDialog = false })
    }
}
