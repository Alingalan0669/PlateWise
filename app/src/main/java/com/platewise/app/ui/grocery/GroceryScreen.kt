package com.platewise.app.ui.grocery

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.platewise.app.domain.formatPeso
import com.platewise.app.domain.model.DayPlan
import com.platewise.app.domain.model.DishOption
import com.platewise.app.domain.model.Ingredient
import com.platewise.app.domain.model.Meal
import com.platewise.app.domain.model.Plan
import com.platewise.app.ui.components.DemoBadge
import com.platewise.app.ui.components.PrimaryButton
import com.platewise.app.ui.theme.CardShape
import com.platewise.app.ui.theme.PlateBorder
import com.platewise.app.ui.theme.PlateGreen
import com.platewise.app.ui.theme.PlateGreenTint
import com.platewise.app.ui.theme.PlateInkMuted
import com.platewise.app.ui.theme.PlateWhite
import com.platewise.app.ui.theme.PlateWiseTheme
import java.util.Locale

/** Space left for the floating Plan | Grocery | Saved bar plus nav bar insets. */
private val BottomBarContentPadding = 128.dp

internal const val GroceryCounterTag = "grocery-counter"
internal const val GroceryTotalTag = "grocery-total"
internal const val GroceryEmptyTag = "grocery-empty"

internal fun groceryItemTag(key: String): String = "grocery-item-$key"

/**
 * Grocery screen. The list is rebuilt from the current plan by domain code on
 * every composition, so a swap and the checked keys stay in sync automatically.
 */
@Composable
fun GroceryScreen(
    state: GroceryUiState,
    onToggleItem: (String) -> Unit,
    onOpenPlanner: () -> Unit,
    modifier: Modifier = Modifier,
    isDemo: Boolean = false,
) {
    val list = state.list

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(bottom = BottomBarContentPadding),
    ) {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Grocery list",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                if (isDemo) {
                    Spacer(Modifier.width(12.dp))
                    DemoBadge()
                }
            }
            Text(
                text = state.plan?.let { plan ->
                    "${plan.days} days - ${plan.people} ${
                        if (plan.people == 1) "person" else "people"
                    } - ${formatPeso(plan.budgetPhp)} budget"
                } ?: "Built from the meals you picked",
                style = MaterialTheme.typography.bodySmall,
                color = PlateInkMuted,
            )
            Spacer(Modifier.height(14.dp))
        }
        if (list == null || list.totalItems == 0) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                GroceryEmptyState(
                    hasPlan = state.hasPlan,
                    onOpenPlanner = onOpenPlanner,
                )
            }
            return@Column
        }

        GroceryProgressCard(
            checkedItems = list.checkedItems,
            totalItems = list.totalItems,
        )
        Spacer(Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp,
                end = 20.dp,
                bottom = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            list.groups.forEach { group ->
                item(key = "group-${group.category}") {
                    Text(
                        text = group.category.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall,
                        color = PlateInkMuted,
                        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
                    )
                }
                items(group.items, key = { it.key }) { item ->
                    GroceryItemRow(
                        name = item.name,
                        quantity = item.quantity,
                        pricePhp = item.pricePhp,
                        checked = item.isChecked,
                        onClick = { onToggleItem(item.key) },
                        modifier = Modifier.testTag(groceryItemTag(item.key)),
                    )
                }
            }
        }

        GroceryTotalBar(
            checkedItems = list.checkedItems,
            totalItems = list.totalItems,
            totalPricePhp = list.totalPricePhp,
        )
    }
}

