package com.example.simats.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import com.example.simats.ui.theme.TextSecondary

@Composable
fun ShieldCheckIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val strokeWidth = width * 0.08f

        val shieldPath = Path().apply {
            moveTo(width * 0.5f, height * 0.08f)
            cubicTo(width * 0.82f, height * 0.12f, width * 0.88f, height * 0.25f, width * 0.88f, height * 0.48f)
            cubicTo(width * 0.88f, height * 0.72f, width * 0.62f, height * 0.88f, width * 0.5f, height * 0.94f)
            cubicTo(width * 0.38f, height * 0.88f, width * 0.12f, height * 0.72f, width * 0.12f, height * 0.48f)
            cubicTo(width * 0.12f, height * 0.25f, width * 0.18f, height * 0.05f, width * 0.5f, height * 0.08f)
            close()
        }
        drawPath(
            path = shieldPath,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        val checkPath = Path().apply {
            moveTo(width * 0.35f, height * 0.49f)
            lineTo(width * 0.46f, height * 0.60f)
            lineTo(width * 0.65f, height * 0.41f)
        }
        drawPath(
            path = checkPath,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun EcgPulseIcon(
    modifier: Modifier = Modifier,
    color: Color = PulseTeal,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        val path = Path().apply {
            moveTo(w * 0.1f, h * 0.5f)
            lineTo(w * 0.3f, h * 0.5f)
            lineTo(w * 0.4f, h * 0.25f)
            lineTo(w * 0.52f, h * 0.75f)
            lineTo(w * 0.64f, h * 0.35f)
            lineTo(w * 0.72f, h * 0.5f)
            lineTo(w * 0.9f, h * 0.5f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun DiamondHeartIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.15f)
            lineTo(w * 0.85f, h * 0.45f)
            lineTo(w * 0.5f, h * 0.85f)
            lineTo(w * 0.15f, h * 0.45f)
            close()
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun LocationPinIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        val pinPath = Path().apply {
            addOval(Rect(w * 0.15f, h * 0.15f, w * 0.85f, h * 0.85f))
        }
        drawPath(
            path = pinPath,
            color = color,
            style = Stroke(width = strokeWidth),
        )
        drawCircle(
            color = color,
            radius = w * 0.12f,
            center = Offset(w * 0.5f, h * 0.5f),
        )
    }
}

@Composable
fun ArrowRightIcon(
    modifier: Modifier = Modifier,
    color: Color = Color.White,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        val path = Path().apply {
            moveTo(w * 0.2f, h * 0.5f)
            lineTo(w * 0.8f, h * 0.5f)
            moveTo(w * 0.55f, h * 0.25f)
            lineTo(w * 0.8f, h * 0.5f)
            lineTo(w * 0.55f, h * 0.75f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun ArrowLeftIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        val path = Path().apply {
            moveTo(w * 0.8f, h * 0.5f)
            lineTo(w * 0.2f, h * 0.5f)
            moveTo(w * 0.45f, h * 0.25f)
            lineTo(w * 0.2f, h * 0.5f)
            lineTo(w * 0.45f, h * 0.75f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun AiSparkleIcon(
    modifier: Modifier = Modifier,
    color: Color = PulseTeal,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.1f)
            quadraticTo(w * 0.5f, h * 0.5f, w * 0.9f, h * 0.5f)
            quadraticTo(w * 0.5f, h * 0.5f, w * 0.5f, h * 0.9f)
            quadraticTo(w * 0.5f, h * 0.5f, w * 0.1f, h * 0.5f)
            quadraticTo(w * 0.5f, h * 0.5f, w * 0.5f, h * 0.1f)
            close()
        }
        drawPath(
            path = path,
            color = color,
            style = Fill,
        )
    }
}

@Composable
fun PeopleCareIcon(
    modifier: Modifier = Modifier,
    color: Color = PulseTeal,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        drawCircle(
            color = color,
            radius = w * 0.11f,
            center = Offset(w * 0.35f, h * 0.3f),
            style = Stroke(width = strokeWidth),
        )
        val body1 = Path().apply {
            moveTo(w * 0.15f, h * 0.75f)
            cubicTo(w * 0.15f, h * 0.55f, w * 0.55f, h * 0.55f, w * 0.55f, h * 0.75f)
        }
        drawPath(path = body1, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))

        drawCircle(
            color = color,
            radius = w * 0.11f,
            center = Offset(w * 0.65f, h * 0.3f),
            style = Stroke(width = strokeWidth),
        )
        val body2 = Path().apply {
            moveTo(w * 0.45f, h * 0.75f)
            cubicTo(w * 0.45f, h * 0.55f, w * 0.85f, h * 0.55f, w * 0.85f, h * 0.75f)
        }
        drawPath(path = body2, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
    }
}

@Composable
fun MailIcon(
    modifier: Modifier = Modifier,
    color: Color = TextSecondary,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        val rectPath = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(w * 0.1f, h * 0.2f, w * 0.9f, h * 0.8f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                ),
            )
        }
        drawPath(path = rectPath, color = color, style = Stroke(width = strokeWidth))

        val flapPath = Path().apply {
            moveTo(w * 0.12f, h * 0.24f)
            lineTo(w * 0.5f, h * 0.52f)
            lineTo(w * 0.88f, h * 0.24f)
        }
        drawPath(path = flapPath, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun EyeOffIcon(
    modifier: Modifier = Modifier,
    color: Color = TextSecondary,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        val eyePath = Path().apply {
            moveTo(w * 0.15f, h * 0.5f)
            quadraticTo(w * 0.5f, h * 0.2f, w * 0.85f, h * 0.5f)
            quadraticTo(w * 0.5f, h * 0.8f, w * 0.15f, h * 0.5f)
        }
        drawPath(path = eyePath, color = color, style = Stroke(width = strokeWidth))
        drawCircle(color = color, radius = w * 0.1f, center = Offset(w * 0.5f, h * 0.5f))

        val slash = Path().apply {
            moveTo(w * 0.2f, h * 0.2f)
            lineTo(w * 0.8f, h * 0.8f)
        }
        drawPath(path = slash, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
    }
}

@Composable
fun AppleIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val appleBody = Path().apply {
            moveTo(w * 0.5f, h * 0.25f)
            cubicTo(w * 0.6f, h * 0.25f, w * 0.7f, h * 0.3f, w * 0.75f, h * 0.38f)
            cubicTo(w * 0.68f, h * 0.42f, w * 0.68f, h * 0.58f, w * 0.75f, h * 0.65f)
            cubicTo(w * 0.7f, h * 0.75f, w * 0.62f, h * 0.88f, w * 0.52f, h * 0.88f)
            cubicTo(w * 0.46f, h * 0.88f, w * 0.42f, h * 0.82f, w * 0.36f, h * 0.82f)
            cubicTo(w * 0.3f, h * 0.82f, w * 0.25f, h * 0.88f, w * 0.2f, h * 0.88f)
            cubicTo(w * 0.1f, h * 0.88f, w * 0.05f, h * 0.72f, w * 0.05f, h * 0.55f)
            cubicTo(w * 0.05f, h * 0.38f, w * 0.18f, h * 0.25f, w * 0.32f, h * 0.25f)
            cubicTo(w * 0.4f, h * 0.25f, w * 0.45f, h * 0.28f, w * 0.5f, h * 0.25f)
            close()
        }
        drawPath(path = appleBody, color = color, style = Fill)

        val leaf = Path().apply {
            moveTo(w * 0.5f, h * 0.22f)
            quadraticTo(w * 0.52f, h * 0.12f, w * 0.6f, h * 0.1f)
            quadraticTo(w * 0.62f, h * 0.2f, w * 0.5f, h * 0.22f)
        }
        drawPath(path = leaf, color = color, style = Fill)
    }
}

@Composable
fun CalendarIcon(
    modifier: Modifier = Modifier,
    color: Color = TextSecondary,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        val rectPath = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(w * 0.12f, h * 0.22f, w * 0.88f, h * 0.88f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                ),
            )
        }
        drawPath(path = rectPath, color = color, style = Stroke(width = strokeWidth))

        drawLine(color = color, start = Offset(w * 0.32f, h * 0.12f), end = Offset(w * 0.32f, h * 0.28f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.68f, h * 0.12f), end = Offset(w * 0.68f, h * 0.28f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.12f, h * 0.42f), end = Offset(w * 0.88f, h * 0.42f), strokeWidth = strokeWidth)
    }
}

