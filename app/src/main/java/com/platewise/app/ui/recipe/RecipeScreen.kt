package com.platewise.app.ui.recipe

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.platewise.app.R
import com.platewise.app.domain.formatPeso
import com.platewise.app.domain.model.DishOption
import com.platewise.app.domain.model.Ingredient
import com.platewise.app.domain.model.Plan
import com.platewise.app.domain.model.selectedOption
import com.platewise.app.ui.components.DemoBadge
import com.platewise.app.ui.components.PrimaryButton
import com.platewise.app.ui.demo.loadDemoRecipe
import com.platewise.app.ui.demo.rememberDemoPlan
import com.platewise.app.ui.theme.CardShape
import com.platewise.app.ui.theme.PillShape
import com.platewise.app.ui.theme.PlateBorder
import com.platewise.app.ui.theme.PlateGreen
import com.platewise.app.ui.theme.PlateGreenTint
import com.platewise.app.ui.theme.PlateInkMuted
import com.platewise.app.ui.theme.PlateOrange
import com.platewise.app.ui.theme.PlateOrangeTint
import com.platewise.app.ui.theme.PlateRed
import com.platewise.app.ui.theme.PlateRedTint
import com.platewise.app.ui.theme.PlateWhite
import com.platewise.app.ui.theme.PlateWiseTheme
import java.util.Locale

internal const val RecipeDishTag = "recipe-dish"
internal const val RecipeLoadingTag = "recipe-steps-loading"
internal const val RecipeErrorTag = "recipe-steps-error"
internal const val RecipeRetryTag = "recipe-retry"
internal const val RecipeFavoriteTag = "recipe-favorite"
internal const val RecipeDemoBadgeTag = "recipe-demo-badge"

internal fun recipeStepTag(index: Int): String = "recipe-step-$index"

/**
 * Recipe detail screen. The hero photo and the ingredient rows come from the
 * plan; the cooking steps are loaded once from Room or Gemini by the ViewModel.
 */
@Composable
fun RecipeScreen(
    state: RecipeUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToggleStep: (Int) -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            RecipeHero(onBack = onBack)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
            ) {
                when {
                    state.isMissing -> MissingRecipeCard()
                    state.dish.isBlank() && state.error != null -> StepsErrorCard(
                        state = state,
                        onRetry = onRetry,
                    )
                    else -> RecipeContent(
                        state = state,
                        onRetry = onRetry,
                        onToggleStep = onToggleStep,
                    )
                }
            }
        }

        if (!state.isDemo) {
            SaveRecipeBar(
                state = state,
                onToggleFavorite = onToggleFavorite,
            )
        }
    }
}

@Composable
private fun RecipeHero(onBack: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.meal_placeholder),
            contentDescription = "Dish photo",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)),
        )
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .size(48.dp)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), CircleShape),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun RecipeContent(
    state: RecipeUiState,
    onRetry: () -> Unit,
    onToggleStep: (Int) -> Unit,
) {
    val dayLabel = state.day?.let { day ->
        "Day $day · ${state.mealType.replaceFirstChar { it.uppercase(Locale.US) }}"
    } ?: "Saved recipe"

    Text(
        text = dayLabel.uppercase(Locale.US),
        style = MaterialTheme.typography.labelSmall,
        color = PlateInkMuted,
    )
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = state.dish,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .testTag(RecipeDishTag),
        )
        if (state.isDemo) {
            Spacer(Modifier.width(10.dp))
            DemoBadge(modifier = Modifier.testTag(RecipeDemoBadgeTag))
        }
    }
    Spacer(Modifier.height(14.dp))

    RecipeInfoChips(state = state)
    Spacer(Modifier.height(22.dp))

    IngredientsSection(state = state)
    Spacer(Modifier.height(24.dp))

    Text(
        text = "Cooking steps",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Spacer(Modifier.height(10.dp))

    when {
        state.isLoading -> StepsLoadingCard()
        state.error != null -> StepsErrorCard(state = state, onRetry = onRetry)
        state.steps.isEmpty() && state.isDemo -> DemoStepsNote()
        state.steps.isEmpty() -> NoStepsCard()
        else -> {
            state.steps.forEachIndexed { index, step ->
                StepCard(
                    number = index + 1,
                    step = step,
                    done = index in state.doneSteps,
                    onClick = { onToggleStep(index) },
                    modifier = Modifier.testTag(recipeStepTag(index)),
                )
                if (index != state.steps.lastIndex) Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (state.isDemo) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = "This is a demo recipe with local sample steps. " +
                "Generate your own plan to save favourites and get AI steps for new dishes.",
            style = MaterialTheme.typography.bodySmall,
            color = PlateInkMuted,
        )
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun RecipeInfoChips(state: RecipeUiState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        InfoChip(icon = Icons.Rounded.Payments, text = formatPeso(state.costPhp))
        InfoChip(
            icon = Icons.Rounded.Schedule,
            text = if (state.cookTimeMinutes > 0) {
                "${state.cookTimeMinutes} min"
            } else {
                "Time pending"
            },
        )
        InfoChip(
            icon = Icons.Rounded.People,
            text = "${state.servings} ${if (state.servings == 1) "serving" else "servings"}",
        )
    }
}

@Composable
private fun InfoChip(icon: ImageVector, text: String) {
    Surface(shape = PillShape, color = PlateGreenTint) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = PlateGreen,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = PlateGreen,
            )
        }
    }
}

