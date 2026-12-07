package com.sand_depth.application.image

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class SandAnalysis(
    val original: Bitmap,
    val feature: Bitmap,
    val mask: Bitmap,
    val annotated: Bitmap,
    val coverage: Double,
    val circularity: Double,
    val regionPixels: Int,
    val processingSize: Int,
    val detected: Boolean,
    val algorithm: SegmentationAlgorithm
)

/**
 * Android port of sand.py with selectable segmentation algorithms.
 *
 * Common pipeline: color feature -> Gaussian blur -> threshold ->
 * morphological opening/closing -> largest connected component -> contour.
 */
object SandAnalyzer {
    private const val MAX_PROCESS_SIZE = 1024
    private const val BLUR_SIGMA = 5.0

    fun analyze(
        input: Bitmap,
        config: AnalysisConfig = AnalysisConfig.Default,
        onStage: (String) -> Unit = {}
    ): SandAnalysis {
        val effective = config.normalized()
        onStage("准备图像")
        val side = min(MAX_PROCESS_SIZE, min(input.width, input.height)).coerceAtLeast(32)
        val work = if (input.width == side && input.height == side) {
            input
        } else {
            Bitmap.createScaledBitmap(input, side, side, true)
        }
        val width = work.width
        val height = work.height
        val pixelCount = width * height
        val pixels = IntArray(pixelCount)
        work.getPixels(pixels, 0, width, 0, 0, width, height)

        onStage("计算颜色特征（${effective.algorithm.shortTitle}）")
        val saturation = saturationChannel(pixels)
        val rawFeature = when (effective.algorithm) {
            SegmentationAlgorithm.HSV_OTSU -> saturation

            SegmentationAlgorithm.LAB_B_OTSU -> labBChannel(pixels)

            SegmentationAlgorithm.COMBINED_OTSU -> {
                val labB = labBChannel(pixels)
                FloatArray(pixelCount) { index ->
                    0.75f * saturation[index] + 0.25f * labB[index]
                }
            }
        }

        val kernelSize = effective.blurRadius * 2 + 1
        onStage("高斯模糊（${kernelSize}×${kernelSize}）")
        val blurred = gaussianBlur(
            rawFeature,
            width,
            height,
            effective.blurRadius,
            BLUR_SIGMA
        )
        val featureBitmap = grayscaleBitmap(blurred, width, height)

        onStage("Otsu 自动阈值")
        val rawMask = otsuMask(blurred)

        onStage("形态学开闭运算去噪")
        var cleaned = morphology(
            rawMask,
            width,
            height,
            effective.openKernel,
            erode = true,
            iterations = 2
        )
        cleaned = morphology(
            cleaned,
            width,
            height,
            effective.openKernel,
            erode = false,
            iterations = 2
        )
        cleaned = morphology(
            cleaned,
            width,
            height,
            effective.closeKernel,
            erode = false,
            iterations = 1
        )
        cleaned = morphology(
            cleaned,
            width,
            height,
            effective.closeKernel,
            erode = true,
            iterations = 1
        )

        onStage("提取最大连通域")
        val component = largestComponent(cleaned, width, height)
        val regionMask = component?.mask ?: ByteArray(pixelCount)
        val regionPixels = component?.count ?: 0
        val coverage = if (pixelCount > 0) {
            regionPixels.toDouble() / pixelCount.toDouble()
        } else {
            0.0
        }

        val maskPixels = IntArray(pixelCount)
        for (i in 0 until pixelCount) {
            maskPixels[i] = if (regionMask[i].toInt() != 0) Color.WHITE else Color.BLACK
        }
        val maskBitmap = Bitmap.createBitmap(maskPixels, width, height, Bitmap.Config.ARGB_8888)
        val originalBitmap = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        val annotatedBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        annotatedBitmap.setPixels(pixels, 0, width, 0, 0, width, height)

        onStage("生成结果图")
        var circularity = 0.0
        if (component != null && component.count > 0) {
            val contour = traceContour(regionMask, width, height, component.start)
            val perimeter = contourPerimeter(contour, width)
            if (perimeter > 0.0) {
                circularity = (4.0 * PI * component.count.toDouble()) / (perimeter * perimeter)
            }
            drawContour(annotatedBitmap, contour, width)
        }

        val minPixels = max(16, (pixelCount * effective.minAreaPercent / 100.0).toInt())
        val detected = regionPixels >= minPixels
        return SandAnalysis(
            original = originalBitmap,
            feature = featureBitmap,
            mask = maskBitmap,
            annotated = annotatedBitmap,
            coverage = coverage,
            circularity = circularity,
            regionPixels = regionPixels,
            processingSize = width,
            detected = detected,
            algorithm = effective.algorithm
        )
    }

