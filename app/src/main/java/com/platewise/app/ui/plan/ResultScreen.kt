package com.platewise.app.ui.plan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.platewise.app.domain.BudgetSummary
import com.platewise.app.domain.calculateBudgetSummary
import com.platewise.app.domain.formatPeso
import com.platewise.app.domain.model.DayPlan
import com.platewise.app.domain.model.DishOption
import com.platewise.app.domain.model.Meal
import com.platewise.app.domain.model.Plan
import com.platewise.app.domain.model.selectedOption
import com.platewise.app.domain.selectedTotal
import com.platewise.app.ui.components.BackupModelNote
import com.platewise.app.ui.components.ChoiceChip
import com.platewise.app.ui.components.DemoBadge
import com.platewise.app.ui.components.MealCard
import com.platewise.app.ui.components.PrimaryButton
import com.platewise.app.ui.demo.rememberDemoPlan
import com.platewise.app.ui.planner.PlateWiseViewModel
import com.platewise.app.ui.theme.CardShape
import com.platewise.app.ui.theme.PlateBorder
import com.platewise.app.ui.theme.PlateGreen
import com.platewise.app.ui.theme.PlateGreenTint
import com.platewise.app.ui.theme.PlateInkMuted
import com.platewise.app.ui.theme.PlateOrange
import com.platewise.app.ui.theme.PlateOrangeTint
import com.platewise.app.ui.theme.PlateRed
import com.platewise.app.ui.theme.PlateRedTint
import com.platewise.app.ui.theme.PlateWiseTheme
import com.platewise.app.ui.theme.SheetShape
import kotlinx.coroutines.launch
import java.util.Locale

/** Space left for the floating Plan | Grocery | Saved bar plus nav bar insets. */
private val BottomBarContentPadding = 128.dp

/** Breakfast, lunch, dinner always appear in this order, whatever Gemini sends. */
private val MealOrder = listOf("breakfast", "lunch", "dinner")

// Test handles. Keeping them next to the UI avoids duplicating string literals in tests.
internal const val BudgetAmountTag = "result-budget-amount"
internal const val BackupNoteTag = "result-backup-note"
internal const val DemoBadgeTag = "result-demo-badge"

internal fun dayChipTag(day: Int): String = "result-day-chip-$day"

internal fun mealCardTag(day: Int, mealType: String): String =
    "result-meal-$day-${mealType.lowercase(Locale.US)}"

/**
 * Result screen. It renders the current plan from the ViewModel, so a swap
 * immediately changes the budget meter and the meal card.
 *
 * Totals are derived from [Plan.dayPlans] with domain code on every composition,
 * never stored separately. A [Plan] with id 0 is the demo plan; it is always
 * shown with a DEMO badge and never gets swap actions because it is not in Room.
 */
@Composable
fun ResultScreen(
    plan: Plan?,
    selectedDay: Int?,
    isLoading: Boolean,
    isDemo: Boolean,
    onSelectDay: (Int) -> Unit,
    onOpenSwap: (day: Int, mealType: String) -> Unit,
    onOpenRecipe: (day: Int, mealType: String) -> Unit,
    onOpenDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dayPlan = plan?.dayPlans?.firstOrNull { it.day == selectedDay }
        ?: plan?.dayPlans?.firstOrNull()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = BottomBarContentPadding),
    ) {
        ResultHeader(plan = plan, isDemo = isDemo, isLoading = isLoading)
        Spacer(Modifier.height(20.dp))

        when {
            isLoading -> LoadingPlanCard()
            plan == null -> MissingPlanCard(onOpenDemo = onOpenDemo)
            else -> PlanContent(
                plan = plan,
                dayPlan = dayPlan,
                isDemo = isDemo,
                onSelectDay = onSelectDay,
                onOpenSwap = onOpenSwap,
                onOpenRecipe = onOpenRecipe,
            )
        }
    }
}

