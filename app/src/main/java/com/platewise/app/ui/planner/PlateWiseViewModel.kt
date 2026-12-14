package com.platewise.app.ui.planner

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.platewise.app.data.FavoriteRecipe
import com.platewise.app.data.PlanRepository
import com.platewise.app.data.PlanStore
import com.platewise.app.data.PlanSummary
import com.platewise.app.data.local.AppDatabase
import com.platewise.app.data.local.SettingsStore
import com.platewise.app.data.local.UserPreferences
import com.platewise.app.data.local.UserSettings
import com.platewise.app.data.remote.GeminiClient
import com.platewise.app.data.remote.GeminiError
import com.platewise.app.data.remote.GeminiErrorKind
import com.platewise.app.data.remote.GeminiResult
import com.platewise.app.data.remote.PlanGenerator
import com.platewise.app.domain.PlanChunk
import com.platewise.app.domain.buildPlanChunks
import com.platewise.app.domain.decideOverBudget
import com.platewise.app.domain.formatPeso
import com.platewise.app.domain.model.DayPlan
import com.platewise.app.domain.model.DishOption
import com.platewise.app.domain.model.GeneratedPlan
import com.platewise.app.domain.model.Ingredient
import com.platewise.app.domain.model.Meal
import com.platewise.app.domain.model.Plan
import com.platewise.app.domain.model.RecipeSteps
import com.platewise.app.domain.model.selectedOption
import com.platewise.app.domain.model.swapOption
import com.platewise.app.domain.selectedTotal
import com.platewise.app.ui.grocery.GroceryUiState
import com.platewise.app.ui.plan.GenerationPhase
import com.platewise.app.ui.plan.LoadingUiState
import com.platewise.app.ui.plan.PlanUiState
import com.platewise.app.ui.plan.SwapTarget
import com.platewise.app.ui.recipe.RecipeUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * App-wide ViewModel. It owns planner inputs, the generation run, the current
 * plan and the swap sheet, so rotation keeps all of them.
 */
