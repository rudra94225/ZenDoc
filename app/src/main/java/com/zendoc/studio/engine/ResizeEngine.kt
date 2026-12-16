package com.zendoc.studio.engine

/**
 * Pure Kotlin abstraction over platform JPEG encoding so [ResizeEngine]
 * runs identically on Android devices and fast JVM unit tests.
 */
fun interface ImageEncoder {
    fun encodeJpeg(width: Int, height: Int, quality: Int): ByteArray
}

enum class ResizeStatus {
    IN_RANGE,
    PADDED_TO_MIN_KB,
    BELOW_MIN_FIXED_DIMENSIONS,
    ABOVE_MAX_EVEN_AT_MIN_QUALITY
}

data class ResizeRequest(
    val width: Int,
    val height: Int,
    val minKb: Int,
    val maxKb: Int,
    val requiredDpi: Int? = 200,
    val allowSafeMinKbPadding: Boolean = false,
    val minQuality: Int = 10,
    val maxQuality: Int = 100
) {
    init {
        require(width > 0 && height > 0) { "Dimensions must be positive" }
        require(minKb >= 0 && maxKb >= minKb && maxKb > 0) { "Invalid KB range: $minKb..$maxKb" }
    }
}

data class ResizeResult(
    val jpegBytes: ByteArray,
    val width: Int,
    val height: Int,
    val qualityUsed: Int,
    val dpiApplied: Int?,
    val status: ResizeStatus
) {
    val sizeBytes: Int get() = jpegBytes.size
    val sizeKb: Double get() = jpegBytes.size / 1024.0
}

/**
 * Binary-search exact-KB JPEG compression engine.
 * Aims for highest visual sharpness safely below [ResizeRequest.maxKb] (leaving a tiny safety margin),
 * patches JFIF DPI metadata, and cleanly handles the Indian-signature fixed-dimension minKb trap.
 */
class ResizeEngine {

    fun compressToRange(
        request: ResizeRequest,
        encoder: ImageEncoder
    ): ResizeResult {
        val minBytes = request.minKb * 1024
        val maxBytes = request.maxKb * 1024
        // Leave 512 bytes headroom below maxBytes (when range allows) so DPI header never pushes over limit
        val safetyTargetMax = if (maxBytes - minBytes > 2048) maxBytes - 512 else maxBytes

        fun encodeWithDpi(quality: Int): ByteArray {
            val raw = encoder.encodeJpeg(request.width, request.height, quality)
            return if (request.requiredDpi != null) {
                JfifDpiPatcher.patchDpi(raw, request.requiredDpi)
            } else {
                raw
            }
        }

        // Fast check at maxQuality first
        val bestQualityBytes = encodeWithDpi(request.maxQuality)
        if (bestQualityBytes.size <= maxBytes) {
            return finalizeWhenUnderMax(
                bytes = bestQualityBytes,
                quality = request.maxQuality,
                minBytes = minBytes,
                request = request
            )
        }

        // Fast check at minQuality
        val lowestQualityBytes = encodeWithDpi(request.minQuality)
        if (lowestQualityBytes.size > maxBytes) {
            return ResizeResult(
                jpegBytes = lowestQualityBytes,
                width = request.width,
                height = request.height,
                qualityUsed = request.minQuality,
                dpiApplied = request.requiredDpi,
                status = ResizeStatus.ABOVE_MAX_EVEN_AT_MIN_QUALITY
            )
        }

        // Binary search for highest quality with size <= safetyTargetMax (or maxBytes)
        var low = request.minQuality
        var high = request.maxQuality
        var bestBytes = lowestQualityBytes
        var bestQuality = request.minQuality

        while (low <= high) {
            val mid = (low + high) ushr 1
            val candidate = encodeWithDpi(mid)
            if (candidate.size <= safetyTargetMax) {
                bestBytes = candidate
                bestQuality = mid
                low = mid + 1
            } else if (candidate.size <= maxBytes && bestBytes.size < minBytes) {
                bestBytes = candidate
                bestQuality = mid
                high = mid - 1
            } else {
                high = mid - 1
            }
        }

        return finalizeWhenUnderMax(
            bytes = bestBytes,
            quality = bestQuality,
            minBytes = minBytes,
            request = request
        )
    }

    private fun finalizeWhenUnderMax(
        bytes: ByteArray,
        quality: Int,
        minBytes: Int,
        request: ResizeRequest
    ): ResizeResult {
        if (bytes.size >= minBytes) {
            return ResizeResult(
                jpegBytes = bytes,
                width = request.width,
                height = request.height,
                qualityUsed = quality,
                dpiApplied = request.requiredDpi,
                status = ResizeStatus.IN_RANGE
            )
        }

        if (request.allowSafeMinKbPadding) {
            val targetWithBuffer = minOf(minBytes + 256, request.maxKb * 1024)
            val padded = JfifDpiPatcher.padToMinBytes(bytes, targetWithBuffer)
            return ResizeResult(
                jpegBytes = padded,
                width = request.width,
                height = request.height,
                qualityUsed = quality,
                dpiApplied = request.requiredDpi,
                status = ResizeStatus.PADDED_TO_MIN_KB
            )
        }

        return ResizeResult(
            jpegBytes = bytes,
            width = request.width,
            height = request.height,
            qualityUsed = quality,
            dpiApplied = request.requiredDpi,
            status = ResizeStatus.BELOW_MIN_FIXED_DIMENSIONS
        )
    }
}
