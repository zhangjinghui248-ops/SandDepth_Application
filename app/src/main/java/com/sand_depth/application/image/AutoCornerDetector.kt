package com.sand_depth.application.image

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Detects the inner corners of a bright, closed square/quadrilateral frame.
 *
 * It finds the largest non-white region that is fully enclosed by the white
 * frame, then takes the four extreme points of that region. Those points lie
 * just inside the frame, which is the area we want to crop.
 */
object AutoCornerDetector {
    private const val MAX_DETECT_SIZE = 1600
    private const val MAX_FRAME_SATURATION = 100
    private const val MAX_FRAME_VARIANCE = 160.0
    fun detect(source: Bitmap): List<Offset>? {
        val scale = min(
            1f,
            MAX_DETECT_SIZE.toFloat() / max(source.width, source.height).toFloat()
        )
        val targetWidth = (source.width * scale).roundToInt().coerceAtLeast(1)
        val targetHeight = (source.height * scale).roundToInt().coerceAtLeast(1)
        val bitmap = if (targetWidth == source.width && targetHeight == source.height) {
            source
        } else {
            Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true)
        }

        val width = bitmap.width
        val height = bitmap.height
        val pixelCount = width * height
        val pixels = IntArray(pixelCount)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val saturation = ByteArray(pixelCount)
        val value = FloatArray(pixelCount)
        for (index in pixels.indices) {
            val color = pixels[index]
            val r = (color ushr 16) and 0xFF
            val g = (color ushr 8) and 0xFF
            val b = color and 0xFF
            val high = maxOf(r, g, b)
            val low = minOf(r, g, b)
            saturation[index] = if (high == 0) {
                0
            } else {
                ((high - low) * 255 / high).toByte()
            }
            value[index] = high.toFloat()
        }

        val frameMask = buildFrameMask(value, saturation, width, height)
        var cleaned = morphology(frameMask, width, height, 7, erode = false, iterations = 1)
        cleaned = morphology(cleaned, width, height, 7, erode = true, iterations = 1)
        cleaned = morphology(cleaned, width, height, 3, erode = true, iterations = 1)
        cleaned = morphology(cleaned, width, height, 3, erode = false, iterations = 1)

        val enclosed = largestEnclosedComponent(cleaned, width, height) ?: return null
        val contour = traceContour(enclosed.mask, width, height, enclosed.start)
        if (contour.size < 4) return null

        var topLeftX = 0
        var topLeftY = 0
        var topRightX = 0
        var topRightY = 0
        var bottomRightX = 0
        var bottomRightY = 0
        var bottomLeftX = 0
        var bottomLeftY = 0
        var minSum = Int.MAX_VALUE
        var maxSum = Int.MIN_VALUE
        var minDiff = Int.MAX_VALUE
        var maxDiff = Int.MIN_VALUE

        for (packed in contour) {
            val x = packed % width
            val y = packed / width
            val sum = x + y
            val diff = x - y
            if (sum < minSum) {
                minSum = sum
                topLeftX = x
                topLeftY = y
            }
            if (sum > maxSum) {
                maxSum = sum
                bottomRightX = x
                bottomRightY = y
            }
            if (diff < minDiff) {
                minDiff = diff
                bottomLeftX = x
                bottomLeftY = y
            }
            if (diff > maxDiff) {
                maxDiff = diff
                topRightX = x
                topRightY = y
            }
        }