class PlateWiseViewModel(
    private val settingsStore: SettingsStore,
    private val planGenerator: PlanGenerator,
    private val planStore: PlanStore,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _planner = MutableStateFlow(PlannerUiState())
    val planner: StateFlow<PlannerUiState> = _planner.asStateFlow()

    private val _loading = MutableStateFlow(LoadingUiState())
    val loading: StateFlow<LoadingUiState> = _loading.asStateFlow()

    private val _plan = MutableStateFlow(PlanUiState())
    val plan: StateFlow<PlanUiState> = _plan.asStateFlow()

    private val _recipe = MutableStateFlow(RecipeUiState())
    val recipe: StateFlow<RecipeUiState> = _recipe.asStateFlow()

    private val _savedPlans = MutableStateFlow<List<PlanSummary>>(emptyList())
    val savedPlans: StateFlow<List<PlanSummary>> = _savedPlans.asStateFlow()

    private val _favorites = MutableStateFlow<List<FavoriteRecipe>>(emptyList())
    val favorites: StateFlow<List<FavoriteRecipe>> = _favorites.asStateFlow()

    private val _checkedGroceryKeys = MutableStateFlow<Set<String>>(emptySet())
    val checkedGroceryKeys: StateFlow<Set<String>> = _checkedGroceryKeys.asStateFlow()

    /** Grocery list rebuilt from the current plan; checks survive a swap by key. */
    val grocery: StateFlow<GroceryUiState> =
        combine(_plan, _checkedGroceryKeys) { planState, checked ->
            GroceryUiState(plan = planState.plan, checkedKeys = checked)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = GroceryUiState(),
        )

    /**
     * The plan the Plan tab opens: the current plan, else the newest saved plan
     * (so a cold start never defaults to the demo while real plans exist), else
     * null, which the navigation layer maps to the labelled demo.
     */
    val activePlanId: StateFlow<Long?> =
        combine(_plan, _savedPlans) { planState, saved ->
            planState.plan?.id ?: saved.firstOrNull()?.id
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null,
        )

    /** True as soon as the user changes anything, so a slow disk read cannot
     *  overwrite fresh input. */
    private var editedByUser = false
    private var saveJob: Job? = null

    private var generationJob: Job? = null
    private var retryGate: CompletableDeferred<Boolean>? = null
    private var generationCancelled = false
    private var recipeJob: Job? = null
    private val swapSaveMutex = Mutex()

    init {
        viewModelScope.launch {
            settingsStore.settings.collect { saved ->
                if (_planner.value.settingsLoaded) return@collect
                if (editedByUser) {
                    _planner.update { it.copy(settingsLoaded = true) }
                    // Keep the typed value: write it once the first read is done.
                    scheduleSave()
                    return@collect
                }
                _planner.value = PlannerUiState(
                    budgetDigits = if (saved.lastBudgetPhp > 0) {
                        saved.lastBudgetPhp.toString()
                    } else {
                        ""
                    },
                    days = saved.days.takeIf { it in DAY_OPTIONS } ?: DAY_OPTIONS.first(),
                    people = saved.people.coerceIn(MIN_PEOPLE, MAX_PEOPLE),
                    avoidFoods = saved.avoidFoods,
                    settingsLoaded = true,
                )
            }
        }
        viewModelScope.launch {
            var coldStartHandled = false
            planStore.observePlanSummaries().collect { summaries ->
                _savedPlans.value = summaries
                if (!coldStartHandled) {
                    coldStartHandled = true
                    // Cold start: make the newest saved plan current immediately,
                    // so Plan and Grocery show real data without opening Saved.
                    // With no saved plans the demo stays the fallback.
                    val latestId = summaries.firstOrNull()?.id
                    if (latestId != null &&
                        _plan.value.plan == null &&
                        generationJob?.isActive != true
                    ) {
                        openPlan(latestId)
                    }
                }
            }
        }
        viewModelScope.launch {
            planStore.observeFavorites().collect { _favorites.value = it }
        }
    }

    // ---------------------------------------------------------------- planner

    fun onBudgetChanged(raw: String) {
        updateBudget(normalizeBudget(raw))
    }

    fun clearBudget() {
        updateBudget("")
    }

    fun selectPreset(amountPhp: Int) {
        if (amountPhp in BUDGET_PRESETS) updateBudget(amountPhp.toString())
    }

    fun adjustBudget(deltaPhp: Int) {
        val next = (_planner.value.budgetPhp.toLong() + deltaPhp)
            .coerceIn(0L, Int.MAX_VALUE.toLong())
            .toInt()
        updateBudget(next.toString())
    }

    fun selectDays(days: Int) {
        if (days !in DAY_OPTIONS) return
        editedByUser = true
        _planner.update { it.copy(days = days) }
        scheduleSave()
    }

    fun adjustPeople(delta: Int) {
        val next = (_planner.value.people + delta).coerceIn(MIN_PEOPLE, MAX_PEOPLE)
        editedByUser = true
        _planner.update { it.copy(people = next) }
        scheduleSave()
    }

    fun onAvoidChanged(text: String) {
        editedByUser = true
        _planner.update { it.copy(avoidFoods = text) }
        scheduleSave()
    }

    /** Called just before navigating to the loading screen; writes immediately. */
    fun persistForGeneration() {
        saveJob?.cancel()
        viewModelScope.launch { saveNow() }
    }

    private fun updateBudget(digits: String) {
        // There is no product-level maximum, but the app stores pesos in an Int.
        // Ignore digits that would overflow instead of showing a valid number
        // that the rest of the app silently treats as zero.
        if (digits.isNotEmpty() && (digits.toLongOrNull() ?: return) > Int.MAX_VALUE) return
        editedByUser = true
        _planner.update { it.copy(budgetDigits = digits) }
        scheduleSave()
    }

    /** Keeps digits only and drops leading zeros, e.g. "₱00,1,250" -> "1250". */
    private fun normalizeBudget(raw: String): String {
        val digitsOnly = raw.filter(Char::isDigit)
        val trimmed = digitsOnly.trimStart('0')
        return when {
            trimmed.isNotEmpty() -> trimmed
            digitsOnly.isNotEmpty() -> "0"
            else -> ""
        }
    }

    private fun scheduleSave() {
        // Wait until the first read finishes so defaults never overwrite storage.
        if (!_planner.value.settingsLoaded) return
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(SAVE_DEBOUNCE_MS)
            saveNow()
        }
    }

    private suspend fun saveNow() {
        val state = _planner.value
        if (!state.settingsLoaded) return
        settingsStore.save(
            UserSettings(
                lastBudgetPhp = state.budgetPhp,
                days = state.days,
                people = state.people,
                avoidFoods = state.avoidFoods,
            ),
        )
    }

    // ------------------------------------------------------------- generation

    /**
     * Runs the 1/2/4 PLAN chunks one after another, retries a failed chunk only,
     * retries an over-budget week once with the stricter reminder, then saves the
     * finished plan to Room.
     */
    fun generatePlan() {
        if (generationJob?.isActive == true) return

        val snapshot = _planner.value
        if (!snapshot.canGenerate) return

        val chunks = buildPlanChunks(snapshot.days, snapshot.budgetPhp)
        if (chunks.isEmpty()) return

        generationCancelled = false
        _plan.value = PlanUiState()
        _checkedGroceryKeys.value = emptySet()
        _loading.value = LoadingUiState(
            phase = GenerationPhase.GENERATING,
            totalChunks = chunks.size,
            targetDays = snapshot.days,
            progressLabel = chunks.first().progressLabel,
        )

        generationJob = viewModelScope.launch {
            val accumulated = mutableListOf<DayPlan>()
            val warnings = linkedSetOf<String>()
            var usedFallback = false
            var index = 0

            try {
                while (index < chunks.size) {
                    currentCoroutineContext().ensureActive()
                    val chunk = chunks[index]
                    _loading.update {
                        it.copy(
                            phase = GenerationPhase.GENERATING,
                            progressLabel = chunk.progressLabel,
                            completedDays = accumulated.size,
                            failedChunkLabel = null,
                            error = null,
                            isStrictRetry = false,
                        )
                    }

                    val first = planGenerator.generatePlan(
                        weekBudgetPhp = chunk.budgetPhp,
                        startDay = chunk.startDay,
                        daysInChunk = chunk.dayCount,
                        people = snapshot.people,
                        avoid = snapshot.avoidFoods,
                    )

                    if (first is GeminiResult.Failure) {
                        // A missing key cannot be fixed by retrying, so show the
                        // final error with a way back instead of a Retry loop.
                        if (first.error.kind == GeminiErrorKind.MISSING_KEY) {
                            _loading.value = LoadingUiState(
                                phase = GenerationPhase.FAILED,
                                error = first.error,
                            )
                            return@launch
                        }
                        if (!awaitChunkRetry(chunk, first.error, accumulated.size)) {
                            _loading.value = LoadingUiState()
                            return@launch
                        }
                        continue
                    }

                    val firstSuccess = first as GeminiResult.Success<GeneratedPlan>
                    usedFallback = usedFallback || firstSuccess.usedFallback
                    firstSuccess.value.warning?.let(warnings::add)

                    var chosen = renumber(firstSuccess.value, chunk.startDay)
                    val firstProblem = validateChunk(chosen, chunk)
                    if (firstProblem != null) {
                        if (!awaitChunkRetry(chunk, firstProblem, accumulated.size)) {
                            _loading.value = LoadingUiState()
                            return@launch
                        }
                        continue
                    }

                    val overBudget = decideOverBudget(
                        spentPhp = selectedTotal(chosen.dayPlans),
                        weekBudgetPhp = chunk.budgetPhp,
                        retryAlreadyUsed = false,
                    )

                    if (overBudget.shouldRetry) {
                        _loading.update { it.copy(isStrictRetry = true, error = null) }
                        val strict = planGenerator.generatePlan(
                            weekBudgetPhp = chunk.budgetPhp,
                            startDay = chunk.startDay,
                            daysInChunk = chunk.dayCount,
                            people = snapshot.people,
                            avoid = snapshot.avoidFoods,
                            stricterBudget = true,
                        )

                        val strictSuccess = strict as? GeminiResult.Success<GeneratedPlan>
                        if (strictSuccess != null) {
                            usedFallback = usedFallback || strictSuccess.usedFallback
                            val strictPlan = renumber(strictSuccess.value, chunk.startDay)
                            val strictProblem = validateChunk(strictPlan, chunk)
                            if (strictProblem == null) {
                                strictPlan.warning?.let(warnings::add)
                                val strictDecision = decideOverBudget(
                                    spentPhp = selectedTotal(strictPlan.dayPlans),
                                    weekBudgetPhp = chunk.budgetPhp,
                                    retryAlreadyUsed = true,
                                )
                                strictDecision.warning?.let(warnings::add)
                                chosen = strictPlan
                            } else {
                                // The stricter retry came back malformed. Keep the
                                // first week and warn instead of losing it.
                                warnings += overBudgetWarning(
                                    selectedTotal(chosen.dayPlans),
                                    chunk.budgetPhp,
                                )
                            }
                        } else {
                            // Network/error on the stricter retry: keep the first
                            // generated week, but tell the user it is over budget.
                            warnings += overBudgetWarning(
                                selectedTotal(chosen.dayPlans),
                                chunk.budgetPhp,
                            )
                        }
                    }

                    accumulated += chosen.dayPlans
                    index++
                    _loading.update {
                        it.copy(
                            completedDays = accumulated.size,
                            isStrictRetry = false,
                        )
                    }
                }

                _loading.update {
                    it.copy(
                        phase = GenerationPhase.SAVING,
                        completedDays = accumulated.size,
                        isStrictRetry = false,
                    )
                }

                val generated = Plan(
                    title = "${
                        snapshot.days
                    }-day meal plan",
                    budgetPhp = snapshot.budgetPhp,
                    days = snapshot.days,
                    people = snapshot.people,
                    createdAt = nowMillis(),
                    warning = warnings.takeIf { it.isNotEmpty() }?.joinToString("\n"),
                    usedFallback = usedFallback,
                    dayPlans = accumulated,
                )
                val saved = planStore.savePlan(generated)

                if (generationCancelled) return@launch

                _plan.value = PlanUiState(
                    plan = saved,
                    selectedDay = saved.dayPlans.firstOrNull()?.day,
                )
                _loading.update {
                    it.copy(
                        phase = GenerationPhase.DONE,
                        planReadyId = saved.id,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!generationCancelled) {
                    _loading.update {
                        it.copy(
                            phase = GenerationPhase.FAILED,
                            error = GeminiError(
                                GeminiErrorKind.UNKNOWN,
                                "The plan could not be finished or saved. Please try again.",
                            ),
                        )
                    }
                }
            }
        }
    }

    /** Retries only the chunk that failed; finished days stay in [accumulated]. */
    fun retryChunk() {
        val gate = retryGate ?: return
        if (gate.complete(true)) {
            _loading.update {
                it.copy(
                    phase = GenerationPhase.GENERATING,
                    error = null,
                    isStrictRetry = false,
                )
            }
        }
    }

    /** Cancel button and Back during loading both call this. */
    fun cancelGeneration() {
        generationCancelled = true
        retryGate?.complete(false)
        retryGate = null
        generationJob?.cancel()
        generationJob = null
        _loading.value = LoadingUiState()
    }

    /** Called by navigation after it has consumed [LoadingUiState.planReadyId]. */
    fun consumePlanReady() {
        _loading.update { it.copy(planReadyId = null) }
    }

    private suspend fun awaitChunkRetry(
        chunk: PlanChunk,
        error: GeminiError,
        completedDays: Int,
    ): Boolean {
        val gate = CompletableDeferred<Boolean>()
        retryGate = gate
        _loading.update {
            it.copy(
                phase = GenerationPhase.WAITING_RETRY,
                progressLabel = chunk.progressLabel,
                failedChunkLabel = chunk.progressLabel,
                completedDays = completedDays,
                error = error,
                isStrictRetry = false,
            )
        }
        return try {
            gate.await()
        } finally {
            if (retryGate === gate) retryGate = null
        }
    }

    /** Keeps the day numbers contiguous even if the model restarts at 1. */
    private fun renumber(plan: GeneratedPlan, startDay: Int): GeneratedPlan = plan.copy(
        dayPlans = plan.dayPlans.mapIndexed { offset, day ->
            day.copy(day = startDay + offset)
        },
    )

    /** A short or empty week gets the per-chunk Retry instead of a broken plan. */
    private fun validateChunk(plan: GeneratedPlan, chunk: PlanChunk): GeminiError? {
        if (plan.dayPlans.size == chunk.dayCount) return null
        return GeminiError(
            GeminiErrorKind.INVALID_JSON,
            "Gemini returned ${plan.dayPlans.size} of ${chunk.dayCount} days for " +
                "${chunk.progressLabel}. Please retry this week.",
        )
    }

    private fun overBudgetWarning(spentPhp: Int, weekBudgetPhp: Int): String {
        val overBy = (spentPhp - weekBudgetPhp).coerceAtLeast(0)
        return "This week is ${formatPeso(overBy)} over budget. Swap a meal to bring it down."
    }

    // ------------------------------------------------------------------ result

    /** Loads a saved plan when Result was opened from a route id. */
    fun openPlan(planId: Long) {
        if (planId <= 0L) return
        if (_plan.value.plan?.id == planId) return

        val differentPlan = _plan.value.plan?.id != planId
        viewModelScope.launch {
            _plan.update { it.copy(isLoading = true) }
            val loaded = runCatching { planStore.loadPlan(planId) }.getOrNull()
            if (differentPlan) _checkedGroceryKeys.value = emptySet()
            _plan.value = PlanUiState(
                plan = loaded,
                selectedDay = loaded?.dayPlans?.firstOrNull()?.day,
                isLoading = false,
            )
        }
    }

    fun selectDay(day: Int) {
        val exists = _plan.value.plan?.dayPlans?.any { it.day == day } == true
        if (exists) _plan.update { it.copy(selectedDay = day) }
    }

    fun openSwap(day: Int, mealType: String) {
        val exists = _plan.value.plan?.dayPlans
            ?.firstOrNull { it.day == day }
            ?.meals
            ?.any { it.type.equals(mealType, ignoreCase = true) } == true
        if (exists) {
            _plan.update { it.copy(swapTarget = SwapTarget(day, mealType)) }
        }
    }

    fun dismissSwap() {
        _plan.update { it.copy(swapTarget = null) }
    }

    /**
     * Selecting an option closes the sheet, swaps the plan, and saves the same
     * Room row. The meter reads the new selected total immediately.
     */
    fun selectSwapOption(optionIndex: Int) {
        val state = _plan.value
        val target = state.swapTarget ?: return
        val current = state.plan ?: return
        val meal = current.dayPlans
            .firstOrNull { it.day == target.day }
            ?.meals
            ?.firstOrNull { it.type.equals(target.mealType, ignoreCase = true) }
            ?: return
        if (optionIndex !in meal.options.indices) return

        val updated = current.swapOption(target.day, target.mealType, optionIndex)
        _plan.update { it.copy(plan = updated, swapTarget = null) }

        viewModelScope.launch {
            swapSaveMutex.withLock {
                runCatching { planStore.savePlan(updated) }
            }
        }
    }

    // ---------------------------------------------------------------- recipe

    /**
     * Opens the recipe for one meal. It checks the Room cache first and only
     * calls the STEPS endpoint when the dish has no cached steps yet.
     */
    fun openRecipe(planId: Long, day: Int, mealType: String) {
        if (planId <= 0L) return
        recipeJob?.cancel()
        // Reset before the coroutine starts so an older recipe never flashes.
        _recipe.value = RecipeUiState(
            planId = planId,
            day = day,
            mealType = mealType,
            isLoading = true,
        )
        recipeJob = viewModelScope.launch {
            val plan = _plan.value.plan?.takeIf { it.id == planId }
                ?: runCatching { planStore.loadPlan(planId) }.getOrNull()
            val dayPlan = plan?.dayPlans?.firstOrNull { it.day == day }
            val meal = dayPlan?.meals?.firstOrNull { it.type.equals(mealType, ignoreCase = true) }
            val option = meal?.selectedOption()

            if (option == null) {
                _recipe.value = RecipeUiState(
                    planId = planId,
                    day = day,
                    mealType = mealType,
                    isLoading = false,
                )
                return@launch
            }

            val base = RecipeUiState(
                planId = planId,
                day = day,
                mealType = meal.type,
                dish = option.dish,
                costPhp = option.estCostPhp,
                servings = plan.people,
                ingredients = option.ingredients,
                isLoading = true,
            )
            _recipe.value = base
            loadSteps(base)
        }
    }

    /** Opens a recipe saved in the Favorites section, preferring the saved steps. */
    fun openFavoriteRecipe(dish: String) {
        if (dish.isBlank()) return
        recipeJob?.cancel()
        _recipe.value = RecipeUiState(dish = dish, isLoading = true, isFavorite = true)
        recipeJob = viewModelScope.launch {
            val favorite = runCatching { planStore.favoriteRecipe(dish) }.getOrNull()
            val cached = favorite?.recipe
                ?: runCatching { planStore.cachedRecipe(dish) }.getOrNull()
            if (cached == null) {
                _recipe.value = RecipeUiState(dish = dish, isLoading = false)
                return@launch
            }

            var state = RecipeUiState(
                planId = favorite?.planId,
                dish = dish,
                steps = cached.steps,
                cookTimeMinutes = cached.cookTimeMinutes,
                isFavorite = favorite != null,
                isLoading = false,
            )

            val planId = favorite?.planId
            if (planId != null && planId > 0L) {
                val plan = _plan.value.plan?.takeIf { it.id == planId }
                    ?: runCatching { planStore.loadPlan(planId) }.getOrNull()
                if (plan != null) {
                    val match = findDish(plan, dish)
                    if (match != null) {
                        state = state.copy(
                            day = match.day,
                            mealType = match.mealType,
                            costPhp = match.option.estCostPhp,
                            servings = plan.people,
                            ingredients = match.option.ingredients,
                            planId = planId,
                        )
                    }
                }
            }
            _recipe.value = state
        }
    }

    /** Retry after a typed STEPS error. The cache is checked again first. */
    fun retrySteps() {
        val current = _recipe.value
        if (current.dish.isBlank() || current.isDemo) return
        recipeJob?.cancel()
        recipeJob = viewModelScope.launch { loadSteps(current) }
    }

    private suspend fun loadSteps(base: RecipeUiState) {
        _recipe.value = base.copy(isLoading = true, error = null)

        val cached = runCatching { planStore.cachedRecipe(base.dish) }.getOrNull()
        if (cached != null) {
            _recipe.value = base.copy(
                steps = cached.steps,
                cookTimeMinutes = cached.cookTimeMinutes,
                isLoading = false,
                error = null,
                isFavorite = favoriteOrFalse(base.dish),
            )
            return
        }

        val result = runCatching {
            planGenerator.generateSteps(
                dish = base.dish,
                servings = base.servings,
                ingredients = ingredientsSummary(base.ingredients),
            )
        }.getOrElse {
            GeminiResult.Failure(GeminiError(GeminiErrorKind.UNKNOWN))
        }

        when (result) {
            is GeminiResult.Success -> {
                val recipe = result.value
                runCatching { planStore.cacheRecipe(recipe) }
                _recipe.value = base.copy(
                    steps = recipe.steps,
                    cookTimeMinutes = recipe.cookTimeMinutes,
                    isLoading = false,
                    error = null,
                    isFavorite = favoriteOrFalse(base.dish),
                )
            }
            is GeminiResult.Failure -> {
                _recipe.value = base.copy(
                    steps = emptyList(),
                    cookTimeMinutes = 0,
                    isLoading = false,
                    error = result.error,
                )
            }
        }
    }

    /** Step ticks are local to the ViewModel and reset for the next recipe. */
    fun toggleStep(index: Int) {
        _recipe.update { state ->
            if (index !in state.steps.indices) {
                state
            } else {
                state.copy(
                    doneSteps = if (index in state.doneSteps) {
                        state.doneSteps - index
                    } else {
                        state.doneSteps + index
                    },
                )
            }
        }
    }

    /** Heart on the sticky Save Recipe button. The full recipe is stored. */
    fun toggleFavorite() {
        val state = _recipe.value
        if (state.isDemo || state.dish.isBlank() || state.steps.isEmpty()) return

        val favorite = !state.isFavorite
        _recipe.update { it.copy(isFavorite = favorite) }
        viewModelScope.launch {
            runCatching {
                planStore.setFavorite(
                    recipe = RecipeSteps(
                        dish = state.dish,
                        cookTimeMinutes = state.cookTimeMinutes,
                        steps = state.steps,
                    ),
                    planId = state.planId,
                    favorite = favorite,
                )
            }
        }
    }

    private suspend fun favoriteOrFalse(dish: String): Boolean =
        runCatching { planStore.isFavorite(dish) }.getOrDefault(false)

    private fun ingredientsSummary(ingredients: List<Ingredient>): String =
        ingredients.joinToString(separator = ", ") { ingredient ->
            listOf(ingredient.qty, ingredient.item)
                .filter { it.isNotBlank() }
                .joinToString(separator = " ")
        }

    private data class MatchedDish(
        val day: Int,
        val mealType: String,
        val option: DishOption,
    )

    private fun findDish(plan: Plan, dish: String): MatchedDish? {
        plan.dayPlans.forEach { dayPlan ->
            dayPlan.meals.forEach { meal ->
                val option = meal.options.firstOrNull { it.dish.equals(dish, ignoreCase = true) }
                if (option != null) {
                    return MatchedDish(dayPlan.day, meal.type, option)
                }
            }
        }
        return null
    }

    // ---------------------------------------------------------------- grocery

    fun toggleGroceryItem(key: String) {
        if (key.isBlank()) return
        _checkedGroceryKeys.update { checked ->
            if (key in checked) checked - key else checked + key
        }
    }

    // ------------------------------------------------------------------ saved

    /** Deletes a saved plan and clears it from the open screens if it is showing. */
    fun deletePlan(planId: Long) {
        if (planId <= 0L) return
        viewModelScope.launch {
            runCatching { planStore.deletePlan(planId) }
            if (_plan.value.plan?.id == planId) {
                _plan.value = PlanUiState()
                _checkedGroceryKeys.value = emptySet()
            }
            if (_recipe.value.planId == planId) {
                _recipe.value = RecipeUiState()
            }
        }
    }

    class Factory(
        private val settingsStore: SettingsStore,
        private val planGenerator: PlanGenerator,
        private val planStore: PlanStore,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(PlateWiseViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return PlateWiseViewModel(settingsStore, planGenerator, planStore) as T
        }

        companion object {
            fun from(context: Context): Factory {
                val app = context.applicationContext
                val database = AppDatabase.get(app)
                return Factory(
                    settingsStore = UserPreferences(app),
                    planGenerator = GeminiClient(),
                    planStore = PlanRepository(database.planDao(), database.recipeDao()),
                )
            }
        }
    }

    private companion object {
        const val SAVE_DEBOUNCE_MS = 250L
    }
}
