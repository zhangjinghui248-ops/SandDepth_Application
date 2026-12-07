package com.sand_depth.application.image

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import kotlin.math.roundToInt

object PerspectiveCropper {
    fun cropSquare(
        source: Bitmap,
        normalizedCorners: List<Offset>,
        outputSize: Int = 1024
    ): Bitmap {
        require(normalizedCorners.size == 4) { "需要四个角点" }

        val src = FloatArray(8)
        normalizedCorners.forEachIndexed { index, point ->
            src[index * 2] = point.x * source.width
            src[index * 2 + 1] = point.y * source.height
        }
        val side = outputSize.toFloat()
        val dst = floatArrayOf(
            0f, 0f,
            side, 0f,
            side, side,
            0f, side
        )

        val matrix = Matrix()
        val ok = matrix.setPolyToPoly(src, 0, dst, 0, 4)
        require(ok) { "无法建立透视变换矩阵，请检查四个角点" }

        val output = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(
            source,
            matrix,
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )
        return output
    }
}

