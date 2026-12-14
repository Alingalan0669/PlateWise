package com.platewise.app.ui.planner

import com.platewise.app.domain.formatPeso
import com.platewise.app.domain.isLowBudget
import com.platewise.app.domain.perPersonPerDayBudget

/** Days offered by the planner. Values outside this list are ignored. */
val DAY_OPTIONS = listOf(7, 14, 30)

/** Quick budget chips. Typing any other amount deselects them automatically. */
val BUDGET_PRESETS = listOf(500, 1_000, 2_000)

const val BUDGET_STEP_PHP = 100
const val MIN_PEOPLE = 1
const val MAX_PEOPLE = 10

/**
 * Everything the planner screen needs. It lives in the ViewModel, so rotation
 * keeps the typed budget, day choice, people count and avoid text.
 */
data class PlannerUiState(
    /** Digits only; thousands separators are added only for display. */
    val budgetDigits: String = "",
    val days: Int = 7,
    val people: Int = 1,
    val avoidFoods: String = "",
    /** False until DataStore has been read once. */
    val settingsLoaded: Boolean = false,
) {
    val budgetPhp: Int get() = budgetDigits.toIntOrNull() ?: 0

    val selectedPresetPhp: Int?
        get() = BUDGET_PRESETS.firstOrNull { it.toString() == budgetDigits }

    /** Same math as the orange low-budget note: budget / days / people. */
    val perPersonPerDayPhp: Int
        get() = perPersonPerDayBudget(budgetPhp, days, people)

    val helperText: String?
        get() = if (budgetPhp <= 0) {
            null
        } else {
            "≈ ${formatPeso(perPersonPerDayPhp)} per day for $days days"
        }

    val showLowBudgetNote: Boolean
        get() = budgetPhp > 0 && isLowBudget(perPersonPerDayPhp)

    /** Generate is disabled only when the budget is empty or zero. */
    val canGenerate: Boolean get() = budgetPhp > 0

    val canDecreasePeople: Boolean get() = people > MIN_PEOPLE
    val canIncreasePeople: Boolean get() = people < MAX_PEOPLE
}