@Composable
fun PhoneIcon(
    modifier: Modifier = Modifier,
    color: Color = TextSecondary,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        val path = Path().apply {
            moveTo(w * 0.22f, h * 0.25f)
            cubicTo(w * 0.22f, h * 0.18f, w * 0.32f, h * 0.18f, w * 0.38f, h * 0.28f)
            lineTo(w * 0.45f, h * 0.4f)
            cubicTo(w * 0.5f, h * 0.48f, w * 0.42f, h * 0.55f, w * 0.38f, h * 0.62f)
            cubicTo(w * 0.45f, h * 0.72f, w * 0.55f, h * 0.82f, w * 0.65f, h * 0.88f)
            cubicTo(w * 0.72f, h * 0.82f, w * 0.78f, h * 0.75f, w * 0.86f, h * 0.82f)
            lineTo(w * 0.95f, h * 0.9f)
            cubicTo(w * 1.02f, h * 0.98f, w * 0.95f, h * 1.08f, w * 0.88f, h * 1.08f)
            cubicTo(w * 0.52f, h * 1.08f, w * 0.12f, h * 0.68f, w * 0.12f, h * 0.32f)
            close()
        }
        drawPath(path = path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun DropdownArrowIcon(
    modifier: Modifier = Modifier,
    color: Color = TextSecondary,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        val path = Path().apply {
            moveTo(w * 0.25f, h * 0.38f)
            lineTo(w * 0.5f, h * 0.65f)
            lineTo(w * 0.75f, h * 0.38f)
        }
        drawPath(path = path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun BluetoothIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        val path = Path().apply {
            moveTo(w * 0.35f, h * 0.3f)
            lineTo(w * 0.65f, h * 0.5f)
            lineTo(w * 0.5f, h * 0.15f)
            lineTo(w * 0.5f, h * 0.85f)
            lineTo(w * 0.65f, h * 0.5f)
            lineTo(w * 0.35f, h * 0.7f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun WatchDeviceIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        drawRoundRect(
            color = color.copy(alpha = 0.3f),
            topLeft = Offset(w * 0.36f, h * 0.08f),
            size = Size(w * 0.28f, h * 0.2f),
            cornerRadius = CornerRadius(8f, 8f),
        )
        drawRoundRect(
            color = color.copy(alpha = 0.3f),
            topLeft = Offset(w * 0.36f, h * 0.72f),
            size = Size(w * 0.28f, h * 0.2f),
            cornerRadius = CornerRadius(8f, 8f),
        )

        val rectPath = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(w * 0.24f, h * 0.24f, w * 0.76f, h * 0.76f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
                ),
            )
        }
        drawPath(path = rectPath, color = color, style = Stroke(width = strokeWidth))
        drawCircle(color = color, radius = w * 0.08f, center = Offset(w * 0.5f, h * 0.5f))
    }
}

@Composable
fun CheckCircleIcon(
    modifier: Modifier = Modifier,
    color: Color = PulseTeal,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawCircle(color = color, radius = w * 0.45f, center = Offset(w * 0.5f, h * 0.5f))

        val checkPath = Path().apply {
            moveTo(w * 0.32f, h * 0.5f)
            lineTo(w * 0.45f, h * 0.65f)
            lineTo(w * 0.68f, h * 0.38f)
        }
        drawPath(
            path = checkPath,
            color = Color.White,
            style = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun BellIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        val path = Path().apply {
            moveTo(w * 0.3f, h * 0.4f)
            cubicTo(w * 0.3f, h * 0.2f, w * 0.7f, h * 0.2f, w * 0.7f, h * 0.4f)
            lineTo(w * 0.82f, h * 0.68f)
            lineTo(w * 0.18f, h * 0.68f)
            close()
        }
        drawPath(path = path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color = color, radius = w * 0.08f, center = Offset(w * 0.5f, h * 0.82f))
    }
}

@Composable
fun VideoCameraIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        val rectPath = Path().apply {
            addRoundRect(RoundRect(Rect(w * 0.1f, h * 0.25f, w * 0.65f, h * 0.75f), CornerRadius(w * 0.08f, w * 0.08f)))
        }
        drawPath(path = rectPath, color = color, style = Stroke(width = strokeWidth))

        val lensPath = Path().apply {
            moveTo(w * 0.65f, h * 0.4f)
            lineTo(w * 0.9f, h * 0.28f)
            lineTo(w * 0.9f, h * 0.72f)
            lineTo(w * 0.65f, h * 0.6f)
            close()
        }
        drawPath(path = lensPath, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun ClockHistoryIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        drawCircle(color = color, radius = w * 0.4f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = strokeWidth))

        val clockHands = Path().apply {
            moveTo(w * 0.5f, h * 0.25f)
            lineTo(w * 0.5f, h * 0.5f)
            lineTo(w * 0.68f, h * 0.5f)
        }
        drawPath(path = clockHands, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun BarChartIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        drawLine(color = color, start = Offset(w * 0.22f, h * 0.8f), end = Offset(w * 0.22f, h * 0.5f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.5f, h * 0.8f), end = Offset(w * 0.5f, h * 0.25f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.78f, h * 0.8f), end = Offset(w * 0.78f, h * 0.38f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
    }
}

@Composable
fun PillIcon(
    modifier: Modifier = Modifier,
    color: Color = PulseTeal,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val path = Path().apply {
            moveTo(w * 0.25f, h * 0.75f)
            lineTo(w * 0.75f, h * 0.25f)
        }
        drawPath(path = path, color = color, style = Stroke(width = w * 0.32f, cap = StrokeCap.Round))
    }
}

@Composable
fun HomeIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        val path = Path().apply {
            moveTo(w * 0.15f, h * 0.85f)
            lineTo(w * 0.15f, h * 0.45f)
            lineTo(w * 0.5f, h * 0.18f)
            lineTo(w * 0.85f, h * 0.45f)
            lineTo(w * 0.85f, h * 0.85f)
            close()
        }
        drawPath(path = path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun UserCircleIcon(
    modifier: Modifier = Modifier,
    color: Color = TextSecondary,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        drawCircle(color = color, radius = w * 0.15f, center = Offset(w * 0.5f, h * 0.32f), style = Stroke(width = strokeWidth))
        val bodyPath = Path().apply {
            moveTo(w * 0.2f, h * 0.82f)
            cubicTo(w * 0.2f, h * 0.6f, w * 0.8f, h * 0.6f, w * 0.8f, h * 0.82f)
        }
        drawPath(path = bodyPath, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
    }
}

@Composable
fun FullscreenExpandIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        val pathTL = Path().apply {
            moveTo(w * 0.15f, h * 0.4f)
            lineTo(w * 0.15f, h * 0.15f)
            lineTo(w * 0.4f, h * 0.15f)
        }
        drawPath(path = pathTL, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))

        val pathTR = Path().apply {
            moveTo(w * 0.6f, h * 0.15f)
            lineTo(w * 0.85f, h * 0.15f)
            lineTo(w * 0.85f, h * 0.4f)
        }
        drawPath(path = pathTR, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))

        val pathBL = Path().apply {
            moveTo(w * 0.15f, h * 0.6f)
            lineTo(w * 0.15f, h * 0.85f)
            lineTo(w * 0.4f, h * 0.85f)
        }
        drawPath(path = pathBL, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))

        val pathBR = Path().apply {
            moveTo(w * 0.6f, h * 0.85f)
            lineTo(w * 0.85f, h * 0.85f)
            lineTo(w * 0.6f, h * 0.6f)
        }
        drawPath(path = pathBR, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun WifiSignalIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        val arc1 = Path().apply {
            addArc(Rect(w * 0.15f, h * 0.2f, w * 0.85f, h * 0.9f), 220f, 100f)
        }
        drawPath(path = arc1, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))

        val arc2 = Path().apply {
            addArc(Rect(w * 0.32f, h * 0.4f, w * 0.68f, h * 0.9f), 220f, 100f)
        }
        drawPath(path = arc2, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))

        drawCircle(color = color, radius = w * 0.08f, center = Offset(w * 0.5f, h * 0.75f))
    }
}

