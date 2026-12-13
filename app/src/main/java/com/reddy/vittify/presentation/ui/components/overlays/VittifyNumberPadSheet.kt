package com.reddy.vittify.presentation.ui.components.overlays

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.VittifyCalculatorState
import com.reddy.vittify.presentation.ui.components.inputs.VittifyHeroAmountInput
import com.reddy.vittify.presentation.ui.components.inputs.VittifyNumberPad
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

/**
 * Reusable modal bottom sheet hosting [VittifyHeroAmountInput] and the math-capable [VittifyNumberPad].
 * Replaces legacy `NumberPad` bottom sheets with tokenized geometry and shared calculator evaluation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VittifyNumberPadSheet(
    title: String,
    initialValue: String,
    currencyCode: String,
    currencySymbol: String,
    onDone: (String) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    doneButtonLabel: String = "Confirm",
    tone: FinancialTone = FinancialTone.NEUTRAL
) {
    val spacing = VittifyTheme.spacing
    var calcState by remember(initialValue) {
        mutableStateOf(VittifyCalculatorState.fromInitial(initialValue))
    }

    VittifyModalBottomSheet(
        onDismissRequest = onDismissRequest,
        title = title,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.standard)
                .padding(bottom = spacing.hero),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            VittifyHeroAmountInput(
                amountText = calcState.displayValue,
                expressionText = if (calcState.hasOperator) calcState.expression else null,
                currencyCode = currencyCode,
                currencySymbol = currencySymbol,
                tone = tone
            )

            VittifyNumberPad(
                state = calcState,
                onStateChange = { calcState = it },
                doneButtonLabel = doneButtonLabel,
                onDone = { evaluated ->
                    onDone(evaluated)
                    onDismissRequest()
                }
            )
        }
    }
}
