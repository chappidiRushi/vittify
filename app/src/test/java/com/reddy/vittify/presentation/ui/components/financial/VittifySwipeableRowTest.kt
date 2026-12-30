package com.reddy.vittify.presentation.ui.components.financial

import org.junit.Assert.assertEquals
import org.junit.Test

class VittifySwipeableRowTest {

    private val revealWidth = 100f
    private val flingThreshold = 400f

    @Test
    fun `slow drag past threshold reveals respective side when enabled`() {
        assertEquals(
            SwipeRevealDirection.StartToEnd,
            resolveSwipeRevealTarget(
                currentOffset = 50f,
                velocity = 0f,
                revealWidthPx = revealWidth,
                flingVelocityThreshold = flingThreshold,
                canRevealStart = true,
                canRevealEnd = true
            )
        )
        assertEquals(
            SwipeRevealDirection.EndToStart,
            resolveSwipeRevealTarget(
                currentOffset = -50f,
                velocity = 0f,
                revealWidthPx = revealWidth,
                flingVelocityThreshold = flingThreshold,
                canRevealStart = true,
                canRevealEnd = true
            )
        )
    }

    @Test
    fun `slow drag below threshold settles closed`() {
        assertEquals(
            SwipeRevealDirection.Settled,
            resolveSwipeRevealTarget(
                currentOffset = 40f,
                velocity = 0f,
                revealWidthPx = revealWidth,
                flingVelocityThreshold = flingThreshold,
                canRevealStart = true,
                canRevealEnd = true
            )
        )
        assertEquals(
            SwipeRevealDirection.Settled,
            resolveSwipeRevealTarget(
                currentOffset = -40f,
                velocity = 0f,
                revealWidthPx = revealWidth,
                flingVelocityThreshold = flingThreshold,
                canRevealStart = true,
                canRevealEnd = true
            )
        )
    }

    @Test
    fun `fling opens enabled direction from settled and closes opposite revealed direction`() {
        assertEquals(
            SwipeRevealDirection.StartToEnd,
            resolveSwipeRevealTarget(
                currentOffset = 15f,
                velocity = 600f,
                revealWidthPx = revealWidth,
                flingVelocityThreshold = flingThreshold,
                canRevealStart = true,
                canRevealEnd = true
            )
        )
        assertEquals(
            SwipeRevealDirection.EndToStart,
            resolveSwipeRevealTarget(
                currentOffset = -15f,
                velocity = -600f,
                revealWidthPx = revealWidth,
                flingVelocityThreshold = flingThreshold,
                canRevealStart = true,
                canRevealEnd = true
            )
        )
        // Flinging right while EndToStart is open closes back to Settled instead of jumping across.
        assertEquals(
            SwipeRevealDirection.Settled,
            resolveSwipeRevealTarget(
                currentOffset = -60f,
                velocity = 600f,
                revealWidthPx = revealWidth,
                flingVelocityThreshold = flingThreshold,
                canRevealStart = true,
                canRevealEnd = true
            )
        )
        // Flinging left while StartToEnd is open closes back to Settled instead of jumping across.
        assertEquals(
            SwipeRevealDirection.Settled,
            resolveSwipeRevealTarget(
                currentOffset = 60f,
                velocity = -600f,
                revealWidthPx = revealWidth,
                flingVelocityThreshold = flingThreshold,
                canRevealStart = true,
                canRevealEnd = true
            )
        )
    }

    @Test
    fun `disabled direction never reveals`() {
        assertEquals(
            SwipeRevealDirection.Settled,
            resolveSwipeRevealTarget(
                currentOffset = 90f,
                velocity = 800f,
                revealWidthPx = revealWidth,
                flingVelocityThreshold = flingThreshold,
                canRevealStart = false,
                canRevealEnd = true
            )
        )
        assertEquals(
            SwipeRevealDirection.Settled,
            resolveSwipeRevealTarget(
                currentOffset = -90f,
                velocity = -800f,
                revealWidthPx = revealWidth,
                flingVelocityThreshold = flingThreshold,
                canRevealStart = true,
                canRevealEnd = false
            )
        )
    }
}
