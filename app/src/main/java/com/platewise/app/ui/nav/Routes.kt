package com.platewise.app.ui.nav

import android.net.Uri

/** All navigation routes in one place. */
object Routes {
    const val WELCOME = "welcome"
    const val PLANNER = "planner"
    const val LOADING = "loading"
    const val GROCERY = "grocery"
    const val SAVED = "saved"

    const val ARG_PLAN_ID = "planId"
    const val ARG_DAY = "day"
    const val ARG_MEAL = "meal"
    const val ARG_DISH = "dish"

    const val RESULT = "result/{$ARG_PLAN_ID}"
    const val RECIPE = "recipe/{$ARG_PLAN_ID}/{$ARG_DAY}/{$ARG_MEAL}"
    const val FAVORITE_RECIPE = "favorite/{$ARG_DISH}"

    /** Demo plans use id 0; real saved plans use their Room id. */
    const val DEMO_PLAN_ID = 0L

    fun result(planId: Long): String = "result/$planId"

    fun recipe(planId: Long, day: Int, mealType: String): String =
        "recipe/$planId/$day/${Uri.encode(mealType)}"

    fun favoriteRecipe(dish: String): String = "favorite/${Uri.encode(dish)}"
}
