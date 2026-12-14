package com.platewise.app.domain

import java.util.Locale

/** Formats a peso amount with thousands separators, e.g. 1250 -> ₱1,250. */
fun formatPeso(amount: Int): String = String.format(Locale.US, "₱%,d", amount)

/**
 * Groups raw budget digits for display, e.g. "1250" -> "1,250".
 * The planner keeps the digits only, so this is safe to use in a
 * VisualTransformation without changing the saved value.
 */
fun formatDigits(digits: String): String {
    val clean = digits.filter(Char::isDigit)
    if (clean.isEmpty()) return ""
    val number = clean.toLongOrNull() ?: return clean
    return String.format(Locale.US, "%,d", number)
}
