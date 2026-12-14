package com.platewise.app.domain

import com.platewise.app.domain.model.swapOption
import com.platewise.app.testPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GroceryListTest {

    @Test
    fun `grocery list uses only selected options`() {
        val list = buildGroceryList(testPlan())

        assertEquals(12, list.totalItems)
        assertEquals(303, list.totalPricePhp)

        // Ingredients from unselected swap options must not leak in.
        assertNull(list.allItems.firstOrNull { it.name == "Pork tocino" })
        assertNull(list.allItems.firstOrNull { it.name == "Sardines" })
        assertNull(list.allItems.firstOrNull { it.name == "Pork" })
    }

    @Test
    fun `duplicate ingredients are merged`() {
        val list = buildGroceryList(testPlan())

        val egg = list.allItems.first { it.name == "Egg" }
        assertEquals(2, egg.occurrences)
        assertEquals(24, egg.pricePhp)

        val rice = list.allItems.first { it.name == "Rice" }
        assertEquals(4, rice.occurrences)
        assertEquals(40, rice.pricePhp)

        val kangkong = list.allItems.first { it.name == "Kangkong" }
        assertEquals(1, kangkong.occurrences)
        assertEquals(15, kangkong.pricePhp)
    }

    @Test
    fun `items are grouped by category`() {
        val list = buildGroceryList(testPlan())
        val categories = list.groups.map { it.category }.toSet()

        assertEquals(
            setOf("Vegetables", "Protein", "Grains", "Pantry", "Dairy"),
            categories,
        )
        assertTrue(list.groups.first().category == "Vegetables")
        assertEquals(4, list.groups.first { it.category == "Vegetables" }.items.size)
    }

    @Test
    fun `checked count follows the checked keys`() {
        val list = buildGroceryList(testPlan(), checkedKeys = setOf("egg", "rice"))

        assertEquals(2, list.checkedItems)
        assertEquals("2 of 12 items", list.counterLabel)
    }

    @Test
    fun `swap keeps checks for items that are still there`() {
        val checked = setOf("egg", "kangkong")

        // Change breakfast only: kangkong is untouched.
        val breakfastSwap = testPlan().swapOption(day = 1, mealType = "breakfast", optionIndex = 1)
        val afterBreakfast = buildGroceryList(breakfastSwap, checkedKeys = checked)
        assertTrue(afterBreakfast.allItems.first { it.name == "Kangkong" }.isChecked)
        assertTrue(afterBreakfast.allItems.first { it.name == "Egg" }.isChecked)

        // Change dinner: kangkong disappears, egg stays checked, new pork is unchecked.
        val dinnerSwap = testPlan().swapOption(day = 2, mealType = "dinner", optionIndex = 1)
        val afterDinner = buildGroceryList(dinnerSwap, checkedKeys = checked)
        assertNull(afterDinner.allItems.firstOrNull { it.name == "Kangkong" })
        assertTrue(afterDinner.allItems.first { it.name == "Egg" }.isChecked)
        assertFalse(afterDinner.allItems.first { it.name == "Pork" }.isChecked)
        assertEquals(1, afterDinner.checkedItems)
    }

    @Test
    fun `swap clamps an option index that is too large`() {
        val swapped = testPlan().swapOption(day = 1, mealType = "lunch", optionIndex = 99)
        assertEquals(1, swapped.dayPlans[0].meals[1].selectedIndex)

        val unknownDay = testPlan().swapOption(day = 99, mealType = "lunch", optionIndex = 1)
        assertEquals(testPlan(), unknownDay)
    }
}
