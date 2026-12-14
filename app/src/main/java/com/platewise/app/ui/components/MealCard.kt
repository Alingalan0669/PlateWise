package com.platewise.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.platewise.app.R
import com.platewise.app.domain.formatPeso
import com.platewise.app.ui.theme.CardShape
import com.platewise.app.ui.theme.PillShape
import com.platewise.app.ui.theme.PlateGreen
import com.platewise.app.ui.theme.PlateGreenTint
import com.platewise.app.ui.theme.PlateInkMuted
import com.platewise.app.ui.theme.PlateWiseTheme
import java.util.Locale

/**
 * Meal card on the plan screen: meal label, dish name, cost and a Swap action.
 * Tapping the card opens the recipe. [onSwap] opens the swap sheet.
 */
@Composable
fun MealCard(
    mealType: String,
    dish: String,
    costPhp: Int,
    modifier: Modifier = Modifier,
    imageRes: Int = R.drawable.meal_placeholder,
    onSwap: (() -> Unit)? = null,
    onClick: () -> Unit = {},
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(imageRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(20.dp)),
            )
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = mealType.uppercase(Locale.US),
                    style = MaterialTheme.typography.labelSmall,
                    color = PlateInkMuted,
                )
                Text(
                    text = dish,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatPeso(costPhp),
                    style = MaterialTheme.typography.labelMedium,
                    color = PlateGreen,
                )
            }
            if (onSwap != null) {
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = onSwap,
                    shape = PillShape,
                    color = PlateGreenTint,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = PlateGreen,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Swap",
                            style = MaterialTheme.typography.labelMedium,
                            color = PlateGreen,
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8EF)
@Composable
private fun MealCardPreview() {
    PlateWiseTheme {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MealCard(
                mealType = "Lunch",
                dish = "Chicken Adobo with Rice",
                costPhp = 85,
                onSwap = {},
            )
            MealCard(
                mealType = "Dinner",
                dish = "Sinigang na Bangus",
                costPhp = 120,
            )
        }
    }
}
