package com.platewise.app.ui.saved

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.RestaurantMenu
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.platewise.app.data.FavoriteRecipe
import com.platewise.app.data.PlanSummary
import com.platewise.app.domain.formatPeso
import com.platewise.app.domain.model.RecipeSteps
import com.platewise.app.ui.components.PrimaryButton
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Space left for the floating Plan | Grocery | Saved bar plus nav bar insets. */
private val BottomBarContentPadding = 128.dp

internal const val SavedPlansEmptyTag = "saved-plans-empty"
internal const val SavedFavoritesEmptyTag = "saved-favorites-empty"

internal fun savedPlanTag(planId: Long): String = "saved-plan-$planId"

internal fun savedDeleteTag(planId: Long): String = "saved-delete-$planId"

internal fun savedConfirmDeleteTag(planId: Long): String = "saved-confirm-delete-$planId"

internal fun savedCancelDeleteTag(planId: Long): String = "saved-cancel-delete-$planId"

internal fun savedFavoriteTag(dish: String): String =
    "saved-favorite-${dish.lowercase(Locale.US)}"

/** "12 Mar 2025" style date; blank while the timestamp is still zero. */
internal fun formatSavedDate(createdAt: Long): String {
    if (createdAt <= 0L) return ""
    return SimpleDateFormat("d MMM yyyy", Locale.US).format(Date(createdAt))
}

/**
 * Saved screen. Plans are the auto-saved Room rows, so opening one goes back to
 * the real Result. Deleting is a two-step, in-UI confirmation: the card itself
 * turns into the question, and nothing happens until Delete is pressed again.
 */
@Composable
fun SavedScreen(
    plans: List<PlanSummary>,
    favorites: List<FavoriteRecipe>,
    onOpenPlan: (Long) -> Unit,
    onDeletePlan: (Long) -> Unit,
    onOpenFavorite: (String) -> Unit,
    onOpenPlanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmingId by rememberSaveable { mutableStateOf<Long?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = BottomBarContentPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "saved-header") {
            Column {
                Text(
                    text = "Saved",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Your meal plans and favourite recipes, kept on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PlateInkMuted,
                )
                Spacer(Modifier.height(6.dp))
            }
        }

        item(key = "saved-plans-title") {
            SectionTitle(text = "Meal plans", count = plans.size)
        }

        if (plans.isEmpty()) {
            item(key = "saved-plans-empty") {
                NoPlansCard(onOpenPlanner = onOpenPlanner)
            }
        } else {
            items(plans, key = { it.id }) { plan ->
                SavedPlanCard(
                    plan = plan,
                    confirming = confirmingId == plan.id,
                    onOpen = { onOpenPlan(plan.id) },
                    onAskDelete = { confirmingId = plan.id },
                    onCancelDelete = { confirmingId = null },
                    onConfirmDelete = {
                        confirmingId = null
                        onDeletePlan(plan.id)
                    },
                )
            }
        }

        item(key = "saved-favorites-title") {
            Spacer(Modifier.height(10.dp))
            SectionTitle(text = "Favourite recipes", count = favorites.size)
        }

        if (favorites.isEmpty()) {
            item(key = "saved-favorites-empty") {
                NoFavoritesCard()
            }
        } else {
            items(favorites, key = { "favorite-${it.recipe.dish}" }) { favorite ->
                FavoriteRecipeCard(
                    favorite = favorite,
                    onClick = { onOpenFavorite(favorite.recipe.dish) },
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = if (count == 1) "1 item" else "$count items",
            style = MaterialTheme.typography.bodySmall,
            color = PlateInkMuted,
        )
    }
}

@Composable
private fun SavedPlanCard(
    plan: PlanSummary,
    confirming: Boolean,
    onOpen: () -> Unit,
    onAskDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpen)
                    .heightIn(min = 72.dp)
                    .testTag(savedPlanTag(plan.id))
                    .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plan.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MetaText(text = "${plan.days} days")
                        MetaText(text = "${plan.people} ${if (plan.people == 1) "person" else "people"}")
                        MetaText(text = formatPeso(plan.budgetPhp))
                        val date = formatSavedDate(plan.createdAt)
                        if (date.isNotEmpty()) {
                            MetaText(text = date, icon = Icons.Rounded.CalendarMonth)
                        }
                    }
                }
                IconButton(
                    onClick = onAskDelete,
                    enabled = !confirming,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(savedDeleteTag(plan.id)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete ${plan.title}",
                        tint = if (confirming) PlateInkMuted else PlateRed,
                    )
                }
            }

            if (confirming) {
                HorizontalDivider(color = PlateBorder)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PlateRedTint)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "Delete this plan?",
                        style = MaterialTheme.typography.titleSmall,
                        color = PlateRed,
                    )
                    Text(
                        text = "The meals and grocery list for this plan will be removed. " +
                            "Saved favourites stay.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = onCancelDelete,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(savedCancelDeleteTag(plan.id)),
                        ) {
                            Text(text = "Keep", style = MaterialTheme.typography.labelLarge)
                        }
                        TextButton(
                            onClick = onConfirmDelete,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(savedConfirmDeleteTag(plan.id)),
                        ) {
                            Text(
                                text = "Delete",
                                style = MaterialTheme.typography.labelLarge,
                                color = PlateRed,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaText(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = PlateInkMuted,
                modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = PlateInkMuted,
        )
    }
}