@Composable
private fun IngredientsSection(state: RecipeUiState) {
    var checked by remember(state.dish) { mutableStateOf<Set<Int>>(emptySet()) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "Ingredients",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "${state.ingredients.size} items",
            style = MaterialTheme.typography.bodySmall,
            color = PlateInkMuted,
        )
    }
    Spacer(Modifier.height(8.dp))

    if (state.ingredients.isEmpty()) {
        Text(
            text = if (state.planId == null) {
                "The original plan is no longer saved, so only the steps are available."
            } else {
                "No ingredients were saved for this dish."
            },
            style = MaterialTheme.typography.bodySmall,
            color = PlateInkMuted,
        )
    } else {
        state.ingredients.forEachIndexed { index, ingredient ->
            IngredientRow(
                ingredient = ingredient,
                checked = index in checked,
                onClick = {
                    checked = if (index in checked) checked - index else checked + index
                },
            )
        }
    }
}

@Composable
private fun IngredientRow(
    ingredient: Ingredient,
    checked: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (checked) {
                Icons.Rounded.CheckCircle
            } else {
                Icons.Rounded.RadioButtonUnchecked
            },
            contentDescription = null,
            tint = if (checked) PlateGreen else PlateBorder,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .alpha(if (checked) 0.5f else 1f),
        ) {
            Text(
                text = ingredient.item,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
            )
            if (ingredient.qty.isNotBlank()) {
                Text(
                    text = ingredient.qty,
                    style = MaterialTheme.typography.bodySmall,
                    color = PlateInkMuted,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (ingredient.estPricePhp > 0) formatPeso(ingredient.estPricePhp) else "—",
            style = MaterialTheme.typography.labelMedium,
            color = PlateInkMuted,
            modifier = Modifier.alpha(if (checked) 0.5f else 1f),
        )
    }
}

@Composable
private fun StepsLoadingCard() {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(RecipeLoadingTag),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                color = PlateGreen,
                modifier = Modifier.size(24.dp),
                strokeWidth = 3.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "Writing the cooking steps...",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Usually a few seconds. The recipe is cached after this.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PlateInkMuted,
                )
            }
        }
    }
}

