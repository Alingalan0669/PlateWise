package com.platewise.app.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.platewise.app.ui.theme.PillShape
import com.platewise.app.ui.theme.PlateOrange
import com.platewise.app.ui.theme.PlateOrangeTint
import com.platewise.app.ui.theme.PlateWiseTheme

/**
 * Orange DEMO pill. Every screen that shows the asset-loaded sample plan uses
 * this badge so demo data is never mistaken for a real saved plan.
 */
@Composable
fun DemoBadge(modifier: Modifier = Modifier) {
    Surface(
        shape = PillShape,
        color = PlateOrangeTint,
        modifier = modifier,
    ) {
        Text(
            text = "DEMO",
            style = MaterialTheme.typography.labelSmall,
            color = PlateOrange,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8EF)
@Composable
private fun DemoBadgePreview() {
    PlateWiseTheme {
        DemoBadge(modifier = Modifier.padding(20.dp))
    }
}
