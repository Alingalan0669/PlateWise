package com.platewise.app.ui.loading

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.platewise.app.data.remote.GeminiError
import com.platewise.app.data.remote.GeminiErrorKind
import com.platewise.app.ui.components.PrimaryButton
import com.platewise.app.ui.plan.GenerationPhase
import com.platewise.app.ui.plan.LoadingUiState
import com.platewise.app.ui.theme.CardShape
import com.platewise.app.ui.theme.PlateGreen
import com.platewise.app.ui.theme.PlateGreenTint
import com.platewise.app.ui.theme.PlateInkMuted
import com.platewise.app.ui.theme.PlateOrange
import com.platewise.app.ui.theme.PlateRed
import com.platewise.app.ui.theme.PlateRedTint
import com.platewise.app.ui.theme.PlateWhite
import com.platewise.app.ui.theme.PlateWiseTheme

/**
 * Real loading screen. It shows the chunk label ("Week 2 of 4"), keeps finished
 * days when a later chunk fails, and cancels safely through the button or Back.
 */
@Composable
fun LoadingScreen(
    state: LoadingUiState,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onOpenDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onCancel() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedPlate()
            Spacer(Modifier.height(28.dp))

            when (state.phase) {
                GenerationPhase.WAITING_RETRY -> RetryContent(state = state, onRetry = onRetry)
                GenerationPhase.FAILED -> FailedContent(state = state, onBack = onCancel)
                GenerationPhase.SAVING -> StatusContent(
                    title = "Saving your plan...",
                    message = "Almost there. Your plan will stay on this phone.",
                    label = state.progressLabel,
                )
                GenerationPhase.DONE -> StatusContent(
                    title = "Your plan is ready",
                    message = "Opening it now...",
                    label = state.progressLabel,
                )
                else -> StatusContent(
                    title = "Cooking up your plan...",
                    message = when {
                        state.isStrictRetry ->
                            "${state.progressLabel} is over budget. Trying cheaper meals..."
                        state.completedDays > 0 ->
                            "Keeping the ${state.completedDays} days already finished."
                        else -> "Matching Filipino meals to your budget."
                    },
                    label = state.progressLabel,
                )
            }

            if (state.phase != GenerationPhase.DONE && state.phase != GenerationPhase.FAILED) {
                Spacer(Modifier.height(28.dp))
                OutlinedButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(percent = 50),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(text = "Cancel")
                }
            }

            Spacer(Modifier.height(20.dp))
            TextButton(onClick = onOpenDemo) {
                Text(
                    text = "Demo: view a sample plan",
                    style = MaterialTheme.typography.labelMedium,
                    color = PlateOrange,
                )
            }
        }
    }
}

@Composable
private fun StatusContent(
    title: String,
    message: String,
    label: String,
) {
    if (label.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(percent = 50),
            color = PlateGreenTint,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = PlateGreen,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
    }
    Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(10.dp))
    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = PlateInkMuted,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun RetryContent(
    state: LoadingUiState,
    onRetry: () -> Unit,
) {
    Surface(
        shape = CardShape,
        color = PlateRedTint,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "${state.failedChunkLabel ?: "This week"} needs a retry",
                style = MaterialTheme.typography.titleMedium,
                color = PlateRed,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = state.error?.message ?: "Please try this week again.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (state.completedDays > 0) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "The first ${state.completedDays} days are safe. " +
                        "Only ${state.failedChunkLabel ?: "this week"} is fetched again.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PlateInkMuted,
                )
            }
        }
    }
    Spacer(Modifier.height(18.dp))
    PrimaryButton(
        text = "Retry ${state.failedChunkLabel ?: "this week"}",
        onClick = onRetry,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun FailedContent(
    state: LoadingUiState,
    onBack: () -> Unit,
) {
    Surface(
        shape = CardShape,
        color = PlateRedTint,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "We could not finish this plan",
                style = MaterialTheme.typography.titleMedium,
                color = PlateRed,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = state.error?.message ?: GeminiError(GeminiErrorKind.UNKNOWN).message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
    Spacer(Modifier.height(18.dp))
    PrimaryButton(
        text = "Back to planner",
        onClick = onBack,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun AnimatedPlate() {
    val transition = rememberInfiniteTransition(label = "plate")
    val scale by transition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "plate-scale",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(164.dp),
    ) {
        CircularProgressIndicator(
            color = PlateGreen.copy(alpha = 0.35f),
            strokeWidth = 3.dp,
            modifier = Modifier.fillMaxSize(),
        )
        Surface(
            shape = CircleShape,
            color = PlateWhite,
            shadowElevation = 12.dp,
            modifier = Modifier.size(118.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Restaurant,
                    contentDescription = null,
                    tint = PlateGreen,
                    modifier = Modifier
                        .size(54.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        },
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8EF, heightDp = 800)
@Composable
private fun LoadingScreenGeneratingPreview() {
    PlateWiseTheme {
        LoadingScreen(
            state = LoadingUiState(
                phase = GenerationPhase.GENERATING,
                totalChunks = 4,
                completedDays = 14,
                targetDays = 30,
                progressLabel = "Week 3 of 4",
            ),
            onRetry = {},
            onCancel = {},
            onOpenDemo = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8EF, heightDp = 800)
@Composable
private fun LoadingScreenRetryPreview() {
    PlateWiseTheme {
        LoadingScreen(
            state = LoadingUiState(
                phase = GenerationPhase.WAITING_RETRY,
                totalChunks = 2,
                completedDays = 7,
                targetDays = 14,
                progressLabel = "Week 2 of 2",
                failedChunkLabel = "Week 2 of 2",
                error = GeminiError(GeminiErrorKind.OFFLINE),
            ),
            onRetry = {},
            onCancel = {},
            onOpenDemo = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8EF, heightDp = 800)
@Composable
private fun AnimatedPlatePreview() {
    PlateWiseTheme {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(32.dp),
        ) {
            AnimatedPlate()
        }
    }
}
