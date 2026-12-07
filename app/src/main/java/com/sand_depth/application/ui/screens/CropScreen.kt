package com.sand_depth.application.ui.screens

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sand_depth.application.i18n.tr
import com.sand_depth.application.image.AutoCornerDetector
import com.sand_depth.application.image.QuadGeometry
import com.sand_depth.application.ui.components.ResetGlyph
import com.sand_depth.application.ui.components.ScreenHeader
import com.sand_depth.application.ui.components.StepIndicator
import com.sand_depth.application.ui.theme.DangerRed
import com.sand_depth.application.ui.theme.MintAccent
import com.sand_depth.application.ui.theme.SandDark
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Stable
class CropViewportState {
    var zoom by mutableFloatStateOf(1f)
    var pan by mutableStateOf(Offset.Zero)

    fun reset() {
        zoom = 1f
        pan = Offset.Zero
    }
}


@Composable
fun CropScreen(
    bitmap: Bitmap,
    corners: List<Offset>,
    onCornersChange: (List<Offset>) -> Unit,
    onBack: () -> Unit,
    onReselect: () -> Unit,
    onConfirm: (List<Offset>) -> Unit,
    modifier: Modifier = Modifier
) {
    val viewport = remember(bitmap) { CropViewportState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var detectingCorners by remember { mutableStateOf(false) }
    val detectionFailedMessage = tr("未识别到边框", "Frame not detected")
    val detectingLabel = tr("识别中…", "Detecting…")
    val autoDetectLabel = tr("自动识别", "Auto Detect")
    val valid = QuadGeometry.isValid(corners)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ScreenHeader(
            title = tr("对齐标定框", "Align Frame"),
            onBack = onBack
        )
        Text(
            text = tr("拖动四角，对齐画面中的正方形框", "Drag corners to align the square frame"),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SandDark)
        ) {
            CropImageCanvas(
                bitmap = bitmap,
                corners = corners,
                onCornersChange = onCornersChange,
                viewport = viewport,
                modifier = Modifier.fillMaxSize()
            )

            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.54f)
            ) {
                Text(
                    text = String.format(Locale.US, "%.1f×", viewport.zoom),
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = {
                        onCornersChange(QuadGeometry.defaultCorners())
                        viewport.reset()
                    },
                    modifier = Modifier.size(36.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.54f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        ResetGlyph(
                            modifier = Modifier.size(17.dp),
                            tint = Color.White
                        )
                    }
                }
                Surface(
                    onClick = {
                        if (!detectingCorners) {
                            detectingCorners = true
                            scope.launch {
                                val detected = withContext(Dispatchers.Default) {
                                    runCatching { AutoCornerDetector.detect(bitmap) }.getOrNull()
                                }
                                if (detected != null) {
                                    onCornersChange(detected)
                                    viewport.reset()
                                } else {
                                    Toast.makeText(context, detectionFailedMessage, Toast.LENGTH_SHORT).show()
                                }
                                detectingCorners = false
                            }
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.58f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (detectingCorners) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                        }
                        Text(
                            text = if (detectingCorners) detectingLabel else autoDetectLabel,
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                if (!valid) {
                    Text(
                        text = tr("角点顺序无效，请重新调整", "Invalid corners. Adjust again."),
                        style = MaterialTheme.typography.bodySmall,
                        color = DangerRed,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onReselect,
                        modifier = Modifier
                            .weight(0.9f)
                            .height(50.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text(
                            text = tr("重选照片", "Reselect"),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Button(
                        onClick = { onConfirm(corners) },
                        modifier = Modifier
                            .weight(1.1f)
                            .height(50.dp),
                        enabled = valid,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text(
                            text = tr("确认裁切", "Confirm"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CropImageCanvas(
    bitmap: Bitmap,
    corners: List<Offset>,
    onCornersChange: (List<Offset>) -> Unit,
    viewport: CropViewportState,
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val latestCorners by rememberUpdatedState(corners)
    val latestOnChange by rememberUpdatedState(onCornersChange)

    Canvas(
        modifier = modifier.pointerInput(bitmap) {
            val touchRadius = 30.dp.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val canvasWidth = size.width.toFloat()
                val canvasHeight = size.height.toFloat()
                if (canvasWidth <= 0f || canvasHeight <= 0f) return@awaitEachGesture

                fun baseScale(): Float {
                    return min(
                        canvasWidth / bitmap.width.toFloat(),
                        canvasHeight / bitmap.height.toFloat()
                    )
                }

                fun imageToScreen(point: Offset): Offset {
                    val scale = baseScale() * viewport.zoom
                    return Offset(
                        canvasWidth / 2f + (point.x - bitmap.width / 2f) * scale + viewport.pan.x,
                        canvasHeight / 2f + (point.y - bitmap.height / 2f) * scale + viewport.pan.y
                    )
                }

                fun screenToImage(point: Offset): Offset {
                    val scale = baseScale() * viewport.zoom
                    return Offset(
                        (point.x - canvasWidth / 2f - viewport.pan.x) / scale + bitmap.width / 2f,
                        (point.y - canvasHeight / 2f - viewport.pan.y) / scale + bitmap.height / 2f
                    )
                }

                fun clampPan() {
                    val scale = baseScale() * viewport.zoom
                    val scaledWidth = bitmap.width * scale
                    val scaledHeight = bitmap.height * scale
                    val maxPanX = max(0f, (scaledWidth - canvasWidth) / 2f)
                    val maxPanY = max(0f, (scaledHeight - canvasHeight) / 2f)
                    viewport.pan = Offset(
                        viewport.pan.x.coerceIn(-maxPanX, maxPanX),
                        viewport.pan.y.coerceIn(-maxPanY, maxPanY)
                    )
                }

                val handles = latestCorners.map { corner ->
                    imageToScreen(Offset(corner.x * bitmap.width, corner.y * bitmap.height))
                }
                var hitCorner = -1
                var bestDistance = touchRadius
                handles.forEachIndexed { index, handle ->
                    val distance = (handle - down.position).getDistance()
                    if (distance <= bestDistance) {
                        bestDistance = distance
                        hitCorner = index
                    }
                }

                if (hitCorner >= 0) {
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val imagePoint = screenToImage(change.position)
                        val updated = latestCorners.toMutableList()
                        updated[hitCorner] = Offset(
                            (imagePoint.x / bitmap.width).coerceIn(0f, 1f),
                            (imagePoint.y / bitmap.height).coerceIn(0f, 1f)
                        )
                        latestOnChange(updated)
                        change.consume()
                    }
                } else {
                    var previousCentroid: Offset? = null
                    var previousSpan = 0f
                    var previousPointerCount = 0
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size != previousPointerCount) {
                            previousCentroid = null
                            previousSpan = 0f
                        }
                        previousPointerCount = pressed.size

                        var centroid = Offset.Zero
                        for (change in pressed) {
                            centroid += change.position
                        }
                        centroid /= pressed.size.toFloat()

                        if (pressed.size >= 2) {
                            val span = (pressed[0].position - pressed[1].position).getDistance()
                            val lastCentroid = previousCentroid
                            if (lastCentroid != null && previousSpan > 0f) {
                                viewport.pan += centroid - lastCentroid
                                val factor = span / previousSpan
                                if (factor.isFinite() && factor > 0f) {
                                    val oldZoom = viewport.zoom
                                    val newZoom = (oldZoom * factor).coerceIn(1f, 6f)
                                    if (abs(newZoom - oldZoom) > 0.001f) {
                                        val focusImage = screenToImage(centroid)
                                        viewport.zoom = newZoom
                                        val focusScreen = imageToScreen(focusImage)
                                        viewport.pan += centroid - focusScreen
                                    }
                                    clampPan()
                                }
                            }
                            previousSpan = span
                        } else {
                            previousSpan = 0f
                            val lastCentroid = previousCentroid
                            if (lastCentroid != null) {
                                viewport.pan += pressed[0].position - lastCentroid
                                clampPan()
                            }
                        }

                        previousCentroid = centroid
                        event.changes.forEach { if (it.pressed) it.consume() }
                    }
                }
            }
        }
    ) {
        val baseScale = min(
            size.width / bitmap.width.toFloat(),
            size.height / bitmap.height.toFloat()
        )
        val scale = baseScale * viewport.zoom
        val left = size.width / 2f + (-bitmap.width / 2f) * scale + viewport.pan.x
        val top = size.height / 2f + (-bitmap.height / 2f) * scale + viewport.pan.y
        val scaledWidth = bitmap.width * scale
        val scaledHeight = bitmap.height * scale

        fun imageToScreen(point: Offset): Offset {
            return Offset(left + point.x * scale, top + point.y * scale)
        }

        drawImage(
            image = imageBitmap,
            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize(
                scaledWidth.roundToInt().coerceAtLeast(1),
                scaledHeight.roundToInt().coerceAtLeast(1)
            ),
            filterQuality = FilterQuality.High
        )

        val screenCorners = latestCorners.map { corner ->
            imageToScreen(Offset(corner.x * bitmap.width, corner.y * bitmap.height))
        }

        val dimPath = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, size.width, size.height))
            moveTo(screenCorners[0].x, screenCorners[0].y)
            lineTo(screenCorners[1].x, screenCorners[1].y)
            lineTo(screenCorners[2].x, screenCorners[2].y)
            lineTo(screenCorners[3].x, screenCorners[3].y)
            close()
        }
        drawPath(dimPath, Color.Black.copy(alpha = 0.58f))

        val polygonPath = Path().apply {
            moveTo(screenCorners[0].x, screenCorners[0].y)
            lineTo(screenCorners[1].x, screenCorners[1].y)
            lineTo(screenCorners[2].x, screenCorners[2].y)
            lineTo(screenCorners[3].x, screenCorners[3].y)
            close()
        }
        drawPath(polygonPath, MintAccent.copy(alpha = 0.07f))
        drawPath(
            path = polygonPath,
            color = Color.Black.copy(alpha = 0.45f),
            style = Stroke(width = 4.5.dp.toPx())
        )
        drawPath(
            path = polygonPath,
            color = MintAccent,
            style = Stroke(width = 2.dp.toPx())
        )

        val outerRadius = 12.dp.toPx()
        val innerRadius = 9.5.dp.toPx()
        for (corner in screenCorners) {
            drawCircle(
                color = Color.Black.copy(alpha = 0.55f),
                radius = outerRadius + 1.5.dp.toPx(),
                center = corner,
                style = Stroke(width = 4.5.dp.toPx())
            )
            drawCircle(
                color = MintAccent,
                radius = innerRadius,
                center = corner,
                style = Stroke(width = 3.dp.toPx())
            )
            drawCircle(
                color = MintAccent,
                radius = 2.7.dp.toPx(),
                center = corner
            )
        }
    }
}

















