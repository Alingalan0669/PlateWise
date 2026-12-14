package com.platewise.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// Main content cards (meal cards, grocery groups, planner panels).
val CardShape = RoundedCornerShape(24.dp)

// Pills: primary/secondary buttons, filter chips.
val PillShape = RoundedCornerShape(percent = 50)

// Small chips and inputs.
val ChipShape = RoundedCornerShape(18.dp)
val FieldShape = RoundedCornerShape(18.dp)

// Bottom sheet (swap meal) rounds only the top corners.
val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

// Floating bottom navigation.
val BottomBarShape = RoundedCornerShape(22.dp)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = CardShape,
    extraLarge = RoundedCornerShape(28.dp),
)
