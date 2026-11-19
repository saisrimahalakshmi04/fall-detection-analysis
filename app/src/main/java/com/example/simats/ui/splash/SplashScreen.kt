package com.example.simats.ui.splash

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.ui.components.ArrowRightIcon
import com.example.simats.ui.components.DiamondHeartIcon
import com.example.simats.ui.components.EcgPulseIcon
import com.example.simats.ui.components.LocationPinIcon
import com.example.simats.ui.components.ShieldCheckIcon
import com.example.simats.ui.theme.BackgroundEnd
import com.example.simats.ui.theme.BackgroundMiddle
import com.example.simats.ui.theme.BackgroundStart
import com.example.simats.ui.theme.FallTheme
import com.example.simats.ui.theme.OrbitLineColor
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import com.example.simats.ui.theme.TagBackground
import com.example.simats.ui.theme.TextMuted
import com.example.simats.ui.theme.TextPrimary
import com.example.simats.ui.theme.TextSecondary
import com.example.simats.ui.theme.TextTeal

@Composable
fun SplashScreen(
    viewModel: SplashViewModel = remember { SplashViewModel() },
    onGetStarted: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        BackgroundStart,
                        BackgroundMiddle,
                        BackgroundEnd,
                    ),
                ),
            )
            .systemBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Section: Tag Badge
            TagBadge(tagText = uiState.tagText)

            // Center Graphic Section
            GraphicSection()

            // Text Info Section
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = uiState.title,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                    lineHeight = 36.sp,
                )

                Text(
                    text = uiState.subtitle,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp,
                )

                Text(
                    text = uiState.tagline,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextTeal,
                    textAlign = TextAlign.Center,
                )
            }

            // Bottom Section: Action Button and Footer
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = { viewModel.onGetStartedClicked(onGetStarted) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryBlue,
                    ),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 2.dp,
                    ),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        ArrowRightIcon(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = uiState.buttonText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }

                Text(
                    text = uiState.footerText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun TagBadge(tagText: String) {
    Surface(
        shape = CircleShape,
        color = TagBackground,
        modifier = Modifier.padding(top = 16.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LocationPinIcon(
                modifier = Modifier.size(14.dp),
                color = PrimaryBlue,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = tagText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = PrimaryBlue,
                letterSpacing = 0.5.sp,
            )
        }
    }
}

@Composable
private fun GraphicSection(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(260.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Subtle Orbit Circle
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2.3f
            drawCircle(
                color = OrbitLineColor,
                radius = radius,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }

        // Central white elevated circle with shield icon
        Surface(
            modifier = Modifier.size(96.dp),
            shape = CircleShape,
            color = Color.White,
            shadowElevation = 8.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                ShieldCheckIcon(
                    modifier = Modifier.size(48.dp),
                    color = PrimaryBlue,
                )
            }
        }

        // Top-Right Orbit Badge (Pulse/ECG)
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-24).dp, y = 32.dp)
                .size(44.dp),
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            shadowElevation = 6.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                EcgPulseIcon(
                    modifier = Modifier.size(22.dp),
                    color = PulseTeal,
                )
            }
        }

        // Bottom-Left Orbit Badge (Diamond / Heart)
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = 24.dp, y = (-32).dp)
                .size(38.dp),
            shape = RoundedCornerShape(10.dp),
            color = Color.White,
            shadowElevation = 6.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                DiamondHeartIcon(
                    modifier = Modifier.size(18.dp),
                    color = PrimaryBlue,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun SplashScreenPreview() {
    FallTheme {
        SplashScreen()
    }
}