@Composable
fun AiFocusFrameIcon(
    modifier: Modifier = Modifier,
    color: Color = PulseTeal,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        val p1 = Path().apply {
            moveTo(w * 0.2f, h * 0.35f)
            lineTo(w * 0.2f, h * 0.2f)
            lineTo(w * 0.35f, h * 0.2f)
        }
        drawPath(path = p1, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))

        val p2 = Path().apply {
            moveTo(w * 0.65f, h * 0.2f)
            lineTo(w * 0.8f, h * 0.2f)
            lineTo(w * 0.8f, h * 0.35f)
        }
        drawPath(path = p2, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))

        val p3 = Path().apply {
            moveTo(w * 0.2f, h * 0.65f)
            lineTo(w * 0.2f, h * 0.8f)
            lineTo(w * 0.35f, h * 0.8f)
        }
        drawPath(path = p3, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))

        val p4 = Path().apply {
            moveTo(w * 0.65f, h * 0.8f)
            lineTo(w * 0.8f, h * 0.8f)
            lineTo(w * 0.8f, h * 0.65f)
        }
        drawPath(path = p4, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
    }
}

@Composable
fun InfoCircleIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        drawCircle(color = color, radius = w * 0.42f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = strokeWidth))
        drawCircle(color = color, radius = w * 0.06f, center = Offset(w * 0.5f, h * 0.32f))
        drawLine(color = color, start = Offset(w * 0.5f, h * 0.46f), end = Offset(w * 0.5f, h * 0.72f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
    }
}

