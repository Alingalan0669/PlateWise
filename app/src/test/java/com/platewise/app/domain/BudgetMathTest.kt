package com.platewise.app.domain

import com.platewise.app.testPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetMathTest {

    @Test
    fun `total uses only the selected option`() {
        val plan = testPlan()
        // 65 + 85 + 55 + 35 + 80 + 50 = 370. Options 1 and 2 are ignored.
        assertEquals(370, selectedTotal(plan.dayPlans))
    }

    @Test
    fun `summary reports spent remaining and over-budget`() {
        val summary = calculateBudgetSummary(testPlan(budgetPhp = 300))

        assertEquals(300, summary.budgetPhp)
        assertEquals(370, summary.spentPhp)
        assertEquals(-70, summary.remainingPhp)
        assertTrue(summary.isOverBudget)
        assertEquals(1f, summary.progress)
    }

    @Test
    fun `summary is under budget with a partial meter`() {
        val summary = calculateBudgetSummary(testPlan(budgetPhp = 1_000))

        assertEquals(370, summary.spentPhp)
        assertEquals(630, summary.remainingPhp)
        assertFalse(summary.isOverBudget)
        assertEquals(0.37f, summary.progress, 0.001f)
    }

    @Test
    fun `per day budget divides by days`() {
        assertEquals(142, perDayBudget(1_000, 7))
        assertEquals(0, perDayBudget(1_000, 0))
    }

    @Test
    fun `per person per day divides by days then people`() {
        assertEquals(71, perPersonPerDayBudget(1_000, 7, 2))
        assertEquals(0, perPersonPerDayBudget(1_000, 7, 0))
        assertEquals(0, perPersonPerDayBudget(1_000, 0, 2))
    }

    @Test
    fun `low budget note starts below twenty pesos`() {
        assertTrue(isLowBudget(19))
        assertFalse(isLowBudget(20))
        assertFalse(isLowBudget(100))
    }

    @Test
    fun `empty plan has zero spend`() {
        val summary = calculateBudgetSummary(
            budgetPhp = 500,
            days = 7,
            people = 2,
            dayPlans = emptyList(),
        )
        assertEquals(0, summary.spentPhp)
        assertEquals(500, summary.remainingPhp)
        assertEquals(0f, summary.progress)
    }
}
