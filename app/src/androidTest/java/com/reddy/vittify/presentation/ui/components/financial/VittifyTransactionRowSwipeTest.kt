package com.reddy.vittify.presentation.ui.components.financial

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.reddy.vittify.HiltTestActivity
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.theme.VittifyTheme
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class VittifyTransactionRowSwipeTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<HiltTestActivity>()

    private fun sampleRowModel() = TransactionRowUiModel(
        id = 1L,
        merchantName = "Coffee Shop",
        subtitle = "Food & Drinks",
        money = MoneyFormatter.format(
            amount = BigDecimal("250.00"),
            currencyCode = "INR",
            tone = FinancialTone.EXPENSE
        ),
        iconSpec = VittifyIconSpec.Vector(Icons.Rounded.ShoppingBag)
    )

    @Test
    fun swipeRightRevealsDuplicateAndExecutesOnlyOnClick() {
        var duplicateCount = 0
        var deleteCount = 0

        composeRule.setContent {
            VittifyTheme {
                VittifyTransactionRow(
                    model = sampleRowModel(),
                    onClick = {},
                    onDuplicate = { duplicateCount++ },
                    onDelete = { deleteCount++ }
                )
            }
        }

        composeRule.onNodeWithText("Coffee Shop").performTouchInput {
            swipeRight()
        }

        assertEquals(0, duplicateCount)
        assertEquals(0, deleteCount)
        composeRule.onNodeWithText("Duplicate").assertIsDisplayed().performClick()

        assertEquals(1, duplicateCount)
        assertEquals(0, deleteCount)
    }

    @Test
    fun swipeLeftRevealsDeleteAndExecutesOnlyOnClick() {
        var duplicateCount = 0
        var deleteCount = 0

        composeRule.setContent {
            VittifyTheme {
                VittifyTransactionRow(
                    model = sampleRowModel(),
                    onClick = {},
                    onDuplicate = { duplicateCount++ },
                    onDelete = { deleteCount++ }
                )
            }
        }

        composeRule.onNodeWithText("Coffee Shop").performTouchInput {
            swipeLeft()
        }

        assertEquals(0, duplicateCount)
        assertEquals(0, deleteCount)
        composeRule.onNodeWithText("Delete").assertIsDisplayed().performClick()

        assertEquals(0, duplicateCount)
        assertEquals(1, deleteCount)
    }

    @Test
    fun tappingForegroundWhileRevealedClosesWithoutOpeningOrExecutingAction() {
        var clickCount = 0
        var duplicateCount = 0
        var deleteCount = 0

        composeRule.setContent {
            VittifyTheme {
                VittifyTransactionRow(
                    model = sampleRowModel(),
                    onClick = { clickCount++ },
                    onDuplicate = { duplicateCount++ },
                    onDelete = { deleteCount++ }
                )
            }
        }

        composeRule.onNodeWithText("Coffee Shop").performTouchInput {
            swipeLeft()
        }

        composeRule.onNodeWithText("Delete").assertIsDisplayed()
        composeRule.onNodeWithText("Coffee Shop").performClick()
        composeRule.waitForIdle()

        assertEquals(0, clickCount)
        assertEquals(0, duplicateCount)
        assertEquals(0, deleteCount)
        composeRule.onNodeWithText("Delete").assertDoesNotExist()
    }
}