@Composable
fun WarningTriangleIcon(
    modifier: Modifier = Modifier,
    color: Color = Color(0xFFDC2626),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.12f)
            lineTo(w * 0.9f, h * 0.82f)
            lineTo(w * 0.1f, h * 0.82f)
            close()
        }
        drawPath(path = path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))

        drawLine(color = color, start = Offset(w * 0.5f, h * 0.35f), end = Offset(w * 0.5f, h * 0.58f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawCircle(color = color, radius = w * 0.05f, center = Offset(w * 0.5f, h * 0.72f))
    }
}

@Composable
fun SirenAlertIcon(
    modifier: Modifier = Modifier,
    color: Color = Color.White,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        val path = Path().apply {
            moveTo(w * 0.25f, h * 0.65f)
            cubicTo(w * 0.25f, h * 0.25f, w * 0.75f, h * 0.25f, w * 0.75f, h * 0.65f)
            close()
        }
        drawPath(path = path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))

        drawLine(color = color, start = Offset(w * 0.18f, h * 0.75f), end = Offset(w * 0.82f, h * 0.75f), strokeWidth = strokeWidth, cap = StrokeCap.Round)

        drawLine(color = color, start = Offset(w * 0.5f, h * 0.15f), end = Offset(w * 0.5f, h * 0.05f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.2f, h * 0.3f), end = Offset(w * 0.1f, h * 0.2f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.8f, h * 0.3f), end = Offset(w * 0.9f, h * 0.2f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
    }
}

