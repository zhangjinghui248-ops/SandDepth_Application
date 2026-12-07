package com.sand_depth.application.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sand_depth.application.i18n.tr

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = 58.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(46.dp)) {
            BackGlyph(
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 2.dp, end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SandMark(
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    accent: Color = Color(0xFF32D5E7)
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.055f
        val inset = size.minDimension * 0.2f
        val right = size.width - inset
        val bottom = size.height - inset

        drawRect(
            color = tint,
            topLeft = Offset(inset, inset),
            size = Size(right - inset, bottom - inset),
            style = Stroke(width = stroke)
        )
        drawCircle(color = tint, radius = size.minDimension * 0.055f, center = Offset(inset, inset))
        drawCircle(color = tint, radius = size.minDimension * 0.055f, center = Offset(right, inset))
        drawCircle(color = tint, radius = size.minDimension * 0.055f, center = Offset(right, bottom))
        drawCircle(color = tint, radius = size.minDimension * 0.055f, center = Offset(inset, bottom))
        drawCircle(
            color = accent,
            radius = size.minDimension * 0.205f,
            center = center,
            style = Stroke(width = stroke)
        )
        drawCircle(
            color = accent.copy(alpha = 0.22f),
            radius = size.minDimension * 0.135f,
            center = center
        )
    }
}

@Composable
fun ChevronGlyph(
    modifier: Modifier = Modifier,
    tint: Color = Color.Black
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.1f
        drawLine(
            color = tint,
            start = Offset(size.width * 0.36f, size.height * 0.25f),
            end = Offset(size.width * 0.64f, size.height * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(size.width * 0.64f, size.height * 0.50f),
            end = Offset(size.width * 0.36f, size.height * 0.75f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun StepIndicator(
    current: Int,
    modifier: Modifier = Modifier,
    steps: List<String>? = null
) {
    val labels = steps ?: listOf(tr("载入", "Load"), tr("对齐", "Align"), tr("分析", "Analyze"))
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        labels.forEachIndexed { index, label ->
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .padding(top = 14.dp)
                ) {
                    HorizontalDivider(
                        thickness = 2.dp,
                        color = if (index <= current) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        }
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .background(
                            color = if (index <= current) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = CircleShape
                        )
                        .then(
                            if (index == current) {
                                Modifier.border(
                                    width = 3.dp,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = CircleShape
                                )
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${index + 1}",
                        color = if (index <= current) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (index <= current) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

@Composable
fun BackGlyph(
    modifier: Modifier = Modifier,
    tint: Color = Color.Black
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.09f
        drawLine(
            color = tint,
            start = Offset(size.width * 0.72f, size.height * 0.18f),
            end = Offset(size.width * 0.28f, size.height * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(size.width * 0.28f, size.height * 0.50f),
            end = Offset(size.width * 0.72f, size.height * 0.82f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun CameraGlyph(
    modifier: Modifier = Modifier,
    tint: Color = Color.Black
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.065f
        val strokeStyle = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)

        val bodyTop = h * 0.28f
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.08f, bodyTop),
            size = Size(w * 0.84f, h * 0.58f),
            cornerRadius = CornerRadius(w * 0.13f),
            style = strokeStyle
        )
        val bump = Path().apply {
            moveTo(w * 0.31f, bodyTop)
            lineTo(w * 0.37f, h * 0.17f)
            lineTo(w * 0.63f, h * 0.17f)
            lineTo(w * 0.69f, bodyTop)
        }
        drawPath(bump, color = tint, style = strokeStyle)
        drawCircle(
            color = tint,
            radius = w * 0.16f,
            center = Offset(w * 0.50f, h * 0.57f),
            style = Stroke(width = stroke)
        )
        drawCircle(
            color = tint,
            radius = w * 0.035f,
            center = Offset(w * 0.79f, h * 0.38f)
        )
    }
}

@Composable
fun GalleryGlyph(
    modifier: Modifier = Modifier,
    tint: Color = Color.Black
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.065f
        val strokeStyle = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)

        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.09f, h * 0.12f),
            size = Size(w * 0.82f, h * 0.76f),
            cornerRadius = CornerRadius(w * 0.13f),
            style = strokeStyle
        )
        drawCircle(
            color = tint,
            radius = w * 0.075f,
            center = Offset(w * 0.33f, h * 0.35f)
        )
        val mountain = Path().apply {
            moveTo(w * 0.15f, h * 0.76f)
            lineTo(w * 0.39f, h * 0.48f)
            lineTo(w * 0.55f, h * 0.66f)
            lineTo(w * 0.67f, h * 0.55f)
            lineTo(w * 0.85f, h * 0.76f)
        }
        drawPath(mountain, color = tint, style = strokeStyle)
    }
}

@Composable
fun ResetGlyph(
    modifier: Modifier = Modifier,
    tint: Color = Color.Black
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.08f
        drawArc(
            color = tint,
            startAngle = -55f,
            sweepAngle = 285f,
            useCenter = false,
            topLeft = Offset(size.width * 0.18f, size.height * 0.18f),
            size = Size(size.width * 0.64f, size.height * 0.64f),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        val arrow = Path().apply {
            moveTo(size.width * 0.12f, size.height * 0.22f)
            lineTo(size.width * 0.46f, size.height * 0.22f)
            lineTo(size.width * 0.24f, size.height * 0.46f)
        }
        drawPath(arrow, color = tint)
    }
}

@Composable
fun CloseGlyph(
    modifier: Modifier = Modifier,
    tint: Color = Color.White
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.08f
        drawLine(
            color = tint,
            start = Offset(size.width * 0.22f, size.height * 0.22f),
            end = Offset(size.width * 0.78f, size.height * 0.78f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(size.width * 0.78f, size.height * 0.22f),
            end = Offset(size.width * 0.22f, size.height * 0.78f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun TuneGlyph(
    modifier: Modifier = Modifier,
    tint: Color = Color.Black
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.075f
        val left = size.width * 0.14f
        val right = size.width * 0.86f
        val rows = listOf(0.27f, 0.50f, 0.73f)
        val knobs = listOf(0.38f, 0.64f, 0.46f)
        rows.forEachIndexed { index, yFraction ->
            val y = size.height * yFraction
            drawLine(
                color = tint,
                start = Offset(left, y),
                end = Offset(right, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = tint,
                radius = size.width * 0.085f,
                center = Offset(size.width * knobs[index], y),
                style = Stroke(width = stroke)
            )
        }
    }
}

@Composable
fun GearGlyph(
    modifier: Modifier = Modifier,
    tint: Color = Color.Black
) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val outerRadius = size.minDimension * 0.34f
        val toothWidth = size.minDimension * 0.145f
        val toothLength = size.minDimension * 0.15f
        val stroke = size.minDimension * 0.075f

        for (index in 0 until 8) {
            rotate(degrees = index * 45f, pivot = center) {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(
                        center.x - toothWidth / 2f,
                        center.y - outerRadius - toothLength * 0.38f
                    ),
                    size = Size(toothWidth, toothLength),
                    cornerRadius = CornerRadius(toothWidth * 0.32f)
                )
            }
        }
        drawCircle(
            color = tint,
            radius = outerRadius * 0.82f,
            center = center,
            style = Stroke(width = stroke)
        )
        drawCircle(
            color = tint,
            radius = outerRadius * 0.34f,
            center = center,
            style = Stroke(width = stroke)
        )
    }
}






