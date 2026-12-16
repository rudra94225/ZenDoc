package com.zendoc.studio.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SignatureCleanerCoreTest {

    @Test
    fun `removes uneven paper shadow while keeping dark ink strokes and auto-cropping`() {
        val width = 120
        val height = 60
        val pixels = IntArray(width * height)

        // Create uneven shadow gradient across paper (left side darker gray 130, right side bright 240)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val bgLum = 130 + (x * 110 / width)
                pixels[y * width + x] = (0xFF shl 24) or (bgLum shl 16) or (bgLum shl 8) or bgLum
            }
        }

        // Draw a horizontal dark ink stroke in the center (x=35..85, y=28..31)
        for (y in 28..31) {
            for (x in 35..85) {
                pixels[y * width + x] = 0xFF181818.toInt()
            }
        }

        val cleaned = SignatureCleanerCore.cleanSignature(
            argb = pixels,
            width = width,
            height = height,
            inkStrength = 0.14f,
            autoCrop = true
        )

        // Should crop smaller than original 120x60 canvas
        assertTrue("Expected cropped width < $width, got ${cleaned.width}", cleaned.width < width)
        assertTrue("Expected cropped height < $height, got ${cleaned.height}", cleaned.height < height)

        val darkCount = cleaned.pixels.count { it == 0xFF111111.toInt() }
        val whiteCount = cleaned.pixels.count { it == 0xFFFFFFFF.toInt() }

        assertEquals(cleaned.pixels.size, darkCount + whiteCount)
        assertTrue("Ink stroke pixels must be preserved (got $darkCount)", darkCount >= 120)
        assertTrue("Background must be pure white (got $whiteCount)", whiteCount > darkCount)
    }
}
