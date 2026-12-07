
package com.sand_depth.application.ui.screens

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sand_depth.application.i18n.LocalAppLanguage
import com.sand_depth.application.i18n.localizeAnalysisStage
import com.sand_depth.application.i18n.tr
import com.sand_depth.application.image.AnalysisConfig
import com.sand_depth.application.image.ImageSaver
import com.sand_depth.application.image.SandAnalysis
import com.sand_depth.application.image.SandAnalyzer
import com.sand_depth.application.ui.components.CloseGlyph
import com.sand_depth.application.ui.components.ScreenHeader
import com.sand_depth.application.ui.theme.DangerRed
import com.sand_depth.application.ui.theme.SandDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private const val RESULT_ITEM_INDEX = 2

@Composable
fun AnalyzeScreen(
    croppedBitmap: Bitmap,
    config: AnalysisConfig,
    onBack: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier
) {
    var edgeText by rememberSaveable { mutableStateOf("30.0") }
    var volumeText by rememberSaveable { mutableStateOf("25.0") }
    var analysis by remember(croppedBitmap) { mutableStateOf<SandAnalysis?>(null) }
    var analyzing by remember(croppedBitmap) { mutableStateOf(false) }
    var stageText by remember(croppedBitmap) { mutableStateOf("准备图像") }
    var errorText by remember(croppedBitmap) { mutableStateOf<String?>(null) }
    var selectedTab by rememberSaveable { mutableIntStateOf(3) }
    var fullScreenImage by remember { mutableStateOf<Bitmap?>(null) }

    val language = LocalAppLanguage.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val listState = rememberLazyListState()

    val edgeLength = parsePositive(edgeText)
    val sandVolume = parsePositive(volumeText)
    val inputError = when {
        edgeLength == null -> tr("请输入框边长", "Enter edge length")
        sandVolume == null -> tr("请输入砂用量", "Enter sand volume")
        else -> null
    }

    val area = analysis?.let { result ->
        edgeLength?.let { edge -> result.coverage * edge * edge }
    }
    val mtdCm = if (area != null && sandVolume != null && area > 0.0) {
        sandVolume / area
    } else {
        null
    }
    val mtdMm = mtdCm?.times(10.0)

    LaunchedEffect(analysis) {
        if (analysis != null) {
            delay(80)
            listState.animateScrollToItem(RESULT_ITEM_INDEX)
        }
    }

    fun startAnalysis() {
        if (inputError != null) {
            errorText = inputError
            return
        }
        focusManager.clearFocus()
        errorText = null
        analyzing = true
        stageText = "准备图像"
        scope.launch {
            try {
                val result = withContext(Dispatchers.Default) {
                    SandAnalyzer.analyze(croppedBitmap, config) { stage ->
                        mainHandler.post { stageText = stage }
                    }
                }
                analysis = result
                selectedTab = 3
            } catch (throwable: Throwable) {
                errorText = language.localized("分析失败：", "Analysis failed: ") +
                    (throwable.message ?: language.localized("未知错误", "Unknown error"))
            } finally {
                analyzing = false
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        ScreenHeader(
            title = tr("参数与结果", "Measure"),
            onBack = onBack
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                CorrectedPreviewCard(
                    bitmap = croppedBitmap,
                    onClick = { fullScreenImage = croppedBitmap }
                )
            }

            item {
                MeasurementPanel(
                    edgeText = edgeText,
                    onEdgeChange = {
                        edgeText = it
                        errorText = null
                    },
                    volumeText = volumeText,
                    onVolumeChange = {
                        volumeText = it
                        errorText = null
                    },
                    edgeError = edgeText.isNotBlank() && edgeLength == null,
                    volumeError = volumeText.isNotBlank() && sandVolume == null,
                    analyzing = analyzing,
                    hasResult = analysis != null,
                    stageText = localizeAnalysisStage(stageText, language),
                    errorText = errorText,
                    onAnalyze = ::startAnalysis
                )
            }

            val currentAnalysis = analysis
            if (currentAnalysis != null) {
                item {
                    ResultSummary(
                        area = area,
                        mtdMm = mtdMm,
                        circularity = currentAnalysis.circularity,
                        detected = currentAnalysis.detected
                    )
                }
                item {
                    ResultGallery(
                        analysis = currentAnalysis,
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTab = it },
                        onOpenFullScreen = {
                            fullScreenImage = when (selectedTab) {
                                0 -> currentAnalysis.original
                                1 -> currentAnalysis.feature
                                2 -> currentAnalysis.mask
                                else -> currentAnalysis.annotated
                            }
                        }
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = tr("返回调整", "Back"),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Button(
                        onClick = onRestart,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = tr("重新开始", "Restart"),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }

    fullScreenImage?.let { image ->
        FullScreenImageDialog(
            bitmap = image,
            onDismiss = { fullScreenImage = null }
        )
    }
}

@Composable
private fun CorrectedPreviewCard(
    bitmap: Bitmap,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                contentDescription = tr("透视校正后的图像", "Perspective-corrected image"),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(
                                color = MaterialTheme.colorScheme.tertiary,
                                shape = CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = tr("透视校正完成", "Perspective Corrected"),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(7.dp))
                Text(
                    text = "${bitmap.width} × ${bitmap.height} px",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun MeasurementPanel(
    edgeText: String,
    onEdgeChange: (String) -> Unit,
    volumeText: String,
    onVolumeChange: (String) -> Unit,
    edgeError: Boolean,
    volumeError: Boolean,
    analyzing: Boolean,
    hasResult: Boolean,
    stageText: String,
    errorText: String?,
    onAnalyze: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("测量参数", "Measurements"),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "cm · cm³",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NumberField(
                    label = tr("框边长", "Edge"),
                    value = edgeText,
                    onValueChange = onEdgeChange,
                    unit = "cm",
                    isError = edgeError,
                    imeAction = ImeAction.Next,
                    modifier = Modifier.weight(1f)
                )
                NumberField(
                    label = tr("砂用量", "Volume"),
                    value = volumeText,
                    onValueChange = onVolumeChange,
                    unit = "cm³",
                    isError = volumeError,
                    imeAction = ImeAction.Done,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onAnalyze,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                enabled = !analyzing,
                shape = RoundedCornerShape(10.dp)
            ) {
                if (analyzing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(17.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = tr("分析中…", "Analyzing…"),
                        maxLines = 1,
                        softWrap = false
                    )
                } else {
                    Text(
                        text = if (hasResult) tr("重新分析", "Analyze Again") else tr("开始分析", "Analyze"),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            if (analyzing) {
                Spacer(modifier = Modifier.height(9.dp))
                Text(
                    text = stageText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (errorText != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.bodySmall,
                    color = DangerRed,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    unit: String,
    isError: Boolean,
    imeAction: ImeAction,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            singleLine = true,
            isError = isError,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = imeAction
            ),
            shape = RoundedCornerShape(8.dp)
        )
    }
}

@Composable
private fun ResultSummary(
    area: Double?,
    mtdMm: Double?,
    circularity: Double,
    detected: Boolean
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primary
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MTD",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.tertiary,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(
                            color = if (detected) MaterialTheme.colorScheme.tertiary else DangerRed,
                            shape = CircleShape
                        )
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (detected) tr("已识别", "Detected") else tr("需复测", "Review"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.76f),
                    maxLines = 1,
                    softWrap = false
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = mtdMm?.let { format(it, 3) } ?: "—",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 47.sp,
                    lineHeight = 52.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = "mm",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.tertiary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(bottom = 7.dp)
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 14.dp),
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.15f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("砂面面积", "Area"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = area?.let { "${format(it, 2)} cm²" } ?: "—",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("圆度", "Circularity"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (circularity > 0.0) format(circularity, 3) else "—",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun ResultGallery(
    analysis: SandAnalysis,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onOpenFullScreen: () -> Unit
) {
    val images = listOf(analysis.original, analysis.feature, analysis.mask, analysis.annotated)
    val labels = listOf(
        tr("原图", "Original"),
        tr("特征", "Feature"),
        tr("掩膜", "Mask"),
        tr("轮廓", "Contour")
    )
    val safeTab = selectedTab.coerceIn(0, images.lastIndex)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            ) {
                labels.forEachIndexed { index, label ->
                    val selected = index == safeTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { onSelectTab(index) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                softWrap = false
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(2.dp)
                                    .background(
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(SandDark)
                    .clickable(onClick = onOpenFullScreen),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = remember(images[safeTab]) { images[safeTab].asImageBitmap() },
                    contentDescription = labels[safeTab],
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                )
            }
        }
    }
}

@Composable
private fun FullScreenImageDialog(bitmap: Bitmap, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    val saveLabel = tr("保存图片", "Save Image")
    val savingLabel = tr("保存中…", "Saving…")
    val savedMessage = tr("已保存到相册", "Saved to gallery")
    val failedMessage = tr("保存失败", "Save failed")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            Image(
                bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                contentDescription = tr("放大查看处理图", "Enlarged result image"),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 12.dp, end = 12.dp, top = 56.dp, bottom = 84.dp)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
            ) {
                CloseGlyph(modifier = Modifier.size(22.dp))
            }
            Button(
                onClick = {
                    if (!saving) {
                        saving = true
                        scope.launch {
                            val success = withContext(Dispatchers.IO) {
                                runCatching { ImageSaver.saveToGallery(context, bitmap) }.isSuccess
                            }
                            Toast.makeText(
                                context,
                                if (success) savedMessage else failedMessage,
                                Toast.LENGTH_SHORT
                            ).show()
                            saving = false
                        }
                    }
                },
                enabled = !saving,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 18.dp)
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(9.dp))
                    Text(savingLabel, maxLines = 1, softWrap = false)
                } else {
                    Text(saveLabel, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

private fun parsePositive(text: String): Double? {
    val normalized = text.trim()
        .replace('，', '.')
        .replace(',', '.')
        .replace('。', '.')
    return normalized.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
}

private fun format(value: Double, decimals: Int): String {
    return String.format(Locale.US, "%.${decimals}f", value)
}



