    private fun saturationChannel(pixels: IntArray): FloatArray {
        val result = FloatArray(pixels.size)
        for (i in pixels.indices) {
            val color = pixels[i]
            val r = (color ushr 16) and 0xFF
            val g = (color ushr 8) and 0xFF
            val b = color and 0xFF
            val high = max(r, max(g, b))
            val low = min(r, min(g, b))
            result[i] = if (high == 0) 0f else (high - low) * 255f / high
        }
        return result
    }

    /**
     * Approximate CIELAB b* channel (yellow-blue), remapped to 0..255.
     * Higher values indicate a more yellow surface.
     */
    private fun labBChannel(pixels: IntArray): FloatArray {
        val linear = FloatArray(256) { value ->
            val channel = value / 255f
            if (channel <= 0.04045f) {
                channel / 12.92f
            } else {
                Math.pow(((channel + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
            }
        }
        val result = FloatArray(pixels.size)
        for (i in pixels.indices) {
            val color = pixels[i]
            val r = linear[(color ushr 16) and 0xFF]
            val g = linear[(color ushr 8) and 0xFF]
            val b = linear[color and 0xFF]

            val y = 0.2126729f * r + 0.7151522f * g + 0.0721750f * b
            val z = 0.0193339f * r + 0.1191920f * g + 0.9503041f * b
            val fy = labF(y)
            val fz = labF(z / 1.08883f)
            val bStar = 200f * (fy - fz)
            result[i] = (bStar + 128f).coerceIn(0f, 255f)
        }
        return result
    }

    private fun labF(value: Float): Float {
        return if (value > 0.008856f) {
            Math.cbrt(value.toDouble()).toFloat()
        } else {
            7.787f * value + 16f / 116f
        }
    }

    private fun otsuMask(values: FloatArray): ByteArray {
        val threshold = otsuThreshold(values)
        return ByteArray(values.size) { index ->
            if (values[index] > threshold) 1 else 0
        }
    }

    private fun gaussianBlur(
        source: FloatArray,
        width: Int,
        height: Int,
        radius: Int,
        sigma: Double
    ): FloatArray {
        val kernel = FloatArray(radius * 2 + 1)
        var kernelSum = 0.0
        for (i in kernel.indices) {
            val offset = i - radius
            val value = kotlin.math.exp(-(offset * offset) / (2.0 * sigma * sigma))
            kernel[i] = value.toFloat()
            kernelSum += value
        }
        for (i in kernel.indices) {
            kernel[i] = (kernel[i] / kernelSum).toFloat()
        }

        val horizontal = FloatArray(source.size)
        val output = FloatArray(source.size)

        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                var sum = 0f
                for (k in -radius..radius) {
                    val sampleX = (x + k).coerceIn(0, width - 1)
                    sum += source[row + sampleX] * kernel[k + radius]
                }
                horizontal[row + x] = sum
            }
        }

        for (y in 0 until height) {
            for (x in 0 until width) {
                var sum = 0f
                for (k in -radius..radius) {
                    val sampleY = (y + k).coerceIn(0, height - 1)
                    sum += horizontal[sampleY * width + x] * kernel[k + radius]
                }
                output[y * width + x] = sum
            }
        }
        return output
    }

    private fun grayscaleBitmap(values: FloatArray, width: Int, height: Int): Bitmap {
        val pixels = IntArray(values.size)
        for (i in values.indices) {
            val gray = values[i].roundToInt().coerceIn(0, 255)
            pixels[i] = Color.rgb(gray, gray, gray)
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    private fun otsuThreshold(values: FloatArray): Int {
        val histogram = IntArray(256)
        for (value in values) {
            val index = value.roundToInt().coerceIn(0, 255)
            histogram[index]++
        }

        val total = values.size
        var sum = 0.0
        for (i in 0..255) {
            sum += i.toDouble() * histogram[i].toDouble()
        }

        var sumBackground = 0.0
        var weightBackground = 0
        var bestVariance = -1.0
        var bestThreshold = 127

        for (t in 0..255) {
            weightBackground += histogram[t]
            if (weightBackground == 0) continue
            val weightForeground = total - weightBackground
            if (weightForeground == 0) break

            sumBackground += t.toDouble() * histogram[t].toDouble()
            val meanBackground = sumBackground / weightBackground
            val meanForeground = (sum - sumBackground) / weightForeground
            val difference = meanBackground - meanForeground
            val variance = weightBackground.toDouble() * weightForeground.toDouble() * difference * difference
            if (variance > bestVariance) {
                bestVariance = variance
                bestThreshold = t
            }
        }
        return bestThreshold
    }

    private fun morphology(
        source: ByteArray,
        width: Int,
        height: Int,
        kernelSize: Int,
        erode: Boolean,
        iterations: Int
    ): ByteArray {
        if (iterations <= 0) return source
        val prefix = IntArray((width + 1) * (height + 1))
        var current = source
        var next = ByteArray(source.size)
        repeat(iterations) {
            if (erode) {
                erodeInto(current, next, width, height, kernelSize, prefix)
            } else {
                dilateInto(current, next, width, height, kernelSize, prefix)
            }
            val swap = current
            current = next
            next = swap
        }
        return current
    }

    private fun erodeInto(
        source: ByteArray,
        output: ByteArray,
        width: Int,
        height: Int,
        kernelSize: Int,
        prefix: IntArray
    ) {
        buildIntegral(source, width, height, prefix)
        val stride = width + 1
        val left = kernelSize / 2
        val right = kernelSize - 1 - left
        for (y in 0 until height) {
            val y0 = (y - left).coerceAtLeast(0)
            val y1 = (y + right).coerceAtMost(height - 1)
            for (x in 0 until width) {
                val x0 = (x - left).coerceAtLeast(0)
                val x1 = (x + right).coerceAtMost(width - 1)
                val count = (x1 - x0 + 1) * (y1 - y0 + 1)
                val sum = rectSum(prefix, stride, x0, y0, x1, y1)
                output[y * width + x] = if (sum == count) 1 else 0
            }
        }
    }

    private fun dilateInto(
        source: ByteArray,
        output: ByteArray,
        width: Int,
        height: Int,
        kernelSize: Int,
        prefix: IntArray
    ) {
        buildIntegral(source, width, height, prefix)
        val stride = width + 1
        val left = kernelSize / 2
        val right = kernelSize - 1 - left
        for (y in 0 until height) {
            val y0 = (y - left).coerceAtLeast(0)
            val y1 = (y + right).coerceAtMost(height - 1)
            for (x in 0 until width) {
                val x0 = (x - left).coerceAtLeast(0)
                val x1 = (x + right).coerceAtMost(width - 1)
                val sum = rectSum(prefix, stride, x0, y0, x1, y1)
                output[y * width + x] = if (sum > 0) 1 else 0
            }
        }
    }

    private fun buildIntegral(source: ByteArray, width: Int, height: Int, prefix: IntArray) {
        val stride = width + 1
        for (y in 0 until height) {
            var rowSum = 0
            val sourceRow = y * width
            val previousRow = y * stride
            val outputRow = (y + 1) * stride
            for (x in 0 until width) {
                rowSum += source[sourceRow + x].toInt()
                prefix[outputRow + x + 1] = prefix[previousRow + x + 1] + rowSum
            }
        }
    }

    private inline fun rectSum(
        prefix: IntArray,
        stride: Int,
        x0: Int,
        y0: Int,
        x1: Int,
        y1: Int
    ): Int {
        return prefix[(y1 + 1) * stride + x1 + 1] -
            prefix[y0 * stride + x1 + 1] -
            prefix[(y1 + 1) * stride + x0] +
            prefix[y0 * stride + x0]
    }

    private data class Component(
        val mask: ByteArray,
        val count: Int,
        val start: Int
    )

    private fun largestComponent(source: ByteArray, width: Int, height: Int): Component? {
        val size = source.size
        val visited = ByteArray(size)
        val queue = IntArray(size)
        var bestCount = 0
        var bestStart = -1
        var bestPixels: IntArray? = null

        for (start in 0 until size) {
            if (source[start].toInt() == 0 || visited[start].toInt() != 0) continue

            var head = 0
            var tail = 0
            queue[tail++] = start
            visited[start] = 1

            while (head < tail) {
                val index = queue[head++]
                val x = index % width
                val y = index / width
                for (dy in -1..1) {
                    val ny = y + dy
                    if (ny < 0 || ny >= height) continue
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val nx = x + dx
                        if (nx < 0 || nx >= width) continue
                        val neighbor = ny * width + nx
                        if (source[neighbor].toInt() != 0 && visited[neighbor].toInt() == 0) {
                            visited[neighbor] = 1
                            queue[tail++] = neighbor
                        }
                    }
                }
            }

            if (tail > bestCount) {
                bestCount = tail
                bestStart = start
                bestPixels = queue.copyOf(tail)
            }
        }

        if (bestCount == 0 || bestStart < 0 || bestPixels == null) return null
        val mask = ByteArray(size)
        for (index in bestPixels) {
            mask[index] = 1
        }
        return Component(mask, bestCount, bestStart)
    }

    private fun traceContour(mask: ByteArray, width: Int, height: Int, start: Int): IntArray {
        val startX = start % width
        val startY = start / width
        val dx = intArrayOf(0, 1, 1, 1, 0, -1, -1, -1)
        val dy = intArrayOf(-1, -1, 0, 1, 1, 1, 0, -1)
        val points = ArrayList<Int>(256)
        var x = startX
        var y = startY
        var backtrackDirection = 6
        var steps = 0
        val maxSteps = width * height * 4

        while (steps <= maxSteps) {
            points.add(y * width + x)
            var foundDirection = -1
            for (i in 1..8) {
                val direction = (backtrackDirection + i) % 8
                val nx = x + dx[direction]
                val ny = y + dy[direction]
                if (nx in 0 until width && ny in 0 until height && mask[ny * width + nx].toInt() != 0) {
                    foundDirection = direction
                    break
                }
            }
            if (foundDirection < 0) break
            x += dx[foundDirection]
            y += dy[foundDirection]
            backtrackDirection = (foundDirection + 4) % 8
            steps++
            if (x == startX && y == startY) break
        }
        return points.toIntArray()
    }

    private fun contourPerimeter(contour: IntArray, width: Int): Double {
        if (contour.size < 2) return 0.0
        var perimeter = 0.0
        for (i in 0 until contour.size) {
            val current = contour[i]
            val next = contour[(i + 1) % contour.size]
            val dx = (next % width - current % width).toDouble()
            val dy = (next / width - current / width).toDouble()
            perimeter += sqrt(dx * dx + dy * dy)
        }
        return perimeter
    }

    private fun drawContour(bitmap: Bitmap, contour: IntArray, width: Int) {
        if (contour.size < 2) return
        val path = Path()
        path.moveTo((contour[0] % width).toFloat() + 0.5f, (contour[0] / width).toFloat() + 0.5f)
        for (i in 1 until contour.size) {
            path.lineTo((contour[i] % width).toFloat() + 0.5f, (contour[i] / width).toFloat() + 0.5f)
        }
        path.close()

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.rgb(0, 230, 118)
            strokeWidth = max(2.5f, width / 320f)
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        Canvas(bitmap).drawPath(path, paint)
    }
}




