package com.platewise.app.ui.grocery

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.platewise.app.testPlan
import com.platewise.app.ui.theme.PlateWiseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class GroceryScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `counter and total reflect the checked keys`() {
        compose.setContent {
            PlateWiseTheme {
                GroceryScreen(
                    state = GroceryUiState(plan = testPlan(), checkedKeys = setOf("egg")),
                    onToggleItem = {},
                    onOpenPlanner = {},
                )
            }
        }

        compose.onNodeWithTag(GroceryCounterTag).assertIsDisplayed()
            .assertTextEquals("1 of 12 items")
        compose.onNodeWithTag(GroceryTotalTag).assertIsDisplayed()
            .assertTextEquals("₱303")
    }

    @Test
    fun `tapping an item reports its key`() {
        var toggled: String? = null
        compose.setContent {
            PlateWiseTheme {
                GroceryScreen(
                    state = GroceryUiState(plan = testPlan()),
                    onToggleItem = { toggled = it },
                    onOpenPlanner = {},
                )
            }
        }

        compose.onNodeWithTag(groceryItemTag("ginger")).performScrollTo().performClick()

        compose.runOnIdle { assertEquals("ginger", toggled) }
    }

    @Test
    fun `no plan shows the empty state`() {
        compose.setContent {
            PlateWiseTheme {
                GroceryScreen(
                    state = GroceryUiState(),
                    onToggleItem = {},
                    onOpenPlanner = {},
                )
            }
        }

        compose.onNodeWithTag(GroceryEmptyTag).assertIsDisplayed()
        compose.onNodeWithText("No plan yet").assertIsDisplayed()
    }
}
