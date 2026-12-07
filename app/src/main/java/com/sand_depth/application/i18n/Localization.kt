package com.sand_depth.application.i18n

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.sand_depth.application.image.AnalysisConfig
import com.sand_depth.application.image.SegmentationAlgorithm

enum class AppLanguage(val code: String) {
    ZH("zh"),
    EN("en");

    val displayLabel: String
        get() = when (this) {
            ZH -> "中文"
            EN -> "English"
        }

    fun localized(chinese: String, english: String): String {
        return if (this == ZH) chinese else english
    }

    companion object {
        fun fromCode(code: String?): AppLanguage {
            return AppLanguage.entries.firstOrNull { it.code == code } ?: ZH
        }
    }
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ZH }

@Composable
fun tr(chinese: String, english: String): String {
    return LocalAppLanguage.current.localized(chinese, english)
}

@Composable
fun algorithmTitle(algorithm: SegmentationAlgorithm): String {
    return when (algorithm) {
        SegmentationAlgorithm.HSV_OTSU -> tr(
            "HSV 饱和度 + Otsu",
            "HSV Saturation + Otsu"
        )

        SegmentationAlgorithm.LAB_B_OTSU -> tr(
            "Lab 黄度通道 + Otsu",
            "Lab b* Yellow Channel + Otsu"
        )


        SegmentationAlgorithm.COMBINED_OTSU -> tr(
            "HSV + Lab b* 综合",
            "HSV, Lab b* + Otsu"
        )
    }
}

@Composable
fun algorithmShortTitle(algorithm: SegmentationAlgorithm): String {
    return when (algorithm) {
        SegmentationAlgorithm.HSV_OTSU -> "HSV-Otsu"
        SegmentationAlgorithm.LAB_B_OTSU -> "Lab-b*"
        SegmentationAlgorithm.COMBINED_OTSU -> tr("综合评分", "Combined")
    }
}

@Composable
fun algorithmDescription(algorithm: SegmentationAlgorithm): String {
    return when (algorithm) {
        SegmentationAlgorithm.HSV_OTSU -> tr(
            "利用砂面与背景的饱和度差异，适合大多数均匀光照场景。",
            "Uses saturation contrast between sand and background; suits most evenly lit scenes."
        )

        SegmentationAlgorithm.LAB_B_OTSU -> tr(
            "利用砂子的黄色倾向，对灰色路面和相近明度的背景更稳定。",
            "Uses the yellow tendency of sand; more stable on grey pavement with similar brightness."
        )


        SegmentationAlgorithm.COMBINED_OTSU -> tr(
            "综合颜色饱和度与黄度特征，适合颜色偏黄或偏灰的砂面。",
            "Combines saturation and yellow cues for yellow or grey sand surfaces."
        )
    }
}

@Composable
fun configParameterSummary(config: AnalysisConfig): String {
    val parts = mutableListOf<String>()
    parts += tr("平滑 ", "Smooth ") + config.blurRadius
    parts += tr("开运算 ", "Open ") + config.openKernel
    parts += tr("闭运算 ", "Close ") + config.closeKernel

    return parts.joinToString(" · ")
}

fun localizeAnalysisStage(stage: String, language: AppLanguage): String {
    if (language == AppLanguage.ZH) return stage
    return when {
        stage.startsWith("准备图像") -> language.localized("准备图像", "Preparing image")
        stage.startsWith("计算颜色特征") -> language.localized(
            "计算颜色特征",
            "Computing color features"
        )

        stage.startsWith("高斯模糊") -> language.localized("高斯模糊", "Gaussian blur")
        stage.startsWith("Otsu") -> language.localized("Otsu 自动阈值", "Otsu threshold")
        stage.startsWith("形态学") -> language.localized(
            "形态学开闭运算去噪",
            "Morphological cleanup"
        )

        stage.startsWith("提取最大连通域") -> language.localized(
            "提取最大连通域",
            "Finding largest connected region"
        )

        stage.startsWith("生成结果图") -> language.localized("生成结果图", "Rendering results")
        else -> stage
    }
}

object LanguagePreferences {
    private const val PREFS_NAME = "sand_depth_preferences"
    private const val KEY_LANGUAGE = "ui_language"

    fun load(context: Context): AppLanguage {
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AppLanguage.fromCode(preferences.getString(KEY_LANGUAGE, null))
    }

    fun save(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, language.code)
            .apply()
    }
}