@Composable
private fun GroceryProgressCard(
    checkedItems: Int,
    totalItems: Int,
) {
    val progress = if (totalItems == 0) 0f else checkedItems.toFloat() / totalItems
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "$checkedItems of $totalItems items",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(GroceryCounterTag),
                )
                Text(
                    text = "${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = PlateGreen,
                )
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = PlateGreen,
                trackColor = PlateGreenTint,
                strokeCap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun GroceryItemRow(
    name: String,
    quantity: String,
    pricePhp: Int,
    checked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .background(
                    color = if (checked) PlateGreen else MaterialTheme.colorScheme.surface,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Checked",
                    tint = PlateWhite,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .background(PlateBorder, CircleShape)
                        .background(MaterialTheme.colorScheme.surface, CircleShape),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .alpha(if (checked) 0.5f else 1f),
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
            )
            if (quantity.isNotBlank()) {
                Text(
                    text = quantity,
                    style = MaterialTheme.typography.bodySmall,
                    color = PlateInkMuted,
                    textDecoration = if (checked) {
                        TextDecoration.LineThrough
                    } else {
                        TextDecoration.None
                    },
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = formatPeso(pricePhp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.alpha(if (checked) 0.5f else 1f),
        )
    }
}

@Composable
private fun GroceryTotalBar(
    checkedItems: Int,
    totalItems: Int,
    totalPricePhp: Int,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Estimated total",
                    style = MaterialTheme.typography.labelMedium,
                    color = PlateInkMuted,
                )
                Text(
                    text = "$checkedItems of $totalItems checked",
                    style = MaterialTheme.typography.bodySmall,
                    color = PlateInkMuted,
                )
            }
            Text(
                text = formatPeso(totalPricePhp),
                style = MaterialTheme.typography.headlineSmall,
                color = PlateGreen,
                modifier = Modifier.testTag(GroceryTotalTag),
            )
        }
    }
}

@Composable
private fun GroceryEmptyState(
    hasPlan: Boolean,
    onOpenPlanner: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.testTag(GroceryEmptyTag),
    ) {
        Surface(
            shape = CircleShape,
            color = PlateGreenTint,
            modifier = Modifier.size(84.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.ShoppingBasket,
                    contentDescription = null,
                    tint = PlateGreen,
                    modifier = Modifier.size(38.dp),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = if (hasPlan) "No ingredients in this plan" else "No plan yet",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (hasPlan) {
                "Swap a meal on the plan screen to add ingredients."
            } else {
                "Generate a meal plan first and its ingredients will appear here, " +
                    "merged and grouped by category."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = PlateInkMuted,
            textAlign = TextAlign.Center,
        )
        if (!hasPlan) {
            Spacer(Modifier.height(18.dp))
            PrimaryButton(text = "Plan a week", onClick = onOpenPlanner)
        }
    }
}

private fun previewPlan(): Plan = Plan(
    id = 1L,
    title = "Sample week",
    budgetPhp = 1_000,
    days = 2,
    people = 2,
    dayPlans = listOf(
        DayPlan(
            day = 1,
            meals = listOf(
                Meal(
                    type = "breakfast",
                    options = listOf(
                        DishOption(
                            dish = "Tapsilog",
                            estCostPhp = 65,
                            ingredients = listOf(
                                Ingredient("Egg", "2 pcs", "Protein", 12),
                                Ingredient("Rice", "1 cup", "Grains", 10),
                            ),
                        ),
                    ),
                ),
                Meal(
                    type = "lunch",
                    options = listOf(
                        DishOption(
                            dish = "Chicken Adobo",
                            estCostPhp = 85,
                            ingredients = listOf(
                                Ingredient("Chicken", "500g", "Protein", 60),
                                Ingredient("Soy sauce", "3 tbsp", "Pantry", 8),
                            ),
                        ),
                    ),
                ),
            ),
        ),
    ),
)

@Preview(showBackground = true, backgroundColor = 0xFFFFF8EF, heightDp = 900)
@Composable
private fun GroceryScreenPreview() {
    PlateWiseTheme {
        GroceryScreen(
            state = GroceryUiState(plan = previewPlan(), checkedKeys = setOf("egg")),
            onToggleItem = {},
            onOpenPlanner = {},
        )
    }
}
