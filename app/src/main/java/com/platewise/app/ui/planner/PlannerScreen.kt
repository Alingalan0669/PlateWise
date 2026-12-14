package com.platewise.app.ui.planner

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.platewise.app.R
import com.platewise.app.domain.formatDigits
import com.platewise.app.domain.formatPeso
import com.platewise.app.ui.components.AppTextField
import com.platewise.app.ui.components.ChoiceChip
import com.platewise.app.ui.components.PrimaryButton
import com.platewise.app.ui.theme.CardShape
import com.platewise.app.ui.theme.ChipShape
import com.platewise.app.ui.theme.FieldShape
import com.platewise.app.ui.theme.PlateBorder
import com.platewise.app.ui.theme.PlateGreen
import com.platewise.app.ui.theme.PlateGreenTint
import com.platewise.app.ui.theme.PlateInkMuted
import com.platewise.app.ui.theme.PlateInkSoft
import com.platewise.app.ui.theme.PlateOrange
import com.platewise.app.ui.theme.PlateOrangeTint
import com.platewise.app.ui.theme.PlateWiseTheme

/**
 * Planner form. Stateless on purpose: the ViewModel owns [state], and every
 * action is passed in, which keeps previews and tests simple.
 */
@Composable
fun PlannerScreen(
    state: PlannerUiState,
    onBudgetChanged: (String) -> Unit,
    onClearBudget: () -> Unit,
    onSelectPreset: (Int) -> Unit,
    onAdjustBudget: (Int) -> Unit,
    onSelectDays: (Int) -> Unit,
    onAdjustPeople: (Int) -> Unit,
    onAvoidChanged: (String) -> Unit,
    onGenerate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            PlannerHeader()
            Spacer(Modifier.height(24.dp))

            Text(
                text = "Weekly food budget",
                style = MaterialTheme.typography.labelMedium,
                color = PlateInkMuted,
                modifier = Modifier.padding(start = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
            BudgetField(
                digits = state.budgetDigits,
                onValueChange = onBudgetChanged,
                onClear = onClearBudget,
            )
            Spacer(Modifier.height(12.dp))
            BudgetPresetRow(
                selectedPhp = state.selectedPresetPhp,
                onSelect = onSelectPreset,
            )
            Spacer(Modifier.height(12.dp))
            BudgetStepRow(
                budgetPhp = state.budgetPhp,
                onAdjust = onAdjustBudget,
            )

            state.helperText?.let { helper ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = helper,
                    style = MaterialTheme.typography.bodySmall,
                    color = PlateGreen,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            if (state.showLowBudgetNote) {
                Spacer(Modifier.height(10.dp))
                LowBudgetNote()
            }

            Spacer(Modifier.height(28.dp))
            SectionLabel("How many days?")
            Spacer(Modifier.height(10.dp))
            DaysRow(selectedDays = state.days, onSelect = onSelectDays)

            Spacer(Modifier.height(28.dp))
            SectionLabel("People")
            Spacer(Modifier.height(10.dp))
            PeopleCounter(
                people = state.people,
                canDecrease = state.canDecreasePeople,
                canIncrease = state.canIncreasePeople,
                onAdjust = onAdjustPeople,
            )

            Spacer(Modifier.height(28.dp))
            AppTextField(
                value = state.avoidFoods,
                onValueChange = onAvoidChanged,
                label = "Foods to avoid (optional)",
                placeholder = "e.g. pork, shrimp, peanuts",
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
                helper = "Separate items with commas. These are passed to Gemini.",
            )
            Spacer(Modifier.height(24.dp))
        }

        PrimaryButton(
            text = "Generate My Plan",
            onClick = onGenerate,
            enabled = state.canGenerate,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun PlannerHeader() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(R.drawable.app_icon_platewise),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = "PlateWise",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Plan your week",
                style = MaterialTheme.typography.bodySmall,
                color = PlateInkMuted,
            )
        }
    }
}

/**
 * Large peso input. [digits] holds micro-digits only; commas are drawn by
 * [PesoVisualTransformation], so validation never has to strip commas.
 */
@Composable
fun BudgetField(
    digits: String,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = digits,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        shape = FieldShape,
        textStyle = MaterialTheme.typography.displaySmall.copy(
            color = MaterialTheme.colorScheme.onSurface,
        ),
        placeholder = {
            Text(
                text = "0",
                style = MaterialTheme.typography.displaySmall,
                color = PlateInkSoft.copy(alpha = 0.55f),
            )
        },
        prefix = {
            Text(
                text = "₱",
                style = MaterialTheme.typography.headlineSmall,
                color = PlateGreen,
            )
        },
        trailingIcon = if (digits.isNotEmpty()) {
            {
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear budget",
                        tint = PlateInkMuted,
                    )
                }
            }
        } else {
            null
        },
        visualTransformation = PesoVisualTransformation,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done,
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            cursorColor = MaterialTheme.colorScheme.primary,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = PlateBorder,
            focusedPrefixColor = PlateGreen,
            unfocusedPrefixColor = PlateGreen,
            focusedPlaceholderColor = PlateInkSoft,
            unfocusedPlaceholderColor = PlateInkSoft,
        ),
    )
}

