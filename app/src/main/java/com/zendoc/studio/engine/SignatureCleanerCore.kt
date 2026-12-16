package com.zendoc.studio.engine

import kotlin.math.max
import kotlin.math.min

data class CleanedPixels(
    val pixels: IntArray,
    val width: Int,
    val height: Int
)

/**
 * Pure Kotlin O(N) Local Adaptive Thresholding using an Integral Image (Bradley-Roth method).
 * Removes uneven phone shadows on white paper while keeping ink strokes crisp black.
 * Zero OpenCV dependency. 100% JVM unit-testable.
 */
object SignatureCleanerCore {

    private const val PURE_WHITE = 0xFFFFFFFF.toInt()
    private const val CRISP_BLACK = 0xFF111111.toInt()

    /**
     * @param argb Input ARGB pixel array of size [width] * [height]
     * @param inkStrength Sensitivity in 0.04f..0.35f (lower = catches lighter ink, higher = stricter shadow removal)
     * @param autoCrop Whether to crop tightly around detected ink strokes with a clean margin
     */
    fun cleanSignature(
        argb: IntArray,
        width: Int,
        height: Int,
        inkStrength: Float = 0.14f,
        autoCrop: Boolean = true
    ): CleanedPixels {
        require(width > 0 && height > 0 && argb.size == width * height) {
            "Invalid pixel buffer dimensions"
        }

        val thresholdFactor = (1.0f - inkStrength.coerceIn(0.04f, 0.35f))

        // 1. Convert to grayscale luminance (0..255)
        val gray = IntArray(width * height)
        for (i in argb.indices) {
            val p = argb[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            gray[i] = (r * 299 + g * 587 + b * 114) / 1000
        }

        // 2. Build Integral Image (Summed-Area Table) in O(N)
        val integral = LongArray(width * height)
        for (y in 0 until height) {
            var rowSum = 0L
            val rowOffset = y * width
            for (x in 0 until width) {
                rowSum += gray[rowOffset + x]
                integral[rowOffset + x] = if (y == 0) {
                    rowSum
                } else {
                    integral[(y - 1) * width + x] + rowSum
                }
            }
        }

        // 3. Adaptive local mean thresholding
        val windowRadius = max(8, min(width, height) / 16)
        val out = IntArray(width * height)

        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1

        for (y in 0 until height) {
            val y1 = max(0, y - windowRadius)
            val y2 = min(height - 1, y + windowRadius)
            val rowOffset = y * width

            for (x in 0 until width) {
                val x1 = max(0, x - windowRadius)
                val x2 = min(width - 1, x + windowRadius)

                val count = (x2 - x1 + 1) * (y2 - y1 + 1)
                var sum = integral[y2 * width + x2]
                if (y1 > 0) sum -= integral[(y1 - 1) * width + x2]
                if (x1 > 0) sum -= integral[y2 * width + (x1 - 1)]
                if (y1 > 0 && x1 > 0) sum += integral[(y1 - 1) * width + (x1 - 1)]

                val lum = gray[rowOffset + x]
                val isInk = (lum * count) < (sum * thresholdFactor) && lum < 210

                if (isInk) {
                    out[rowOffset + x] = CRISP_BLACK
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                } else {
                    out[rowOffset + x] = PURE_WHITE
                }
            }
        }

        if (!autoCrop || maxX <= minX || maxY <= minY) {
            return CleanedPixels(out, width, height)
        }

        // 4. Tight crop around detected ink with breathing margin
        val padX = max(8, ((maxX - minX) * 0.08f).toInt())
        val padY = max(8, ((maxY - minY) * 0.14f).toInt())

        val cropX1 = max(0, minX - padX)
        val cropY1 = max(0, minY - padY)
        val cropX2 = min(width - 1, maxX + padX)
        val cropY2 = min(height - 1, maxY + padY)

        val cropW = cropX2 - cropX1 + 1
        val cropH = cropY2 - cropY1 + 1
        val cropped = IntArray(cropW * cropH)

        for (row in 0 until cropH) {
            System.arraycopy(
                out,
                (cropY1 + row) * width + cropX1,
                cropped,
                row * cropW,
                cropW
            )
        }

        return CleanedPixels(cropped, cropW, cropH)
    }
}
