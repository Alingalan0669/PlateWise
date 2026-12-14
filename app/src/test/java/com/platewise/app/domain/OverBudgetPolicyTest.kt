package com.platewise.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OverBudgetPolicyTest {

    @Test
    fun `under budget does not retry`() {
        val decision = decideOverBudget(spentPhp = 900, weekBudgetPhp = 1_000, retryAlreadyUsed = false)

        assertFalse(decision.isOverBudget)
        assertFalse(decision.shouldRetry)
        assertNull(decision.warning)
    }

    @Test
    fun `exactly on budget is not over`() {
        val decision = decideOverBudget(spentPhp = 1_000, weekBudgetPhp = 1_000, retryAlreadyUsed = false)

        assertFalse(decision.isOverBudget)
        assertFalse(decision.shouldRetry)
    }

    @Test
    fun `first over-budget week asks for one retry`() {
        val decision = decideOverBudget(spentPhp = 1_050, weekBudgetPhp = 1_000, retryAlreadyUsed = false)

        assertTrue(decision.isOverBudget)
        assertTrue(decision.shouldRetry)
        assertNull(decision.warning)
    }

    @Test
    fun `over budget after retry keeps the plan and warns`() {
        val decision = decideOverBudget(spentPhp = 1_050, weekBudgetPhp = 1_000, retryAlreadyUsed = true)

        assertTrue(decision.isOverBudget)
        assertFalse(decision.shouldRetry)
        assertNotNull(decision.warning)
        assertTrue(decision.warning!!.contains("₱50"))
    }

    @Test
    fun `warning is null for a sensible budget`() {
        val decision = decideOverBudget(spentPhp = 400, weekBudgetPhp = 1_000, retryAlreadyUsed = true)
        assertEquals(null, decision.warning)
    }
}