@Composable
private fun PlanContent(
    plan: Plan,
    dayPlan: DayPlan?,
    isDemo: Boolean,
    onSelectDay: (Int) -> Unit,
    onOpenSwap: (day: Int, mealType: String) -> Unit,
    onOpenRecipe: (day: Int, mealType: String) -> Unit,
) {
    // Domain owns the math: over-budget, remaining and the capped meter value.
    val summary = calculateBudgetSummary(plan)

    if (plan.usedFallback) {
        BackupModelNote(
            usedFallback = true,
            modifier = Modifier.testTag(BackupNoteTag),
        )
        Spacer(Modifier.height(12.dp))
    }

    PlanStatusBanner(warning = plan.warning, summary = summary)
    BudgetMeter(summary = summary)
    Spacer(Modifier.height(22.dp))

    DayChips(
        dayPlans = plan.dayPlans,
        selectedDay = dayPlan?.day,
        onSelectDay = onSelectDay,
    )
    Spacer(Modifier.height(18.dp))

    val day = dayPlan?.day ?: 1
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = "Day $day",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        if (dayPlan != null) {
            Text(
                text = "${formatPeso(selectedTotal(listOf(dayPlan)))} for this day",
                style = MaterialTheme.typography.bodySmall,
                color = PlateInkMuted,
            )
        }
    }
    Spacer(Modifier.height(12.dp))

    OrderedMeals(dayPlan).forEach { meal ->
        val option = meal.selectedOption()
        if (option != null) {
            MealCard(
                mealType = meal.type,
                dish = option.dish,
                costPhp = option.estCostPhp,
                modifier = Modifier.testTag(mealCardTag(day, meal.type)),
                onSwap = if (isDemo) {
                    null
                } else {
                    { onOpenSwap(day, meal.type) }
                },
                onClick = { onOpenRecipe(day, meal.type) },
            )
            Spacer(Modifier.height(10.dp))
        }
    }

    if (isDemo) {
        Spacer(Modifier.height(6.dp))
        Text(
            text = "This is a sample plan from the demo file, not a saved plan. " +
                "Generate your own from the planner.",
            style = MaterialTheme.typography.bodySmall,
            color = PlateInkMuted,
        )
    }
}

/**
 * Navigation-aware wrapper used by the NavHost. A real plan id is loaded from
 * Room; id 0 loads the clearly-labelled demo asset instead.
 */
@Composable
fun ResultRoute(
    planId: Long,
    viewModel: PlateWiseViewModel,
    onOpenRecipe: (day: Int, mealType: String) -> Unit,
    onOpenDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (planId == 0L) {
        val demo = rememberDemoPlan()
        var demoDay by remember(demo) {
            mutableStateOf(demo?.dayPlans?.firstOrNull()?.day)
        }
        ResultScreen(
            plan = demo,
            selectedDay = demoDay,
            isLoading = false,
            isDemo = true,
            onSelectDay = { day -> demoDay = day },
            onOpenSwap = { _, _ -> },
            onOpenRecipe = onOpenRecipe,
            onOpenDemo = onOpenDemo,
            modifier = modifier,
        )
        return
    }

    LaunchedEffect(planId) {
        viewModel.openPlan(planId)
    }

    val state by viewModel.plan.collectAsStateWithLifecycle()
    val swapTarget = state.swapTarget
    val swapMeal = state.swapMeal

    ResultScreen(
        plan = state.plan,
        selectedDay = state.selectedDay,
        isLoading = state.isLoading,
        isDemo = false,
        onSelectDay = viewModel::selectDay,
        onOpenSwap = viewModel::openSwap,
        onOpenRecipe = onOpenRecipe,
        onOpenDemo = onOpenDemo,
        modifier = modifier,
    )

    if (swapTarget != null && swapMeal != null) {
        SwapMealSheet(
            meal = swapMeal,
            day = swapTarget.day,
            onDismiss = viewModel::dismissSwap,
            onSelect = viewModel::selectSwapOption,
        )
    }
}

@Composable
private fun ResultHeader(
    plan: Plan?,
    isDemo: Boolean,
    isLoading: Boolean,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isDemo) "Sample plan" else "Your plan",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = when {
                    isDemo && plan != null ->
                        "Demo data · ${plan.days} days · ${formatPeso(plan.budgetPhp)} budget"
                    plan != null -> "${plan.days} days for ${plan.people} " +
                        "${if (plan.people == 1) "person" else "people"} · " +
                        "${formatPeso(plan.budgetPhp)} budget"
                    isLoading -> "Opening your saved plan"
                    else -> "Plan not found"
                },
                style = MaterialTheme.typography.bodySmall,
                color = PlateInkMuted,
            )
        }
        if (isDemo) {
            Spacer(Modifier.width(12.dp))
            DemoBadge(modifier = Modifier.testTag(DemoBadgeTag))
        }
    }
}

