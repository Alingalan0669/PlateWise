package com.platewise.app.ui.welcome

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.platewise.app.R
import com.platewise.app.ui.components.PrimaryButton
import com.platewise.app.ui.components.WhiteSystemBarIcons
import com.platewise.app.ui.theme.PhotoOverlayTop
import com.platewise.app.ui.theme.PlateOrange
import com.platewise.app.ui.theme.PlateWhite
import com.platewise.app.ui.theme.PlateWiseTheme

/**
 * Full-bleed welcome screen. The photo is a local drawable; the gradient keeps
 * the headline and button readable on any part of the image.
 */
@Composable
fun WelcomeScreen(
    onGetStarted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    WhiteSystemBarIcons()

    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.img_platewise_welcome),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to PhotoOverlayTop.copy(alpha = 0.72f),
                        0.32f to PhotoOverlayTop.copy(alpha = 0.12f),
                        0.58f to PhotoOverlayTop.copy(alpha = 0.28f),
                        1f to Color(0xF2101A13),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Surface(
                shape = CircleShape,
                color = PlateWhite,
                shadowElevation = 10.dp,
                modifier = Modifier.size(88.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.app_icon_platewise),
                    contentDescription = "PlateWise logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .padding(6.dp)
                        .clip(CircleShape),
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = "Eat well.\nSpend wise.",
                style = MaterialTheme.typography.displayLarge,
                color = PlateWhite,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "A week of Filipino meals planned around your budget, " +
                    "with a grocery list you can actually afford.",
                style = MaterialTheme.typography.bodyLarge,
                color = PlateWhite.copy(alpha = 0.86f),
                modifier = Modifier.fillMaxWidth(0.92f),
            )
            Spacer(Modifier.height(28.dp))
            PrimaryButton(
                text = "Get Started",
                onClick = onGetStarted,
                containerColor = PlateOrange,
                contentColor = PlateWhite,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "No sign-up needed. Your plan stays on this phone.",
                style = MaterialTheme.typography.bodySmall,
                color = PlateWhite.copy(alpha = 0.72f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF101A13, heightDp = 800)
@Composable
private fun WelcomeScreenPreview() {
    PlateWiseTheme {
        WelcomeScreen(onGetStarted = {})
    }
}
