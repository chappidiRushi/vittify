package com.reddy.vittify.presentation.ui.components.foundation

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Immutable
enum class VittifyTextEffect {
    /** Per-character spring wave with optional accent-colored span. */
    StaggeredCharacterWave,
    /** Word-by-word spring rise, also used automatically for complex-shaping scripts. */
    WordRise,
    /** Static headline without entrance motion. */
    Static
}

@Immutable
private data class HeadlineUnit(
    val text: String,
    val isAccent: Boolean,
    val orderIndex: Int
)

@Immutable
private data class HeadlineWord(
    val units: List<HeadlineUnit>
)

private val complexScripts = setOf(
    Character.UnicodeScript.ARABIC,
    Character.UnicodeScript.HEBREW,
    Character.UnicodeScript.DEVANAGARI,
    Character.UnicodeScript.BENGALI,
    Character.UnicodeScript.GURMUKHI,
    Character.UnicodeScript.GUJARATI,
    Character.UnicodeScript.ORIYA,
    Character.UnicodeScript.TAMIL,
    Character.UnicodeScript.TELUGU,
    Character.UnicodeScript.KANNADA,
    Character.UnicodeScript.MALAYALAM,
    Character.UnicodeScript.SINHALA,
    Character.UnicodeScript.THAI,
    Character.UnicodeScript.LAO,
    Character.UnicodeScript.TIBETAN,
    Character.UnicodeScript.MYANMAR,
    Character.UnicodeScript.KHMER,
    Character.UnicodeScript.SYRIAC,
    Character.UnicodeScript.THAANA
)

private fun supportsPerCharacterWave(text: String, layoutDirection: LayoutDirection): Boolean {
    if (layoutDirection == LayoutDirection.Rtl) return false
    var i = 0
    while (i < text.length) {
        val codePoint = text.codePointAt(i)
        if (Character.UnicodeScript.of(codePoint) in complexScripts) {
            return false
        }
        i += Character.charCount(codePoint)
    }
    return true
}

private fun buildHeadlineWords(
    text: String,
    accentText: String?,
    perCharacter: Boolean
): Pair<List<HeadlineWord>, Int> {
    val accentStart = if (!accentText.isNullOrBlank()) {
        text.indexOf(accentText, ignoreCase = true)
    } else {
        -1
    }
    val accentEnd = if (accentStart >= 0 && accentText != null) {
        accentStart + accentText.length
    } else {
        -1
    }

    val words = mutableListOf<HeadlineWord>()
    var order = 0
    var i = 0

    while (i < text.length) {
        while (i < text.length && text[i].isWhitespace()) i++
        if (i >= text.length) break
        val wordStart = i
        while (i < text.length && !text[i].isWhitespace()) i++
        val wordEnd = i

        val units = mutableListOf<HeadlineUnit>()
        if (perCharacter) {
            var charIdx = wordStart
            while (charIdx < wordEnd) {
                val cp = text.codePointAt(charIdx)
                val charCount = Character.charCount(cp)
                val nextIdx = charIdx + charCount
                val isAccent = accentStart >= 0 && charIdx >= accentStart && nextIdx <= accentEnd
                units.add(
                    HeadlineUnit(
                        text = text.substring(charIdx, nextIdx),
                        isAccent = isAccent,
                        orderIndex = order++
                    )
                )
                charIdx = nextIdx
            }
        } else {
            val isAccent = accentStart >= 0 && wordStart >= accentStart && wordEnd <= accentEnd
            units.add(
                HeadlineUnit(
                    text = text.substring(wordStart, wordEnd),
                    isAccent = isAccent,
                    orderIndex = order++
                )
            )
        }
        words.add(HeadlineWord(units))
    }

    return words to order
}

