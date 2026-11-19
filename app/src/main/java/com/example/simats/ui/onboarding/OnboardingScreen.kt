package com.example.simats.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simats.ui.components.AiSparkleIcon
import com.example.simats.ui.components.ArrowRightIcon
import com.example.simats.ui.components.PeopleCareIcon
import com.example.simats.ui.components.ShieldCheckIcon
import com.example.simats.ui.theme.BackgroundEnd
import com.example.simats.ui.theme.BackgroundMiddle
import com.example.simats.ui.theme.BackgroundStart
import com.example.simats.ui.theme.FallTheme
import com.example.simats.ui.theme.OrbitLineColor
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import com.example.simats.ui.theme.TextPrimary
import com.example.simats.ui.theme.TextSecondary

@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel = remember { OnboardingViewModel() },
    onOnboardingFinished: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val currentData = uiState.currentData
    val isLastPage = uiState.currentPageIndex == (uiState.totalPages - 1)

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
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Fall Detection Analysis",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryBlue,
                )

                Text(
                    text = "Skip",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    color = TextSecondary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { viewModel.onSkip(onOnboardingFinished) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            // Main Content Area
            AnimatedContent(
                targetState = currentData,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "onboarding_content",
            ) { page ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    // Hero Image Card
                    HeroImageCard(
                        pageIndex = uiState.currentPageIndex,
                        badgeTitle = page.badgeTitle,
                        badgeSubtitle = page.badgeSubtitle,
                    )

                    // Text Info
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = page.categoryLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue,
                            letterSpacing = 0.5.sp,
                        )

                        Text(
                            text = page.title,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            lineHeight = 34.sp,
                        )

                        Text(
                            text = page.description,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Normal,
                            color = TextSecondary,
                            lineHeight = 20.sp,
                        )
                    }
                }
            }

            // Bottom Carousel Indicator and Action Button
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                // Carousel Indicator
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(uiState.totalPages) { index ->
                        val isSelected = index == uiState.currentPageIndex
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (isSelected) 24.dp else 6.dp)
                                .background(
                                    color = if (isSelected) PrimaryBlue else OrbitLineColor,
                                    shape = CircleShape,
                                ),
                        )
                    }
                }

                // Action Button (Continue or Get started)
                Button(
                    onClick = { viewModel.onNextPage(onOnboardingFinished) },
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
                            text = if (isLastPage) "Get started" else "Continue",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroImageCard(
    pageIndex: Int,
    badgeTitle: String,
    badgeSubtitle: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(260.dp),
    ) {
        // Hero Illustration Canvas based on page index
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(24.dp),
            color = when (pageIndex) {
                1 -> Color(0xFFEBF4FA)
                2 -> Color(0xFFFBF3EC)
                else -> Color(0xFFF3EDE2)
            },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                when (pageIndex) {
                    1 -> {
                        // Page 02: AI Motion Detection Illustration
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFF8FAFC),
                                    Color(0xFFE2E8F0),
                                    Color(0xFFCBD5E1),
                                ),
                                center = Offset(w * 0.5f, h * 0.3f),
                                radius = w * 0.9f,
                            ),
                        )

                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.7f),
                            topLeft = Offset(w * 0.1f, h * 0.1f),
                            size = Size(w * 0.35f, h * 0.55f),
                            cornerRadius = CornerRadius(16f, 16f),
                        )
                        drawRoundRect(
                            color = Color(0xFF94A3B8).copy(alpha = 0.2f),
                            topLeft = Offset(w * 0.5f, h * 0.55f),
                            size = Size(w * 0.45f, h * 0.25f),
                            cornerRadius = CornerRadius(20f, 20f),
                        )

                        // Standing Figure
                        val headCenter = Offset(w * 0.5f, h * 0.28f)
                        drawCircle(color = Color(0xFF475569), radius = w * 0.05f, center = headCenter)
                        drawRoundRect(
                            color = Color(0xFF334155),
                            topLeft = Offset(w * 0.46f, h * 0.34f),
                            size = Size(w * 0.08f, h * 0.28f),
                            cornerRadius = CornerRadius(12f, 12f),
                        )
                        val leftArm = Path().apply {
                            moveTo(w * 0.46f, h * 0.36f)
                            lineTo(w * 0.36f, h * 0.22f)
                        }
                        drawPath(leftArm, color = Color(0xFF334155), style = Stroke(width = w * 0.035f, cap = StrokeCap.Round))

                        val rightArm = Path().apply {
                            moveTo(w * 0.54f, h * 0.36f)
                            lineTo(w * 0.64f, h * 0.22f)
                        }
                        drawPath(rightArm, color = Color(0xFF334155), style = Stroke(width = w * 0.035f, cap = StrokeCap.Round))

                        drawRoundRect(
                            color = Color(0xFF1E293B),
                            topLeft = Offset(w * 0.465f, h * 0.6f),
                            size = Size(w * 0.03f, h * 0.22f),
                            cornerRadius = CornerRadius(8f, 8f),
                        )
                        drawRoundRect(
                            color = Color(0xFF1E293B),
                            topLeft = Offset(w * 0.505f, h * 0.6f),
                            size = Size(w * 0.03f, h * 0.22f),
                            cornerRadius = CornerRadius(8f, 8f),
                        )

                        // Green AI Motion Box
                        val boxTopLeft = Offset(w * 0.32f, h * 0.16f)
                        val boxSize = Size(w * 0.36f, h * 0.68f)
                        drawRoundRect(
                            color = PulseTeal,
                            topLeft = boxTopLeft,
                            size = boxSize,
                            cornerRadius = CornerRadius(24f, 24f),
                            style = Stroke(width = 2.5.dp.toPx()),
                        )
                    }

                    2 -> {
                        // Page 03: Caregiver Circle / Two People Smiling on Sofa
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFFF7ED),
                                    Color(0xFFFED7AA).copy(alpha = 0.5f),
                                    Color(0xFFE2E8F0),
                                ),
                                center = Offset(w * 0.5f, h * 0.3f),
                                radius = w * 0.9f,
                            ),
                        )

                        // Sofa Base
                        drawRoundRect(
                            color = Color(0xFF94A3B8).copy(alpha = 0.35f),
                            topLeft = Offset(w * 0.15f, h * 0.45f),
                            size = Size(w * 0.7f, h * 0.35f),
                            cornerRadius = CornerRadius(24f, 24f),
                        )

                        // Senior Figure (Left)
                        drawCircle(color = Color(0xFF64748B), radius = w * 0.055f, center = Offset(w * 0.38f, h * 0.32f))
                        drawRoundRect(
                            color = Color(0xFF475569),
                            topLeft = Offset(w * 0.32f, h * 0.39f),
                            size = Size(w * 0.12f, h * 0.25f),
                            cornerRadius = CornerRadius(14f, 14f),
                        )

                        // Caregiver Figure (Right)
                        drawCircle(color = Color(0xFF334155), radius = w * 0.05f, center = Offset(w * 0.62f, h * 0.33f))
                        drawRoundRect(
                            color = Color(0xFF1E293B),
                            topLeft = Offset(w * 0.56f, h * 0.39f),
                            size = Size(w * 0.12f, h * 0.25f),
                            cornerRadius = CornerRadius(14f, 14f),
                        )

                        // Connected Hands Line
                        val handLine = Path().apply {
                            moveTo(w * 0.42f, h * 0.48f)
                            quadraticTo(w * 0.5f, h * 0.52f, w * 0.58f, h * 0.48f)
                        }
                        drawPath(handLine, color = PulseTeal, style = Stroke(width = w * 0.03f, cap = StrokeCap.Round))
                    }

                    else -> {
                        // Page 01: Warm Sunlight Window & Plant
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFFFBEB),
                                    Color(0xFFE2E8F0),
                                    Color(0xFFCBD5E1),
                                ),
                                center = Offset(w * 0.7f, h * 0.3f),
                                radius = w * 0.8f,
                            ),
                        )

                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.6f),
                            topLeft = Offset(w * 0.55f, h * 0.1f),
                            size = Size(w * 0.38f, h * 0.6f),
                            cornerRadius = CornerRadius(16f, 16f),
                        )

                        val tablePath = Path().apply {
                            moveTo(0f, h * 0.7f)
                            lineTo(w, h * 0.75f)
                            lineTo(w, h)
                            lineTo(0f, h)
                            close()
                        }
                        drawPath(
                            path = tablePath,
                            color = Color(0xFFD97706).copy(alpha = 0.15f),
                        )

                        drawCircle(
                            color = Color(0xFFB45309).copy(alpha = 0.4f),
                            radius = w * 0.08f,
                            center = Offset(w * 0.28f, h * 0.65f),
                        )
                        drawCircle(
                            color = Color(0xFF15803D).copy(alpha = 0.35f),
                            radius = w * 0.12f,
                            center = Offset(w * 0.25f, h * 0.48f),
                        )
                        drawCircle(
                            color = Color(0xFF16A34A).copy(alpha = 0.3f),
                            radius = w * 0.1f,
                            center = Offset(w * 0.35f, h * 0.52f),
                        )

                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.08f),
                                ),
                            ),
                        )
                    }
                }
            }
        }

        // Overlay Badge
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
                .fillMaxWidth(0.92f),
            shape = RoundedCornerShape(16.dp),
            color = Color.White.copy(alpha = 0.95f),
            shadowElevation = 4.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFDCFCE7),
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        when (pageIndex) {
                            1 -> AiSparkleIcon(modifier = Modifier.size(20.dp), color = PulseTeal)
                            2 -> PeopleCareIcon(modifier = Modifier.size(20.dp), color = PulseTeal)
                            else -> ShieldCheckIcon(modifier = Modifier.size(20.dp), color = PulseTeal)
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = badgeTitle,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                    )
                    Text(
                        text = badgeSubtitle,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun OnboardingScreenPreview() {
    FallTheme {
        OnboardingScreen()
    }
}