@Composable
fun CheckMarkIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        val checkPath = Path().apply {
            moveTo(w * 0.2f, h * 0.5f)
            lineTo(w * 0.45f, h * 0.75f)
            lineTo(w * 0.85f, h * 0.25f)
        }
        drawPath(path = checkPath, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun DoubleCheckIcon(
    modifier: Modifier = Modifier,
    color: Color = PulseTeal,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        val check1 = Path().apply {
            moveTo(w * 0.1f, h * 0.5f)
            lineTo(w * 0.32f, h * 0.75f)
            lineTo(w * 0.65f, h * 0.28f)
        }
        drawPath(path = check1, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))

        val check2 = Path().apply {
            moveTo(w * 0.38f, h * 0.5f)
            lineTo(w * 0.52f, h * 0.68f)
            lineTo(w * 0.85f, h * 0.28f)
        }
        drawPath(path = check2, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun ChevronRightIcon(
    modifier: Modifier = Modifier,
    color: Color = TextSecondary,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        val path = Path().apply {
            moveTo(w * 0.35f, h * 0.2f)
            lineTo(w * 0.65f, h * 0.5f)
            lineTo(w * 0.35f, h * 0.8f)
        }
        drawPath(path = path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun NavigationArrowIcon(
    modifier: Modifier = Modifier,
    color: Color = Color.White,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        val path = Path().apply {
            moveTo(w * 0.85f, h * 0.15f)
            lineTo(w * 0.15f, h * 0.45f)
            lineTo(w * 0.45f, h * 0.55f)
            lineTo(w * 0.55f, h * 0.85f)
            close()
        }
        drawPath(path = path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun ClipboardNoteIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        val rectPath = Path().apply {
            addRoundRect(RoundRect(Rect(w * 0.15f, h * 0.22f, w * 0.85f, h * 0.88f), CornerRadius(w * 0.08f, w * 0.08f)))
        }
        drawPath(path = rectPath, color = color, style = Stroke(width = strokeWidth))

        drawRoundRect(color = color, topLeft = Offset(w * 0.35f, h * 0.12f), size = Size(w * 0.3f, h * 0.18f), cornerRadius = CornerRadius(4f, 4f), style = Stroke(width = strokeWidth))

        drawLine(color = color, start = Offset(w * 0.3f, h * 0.45f), end = Offset(w * 0.7f, h * 0.45f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.3f, h * 0.62f), end = Offset(w * 0.6f, h * 0.62f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
    }
}

@Composable
fun DownloadTrayIcon(
    modifier: Modifier = Modifier,
    color: Color = Color.White,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        val arrowPath = Path().apply {
            moveTo(w * 0.5f, h * 0.12f)
            lineTo(w * 0.5f, h * 0.58f)
            moveTo(w * 0.28f, h * 0.42f)
            lineTo(w * 0.5f, h * 0.58f)
            lineTo(w * 0.72f, h * 0.42f)
        }
        drawPath(path = arrowPath, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))

        val trayPath = Path().apply {
            moveTo(w * 0.18f, h * 0.78f)
            lineTo(w * 0.82f, h * 0.78f)
        }
        drawPath(path = trayPath, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
    }
}

@Composable
fun PdfDocIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        val docPath = Path().apply {
            moveTo(w * 0.2f, h * 0.12f)
            lineTo(w * 0.6f, h * 0.12f)
            lineTo(w * 0.8f, h * 0.32f)
            lineTo(w * 0.8f, h * 0.88f)
            lineTo(w * 0.2f, h * 0.88f)
            close()
        }
        drawPath(path = docPath, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))

        val foldPath = Path().apply {
            moveTo(w * 0.6f, h * 0.12f)
            lineTo(w * 0.6f, h * 0.32f)
            lineTo(w * 0.8f, h * 0.32f)
        }
        drawPath(path = foldPath, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))

        drawLine(color = color, start = Offset(w * 0.35f, h * 0.5f), end = Offset(w * 0.65f, h * 0.5f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.35f, h * 0.68f), end = Offset(w * 0.55f, h * 0.68f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
    }
}

@Composable
fun FootstepsIcon(
    modifier: Modifier = Modifier,
    color: Color = Color(0xFFD97706),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        drawCircle(color = color, radius = w * 0.08f, center = Offset(w * 0.32f, h * 0.32f), style = Stroke(width = strokeWidth))
        drawOval(color = color, topLeft = Offset(w * 0.22f, h * 0.42f), size = Size(w * 0.2f, h * 0.35f), style = Stroke(width = strokeWidth))

        drawCircle(color = color, radius = w * 0.08f, center = Offset(w * 0.68f, h * 0.22f), style = Stroke(width = strokeWidth))
        drawOval(color = color, topLeft = Offset(w * 0.58f, h * 0.32f), size = Size(w * 0.2f, h * 0.35f), style = Stroke(width = strokeWidth))
    }
}

@Composable
fun LampLightIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        val shade = Path().apply {
            moveTo(w * 0.3f, h * 0.45f)
            lineTo(w * 0.7f, h * 0.45f)
            lineTo(w * 0.6f, h * 0.2f)
            lineTo(w * 0.4f, h * 0.2f)
            close()
        }
        drawPath(path = shade, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))

        drawLine(color = color, start = Offset(w * 0.5f, h * 0.45f), end = Offset(w * 0.5f, h * 0.8f), strokeWidth = strokeWidth)
        drawLine(color = color, start = Offset(w * 0.3f, h * 0.8f), end = Offset(w * 0.7f, h * 0.8f), strokeWidth = strokeWidth, cap = StrokeCap.Round)

        drawLine(color = color, start = Offset(w * 0.2f, h * 0.6f), end = Offset(w * 0.1f, h * 0.7f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.8f, h * 0.6f), end = Offset(w * 0.9f, h * 0.7f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
    }
}

@Composable
fun FootwearIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        val shoeLeft = Path().apply {
            moveTo(w * 0.18f, h * 0.3f)
            lineTo(w * 0.35f, h * 0.3f)
            cubicTo(w * 0.4f, h * 0.5f, w * 0.42f, h * 0.75f, w * 0.2f, h * 0.75f)
            cubicTo(w * 0.12f, h * 0.75f, w * 0.12f, h * 0.45f, w * 0.18f, h * 0.3f)
        }
        drawPath(path = shoeLeft, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))

        val shoeRight = Path().apply {
            moveTo(w * 0.62f, h * 0.3f)
            lineTo(w * 0.79f, h * 0.3f)
            cubicTo(w * 0.85f, h * 0.45f, w * 0.85f, h * 0.75f, w * 0.77f, h * 0.75f)
            cubicTo(w * 0.55f, h * 0.75f, w * 0.58f, h * 0.5f, w * 0.62f, h * 0.3f)
        }
        drawPath(path = shoeRight, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
    }
}

