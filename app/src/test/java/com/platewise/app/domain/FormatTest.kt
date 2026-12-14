package com.platewise.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatTest {

    @Test
    fun `peso amounts use thousands separators`() {
        assertEquals("₱0", formatPeso(0))
        assertEquals("₱500", formatPeso(500))
        assertEquals("₱1,250", formatPeso(1_250))
        assertEquals("₱1,000,000", formatPeso(1_000_000))
        // Large but realistic budget: no Int overflow, grouped every three digits.
        assertEquals("₱10,000,000", formatPeso(10_000_000))
        assertEquals("₱2,147,483,647", formatPeso(Int.MAX_VALUE))
    }

    @Test
    fun `budget digits are grouped for display`() {
        assertEquals("", formatDigits(""))
        assertEquals("0", formatDigits("0"))
        assertEquals("500", formatDigits("500"))
        assertEquals("1,250", formatDigits("1250"))
        assertEquals("1,000,000", formatDigits("1000000"))
        assertEquals("10,000,000", formatDigits("10000000"))
        // Separators pasted by the user are ignored instead of crashing.
        assertEquals("1,500", formatDigits("1,500"))
    }

    @Test
    fun `low budget helper starts below twenty`() {
        assertTrue(isLowBudget(0))
        assertTrue(isLowBudget(19))
        assertFalse(isLowBudget(20))
    }
}
