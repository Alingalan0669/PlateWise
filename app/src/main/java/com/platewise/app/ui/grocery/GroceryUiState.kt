package com.platewise.app.ui.grocery

import com.platewise.app.domain.GroceryList
import com.platewise.app.domain.buildGroceryList
import com.platewise.app.domain.model.Plan

/**
 * Grocery state is derived from the current plan and the checked keys. Because
 * nothing is copied, a swap rebuilds the list on the next frame and keeps the
 * ticks for ingredients that are still in the plan.
 */
data class GroceryUiState(
    val plan: Plan? = null,
    val checkedKeys: Set<String> = emptySet(),
) {
    val list: GroceryList? get() = plan?.let { buildGroceryList(it, checkedKeys) }

    val hasPlan: Boolean get() = plan != null
}