/** Adds thousands separators without changing the raw digits in state. */
object PesoVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val original = text.text
        val formatted = formatDigits(original)
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                if (original.isEmpty()) return 0
                val target = offset.coerceIn(0, original.length)
                if (target == 0) return 0
                var seen = 0
                formatted.forEachIndexed { index, char ->
                    if (char.isDigit()) {
                        seen++
                        if (seen == target) return index + 1
                    }
                }
                return formatted.length
            }

            override fun transformedToOriginal(offset: Int): Int {
                val target = offset.coerceIn(0, formatted.length)
                return formatted.substring(0, target).count { it.isDigit() }
            }
        }
        return TransformedText(AnnotatedString(formatted), mapping)
    }
}

@Composable
private fun BudgetPresetRow(
    selectedPhp: Int?,
    onSelect: (Int) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BUDGET_PRESETS.forEach { preset ->
            ChoiceChip(
                text = formatPeso(preset),
                selected = selectedPhp == preset,
                onClick = { onSelect(preset) },
                modifier = Modifier.weight(1f),
                showCheck = false,
            )
        }
    }
}

@Composable
private fun BudgetStepRow(
    budgetPhp: Int,
    onAdjust: (Int) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BudgetStepButton(
            text = "− ${formatPeso(BUDGET_STEP_PHP)}",
            enabled = budgetPhp > 0,
            onClick = { onAdjust(-BUDGET_STEP_PHP) },
            modifier = Modifier.weight(1f),
        )
        BudgetStepButton(
            text = "+ ${formatPeso(BUDGET_STEP_PHP)}",
            enabled = true,
            onClick = { onAdjust(BUDGET_STEP_PHP) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun BudgetStepButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = ChipShape,
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = PlateGreen,
            disabledContentColor = PlateInkSoft,
        ),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (enabled) PlateGreen.copy(alpha = 0.45f) else PlateBorder,
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun DaysRow(
    selectedDays: Int,
    onSelect: (Int) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DAY_OPTIONS.forEach { days ->
            ChoiceChip(
                text = "$days days",
                selected = selectedDays == days,
                onClick = { onSelect(days) },
                modifier = Modifier.weight(1f),
                showCheck = false,
            )
        }
    }
}

@Composable
private fun PeopleCounter(
    people: Int,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onAdjust: (Int) -> Unit,
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "How many are eating?",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Quantities are scaled for everyone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PlateInkMuted,
                )
            }
            RoundStepButton(
                icon = Icons.Rounded.Remove,
                contentDescription = "Fewer people",
                enabled = canDecrease,
                onClick = { onAdjust(-1) },
            )
            Text(
                text = people.toString(),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 50.dp),
            )
            RoundStepButton(
                icon = Icons.Rounded.Add,
                contentDescription = "More people",
                enabled = canIncrease,
                onClick = { onAdjust(1) },
            )
        }
    }
}

@Composable
private fun RoundStepButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (enabled) PlateGreenTint else PlateBorder.copy(alpha = 0.45f),
        modifier = Modifier.size(48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) PlateGreen else PlateInkSoft,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 4.dp),
    )
}

@Composable
private fun LowBudgetNote() {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = PlateOrangeTint,
        modifier = Modifier.fillMaxWidth(),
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
            Text(
                text = "Under ₱20 per person per day. Meals will be simple but still filling.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8EF, heightDp = 900)
@Composable
private fun PlannerScreenPreview() {
    PlateWiseTheme {
        PlannerScreen(
            state = PlannerUiState(
                budgetDigits = "1500",
                days = 7,
                people = 2,
                avoidFoods = "pork, shrimp",
                settingsLoaded = true,
            ),
            onBudgetChanged = {},
            onClearBudget = {},
            onSelectPreset = {},
            onAdjustBudget = {},
            onSelectDays = {},
            onAdjustPeople = {},
            onAvoidChanged = {},
            onGenerate = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8EF)
@Composable
private fun BudgetFieldPreview() {
    PlateWiseTheme {
        Column(modifier = Modifier.padding(20.dp)) {
            BudgetField(digits = "1250", onValueChange = {}, onClear = {})
            Spacer(Modifier.height(8.dp))
            Text(
                text = "≈ ₱89 per day for 7 days",
                style = MaterialTheme.typography.bodySmall,
                color = PlateGreen,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8EF)
@Composable
private fun LowBudgetNotePreview() {
    PlateWiseTheme {
        Box(modifier = Modifier.padding(20.dp).background(Color.Transparent)) {
            LowBudgetNote()
        }
    }
}
