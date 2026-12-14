package com.platewise.app.ui.plan

import com.platewise.app.data.remote.GeminiError
import com.platewise.app.domain.BudgetSummary
import com.platewise.app.domain.calculateBudgetSummary
import com.platewise.app.domain.model.DayPlan
import com.platewise.app.domain.model.Meal
import com.platewise.app.domain.model.Plan

/** The meal whose Swap sheet is open. */
data class SwapTarget(
    val day: Int,
    val mealType: String,
)

/**
 * Result-screen state. The whole plan lives in one place, so a swap updates the
 * meter, the meal card and the saved Room row together.
 */
data class PlanUiState(
    val plan: Plan? = null,
    val selectedDay: Int? = null,
    val swapTarget: SwapTarget? = null,
    val isLoading: Boolean = false,
) {
    val selectedDayPlan: DayPlan?
        get() = plan?.dayPlans?.firstOrNull { it.day == selectedDay }
            ?: plan?.dayPlans?.firstOrNull()

    val budgetSummary: BudgetSummary?
        get() = plan?.let(::calculateBudgetSummary)

    val swapMeal: Meal?
        get() {
            val target = swapTarget ?: return null
            return plan?.dayPlans
                ?.firstOrNull { it.day == target.day }
                ?.meals
                ?.firstOrNull { it.type.equals(target.mealType, ignoreCase = true) }
        }
}

enum class GenerationPhase {
    IDLE,
    GENERATING,
    WAITING_RETRY,
    SAVING,
    DONE,
    FAILED,
}

/** Everything the loading screen shows while the chunks run one by one. */
data class LoadingUiState(
    val phase: GenerationPhase = GenerationPhase.IDLE,
    val totalChunks: Int = 0,
    val completedDays: Int = 0,
    val targetDays: Int = 0,
    /** "Week 2 of 4" for the chunk that is running or waiting to retry. */
    val progressLabel: String = "",
    val failedChunkLabel: String? = null,
    val error: GeminiError? = null,
    val isStrictRetry: Boolean = false,
    /** Set once Room has the finished plan; navigation watches this. */
    val planReadyId: Long? = null,
) {
    val isWorking: Boolean
        get() = phase == GenerationPhase.GENERATING || phase == GenerationPhase.SAVING

    val canCancel: Boolean
        get() = phase == GenerationPhase.GENERATING ||
            phase == GenerationPhase.WAITING_RETRY ||
            phase == GenerationPhase.SAVING
}
