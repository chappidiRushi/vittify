package com.reddy.vittify.widget

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.MainActivity
import com.reddy.vittify.R
import com.reddy.vittify.data.nlp.ParsedTransactionDraft
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyCircularProgress
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.theme.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme as VittifyTokens
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class QuickAddWidgetActivity : ComponentActivity() {

    private val viewModel: QuickAddWidgetViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setFinishOnTouchOutside(true)

        setContent {
            VittifyTheme {
                QuickAddOverlayScreen(
                    viewModel = viewModel,
                    onDismiss = { finish() },
                    onDraftParsed = { draft ->
                        val intent = Intent(this, MainActivity::class.java).apply {
                            action = MainActivity.ACTION_QUICK_ADD_PREFILL
                            putExtra(MainActivity.EXTRA_NLP_AMOUNT, draft.amount.ifBlank { null })
                            putExtra(MainActivity.EXTRA_NLP_MERCHANT, draft.merchant.ifBlank { null })
                            putExtra(MainActivity.EXTRA_NLP_TYPE, draft.type.name)
                            putExtra(MainActivity.EXTRA_NLP_BANK_NAME, draft.bankName.ifBlank { null })
                            putExtra(MainActivity.EXTRA_NLP_NOTES, draft.notes.ifBlank { null })
                            putExtra(MainActivity.EXTRA_NLP_CATEGORY, draft.category.ifBlank { null })
                            putExtra(MainActivity.EXTRA_NLP_SUBCATEGORY, draft.subcategory.ifBlank { null })
                            putExtra(MainActivity.EXTRA_NLP_DATE, draft.date?.toString())
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        startActivity(intent)
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
fun QuickAddOverlayScreen(
    viewModel: QuickAddWidgetViewModel,
    onDismiss: () -> Unit,
    onDraftParsed: (ParsedTransactionDraft) -> Unit
) {
    val isProcessing by viewModel.isProcessing.collectAsStateWithLifecycle()
    val parsedDraft by viewModel.parsedDraft.collectAsStateWithLifecycle()
    val spacing = VittifyTokens.spacing
    val shapes = VittifyTokens.shapes
    val alpha = VittifyTokens.alpha
    val elevation = VittifyTokens.elevation

    LaunchedEffect(parsedDraft) {
        parsedDraft?.let(onDraftParsed)
    }

    var inputText by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = alpha.scrim))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        VittifyPlatter(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.standard)
                .imePadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = shapes.hero,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = elevation.toast
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                Text(
                    text = stringResource(R.string.quick_add_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                VittifyTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    placeholder = "e.g. Spent ₹250 on coffee",
                    enabled = !isProcessing,
                    showClearButton = false,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank() && !isProcessing) {
                                viewModel.parseInput(inputText)
                            }
                        }
                    ),
                    trailingContent = {
                        if (isProcessing) {
                            VittifyCircularProgress()
                        } else {
                            VittifyIconButton(
                                icon = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send",
                                onClick = {
                                    if (inputText.isNotBlank()) {
                                        viewModel.parseInput(inputText)
                                    }
                                },
                                enabled = inputText.isNotBlank(),
                                variant = VittifyIconButtonVariant.Tonal,
                                tintOverride = if (inputText.isNotBlank()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                )
            }
        }
    }
}