/** Meter colour, kept as one pure function so the over-budget rule is testable. */
internal fun budgetMeterColor(summary: BudgetSummary): Color =
    if (summary.isOverBudget) PlateRed else PlateGreen

@Composable
private fun BudgetMeter(summary: BudgetSummary) {
    val meterColor = budgetMeterColor(summary)

    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Budget",
                    style = MaterialTheme.typography.labelMedium,
                    color = PlateInkMuted,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (summary.isOverBudget) {
                        "Over by ${formatPeso(-summary.remainingPhp)}"
                    } else {
                        "${formatPeso(summary.remainingPhp)} left"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (summary.isOverBudget) PlateRed else PlateGreen,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${formatPeso(summary.spentPhp)} of " +
                    "${formatPeso(summary.budgetPhp)} used",
                style = MaterialTheme.typography.titleLarge,
                color = meterColor,
                modifier = Modifier.testTag(BudgetAmountTag),
            )
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { summary.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp),
                color = meterColor,
                trackColor = if (summary.isOverBudget) PlateRedTint else PlateGreenTint,
                strokeCap = StrokeCap.Round,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (summary.perPersonPerDayPhp == summary.perDayPhp) {
                    "${formatPeso(summary.perDayPhp)} per day"
                } else {
                    "${formatPeso(summary.perDayPhp)} per day · " +
                        "${formatPeso(summary.perPersonPerDayPhp)} per person"
                },
                style = MaterialTheme.typography.bodySmall,
                color = PlateInkMuted,
            )
        }
    }
}

/**
 * One banner for both cases: red when the plan total is over budget, orange for
 * a Gemini warning. Duplicate "over budget" warning lines are dropped so the
 * same sentence is never shown twice.
 */
@Composable
private fun PlanStatusBanner(
    warning: String?,
    summary: BudgetSummary,
) {
    val messages = buildList {
        if (summary.isOverBudget) {
            add(
                "This plan is ${formatPeso(-summary.remainingPhp)} over budget. " +
                    "Swap a meal to bring it down.",
            )
        }
        warning
            ?.lineSequence()
            ?.map(String::trim)
            ?.filter { it.isNotEmpty() }
            ?.filterNot { line ->
                summary.isOverBudget && line.contains("over budget", ignoreCase = true)
            }
            ?.forEach(::add)
    }
    if (messages.isEmpty()) return

    val accent = if (summary.isOverBudget) PlateRed else PlateOrange
    val tint = if (summary.isOverBudget) PlateRedTint else PlateOrangeTint
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tint,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                messages.forEach { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun DayChips(
    dayPlans: List<DayPlan>,
    selectedDay: Int?,
    onSelectDay: (Int) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(dayPlans, key = { it.day }) { dayPlan ->
            ChoiceChip(
                text = "Day ${dayPlan.day}",
                selected = dayPlan.day == selectedDay,
                onClick = { onSelectDay(dayPlan.day) },
                modifier = Modifier.testTag(dayChipTag(dayPlan.day)),
                showCheck = false,
            )
        }
    }
}

@Composable
private fun LoadingPlanCard() {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(color = PlateGreen)
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Loading your plan...",
                style = MaterialTheme.typography.bodyMedium,
                color = PlateInkMuted,
            )
        }
    }
}

@Composable
private fun MissingPlanCard(onOpenDemo: () -> Unit) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "This plan could not be opened",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "It may have been deleted. Generate a new plan from the planner.",
                style = MaterialTheme.typography.bodySmall,
                color = PlateInkMuted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            PrimaryButton(text = "Demo: view a sample plan", onClick = onOpenDemo)
        }
    }
}

