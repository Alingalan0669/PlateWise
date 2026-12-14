package com.platewise.app.domain

/**
 * One Gemini PLAN call. 14 days are two 7-day calls and 30 days are four calls
 * of 7, 7, 8 and 8 days. The budget is split by number of days.
 */
data class PlanChunk(
    val index: Int,
    val totalChunks: Int,
    val startDay: Int,
    val dayCount: Int,
    val budgetPhp: Int,
) {
    /** Text shown on the loading screen, e.g. "Week 2 of 4". */
    val progressLabel: String get() = "Week ${index + 1} of $totalChunks"
}

fun buildPlanChunks(totalDays: Int, totalBudgetPhp: Int): List<PlanChunk> {
    if (totalDays <= 0) return emptyList()

    val chunkSizes = when (totalDays) {
        7 -> listOf(7)
        14 -> listOf(7, 7)
        30 -> listOf(7, 7, 8, 8)
        else -> {
            val sizes = mutableListOf<Int>()
            var remaining = totalDays
            while (remaining > 0) {
                val take = minOf(7, remaining)
                sizes += take
                remaining -= take
            }
            sizes
        }
    }

    val budget = totalBudgetPhp.coerceAtLeast(0)
    var allocated = 0
    var startDay = 1

    return chunkSizes.mapIndexed { index, dayCount ->
        // Last chunk receives the remainder so the parts always add up to the total.
        val chunkBudget = if (index == chunkSizes.lastIndex) {
            budget - allocated
        } else {
            (budget.toLong() * dayCount / totalDays).toInt()
        }
        allocated += chunkBudget
        PlanChunk(
            index = index,
            totalChunks = chunkSizes.size,
            startDay = startDay,
            dayCount = dayCount,
            budgetPhp = chunkBudget,
        ).also { startDay += dayCount }
    }
}
