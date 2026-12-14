package com.platewise.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanChunkerTest {

    @Test
    fun `seven days makes one chunk`() {
        val chunks = buildPlanChunks(totalDays = 7, totalBudgetPhp = 1_500)

        assertEquals(1, chunks.size)
        assertEquals(1, chunks[0].startDay)
        assertEquals(7, chunks[0].dayCount)
        assertEquals(1_500, chunks[0].budgetPhp)
        assertEquals("Week 1 of 1", chunks[0].progressLabel)
    }

    @Test
    fun `fourteen days makes two seven day chunks`() {
        val chunks = buildPlanChunks(totalDays = 14, totalBudgetPhp = 1_500)

        assertEquals(listOf(7, 7), chunks.map { it.dayCount })
        assertEquals(listOf(1, 8), chunks.map { it.startDay })
        assertEquals(listOf(750, 750), chunks.map { it.budgetPhp })
    }

    @Test
    fun `thirty days is seven seven eight eight with proportional budget`() {
        val chunks = buildPlanChunks(totalDays = 30, totalBudgetPhp = 1_000)

        assertEquals(listOf(7, 7, 8, 8), chunks.map { it.dayCount })
        assertEquals(listOf(1, 8, 15, 23), chunks.map { it.startDay })
        assertEquals(listOf(233, 233, 266, 268), chunks.map { it.budgetPhp })
        assertEquals(1_000, chunks.sumOf { it.budgetPhp })
        assertEquals("Week 4 of 4", chunks.last().progressLabel)
    }

    @Test
    fun `budget parts always add up to the total`() {
        val chunks = buildPlanChunks(totalDays = 30, totalBudgetPhp = 9_999)
        assertEquals(9_999, chunks.sumOf { it.budgetPhp })
    }

    @Test
    fun `fifty thousand peso month keeps the rounding remainder in the last chunk`() {
        val chunks = buildPlanChunks(totalDays = 30, totalBudgetPhp = 50_000)

        assertEquals(listOf(11_666, 11_666, 13_333, 13_335), chunks.map { it.budgetPhp })
        assertEquals(50_000, chunks.sumOf { it.budgetPhp })
    }

    @Test
    fun `no days means no chunks`() {
        assertTrue(buildPlanChunks(totalDays = 0, totalBudgetPhp = 1_000).isEmpty())
    }
}