        val initialPoints = listOf(
            PixelPoint(topLeftX.toDouble(), topLeftY.toDouble()),
            PixelPoint(topRightX.toDouble(), topRightY.toDouble()),
            PixelPoint(bottomRightX.toDouble(), bottomRightY.toDouble()),
            PixelPoint(bottomLeftX.toDouble(), bottomLeftY.toDouble())
        )
        val refinedPoints = refineCorners(contour, width, height, initialPoints) ?: initialPoints
        val points = refinedPoints.map { point ->
            Offset(point.x.toFloat() / width.toFloat(), point.y.toFloat() / height.toFloat())
        }
        return if (QuadGeometry.isValid(points)) points else null
    }

    /**
     * The frame is a bright, smooth band. Brightness alone is not enough,
     * because pavement and sand can also be bright. A local variance filter
     * removes the textured pavement and sand while keeping the smooth frame.
     */
    private fun buildFrameMask(
        value: FloatArray,
        saturation: ByteArray,
        width: Int,
        height: Int
    ): ByteArray {
        val otsu = otsuValueThreshold(value, saturation)
        val valueThreshold = (otsu * 0.75f).coerceIn(80f, 130f)
        val stride = width + 1
        val integralValue = DoubleArray(stride * (height + 1))
        val integralSquared = DoubleArray(stride * (height + 1))

        for (y in 0 until height) {
            var rowSum = 0.0
            var rowSquaredSum = 0.0
            val sourceRow = y * width
            val previousRow = y * stride
            val outputRow = (y + 1) * stride
            for (x in 0 until width) {
                val sample = value[sourceRow + x].toDouble()
                rowSum += sample
                rowSquaredSum += sample * sample
                integralValue[outputRow + x + 1] = integralValue[previousRow + x + 1] + rowSum
                integralSquared[outputRow + x + 1] =
                    integralSquared[previousRow + x + 1] + rowSquaredSum
            }
        }

        val mask = ByteArray(width * height)
        val radius = 4
        for (y in 0 until height) {
            val y0 = (y - radius).coerceAtLeast(0)
            val y1 = (y + radius).coerceAtMost(height - 1)
            for (x in 0 until width) {
                val x0 = (x - radius).coerceAtLeast(0)
                val x1 = (x + radius).coerceAtMost(width - 1)
                val count = (x1 - x0 + 1) * (y1 - y0 + 1)
                val sum = rectSumDouble(integralValue, stride, x0, y0, x1, y1)
                val squaredSum = rectSumDouble(integralSquared, stride, x0, y0, x1, y1)
                val mean = sum / count
                val variance = (squaredSum / count - mean * mean).coerceAtLeast(0.0)
                val index = y * width + x
                val saturationValue = saturation[index].toInt() and 0xFF
                mask[index] = if (
                    value[index] > valueThreshold &&
                    saturationValue < MAX_FRAME_SATURATION &&
                    variance < MAX_FRAME_VARIANCE
                ) {
                    1
                } else {
                    0
                }
            }
        }
        return mask
    }

    private fun otsuValueThreshold(value: FloatArray, saturation: ByteArray): Float {
        val histogram = IntArray(256)
        var total = 0
        for (index in value.indices) {
            val saturationValue = saturation[index].toInt() and 0xFF
            if (saturationValue >= MAX_FRAME_SATURATION) continue
            val bucket = value[index].roundToInt().coerceIn(0, 255)
            histogram[bucket]++
            total++
        }
        if (total == 0) return 90f

        var sum = 0.0
        for (bucket in 0..255) {
            sum += bucket.toDouble() * histogram[bucket]
        }
        var backgroundWeight = 0
        var backgroundSum = 0.0
        var bestVariance = -1.0
        var threshold = 90
        for (bucket in 0..255) {
            backgroundWeight += histogram[bucket]
            if (backgroundWeight == 0) continue
            val foregroundWeight = total - backgroundWeight
            if (foregroundWeight == 0) break
            backgroundSum += bucket.toDouble() * histogram[bucket]
            val backgroundMean = backgroundSum / backgroundWeight
            val foregroundMean = (sum - backgroundSum) / foregroundWeight
            val difference = backgroundMean - foregroundMean
            val variance = backgroundWeight.toDouble() * foregroundWeight * difference * difference
            if (variance > bestVariance) {
                bestVariance = variance
                threshold = bucket
            }
        }
        return threshold.toFloat()
    }

    private inline fun rectSumDouble(
        prefix: DoubleArray,
        stride: Int,
        x0: Int,
        y0: Int,
        x1: Int,
        y1: Int
    ): Double {
        return prefix[(y1 + 1) * stride + x1 + 1] -
            prefix[y0 * stride + x1 + 1] -
            prefix[(y1 + 1) * stride + x0] +
            prefix[y0 * stride + x0]
    }

    private data class PixelPoint(val x: Double, val y: Double)

    private data class Line(val nx: Double, val ny: Double, val c: Double)

    private fun refineCorners(
        contour: IntArray,
        width: Int,
        height: Int,
        initial: List<PixelPoint>
    ): List<PixelPoint>? {
        val lines = ArrayList<Line>(4)
        for (index in initial.indices) {
            val a = initial[index]
            val b = initial[(index + 1) % initial.size]
            lines += fitLine(contour, width, a, b)
        }

        val topLeft = intersect(lines[3], lines[0]) ?: return null
        val topRight = intersect(lines[0], lines[1]) ?: return null
        val bottomRight = intersect(lines[1], lines[2]) ?: return null
        val bottomLeft = intersect(lines[2], lines[3]) ?: return null
        val refined = listOf(topLeft, topRight, bottomRight, bottomLeft)

        val maxShift = min(width, height) * 0.12
        for (index in refined.indices) {
            val dx = refined[index].x - initial[index].x
            val dy = refined[index].y - initial[index].y
            if (dx * dx + dy * dy > maxShift * maxShift) return null
            if (refined[index].x < -width * 0.05 || refined[index].x > width * 1.05) return null
            if (refined[index].y < -height * 0.05 || refined[index].y > height * 1.05) return null
        }
        return refined
    }

    private fun fitLine(
        contour: IntArray,
        width: Int,
        a: PixelPoint,
        b: PixelPoint
    ): Line {
        val vx = b.x - a.x
        val vy = b.y - a.y
        val lengthSquared = vx * vx + vy * vy
        if (lengthSquared < 1.0) return lineThrough(a, b)

        var count = 0
        var sumX = 0.0
        var sumY = 0.0
        var sumXX = 0.0
        var sumYY = 0.0
        var sumXY = 0.0
        val band = 10.0
        val length = sqrt(lengthSquared)

        for (packed in contour) {
            val x = (packed % width).toDouble()
            val y = (packed / width).toDouble()
            val dx = x - a.x
            val dy = y - a.y
            val t = (dx * vx + dy * vy) / lengthSquared
            if (t < 0.08 || t > 0.92) continue
            if (abs(dx * vy - dy * vx) / length > band) continue
            count++
            sumX += x
            sumY += y
            sumXX += x * x
            sumYY += y * y
            sumXY += x * y
        }

        if (count < 20) return lineThrough(a, b)
        val meanX = sumX / count
        val meanY = sumY / count
        val sxx = sumXX / count - meanX * meanX
        val syy = sumYY / count - meanY * meanY
        val sxy = sumXY / count - meanX * meanY
        val theta = 0.5 * atan2(2.0 * sxy, sxx - syy)
        val directionX = cos(theta)
        val directionY = sin(theta)
        val nx = -directionY
        val ny = directionX
        return Line(nx, ny, nx * meanX + ny * meanY)
    }

    private fun lineThrough(a: PixelPoint, b: PixelPoint): Line {
        val vx = b.x - a.x
        val vy = b.y - a.y
        val length = max(sqrt(vx * vx + vy * vy), 1e-6)
        val nx = -vy / length
        val ny = vx / length
        return Line(nx, ny, nx * a.x + ny * a.y)
    }

    private fun intersect(first: Line, second: Line): PixelPoint? {
        val determinant = first.nx * second.ny - first.ny * second.nx
        if (abs(determinant) < 1e-9) return null
        val x = (first.c * second.ny - second.c * first.ny) / determinant
        val y = (first.nx * second.c - second.nx * first.c) / determinant
        if (!x.isFinite() || !y.isFinite()) return null
        return PixelPoint(x, y)
    }

    private data class Component(
        val mask: ByteArray,
        val count: Int,
        val start: Int
    )

    private fun largestEnclosedComponent(
        whiteMask: ByteArray,
        width: Int,
        height: Int
    ): Component? {
        val size = whiteMask.size
        val visited = ByteArray(size)
        val queue = IntArray(size)
        var bestCount = 0
        var bestStart = -1
        var bestPixels: IntArray? = null

        for (start in 0 until size) {
            if (whiteMask[start].toInt() != 0 || visited[start].toInt() != 0) continue

            var head = 0
            var tail = 0
            var touchesBorder = false
            queue[tail++] = start
            visited[start] = 1

            while (head < tail) {
                val index = queue[head++]
                val x = index % width
                val y = index / width
                if (x == 0 || x == width - 1 || y == 0 || y == height - 1) {
                    touchesBorder = true
                }

                if (x + 1 < width) {
                    val neighbor = index + 1
                    if (whiteMask[neighbor].toInt() == 0 && visited[neighbor].toInt() == 0) {
                        visited[neighbor] = 1
                        queue[tail++] = neighbor
                    }
                }
                if (x > 0) {
                    val neighbor = index - 1
                    if (whiteMask[neighbor].toInt() == 0 && visited[neighbor].toInt() == 0) {
                        visited[neighbor] = 1
                        queue[tail++] = neighbor
                    }
                }
                if (y + 1 < height) {
                    val neighbor = index + width
                    if (whiteMask[neighbor].toInt() == 0 && visited[neighbor].toInt() == 0) {
                        visited[neighbor] = 1
                        queue[tail++] = neighbor
                    }
                }
                if (y > 0) {
                    val neighbor = index - width
                    if (whiteMask[neighbor].toInt() == 0 && visited[neighbor].toInt() == 0) {
                        visited[neighbor] = 1
                        queue[tail++] = neighbor
                    }
                }
            }

            if (!touchesBorder && tail > bestCount) {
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

    private fun traceContour(
        mask: ByteArray,
        width: Int,
        height: Int,
        start: Int
    ): IntArray {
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
                if (
                    nx in 0 until width &&
                    ny in 0 until height &&
                    mask[ny * width + nx].toInt() != 0
                ) {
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

    private fun buildIntegral(
        source: ByteArray,
        width: Int,
        height: Int,
        prefix: IntArray
    ) {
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
}








