package com.platewise.app.domain

import com.platewise.app.domain.model.DayPlan
import com.platewise.app.domain.model.Plan
import com.platewise.app.domain.model.selectedOption

/**
 * Everything the budget meter and helper texts need.
 * [progress] is capped at 1f so the meter never draws outside its track.
 */
data class BudgetSummary(
    val budgetPhp: Int,
    val spentPhp: Int,
    val remainingPhp: Int,
    val progress: Float,
    val perDayPhp: Int,
    val perPersonPerDayPhp: Int,
    val isOverBudget: Boolean,
)

/** Sum of the selected option cost for every meal in the plan. */
fun selectedTotal(dayPlans: List<DayPlan>): Int =
    dayPlans.sumOf { day ->
        day.meals.sumOf { meal -> meal.selectedOption()?.estCostPhp ?: 0 }
    }

/** Budget for one day, before splitting between people. */
fun perDayBudget(budgetPhp: Int, days: Int): Int =
    if (days <= 0) 0 else budgetPhp / days

/** Budget for one person for one day. This is what the orange note checks. */
fun perPersonPerDayBudget(budgetPhp: Int, days: Int, people: Int): Int =
    if (days <= 0 || people <= 0) 0 else budgetPhp / days / people

/** The orange note appears when one person gets less than ₱20 per day. */
fun isLowBudget(perPersonPerDayPhp: Int): Boolean = perPersonPerDayPhp < 20

fun calculateBudgetSummary(plan: Plan): BudgetSummary =
    calculateBudgetSummary(plan.budgetPhp, plan.days, plan.people, plan.dayPlans)

fun calculateBudgetSummary(
    budgetPhp: Int,
    days: Int,
    people: Int,
    dayPlans: List<DayPlan>,
): BudgetSummary {
    val spent = selectedTotal(dayPlans)
    val progress = if (budgetPhp <= 0) 0f else (spent.toFloat() / budgetPhp).coerceIn(0f, 1f)
    return BudgetSummary(
        budgetPhp = budgetPhp,
        spentPhp = spent,
        remainingPhp = budgetPhp - spent,
        progress = progress,
        perDayPhp = perDayBudget(budgetPhp, days),
        perPersonPerDayPhp = perPersonPerDayBudget(budgetPhp, days, people),
        isOverBudget = spent > budgetPhp,
    )
}