@Composable
fun ArmchairIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        val back = Path().apply {
            addRoundRect(RoundRect(Rect(w * 0.25f, h * 0.18f, w * 0.75f, h * 0.58f), CornerRadius(12f, 12f)))
        }
        drawPath(path = back, color = color, style = Stroke(width = strokeWidth))

        val seat = Path().apply {
            addRoundRect(RoundRect(Rect(w * 0.15f, h * 0.52f, w * 0.85f, h * 0.75f), CornerRadius(12f, 12f)))
        }
        drawPath(path = seat, color = color, style = Stroke(width = strokeWidth))

        drawLine(color = color, start = Offset(w * 0.22f, h * 0.75f), end = Offset(w * 0.22f, h * 0.88f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.78f, h * 0.75f), end = Offset(w * 0.78f, h * 0.88f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
    }
}

@Composable
fun ChecklistIcon(
    modifier: Modifier = Modifier,
    color: Color = Color.White,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        drawLine(color = color, start = Offset(w * 0.18f, h * 0.25f), end = Offset(w * 0.35f, h * 0.25f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.45f, h * 0.25f), end = Offset(w * 0.82f, h * 0.25f), strokeWidth = strokeWidth, cap = StrokeCap.Round)

        drawLine(color = color, start = Offset(w * 0.18f, h * 0.5f), end = Offset(w * 0.35f, h * 0.5f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.45f, h * 0.5f), end = Offset(w * 0.82f, h * 0.5f), strokeWidth = strokeWidth, cap = StrokeCap.Round)

        drawLine(color = color, start = Offset(w * 0.18f, h * 0.75f), end = Offset(w * 0.35f, h * 0.75f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.45f, h * 0.75f), end = Offset(w * 0.82f, h * 0.75f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
    }
}

@Composable
fun MotionSensorIcon(
    modifier: Modifier = Modifier,
    color: Color = PulseTeal,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        drawLine(color = color, start = Offset(w * 0.2f, h * 0.2f), end = Offset(w * 0.2f, h * 0.8f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.4f, h * 0.25f), end = Offset(w * 0.4f, h * 0.75f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.6f, h * 0.3f), end = Offset(w * 0.6f, h * 0.7f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.8f, h * 0.35f), end = Offset(w * 0.8f, h * 0.65f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
    }
}

@Composable
fun LockIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        val rectPath = Path().apply {
            addRoundRect(RoundRect(Rect(w * 0.2f, h * 0.45f, w * 0.8f, h * 0.88f), CornerRadius(w * 0.08f, w * 0.08f)))
        }
        drawPath(path = rectPath, color = color, style = Stroke(width = strokeWidth))

        val shackle = Path().apply {
            moveTo(w * 0.35f, h * 0.45f)
            lineTo(w * 0.35f, h * 0.3f)
            cubicTo(w * 0.35f, h * 0.15f, w * 0.65f, h * 0.15f, w * 0.65f, h * 0.3f)
            lineTo(w * 0.65f, h * 0.45f)
        }
        drawPath(path = shackle, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
    }
}

@Composable
fun TextSizeIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        drawLine(color = color, start = Offset(w * 0.2f, h * 0.25f), end = Offset(w * 0.8f, h * 0.25f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.5f, h * 0.25f), end = Offset(w * 0.5f, h * 0.8f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
    }
}

@Composable
fun HelpQuestionIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        drawCircle(color = color, radius = w * 0.42f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = strokeWidth))

        val qPath = Path().apply {
            moveTo(w * 0.38f, h * 0.38f)
            cubicTo(w * 0.38f, h * 0.26f, w * 0.62f, h * 0.26f, w * 0.62f, h * 0.42f)
            cubicTo(w * 0.62f, h * 0.55f, w * 0.5f, h * 0.52f, w * 0.5f, h * 0.62f)
        }
        drawPath(path = qPath, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
        drawCircle(color = color, radius = w * 0.05f, center = Offset(w * 0.5f, h * 0.74f))
    }
}

