package com.reddy.vittify.presentation.ui.components.financial

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import com.reddy.vittify.presentation.common.core.MoneyDisplay
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

/**
 * Single source of truth for displaying monetary values per GEMINI.md Rules 11, 13, and 14.
 * Always pairs semantic color with a directional glyph or sign—never color alone.
 */
@Composable
fun VittifyMoneyText(
    money: MoneyDisplay,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    fontWeight: FontWeight = FontWeight.SemiBold,
    showDirection: Boolean = true,
    isMasked: Boolean = false,
    neutralColor: Color = MaterialTheme.colorScheme.onSurface,
    colorOverride: Color? = null
) {
    val alpha = VittifyTheme.alpha
    val semanticColor = colorOverride ?: VittifyTheme.colors.colorForTone(money.tone, neutralColor)

    val displayedText = if (isMasked) {
        buildAnnotatedString {
            if (showDirection && money.directionGlyph.isNotEmpty()) {
                append(money.directionGlyph)
                append(' ')
            }
            append(money.symbol)
            append("••••")
        }
    } else {
        buildAnnotatedString {
            if (showDirection && money.directionGlyph.isNotEmpty()) {
                append(money.directionGlyph)
                if (money.directionGlyph != "-") append(' ')
            } else if (money.isNegative) {
                append('-')
            }
            withStyle(SpanStyle(fontWeight = FontWeight.Normal)) {
                append(money.symbol)
            }
            append(money.major)
            if (money.minor.isNotEmpty()) {
                withStyle(
                    SpanStyle(
                        fontWeight = FontWeight.Normal,
                        color = semanticColor.copy(alpha = alpha.mutedText),
                        fontSize = style.fontSize * 0.85f
                    )
                ) {
                    append(money.minor)
                }
            }
        }
    }

    Text(
        text = displayedText,
        style = style,
        fontWeight = fontWeight,
        color = semanticColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.semantics {
            contentDescription = if (isMasked) "Amount hidden" else money.accessibilityLabel
        }
    )
}

/**
 * Hero balance typography per GEMINI.md Rule 13:
 * Currency symbol smaller & lighter, major amount large & bold, decimal/paise smaller & quieter.
 */
@Composable
fun VittifyHeroBalanceText(
    money: MoneyDisplay,
    modifier: Modifier = Modifier,
    isMasked: Boolean = false,
    neutralColor: Color = MaterialTheme.colorScheme.onSurface,
    colorOverride: Color? = null
) {
    val spacing = VittifyTheme.spacing
    val alpha = VittifyTheme.alpha
    val resolvedColor = colorOverride ?: VittifyTheme.colors.colorForTone(money.tone, neutralColor)

    Row(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = if (isMasked) "Balance hidden" else money.accessibilityLabel
        },
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(spacing.micro)
    ) {
        if (money.isNegative && !isMasked) {
            Text(
                text = "-",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = resolvedColor
            )
        }
        Text(
            text = money.symbol,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Medium,
            color = resolvedColor.copy(alpha = alpha.mutedText)
        )
        Text(
            text = if (isMasked) "••••••" else money.major,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.ExtraBold,
            color = resolvedColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!isMasked && money.minor.isNotEmpty()) {
            Text(
                text = money.minor,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = resolvedColor.copy(alpha = alpha.mutedText)
            )
        }
    }
}
