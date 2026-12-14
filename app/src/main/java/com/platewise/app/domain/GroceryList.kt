package com.platewise.app.domain

import com.platewise.app.domain.model.Plan
import com.platewise.app.domain.model.selectedOption
import java.util.Locale

/** One merged row on the grocery screen. */
data class GroceryItem(
    val key: String,
    val name: String,
    val quantity: String,
    val category: String,
    val pricePhp: Int,
    val occurrences: Int,
    val isChecked: Boolean,
)

data class GroceryGroup(
    val category: String,
    val items: List<GroceryItem>,
)

data class GroceryList(
    val groups: List<GroceryGroup>,
    val checkedKeys: Set<String> = emptySet(),
) {
    val allItems: List<GroceryItem> get() = groups.flatMap { it.items }
    val totalItems: Int get() = allItems.size
    val checkedItems: Int get() = allItems.count { it.isChecked }
    val totalPricePhp: Int get() = allItems.sumOf { it.pricePhp }
    val counterLabel: String get() = "$checkedItems of $totalItems items"
}

/** Normalised key so "Kangkong " and "kangkong" merge into one row. */
fun groceryKey(name: String): String = name.trim().lowercase(Locale.US)

private val CATEGORY_ORDER = listOf(
    "vegetables",
    "protein",
    "seafood",
    "grains",
    "pantry",
    "fruits",
    "dairy",
    "other",
)

/**
 * Builds the grocery list from the selected option of every meal only.
 * Duplicate ingredients are merged; [checkedKeys] lets a swap rebuild keep the
 * ticks for items that are still in the list.
 */
fun buildGroceryList(plan: Plan, checkedKeys: Set<String> = emptySet()): GroceryList {
    data class Accumulator(
        val name: String,
        val category: String,
        var quantity: String,
        var pricePhp: Int,
        var occurrences: Int,
    )

    val merged = LinkedHashMap<String, Accumulator>()

    plan.dayPlans.forEach { day ->
        day.meals.forEach { meal ->
            val option = meal.selectedOption() ?: return@forEach
            option.ingredients.forEach { ingredient ->
                val name = ingredient.item.trim()
                if (name.isBlank()) return@forEach

                val key = groceryKey(name)
                val category = ingredient.category.trim().ifBlank { "Other" }
                val existing = merged[key]
                if (existing == null) {
                    merged[key] = Accumulator(
                        name = name,
                        category = category,
                        quantity = ingredient.qty.trim(),
                        pricePhp = ingredient.estPricePhp.coerceAtLeast(0),
                        occurrences = 1,
                    )
                } else {
                    existing.pricePhp += ingredient.estPricePhp.coerceAtLeast(0)
                    existing.occurrences += 1
                    existing.quantity = mergeQuantity(existing.quantity, ingredient.qty.trim())
                }
            }
        }
    }

    val groups = merged.values
        .groupBy { it.category.lowercase(Locale.US) }
        .map { (categoryKey, rows) ->
            GroceryGroup(
                category = rows.first().category,
                items = rows.map { row ->
                    GroceryItem(
                        key = groceryKey(row.name),
                        name = row.name,
                        quantity = row.quantity,
                        category = row.category,
                        pricePhp = row.pricePhp,
                        occurrences = row.occurrences,
                        isChecked = groceryKey(row.name) in checkedKeys,
                    )
                }.sortedBy { it.name.lowercase(Locale.US) },
            )
        }
        .sortedWith(
            compareBy(
                { CATEGORY_ORDER.indexOf(it.category.lowercase(Locale.US)).takeIf { index -> index >= 0 } ?: CATEGORY_ORDER.size },
                { it.category.lowercase(Locale.US) },
            ),
        )

    return GroceryList(groups = groups, checkedKeys = checkedKeys)
}

private fun mergeQuantity(first: String, second: String): String {
    if (second.isBlank()) return first
    if (first.isBlank()) return second
    if (first.equals(second, ignoreCase = true)) return first
    val alreadyListed = first.split(" + ")
        .any { it.trim().equals(second, ignoreCase = true) }
    return if (alreadyListed) first else "$first + $second"
}