/**
 * Reusable expressive headline supporting staggered spring character wave,
 * word rise, optional accent substring highlight, RTL/Indic ligature safety,
 * and automatic reduced-motion fallback.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VittifyExpressiveHeadline(
    text: String,
    modifier: Modifier = Modifier,
    accentText: String? = null,
    style: TextStyle = MaterialTheme.typography.headlineSmall,
    fontWeight: FontWeight = FontWeight.Bold,
    color: Color = MaterialTheme.colorScheme.onSurface,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    textAlign: TextAlign = TextAlign.Center,
    effect: VittifyTextEffect = VittifyTextEffect.StaggeredCharacterWave,
    initialDelayMs: Long = 0L,
    replayKey: Any? = Unit
) {
    val motion = VittifyTheme.motion
    val spacing = VittifyTheme.spacing
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    if (motion.reducedMotion || effect == VittifyTextEffect.Static || text.isBlank()) {
        val annotated = remember(text, accentText, accentColor) {
            val start = if (!accentText.isNullOrBlank()) {
                text.indexOf(accentText, ignoreCase = true)
            } else {
                -1
            }
            buildAnnotatedString {
                if (start >= 0 && accentText != null) {
                    val end = start + accentText.length
                    append(text.substring(0, start))
                    withStyle(SpanStyle(color = accentColor)) {
                        append(text.substring(start, end))
                    }
                    append(text.substring(end))
                } else {
                    append(text)
                }
            }
        }
        Text(
            text = annotated,
            style = style,
            fontWeight = fontWeight,
            color = color,
            textAlign = textAlign,
            modifier = modifier.clearAndSetSemantics {
                contentDescription = text
                heading()
            }
        )
        return
    }

    val usePerCharacter = effect == VittifyTextEffect.StaggeredCharacterWave &&
        supportsPerCharacterWave(text, layoutDirection)
    val staggerMs = if (usePerCharacter) 24L else 70L

    val (words, totalUnits) = remember(text, accentText, usePerCharacter) {
        buildHeadlineWords(
            text = text,
            accentText = accentText,
            perCharacter = usePerCharacter
        )
    }

    val animatables = remember(text, usePerCharacter, replayKey) {
        List(totalUnits) { Animatable(0f) }
    }

    LaunchedEffect(text, usePerCharacter, initialDelayMs, replayKey, motion.snappyFloatSpec) {
        animatables.forEach { it.snapTo(0f) }
        if (initialDelayMs > 0L) {
            delay(initialDelayMs)
        }
        animatables.forEachIndexed { index, anim ->
            launch {
                if (index > 0) {
                    delay(index * staggerMs)
                }
                anim.animateTo(
                    targetValue = 1f,
                    animationSpec = motion.snappyFloatSpec
                )
            }
        }
    }

    val textMeasurer = rememberTextMeasurer()
    val spaceWidthDp = with(density) {
        remember(style, fontWeight, density) {
            textMeasurer.measure(" ", style.copy(fontWeight = fontWeight)).size.width.toDp()
        }
    }
    val travelPx = with(density) { spacing.compact.toPx() }
    val horizontalAlignment = when (textAlign) {
        TextAlign.Start, TextAlign.Left -> Alignment.Start
        TextAlign.End, TextAlign.Right -> Alignment.End
        else -> Alignment.CenterHorizontally
    }

    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = text
                heading()
            },
        horizontalArrangement = Arrangement.spacedBy(spaceWidthDp, horizontalAlignment),
        verticalArrangement = Arrangement.Center
    ) {
        words.forEach { word ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                word.units.forEach { unit ->
                    Text(
                        text = unit.text,
                        style = style,
                        fontWeight = fontWeight,
                        color = if (unit.isAccent) accentColor else color,
                        modifier = Modifier.graphicsLayer {
                            val progress = animatables[unit.orderIndex].value
                            alpha = progress.coerceIn(0f, 1f)
                            translationY = (1f - progress) * travelPx
                            val scale = 0.88f + (0.12f * progress)
                            scaleX = scale
                            scaleY = scale
                        }
                    )
                }
            }
        }
    }
}
