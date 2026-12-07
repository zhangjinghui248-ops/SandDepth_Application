package com.sand_depth.application.ui

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.sand_depth.application.i18n.AppLanguage
import com.sand_depth.application.i18n.LanguagePreferences
import com.sand_depth.application.i18n.LocalAppLanguage
import com.sand_depth.application.image.AnalysisConfig
import com.sand_depth.application.image.ImageLoader
import com.sand_depth.application.image.PerspectiveCropper
import com.sand_depth.application.image.QuadGeometry
import com.sand_depth.application.ui.screens.AnalyzeScreen
import com.sand_depth.application.ui.screens.CropScreen
import com.sand_depth.application.ui.screens.HomeScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class AppScreen {
    Home,
    Crop,
    Analyze
}

@Composable
fun SandPatchApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var screen by remember { mutableStateOf(AppScreen.Home) }
    var sourceBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var croppedBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var corners by remember { mutableStateOf(QuadGeometry.defaultCorners()) }
    var analysisConfig by remember { mutableStateOf(AnalysisConfig.Default) }
    var loadingText by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var language by remember { mutableStateOf(LanguagePreferences.load(context)) }

    fun loadImage(uri: Uri) {
        scope.launch {
            loadingText = language.localized("正在载入照片…", "Loading photo…")
            try {
                val bitmap = withContext(Dispatchers.IO) {
                    ImageLoader.load(context, uri)
                }
                sourceBitmap = bitmap
                croppedBitmap = null
                corners = QuadGeometry.defaultCorners()
                screen = AppScreen.Crop
            } catch (throwable: Throwable) {
                Toast.makeText(
                    context,
                    language.localized("无法读取图片：", "Could not read image: ") + (throwable.message ?: language.localized("未知错误", "Unknown error")),
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                loadingText = null
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            loadImage(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            loadImage(uri)
        }
    }

    fun takePhoto() {
        try {
            val directory = File(context.cacheDir, "images").apply { mkdirs() }
            val file = File(directory, "sand_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } catch (throwable: Throwable) {
            pendingCameraUri = null
            Toast.makeText(
                context,
                language.localized("无法打开相机：", "Could not open camera: ") + (throwable.message ?: language.localized("未找到可用相机", "No camera app found")),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun pickPhoto() {
        galleryLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    fun restart() {
        screen = AppScreen.Home
        sourceBitmap = null
        croppedBitmap = null
        corners = QuadGeometry.defaultCorners()
    }

    fun confirmCrop(points: List<androidx.compose.ui.geometry.Offset>) {
        val bitmap = sourceBitmap ?: return
        scope.launch {
            loadingText = language.localized("正在透视校正…", "Correcting perspective…")
            try {
                val cropped = withContext(Dispatchers.Default) {
                    PerspectiveCropper.cropSquare(bitmap, points)
                }
                croppedBitmap = cropped
                screen = AppScreen.Analyze
            } catch (throwable: Throwable) {
                Toast.makeText(
                    context,
                    language.localized("裁切失败：", "Crop failed: ") + (throwable.message ?: language.localized("请检查角点", "Please check the corner points")),
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                loadingText = null
            }
        }
    }

    BackHandler(enabled = screen != AppScreen.Home && loadingText == null) {
        when (screen) {
            AppScreen.Analyze -> screen = AppScreen.Crop
            AppScreen.Crop -> screen = AppScreen.Home
            AppScreen.Home -> Unit
        }
    }

    CompositionLocalProvider(LocalAppLanguage provides language) {
        Box(modifier = Modifier.fillMaxSize()) {
        val source = sourceBitmap
        when {
            screen == AppScreen.Home || source == null -> {
                HomeScreen(
                    onTakePhoto = ::takePhoto,
                    onPickPhoto = ::pickPhoto,
                    config = analysisConfig,
                    onConfigChange = { analysisConfig = it },
                    onLanguageChange = { selected ->
                        language = selected
                        LanguagePreferences.save(context, selected)
                    }
                )
            }

            screen == AppScreen.Crop -> {
                CropScreen(
                    bitmap = source,
                    corners = corners,
                    onCornersChange = { corners = it },
                    onBack = { screen = AppScreen.Home },
                    onReselect = {
                        sourceBitmap = null
                        croppedBitmap = null
                        screen = AppScreen.Home
                    },
                    onConfirm = ::confirmCrop
                )
            }

            else -> {
                val cropped = croppedBitmap
                if (cropped == null) {
                    CropScreen(
                        bitmap = source,
                        corners = corners,
                        onCornersChange = { corners = it },
                        onBack = { screen = AppScreen.Home },
                        onReselect = { restart() },
                        onConfirm = ::confirmCrop
                    )
                } else {
                    AnalyzeScreen(
                        croppedBitmap = cropped,
                        config = analysisConfig,
                        onBack = { screen = AppScreen.Crop },
                        onRestart = ::restart
                    )
                }
            }
        }

            val message = loadingText
            if (message != null) {
                LoadingOverlay(message)
            }
        }
    }
}

@Composable
private fun LoadingOverlay(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.38f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}







