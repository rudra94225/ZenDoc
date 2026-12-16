package com.zendoc.studio.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import com.zendoc.studio.engine.FormPreset
import com.zendoc.studio.engine.ImageEncoder
import com.zendoc.studio.engine.PresetType
import com.zendoc.studio.engine.ResizeEngine
import com.zendoc.studio.engine.ResizeRequest
import com.zendoc.studio.engine.ResizeResult
import com.zendoc.studio.engine.SignatureCleanerCore
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

data class ProcessingOptions(
    val rotationDegrees: Int = 0,
    val addDopStrip: Boolean = false,
    val candidateName: String = "",
    val photoDate: String = "",
    val inkStrength: Float = 0.14f,
    val autoCropSignature: Boolean = true,
    val allowSafeMinKbPadding: Boolean = true
)

data class ProcessedOutput(
    val previewBitmap: Bitmap,
    val resizeResult: ResizeResult
)

/**
 * Memory-safe Android image pipeline:
 * 1. Uses ImageDecoder (API 28+) with ALLOCATOR_SOFTWARE & downsampling (handles HEIC/WebP/PNG/JPG + EXIF auto-rotation)
 *    with a fixed two-pass BitmapFactory + ExifInterface fallback for API 26-27 or unusual providers.
 * 2. Applies EXIF orientation BEFORE re-encoding (so photos never save sideways while EXIF/GPS gets stripped).
 * 3. Supports Form Photo center-crop + optional Name/DOP white bottom strip.
 * 4. Supports Signature adaptive shadow removal + aspect-fit on pure white canvas.
 */
class AndroidImageProcessor(private val context: Context) {

    private val resizeEngine = ResizeEngine()