@Composable
private fun StepsErrorCard(
    state: RecipeUiState,
    onRetry: () -> Unit,
) {
    val error = state.error ?: return
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = PlateRedTint,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(RecipeErrorTag),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = PlateRed,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = error.kind.name.replace('_', ' ')
                            .lowercase(Locale.US)
                            .replaceFirstChar { it.uppercase(Locale.US) },
                        style = MaterialTheme.typography.labelMedium,
                        color = PlateRed,
                    )
                    Text(
                        text = error.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            TextButton(
                onClick = onRetry,
                modifier = Modifier
                    .align(Alignment.End)
                    .heightIn(min = 48.dp)
                    .testTag(RecipeRetryTag),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(text = "Retry", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun DemoStepsNote() {
    Surface(
        shape = CardShape,
        color = PlateOrangeTint,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Rounded.RestaurantMenu,
                contentDescription = null,
                tint = PlateOrange,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Cooking steps are not included in the demo sample.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun NoStepsCard() {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = "No cooking steps yet.",
            style = MaterialTheme.typography.bodySmall,
            color = PlateInkMuted,
            modifier = Modifier.padding(14.dp),
        )
    }
}

@Composable
private fun StepCard(
    number: Int,
    step: String,
    done: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = CardShape,
        color = if (done) PlateGreenTint else MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .alpha(if (done) 0.5f else 1f),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(
                        color = if (done) PlateGreen else PlateGreenTint,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (done) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Done",
                        tint = PlateWhite,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Text(
                        text = number.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = PlateGreen,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = step,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MissingRecipeCard() {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Rounded.RestaurantMenu,
                contentDescription = null,
                tint = PlateInkMuted,
                modifier = Modifier.size(32.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Recipe not found",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "This meal may have been removed with its plan.",
                style = MaterialTheme.typography.bodySmall,
                color = PlateInkMuted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SaveRecipeBar(
    state: RecipeUiState,
    onToggleFavorite: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 16.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            HorizontalDivider(color = PlateBorder)
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = if (state.isFavorite) "Saved to favourites" else "Save Recipe",
                onClick = onToggleFavorite,
                enabled = state.steps.isNotEmpty(),
                leadingIcon = if (state.isFavorite) {
                    Icons.Rounded.Favorite
                } else {
                    Icons.Rounded.FavoriteBorder
                },
                containerColor = if (state.isFavorite) {
                    PlateGreenTint
                } else {
                    MaterialTheme.colorScheme.primary
                },
                contentColor = if (state.isFavorite) {
                    PlateGreen
                } else {
                    MaterialTheme.colorScheme.onPrimary
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(RecipeFavoriteTag),
            )
        }
    }
}

/**
 * Demo recipe route. Fully offline: uses the bundled sample plan and local
 * sample recipe steps. It never calls Gemini, never writes cache, and never
 * saves a favourite.
 */
@Composable
fun DemoRecipeRoute(
    day: Int,
    mealType: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val plan = rememberDemoPlan()
    var state by remember(plan, day, mealType) {
        mutableStateOf(buildDemoRecipeState(context, plan, day, mealType))
    }

    RecipeScreen(
        state = state,
        onBack = onBack,
        onRetry = {},
        onToggleStep = { index ->
            state = if (index in state.steps.indices) {
                state.copy(
                    doneSteps = if (index in state.doneSteps) {
                        state.doneSteps - index
                    } else {
                        state.doneSteps + index
                    },
                )
            } else {
                state
            }
        },
        onToggleFavorite = {},
        modifier = modifier,
    )
}

private fun buildDemoRecipeState(
    context: android.content.Context,
    plan: Plan?,
    day: Int,
    mealType: String,
): RecipeUiState {
    val dayPlan = plan?.dayPlans?.firstOrNull { it.day == day }
    val meal = dayPlan?.meals?.firstOrNull { it.type.equals(mealType, ignoreCase = true) }
    val option: DishOption? = meal?.selectedOption()
    val localRecipe = option?.dish?.let { loadDemoRecipe(context, it) }
    return RecipeUiState(
        planId = 0L,
        day = day,
        mealType = mealType,
        dish = option?.dish.orEmpty(),
        costPhp = option?.estCostPhp ?: 0,
        servings = plan?.people ?: 1,
        ingredients = option?.ingredients.orEmpty(),
        steps = localRecipe?.steps.orEmpty(),
        cookTimeMinutes = localRecipe?.cookTimeMinutes ?: 0,
        isDemo = true,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8EF, heightDp = 1100)
@Composable
private fun RecipeScreenPreview() {
    PlateWiseTheme {
        RecipeScreen(
            state = RecipeUiState(
                planId = 1L,
                day = 1,
                mealType = "lunch",
                dish = "Chicken Adobo",
                costPhp = 85,
                servings = 2,
                ingredients = listOf(
                    Ingredient("Chicken", "500g", "Protein", 60),
                    Ingredient("Soy sauce", "3 tbsp", "Pantry", 8),
                    Ingredient("Rice", "2 cups", "Grains", 10),
                ),
                steps = listOf(
                    "Marinate the chicken in soy sauce and garlic.",
                    "Simmer until the chicken is tender.",
                    "Serve hot with rice.",
                ),
                cookTimeMinutes = 35,
                doneSteps = setOf(0),
            ),
            onBack = {},
            onRetry = {},
            onToggleStep = {},
            onToggleFavorite = {},
        )
    }
}