@Composable
private fun FavoriteRecipeCard(
    favorite: FavoriteRecipe,
    onClick: () -> Unit,
) {
    val recipe = favorite.recipe
    Surface(
        onClick = onClick,
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(savedFavoriteTag(recipe.dish)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(PlateGreenTint, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = PlateGreen,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = recipe.dish,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        if (recipe.cookTimeMinutes > 0) append("${recipe.cookTimeMinutes} min")
                        if (recipe.steps.isNotEmpty()) {
                            if (isNotEmpty()) append(" · ")
                            append(
                                if (recipe.steps.size == 1) "1 step" else "${recipe.steps.size} steps",
                            )
                        }
                        if (isEmpty()) append("Steps not saved")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = PlateInkMuted,
                )
            }
            Icon(
                imageVector = Icons.Rounded.RestaurantMenu,
                contentDescription = null,
                tint = PlateInkMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun NoPlansCard(onOpenPlanner: () -> Unit) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(SavedPlansEmptyTag),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(shape = CircleShape, color = PlateGreenTint, modifier = Modifier.size(64.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkBorder,
                        contentDescription = null,
                        tint = PlateGreen,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "No saved plans yet",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Every plan you generate is saved here automatically, with its budget.",
                style = MaterialTheme.typography.bodySmall,
                color = PlateInkMuted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            PrimaryButton(text = "Plan a week", onClick = onOpenPlanner)
        }
    }
}

@Composable
private fun NoFavoritesCard() {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = PlateOrangeTint,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(SavedFavoritesEmptyTag),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Rounded.FavoriteBorder,
                contentDescription = null,
                tint = PlateOrange,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "No saved recipes yet",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Open a meal and tap Save Recipe to keep its cooking steps here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PlateInkMuted,
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8EF, heightDp = 900)
@Composable
private fun SavedScreenPreview() {
    PlateWiseTheme {
        SavedScreen(
            plans = listOf(
                PlanSummary(
                    id = 1L,
                    title = "7-day meal plan",
                    budgetPhp = 1_500,
                    days = 7,
                    people = 2,
                    createdAt = 1_700_000_000_000L,
                ),
                PlanSummary(
                    id = 2L,
                    title = "30-day meal plan",
                    budgetPhp = 5_000,
                    days = 30,
                    people = 4,
                    createdAt = 1_690_000_000_000L,
                ),
            ),
            favorites = listOf(
                FavoriteRecipe(
                    recipe = RecipeSteps(
                        dish = "Chicken Adobo",
                        cookTimeMinutes = 35,
                        steps = listOf("Marinate.", "Simmer.", "Serve."),
                    ),
                    planId = 1L,
                ),
            ),
            onOpenPlan = {},
            onDeletePlan = {},
            onOpenFavorite = {},
            onOpenPlanner = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8EF, heightDp = 700)
@Composable
private fun SavedScreenEmptyPreview() {
    PlateWiseTheme {
        SavedScreen(
            plans = emptyList(),
            favorites = emptyList(),
            onOpenPlan = {},
            onDeletePlan = {},
            onOpenFavorite = {},
            onOpenPlanner = {},
        )
    }
}
