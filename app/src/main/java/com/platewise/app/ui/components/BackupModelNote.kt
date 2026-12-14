package com.platewise.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.platewise.app.ui.theme.PlateInkMuted
import com.platewise.app.ui.theme.PlateOrange
import com.platewise.app.ui.theme.PlateOrangeTint
import com.platewise.app.ui.theme.PlateWiseTheme

/**
 * Small orange note shown when the primary Gemini model was busy and the plan
 * came from the fallback model.
 * [com.platewise.app.data.remote.GeminiResult.Success.usedFallback] carries the
 * flag; the Result and Recipe screens show this note when it is true.
 */
@Composable
fun BackupModelNote(
    usedFallback: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!usedFallback) return

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = PlateOrangeTint,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = PlateOrange,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = "Used backup model",
                    style = MaterialTheme.typography.labelMedium,
                    color = PlateOrange,
                )
                Text(
                    text = "The main model was busy, so this plan was made with " +
                        "the backup model. You can retry for a fresh plan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PlateInkMuted,
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8EF)
@Composable
private fun BackupModelNotePreview() {
    PlateWiseTheme {
        BackupModelNote(
            usedFallback = true,
            modifier = Modifier.padding(20.dp),
        )
    }
}