/** Bottom sheet with the three Gemini options for the chosen meal. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwapMealSheet(
    meal: Meal,
    day: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    // Current Material 3 API; rememberModalBottomSheetState is deprecated.
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    val scope = rememberCoroutineScope()

    fun choose(index: Int) {
        // Let the sheet slide away before the plan swap removes it.
        scope.launch { sheetState.hide() }.invokeOnCompletion { onSelect(index) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = SheetShape,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        SwapSheetContent(
            meal = meal,
            day = day,
            onSelect = ::choose,
            onKeep = onDismiss,
        )
    }
}

@Composable
private fun SwapSheetContent(
    meal: Meal,
    day: Int,
    onSelect: (Int) -> Unit,
    onKeep: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 16.dp),
    ) {
        Text(
            text = "Swap this meal",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Pick another ${meal.type.lowercase(Locale.US)} for Day $day. " +
                "The budget updates right away.",
            style = MaterialTheme.typography.bodySmall,
            color = PlateInkMuted,
        )
        Spacer(Modifier.height(16.dp))

        val options = meal.options.take(3)
        options.forEachIndexed { index, option ->
            SwapOptionRow(
                option = option,
                selected = index == meal.selectedIndex,
                onClick = { onSelect(index) },
            )
            if (index != options.lastIndex) Spacer(Modifier.height(10.dp))
        }

        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = onKeep,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(
                text = "Keep current meal",
                style = MaterialTheme.typography.labelLarge,
                color = PlateInkMuted,
            )
        }
    }
}

@Composable
private fun SwapOptionRow(
    option: DishOption,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CardShape,
        color = if (selected) PlateGreenTint else MaterialTheme.colorScheme.background,
        border = BorderStroke(
            1.dp,
            if (selected) PlateGreen.copy(alpha = 0.5f) else PlateBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = option.dish,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (option.ingredients.isEmpty()) {
                        "Budget-friendly option"
                    } else {
                        "${option.ingredients.size} ingredients"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = PlateInkMuted,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = formatPeso(option.estCostPhp),
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) PlateGreen else MaterialTheme.colorScheme.onSurface,
            )
            if (selected) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = PlateGreen,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private fun OrderedMeals(dayPlan: DayPlan?): List<Meal> {
    val meals = dayPlan?.meals.orEmpty()
    return meals.sortedBy { meal ->
        val index = MealOrder.indexOf(meal.type.lowercase(Locale.US))
        if (index == -1) MealOrder.size else index
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8EF, heightDp = 1000)
@Composable
private fun ResultScreenPreview() {
    val plan = Plan(
        id = 7L,
        title = "7-day meal plan",
        budgetPhp = 500,
        days = 7,
        people = 1,
        dayPlans = listOf(
            DayPlan(
                day = 1,
                meals = listOf(
                    Meal(
                        type = "breakfast",
                        options = listOf(
                            DishOption("Tapsilog", 65),
                            DishOption("Tocilog", 70),
                            DishOption("Longsilog", 65),
                        ),
                    ),
                    Meal(
                        type = "lunch",
                        options = listOf(
                            DishOption("Chicken Adobo", 85),
                            DishOption("Pork Sinigang", 90),
                            DishOption("Monggo", 55),
                        ),
                    ),
                    Meal(
                        type = "dinner",
                        options = listOf(
                            DishOption("Monggo with Rice", 55),
                            DishOption("Sardinas with Rice", 45),
                            DishOption("Kangkong with Tofu", 50),
                        ),
                    ),
                ),
            ),
        ),
    )
    PlateWiseTheme {
        ResultScreen(
            plan = plan,
            selectedDay = 1,
            isLoading = false,
            isDemo = false,
            onSelectDay = {},
            onOpenSwap = { _, _ -> },
            onOpenRecipe = { _, _ -> },
            onOpenDemo = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8EF, heightDp = 700)
@Composable
private fun SwapSheetContentPreview() {
    PlateWiseTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            SwapSheetContent(
                meal = Meal(
                    type = "lunch",
                    options = listOf(
                        DishOption("Chicken Adobo", 85),
                        DishOption("Pork Sinigang", 90),
                        DishOption("Monggo", 55),
                    ),
                    selectedIndex = 0,
                ),
                day = 2,
                onSelect = {},
                onKeep = {},
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8EF, heightDp = 700)
@Composable
private fun MissingPlanCardPreview() {
    PlateWiseTheme {
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(20.dp),
        ) {
            MissingPlanCard(onOpenDemo = {})
        }
    }
}
