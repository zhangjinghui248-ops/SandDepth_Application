package com.sand_depth.application.image

enum class SegmentationAlgorithm(
    val title: String,
    val shortTitle: String,
    val description: String
) {
    HSV_OTSU(
        title = "HSV 饱和度 + Otsu",
        shortTitle = "HSV-Otsu",
        description = "利用砂面与背景的饱和度差异，适合大多数均匀光照场景。"
    ),
    LAB_B_OTSU(
        title = "Lab 黄度通道 + Otsu",
        shortTitle = "Lab-b*",
        description = "利用砂子的黄色倾向，对灰色路面和相近明度的背景更稳定。"
    ),
    COMBINED_OTSU(
        title = "饱和度 + 黄度综合评分",
        shortTitle = "综合评分",
        description = "综合颜色饱和度与黄度特征，适合颜色偏黄或偏灰的砂面。"
    )
}

data class AnalysisConfig(
    val algorithm: SegmentationAlgorithm = SegmentationAlgorithm.HSV_OTSU,
    val blurRadius: Int = 15,
    val openKernel: Int = 8,
    val closeKernel: Int = 16,
    val minAreaPercent: Float = 10f
) {
    fun normalized(): AnalysisConfig = copy(
        blurRadius = blurRadius.coerceIn(3, 30),
        openKernel = openKernel.coerceIn(3, 31),
        closeKernel = closeKernel.coerceIn(3, 31),
        minAreaPercent = minAreaPercent.coerceIn(1f, 50f)
    )

    companion object {
        val Default = AnalysisConfig()
    }
}




