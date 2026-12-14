package com.platewise.app

import com.platewise.app.domain.model.DayPlan
import com.platewise.app.domain.model.DishOption
import com.platewise.app.domain.model.Ingredient
import com.platewise.app.domain.model.Meal
import com.platewise.app.domain.model.Plan

internal fun ingredient(
    name: String,
    qty: String = "1 pc",
    category: String = "Other",
    price: Int = 0,
): Ingredient = Ingredient(item = name, qty = qty, category = category, estPricePhp = price)

internal fun option(
    dish: String,
    cost: Int,
    vararg ingredients: Ingredient,
): DishOption = DishOption(dish = dish, estCostPhp = cost, ingredients = ingredients.toList())

internal fun meal(
    type: String,
    vararg options: DishOption,
    selectedIndex: Int = 0,
): Meal = Meal(type = type, options = options.toList(), selectedIndex = selectedIndex)

/**
 * Two-day test plan. Only option 0 is selected, so option 1/2 ingredients must
 * never appear in the grocery list.
 */
internal fun testPlan(budgetPhp: Int = 1_000): Plan = Plan(
    id = 1L,
    title = "Test plan",
    budgetPhp = budgetPhp,
    days = 2,
    people = 2,
    createdAt = 1_700_000_000_000L,
    dayPlans = listOf(
        DayPlan(
            day = 1,
            meals = listOf(
                meal(
                    "breakfast",
                    option(
                        "Tapsilog",
                        65,
                        ingredient("Egg", "2 pcs", "Protein", 12),
                        ingredient("Rice", "1 cup", "Grains", 10),
                    ),
                    option(
                        "Tocilog",
                        70,
                        ingredient("Egg", "2 pcs", "Protein", 12),
                        ingredient("Rice", "1 cup", "Grains", 10),
                        ingredient("Pork tocino", "100g", "Protein", 45),
                    ),
                    option(
                        "Longsilog",
                        65,
                        ingredient("Egg", "2 pcs", "Protein", 12),
                        ingredient("Longganisa", "2 pcs", "Protein", 40),
                    ),
                ),
                meal(
                    "lunch",
                    option(
                        "Chicken Adobo",
                        85,
                        ingredient("Chicken", "500g", "Protein", 60),
                        ingredient("Soy sauce", "3 tbsp", "Pantry", 8),
                        ingredient("Rice", "2 cups", "Grains", 10),
                    ),
                    option(
                        "Pork Sinigang",
                        90,
                        ingredient("Pork", "400g", "Protein", 65),
                        ingredient("Kangkong", "1 bundle", "Vegetables", 15),
                        ingredient("Radish", "1 pc", "Vegetables", 10),
                    ),
                ),
                meal(
                    "dinner",
                    option(
                        "Monggo with Rice",
                        55,
                        ingredient("Monggo", "1 cup", "Pantry", 20),
                        ingredient("Rice", "2 cups", "Grains", 10),
                        ingredient("Malunggay", "1 bundle", "Vegetables", 10),
                    ),
                    option(
                        "Sardinas with Rice",
                        45,
                        ingredient("Sardines", "2 cans", "Pantry", 30),
                        ingredient("Rice", "2 cups", "Grains", 10),
                        ingredient("Onion", "1 pc", "Vegetables", 5),
                    ),
                ),
            ),
        ),
        DayPlan(
            day = 2,
            meals = listOf(
                meal(
                    "breakfast",
                    option(
                        "Pandesal with Egg",
                        35,
                        ingredient("Pandesal", "4 pcs", "Grains", 15),
                        ingredient("Egg", "2 pcs", "Protein", 12),
                        ingredient("Cheese", "1 slice", "Dairy", 8),
                    ),
                ),
                meal(
                    "lunch",
                    option(
                        "Chicken Tinola",
                        80,
                        ingredient("Chicken", "500g", "Protein", 55),
                        ingredient("Papaya", "1 small", "Vegetables", 18),
                        ingredient("Ginger", "1 thumb", "Vegetables", 5),
                    ),
                    option(
                        "Bicol Express",
                        95,
                        ingredient("Pork", "400g", "Protein", 60),
                        ingredient("Coconut milk", "1 can", "Pantry", 25),
                        ingredient("Chili", "5 pcs", "Vegetables", 8),
                    ),
                ),
                meal(
                    "dinner",
                    option(
                        "Kangkong with Tofu",
                        50,
                        ingredient("Kangkong", "1 bundle", "Vegetables", 15),
                        ingredient("Tofu", "200g", "Protein", 25),
                        ingredient("Rice", "2 cups", "Grains", 10),
                    ),
                    option(
                        "Pork Curry",
                        80,
                        ingredient("Pork", "400g", "Protein", 60),
                        ingredient("Coconut milk", "1 can", "Pantry", 25),
                    ),
                ),
            ),
        ),
    ),
)
