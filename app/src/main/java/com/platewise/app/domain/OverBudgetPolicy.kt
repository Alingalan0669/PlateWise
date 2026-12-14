package com.platewise.app.domain

/** Result of checking one generated week against its share of the budget. */
data class OverBudgetDecision(
    val isOverBudget: Boolean,
    val shouldRetry: Boolean,
    val warning: String?,
)

/**
 * A week that is over budget is retried once with a stricter reminder.
 * If the retry is still over budget, keep the plan and show a warning.
 */
fun decideOverBudget(
    spentPhp: Int,
    weekBudgetPhp: Int,
    retryAlreadyUsed: Boolean,
): OverBudgetDecision {
    if (spentPhp <= weekBudgetPhp) {
        return OverBudgetDecision(isOverBudget = false, shouldRetry = false, warning = null)
    }

    val overBy = spentPhp - weekBudgetPhp
    return if (!retryAlreadyUsed) {
        OverBudgetDecision(isOverBudget = true, shouldRetry = true, warning = null)
    } else {
        OverBudgetDecision(
            isOverBudget = true,
            shouldRetry = false,
            warning = "This week is ${formatPeso(overBy)} over budget. Swap a meal to bring it down.",
        )
    }
}