    fun decodeOrientedSampled(uri: Uri, maxEdge: Int = 1600): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decodedByImageDecoder = runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    // CRITICAL: Software allocator required so Canvas/getPixels never crash on Hardware Bitmaps
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val srcW = info.size.width
                    val srcH = info.size.height
                    val largest = max(srcW, srcH)
                    if (largest > maxEdge) {
                        val scale = maxEdge.toFloat() / largest.toFloat()
                        val targetW = max(1, (srcW * scale).toInt())
                        val targetH = max(1, (srcH * scale).toInt())
                        decoder.setTargetSize(targetW, targetH)
                    }
                }
            }.getOrNull()

            if (decodedByImageDecoder != null) {
                return decodedByImageDecoder
            }
        }

        return decodeWithBitmapFactory(uri, maxEdge)
    }

    private fun decodeWithBitmapFactory(uri: Uri, maxEdge: Int): Bitmap {
        val orientation = readExifOrientation(uri)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = context.contentResolver.openInputStream(uri)
            ?: error("Unable to open image stream")
        boundsStream.use { stream ->
            // Note: decodeStream intentionally returns null when inJustDecodeBounds = true
            BitmapFactory.decodeStream(stream, null, bounds)
        }

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            error("Unsupported or corrupted image format")
        }

        var sampleSize = 1
        val largest = max(bounds.outWidth, bounds.outHeight)
        while (largest / sampleSize > maxEdge * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val decodeStream = context.contentResolver.openInputStream(uri)
            ?: error("Unable to open image stream for decoding")
        val decoded = decodeStream.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: error("Failed to decode bitmap")

        return applyExifOrientation(decoded, orientation)
    }

    fun processForPreset(
        sourceBitmap: Bitmap,
        preset: FormPreset,
        options: ProcessingOptions
    ): ProcessedOutput {
        val rotated = if (options.rotationDegrees % 360 != 0) {
            rotateBitmap(sourceBitmap, options.rotationDegrees.toFloat())
        } else {
            sourceBitmap
        }

        val preparedBitmap = when (preset.type) {
            PresetType.PHOTO -> {
                val cropped = centerCropScale(rotated, preset.width, preset.height)
                if (options.addDopStrip && (options.candidateName.isNotBlank() || options.photoDate.isNotBlank())) {
                    drawDopStrip(cropped, options.candidateName.trim(), options.photoDate.trim())
                } else {
                    cropped
                }
            }
            PresetType.SIGNATURE -> {
                val cleaned = runSignatureCleaner(
                    rotated,
                    inkStrength = options.inkStrength,
                    autoCrop = options.autoCropSignature
                )
                fitInsideWhiteCanvas(cleaned, preset.width, preset.height)
            }
        }

        val encoder = ImageEncoder { _, _, quality ->
            val baos = ByteArrayOutputStream()
            preparedBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            baos.toByteArray()
        }

        val request = ResizeRequest(
            width = preset.width,
            height = preset.height,
            minKb = preset.minKb,
            maxKb = preset.maxKb,
            requiredDpi = preset.requiredDpi,
            allowSafeMinKbPadding = options.allowSafeMinKbPadding
        )

        val result = resizeEngine.compressToRange(request, encoder)
        val preview = BitmapFactory.decodeByteArray(result.jpegBytes, 0, result.jpegBytes.size)
            ?: preparedBitmap

        if (rotated !== sourceBitmap && rotated !== preparedBitmap) {
            rotated.recycle()
        }
        if (preparedBitmap !== sourceBitmap && preparedBitmap !== preview) {
            preparedBitmap.recycle()
        }

        return ProcessedOutput(previewBitmap = preview, resizeResult = result)
    }

    private fun runSignatureCleaner(
        bitmap: Bitmap,
        inkStrength: Float,
        autoCrop: Boolean
    ): Bitmap {
        val working = if (max(bitmap.width, bitmap.height) > 1200) {
            val scale = 1200f / max(bitmap.width, bitmap.height)
            Bitmap.createScaledBitmap(
                bitmap,
                max(1, (bitmap.width * scale).toInt()),
                max(1, (bitmap.height * scale).toInt()),
                true
            )
        } else {
            bitmap
        }

        val pixels = IntArray(working.width * working.height)
        working.getPixels(pixels, 0, working.width, 0, 0, working.width, working.height)

        val cleaned = SignatureCleanerCore.cleanSignature(
            argb = pixels,
            width = working.width,
            height = working.height,
            inkStrength = inkStrength,
            autoCrop = autoCrop
        )

        if (working !== bitmap) working.recycle()

        return Bitmap.createBitmap(
            cleaned.pixels,
            cleaned.width,
            cleaned.height,
            Bitmap.Config.ARGB_8888
        )
    }

    private fun centerCropScale(src: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val output = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.WHITE)

        val scale = max(targetW.toFloat() / src.width, targetH.toFloat() / src.height)
        val scaledW = src.width * scale
        val scaledH = src.height * scale
        val dx = (targetW - scaledW) / 2f
        val dy = (targetH - scaledH) / 2f

        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(src, matrix, paint)
        return output
    }

    private fun fitInsideWhiteCanvas(src: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val output = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.WHITE)

        val marginX = (targetW * 0.06f)
        val marginY = (targetH * 0.10f)
        val availW = max(1f, targetW - marginX * 2)
        val availH = max(1f, targetH - marginY * 2)

        val scale = min(availW / src.width, availH / src.height)
        val drawW = src.width * scale
        val drawH = src.height * scale
        val dx = (targetW - drawW) / 2f
        val dy = (targetH - drawH) / 2f

        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(src, matrix, paint)
        return output
    }

    private fun drawDopStrip(base: Bitmap, name: String, date: String): Bitmap {
        val copy = base.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(copy)

        val lines = buildList {
            if (name.isNotBlank()) add(name.uppercase())
            if (date.isNotBlank()) add("DOP: $date")
        }
        if (lines.isEmpty()) return copy

        val stripHeight = (copy.height * if (lines.size == 2) 0.19f else 0.12f).toInt()
        val stripTop = copy.height - stripHeight

        val bgPaint = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, stripTop.toFloat(), copy.width.toFloat(), copy.height.toFloat(), bgPaint)

        val borderPaint = Paint().apply {
            color = Color.rgb(210, 210, 210)
            strokeWidth = 1f
        }
        canvas.drawLine(0f, stripTop.toFloat(), copy.width.toFloat(), stripTop.toFloat(), borderPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val slotHeight = stripHeight.toFloat() / lines.size
        val maxTextWidth = copy.width * 0.90f

        lines.forEachIndexed { index, line ->
            var textSize = slotHeight * 0.62f
            textPaint.textSize = textSize
            val bounds = Rect()
            textPaint.getTextBounds(line, 0, line.length, bounds)
            if (bounds.width() > maxTextWidth && bounds.width() > 0) {
                textSize *= (maxTextWidth / bounds.width())
                textPaint.textSize = textSize
                textPaint.getTextBounds(line, 0, line.length, bounds)
            }
            val centerY = stripTop + slotHeight * (index + 0.5f) - bounds.exactCenterY()
            canvas.drawText(line, copy.width / 2f, centerY, textPaint)
        }

        if (base !== copy) base.recycle()
        return copy
    }

    private fun readExifOrientation(uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (transformed !== bitmap) bitmap.recycle()
        return transformed
    }

    private fun rotateBitmap(bitmap: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