@Composable
fun ExitLogoutIcon(
    modifier: Modifier = Modifier,
    color: Color = Color.White,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        val frame = Path().apply {
            moveTo(w * 0.55f, h * 0.2f)
            lineTo(w * 0.25f, h * 0.2f)
            lineTo(w * 0.25f, h * 0.8f)
            lineTo(w * 0.55f, h * 0.8f)
        }
        drawPath(path = frame, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))

        val arrow = Path().apply {
            moveTo(w * 0.45f, h * 0.5f)
            lineTo(w * 0.82f, h * 0.5f)
            moveTo(w * 0.68f, h * 0.35f)
            lineTo(w * 0.82f, h * 0.5f)
            lineTo(w * 0.68f, h * 0.65f)
        }
        drawPath(path = arrow, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun EditPencilIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        val pencil = Path().apply {
            moveTo(w * 0.2f, h * 0.8f)
            lineTo(w * 0.35f, h * 0.8f)
            lineTo(w * 0.8f, h * 0.35f)
            lineTo(w * 0.65f, h * 0.2f)
            lineTo(w * 0.2f, h * 0.65f)
            close()
        }
        drawPath(path = pencil, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun SlidersSettingsIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        drawLine(color = color, start = Offset(w * 0.15f, h * 0.3f), end = Offset(w * 0.85f, h * 0.3f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawCircle(color = color, radius = w * 0.08f, center = Offset(w * 0.35f, h * 0.3f))

        drawLine(color = color, start = Offset(w * 0.15f, h * 0.7f), end = Offset(w * 0.85f, h * 0.7f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawCircle(color = color, radius = w * 0.08f, center = Offset(w * 0.65f, h * 0.7f))
    }
}

@Composable
fun SearchMagnifierIcon(
    modifier: Modifier = Modifier,
    color: Color = TextSecondary,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.12f

        drawCircle(color = color, radius = w * 0.32f, center = Offset(w * 0.42f, h * 0.42f), style = Stroke(width = strokeWidth))
        drawLine(color = color, start = Offset(w * 0.65f, h * 0.65f), end = Offset(w * 0.88f, h * 0.88f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
    }
}

@Composable
fun MessageChatIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.1f

        val bubble = Path().apply {
            moveTo(w * 0.2f, h * 0.25f)
            lineTo(w * 0.8f, h * 0.25f)
            quadraticTo(w * 0.88f, h * 0.25f, w * 0.88f, h * 0.35f)
            lineTo(w * 0.88f, h * 0.65f)
            quadraticTo(w * 0.88f, h * 0.75f, w * 0.8f, h * 0.75f)
            lineTo(w * 0.45f, h * 0.75f)
            lineTo(w * 0.25f, h * 0.9f)
            lineTo(w * 0.25f, h * 0.75f)
            lineTo(w * 0.2f, h * 0.75f)
            quadraticTo(w * 0.12f, h * 0.75f, w * 0.12f, h * 0.65f)
            lineTo(w * 0.12f, h * 0.35f)
            quadraticTo(w * 0.12f, h * 0.25f, w * 0.2f, h * 0.25f)
            close()
        }
        drawPath(path = bubble, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun QrScannerIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.09f
        val arm = w * 0.22f
        val pad = w * 0.12f

        // Top-left corner
        drawLine(color, Offset(pad, pad), Offset(pad + arm, pad), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(pad, pad), Offset(pad, pad + arm), strokeWidth = stroke, cap = StrokeCap.Round)
        // Top-right corner
        drawLine(color, Offset(w - pad - arm, pad), Offset(w - pad, pad), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w - pad, pad), Offset(w - pad, pad + arm), strokeWidth = stroke, cap = StrokeCap.Round)
        // Bottom-left corner
        drawLine(color, Offset(pad, h - pad), Offset(pad + arm, h - pad), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(pad, h - pad - arm), Offset(pad, h - pad), strokeWidth = stroke, cap = StrokeCap.Round)
        // Bottom-right corner
        drawLine(color, Offset(w - pad - arm, h - pad), Offset(w - pad, h - pad), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w - pad, h - pad - arm), Offset(w - pad, h - pad), strokeWidth = stroke, cap = StrokeCap.Round)

        // Inner QR squares
        val box = w * 0.17f
        drawRect(color = color, topLeft = Offset(w * 0.27f, h * 0.27f), size = Size(box, box), style = Stroke(width = stroke * 0.85f))
        drawRect(color = color, topLeft = Offset(w * 0.56f, h * 0.27f), size = Size(box, box), style = Stroke(width = stroke * 0.85f))
        drawRect(color = color, topLeft = Offset(w * 0.27f, h * 0.56f), size = Size(box, box), style = Stroke(width = stroke * 0.85f))
        drawRect(color = color, topLeft = Offset(w * 0.58f, h * 0.58f), size = Size(box * 0.85f, box * 0.85f))

        // Horizontal scan laser accent
        drawLine(
            color = PulseTeal,
            start = Offset(w * 0.20f, h * 0.50f),
            end = Offset(w * 0.80f, h * 0.50f),
            strokeWidth = stroke * 0.75f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun QrCodePassIcon(
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.085f
        val finder = w * 0.28f

        // 3 classic QR finder squares
        drawRect(color = color, topLeft = Offset(w * 0.14f, h * 0.14f), size = Size(finder, finder), style = Stroke(width = stroke))
        drawRect(color = color, topLeft = Offset(w * 0.58f, h * 0.14f), size = Size(finder, finder), style = Stroke(width = stroke))
        drawRect(color = color, topLeft = Offset(w * 0.14f, h * 0.58f), size = Size(finder, finder), style = Stroke(width = stroke))

        // Inner dots + bottom-right data modules
        val dot = w * 0.10f
        drawRect(color = color, topLeft = Offset(w * 0.23f, h * 0.23f), size = Size(dot, dot))
        drawRect(color = color, topLeft = Offset(w * 0.67f, h * 0.23f), size = Size(dot, dot))
        drawRect(color = color, topLeft = Offset(w * 0.23f, h * 0.67f), size = Size(dot, dot))

        drawRect(color = color, topLeft = Offset(w * 0.56f, h * 0.56f), size = Size(dot, dot))
        drawRect(color = color, topLeft = Offset(w * 0.74f, h * 0.56f), size = Size(dot, dot))
        drawRect(color = color, topLeft = Offset(w * 0.56f, h * 0.74f), size = Size(dot, dot))
        drawRect(color = color, topLeft = Offset(w * 0.74f, h * 0.74f), size = Size(dot, dot))
    }
}
