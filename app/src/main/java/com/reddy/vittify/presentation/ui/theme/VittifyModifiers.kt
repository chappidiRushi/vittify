package com.reddy.vittify.presentation.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * High-performance [Modifier.Node] tactile press-scale modifier that avoids `Modifier.composed`
 * allocations and respects [reducedMotion].
 */
fun Modifier.vittifyPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f,
    reducedMotion: Boolean = false
): Modifier = if (reducedMotion || pressedScale == 1f) {
    this
} else {
    this then VittifyPressScaleElement(
        interactionSource = interactionSource,
        pressedScale = pressedScale
    )
}

private data class VittifyPressScaleElement(
    private val interactionSource: InteractionSource,
    private val pressedScale: Float
) : ModifierNodeElement<VittifyPressScaleNode>() {
    override fun create(): VittifyPressScaleNode =
        VittifyPressScaleNode(interactionSource, pressedScale)

    override fun update(node: VittifyPressScaleNode) {
        node.updateParams(interactionSource, pressedScale)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "vittifyPressScale"
        properties["pressedScale"] = pressedScale
    }
}

private class VittifyPressScaleNode(
    private var interactionSource: InteractionSource,
    private var pressedScale: Float
) : Modifier.Node(), DrawModifierNode {

    private val scaleAnim = Animatable(1f)
    private var collectJob: Job? = null

    override fun onAttach() {
        startCollecting()
    }

    override fun onDetach() {
        collectJob?.cancel()
        collectJob = null
    }

    fun updateParams(newSource: InteractionSource, newPressedScale: Float) {
        val sourceChanged = newSource !== interactionSource
        interactionSource = newSource
        pressedScale = newPressedScale
        if (sourceChanged && isAttached) {
            startCollecting()
        }
    }

    private fun startCollecting() {
        collectJob?.cancel()
        collectJob = coroutineScope.launch {
            interactionSource.interactions.collectLatest { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        scaleAnim.animateTo(
                            targetValue = pressedScale,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        )
                    }
                    is PressInteraction.Release,
                    is PressInteraction.Cancel -> {
                        scaleAnim.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        )
                    }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val currentScale = scaleAnim.value
        if (currentScale == 1f) {
            drawContent()
        } else {
            scale(scaleX = currentScale, scaleY = currentScale, pivot = center) {
                this@draw.drawContent()
            }
        }
    }
}
