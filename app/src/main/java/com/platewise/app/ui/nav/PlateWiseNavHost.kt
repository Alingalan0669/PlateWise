package com.platewise.app.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.platewise.app.ui.components.BottomTabBar
import com.platewise.app.ui.components.MainTab
import com.platewise.app.ui.grocery.GroceryScreen
import com.platewise.app.ui.loading.LoadingScreen
import com.platewise.app.ui.plan.GenerationPhase
import com.platewise.app.ui.plan.ResultRoute
import com.platewise.app.ui.planner.PlannerScreen
import com.platewise.app.ui.planner.PlateWiseViewModel
import com.platewise.app.ui.recipe.DemoRecipeRoute
import com.platewise.app.ui.recipe.RecipeScreen
import com.platewise.app.ui.saved.SavedScreen
import com.platewise.app.ui.welcome.WelcomeScreen

/**
 * App shell. The bottom bar is drawn as an overlay only on Result, Grocery and
 * Saved; those screens add matching bottom padding so nothing is hidden.
 */
@Composable
fun PlateWiseApp(
    viewModel: PlateWiseViewModel,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val activePlanId by viewModel.activePlanId.collectAsStateWithLifecycle()
    // The Plan tab opens the current real plan, else the newest saved plan. The
    // labelled demo is used only when no real plan exists at all.
    val planTabId = activePlanId ?: Routes.DEMO_PLAN_ID

    val selectedTab = when (currentRoute) {
        Routes.RESULT -> MainTab.Plan
        Routes.GROCERY -> MainTab.Grocery
        Routes.SAVED -> MainTab.Saved
        else -> null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        NavHost(
            navController = navController,
            startDestination = Routes.WELCOME,
            modifier = Modifier.fillMaxSize(),
        ) {
            composable(Routes.WELCOME) {
                WelcomeScreen(
                    onGetStarted = {
                        navController.navigate(Routes.PLANNER) {
                            launchSingleTop = true
                        }
                    },
                )
            }

            composable(Routes.PLANNER) {
                val state by viewModel.planner.collectAsStateWithLifecycle()
                PlannerScreen(
                    state = state,
                    onBudgetChanged = viewModel::onBudgetChanged,
                    onClearBudget = viewModel::clearBudget,
                    onSelectPreset = viewModel::selectPreset,
                    onAdjustBudget = viewModel::adjustBudget,
                    onSelectDays = viewModel::selectDays,
                    onAdjustPeople = viewModel::adjustPeople,
                    onAvoidChanged = viewModel::onAvoidChanged,
                    onGenerate = {
                        viewModel.persistForGeneration()
                        viewModel.generatePlan()
                        navController.navigate(Routes.LOADING) {
                            launchSingleTop = true
                        }
                    },
                )
            }

            composable(Routes.LOADING) {
                val state by viewModel.loading.collectAsStateWithLifecycle()

                // After process death the route can be restored while the in-memory
                // generation job is gone. Send the user back to the planner instead
                // of showing a spinner that can never finish.
                LaunchedEffect(Unit) {
                    if (viewModel.loading.value.phase == GenerationPhase.IDLE) {
                        navController.popBackStack()
                    }
                }

                // Room has the finished plan: replace Loading with its Result.
                LaunchedEffect(state.planReadyId) {
                    val id = state.planReadyId ?: return@LaunchedEffect
                    viewModel.consumePlanReady()
                    navController.navigate(Routes.result(id)) {
                        popUpTo(Routes.LOADING) { inclusive = true }
                    }
                }

                LoadingScreen(
                    state = state,
                    onRetry = viewModel::retryChunk,
                    onCancel = {
                        viewModel.cancelGeneration()
                        navController.popBackStack()
                    },
                    onOpenDemo = {
                        navController.navigate(Routes.result(Routes.DEMO_PLAN_ID)) {
                            // Do not send the user back into a fake loading screen.
                            popUpTo(Routes.LOADING) { inclusive = true }
                        }
                    },
                )
            }

            composable(
                route = Routes.RESULT,
                arguments = listOf(navArgument(Routes.ARG_PLAN_ID) { type = NavType.LongType }),
            ) { entry ->
                val planId = entry.arguments?.getLong(Routes.ARG_PLAN_ID) ?: Routes.DEMO_PLAN_ID
                ResultRoute(
                    planId = planId,
                    viewModel = viewModel,
                    onOpenRecipe = { day, mealType ->
                        navController.navigate(Routes.recipe(planId, day, mealType))
                    },
                    onOpenDemo = {
                        navController.navigate(Routes.result(Routes.DEMO_PLAN_ID)) {
                            // Keep the demo as the only screen above the planner.
                            popUpTo(Routes.PLANNER)
                            launchSingleTop = true
                        }
                    },
                )
            }

            composable(
                route = Routes.RECIPE,
                arguments = listOf(
                    navArgument(Routes.ARG_PLAN_ID) { type = NavType.LongType },
                    navArgument(Routes.ARG_DAY) { type = NavType.IntType },
                    navArgument(Routes.ARG_MEAL) { type = NavType.StringType },
                ),
            ) { entry ->
                val planId = entry.arguments?.getLong(Routes.ARG_PLAN_ID) ?: Routes.DEMO_PLAN_ID
                val day = entry.arguments?.getInt(Routes.ARG_DAY) ?: 1
                val meal = entry.arguments?.getString(Routes.ARG_MEAL) ?: "meal"

                if (planId == Routes.DEMO_PLAN_ID) {
                    DemoRecipeRoute(
                        day = day,
                        mealType = meal,
                        onBack = { navController.popBackStack() },
                    )
                } else {
                    LaunchedEffect(planId, day, meal) {
                        viewModel.openRecipe(planId, day, meal)
                    }
                    val state by viewModel.recipe.collectAsStateWithLifecycle()
                    RecipeScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onRetry = viewModel::retrySteps,
                        onToggleStep = viewModel::toggleStep,
                        onToggleFavorite = viewModel::toggleFavorite,
                    )
                }
            }

            composable(
                route = Routes.FAVORITE_RECIPE,
                arguments = listOf(navArgument(Routes.ARG_DISH) { type = NavType.StringType }),
            ) { entry ->
                val dish = entry.arguments?.getString(Routes.ARG_DISH).orEmpty()
                LaunchedEffect(dish) { viewModel.openFavoriteRecipe(dish) }
                val state by viewModel.recipe.collectAsStateWithLifecycle()
                RecipeScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onRetry = viewModel::retrySteps,
                    onToggleStep = viewModel::toggleStep,
                    onToggleFavorite = viewModel::toggleFavorite,
                )
            }

            composable(Routes.GROCERY) {
                val state by viewModel.grocery.collectAsStateWithLifecycle()
                val demo = if (!state.hasPlan) com.platewise.app.ui.demo.rememberDemoPlan() else null
                if (demo != null) {
                    val demoCheckedState = androidx.compose.runtime.remember {
                        androidx.compose.runtime.mutableStateOf<Set<String>>(emptySet())
                    }
                    GroceryScreen(
                        state = com.platewise.app.ui.grocery.GroceryUiState(
                            plan = demo,
                            checkedKeys = demoCheckedState.value,
                        ),
                        onToggleItem = { key ->
                            val checked = demoCheckedState.value
                            demoCheckedState.value =
                                if (key in checked) checked - key else checked + key
                        },
                        onOpenPlanner = {
                            navController.navigate(Routes.PLANNER) { launchSingleTop = true }
                        },
                        isDemo = true,
                    )
                } else {
                    GroceryScreen(
                        state = state,
                        onToggleItem = viewModel::toggleGroceryItem,
                        onOpenPlanner = {
                            navController.navigate(Routes.PLANNER) { launchSingleTop = true }
                        },
                    )
                }
            }

            composable(Routes.SAVED) {
                val plans by viewModel.savedPlans.collectAsStateWithLifecycle()
                val favorites by viewModel.favorites.collectAsStateWithLifecycle()
                SavedScreen(
                    plans = plans,
                    favorites = favorites,
                    onOpenPlan = { planId ->
                        // Replace the Saved tab with the real Result so Back from
                        // Result always lands on the Planner, never on a tab stack.
                        navController.switchTab(MainTab.Plan, planId, MainTab.Saved)
                    },
                    onDeletePlan = viewModel::deletePlan,
                    onOpenFavorite = { dish ->
                        navController.navigate(Routes.favoriteRecipe(dish)) {
                            launchSingleTop = true
                        }
                    },
                    onOpenPlanner = {
                        navController.navigate(Routes.PLANNER) { launchSingleTop = true }
                    },
                )
            }
        }

        if (selectedTab != null) {
            BottomTabBar(
                selected = selectedTab,
                onSelect = { tab ->
                    // Re-tapping the current tab must not push or recreate it.
                    if (tab != selectedTab) {
                        navController.switchTab(tab, planTabId, selectedTab)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
    }
}

private fun NavHostController.switchTab(tab: MainTab, planId: Long, currentTab: MainTab?) {
    if (tab == currentTab) return
    val route = when (tab) {
        MainTab.Plan -> Routes.result(planId)
        MainTab.Grocery -> Routes.GROCERY
        MainTab.Saved -> Routes.SAVED
    }
    navigate(route) {
        // Keep the three tabs flat above the planner instead of stacking them.
        popUpTo(Routes.PLANNER)
        launchSingleTop = true
    }
}
