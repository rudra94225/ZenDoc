package com.zendoc.studio.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResizeEngineTest {

    private val engine = ResizeEngine()

    /**
     * Generates a synthetic valid JPEG byte array whose size scales cleanly with [quality].
     */
    private fun fakeJpeg(totalSize: Int): ByteArray {
        val size = maxOf(totalSize, 24)
        val data = ByteArray(size) { 0x55 }
        data[0] = 0xFF.toByte()
        data[1] = 0xD8.toByte()
        data[size - 2] = 0xFF.toByte()
        data[size - 1] = 0xD9.toByte()
        return data
    }

    @Test
    fun `binary search lands strictly inside target KB range and injects DPI`() {
        val request = ResizeRequest(
            width = 276,
            height = 354,
            minKb = 20,
            maxKb = 50,
            requiredDpi = 200
        )

        val result = engine.compressToRange(request) { _, _, quality ->
            // Simulates 10 KB at Q=10 up to 100 KB at Q=100
            fakeJpeg(quality * 1024)
        }

        assertEquals(ResizeStatus.IN_RANGE, result.status)
        assertTrue("Size ${result.sizeBytes} must be >= 20 KB", result.sizeBytes >= 20 * 1024)
        assertTrue("Size ${result.sizeBytes} must be <= 50 KB", result.sizeBytes <= 50 * 1024)
        assertTrue("Valid JPEG markers preserved", JfifDpiPatcher.isValidJpeg(result.jpegBytes))
        assertEquals(200 to 200, JfifDpiPatcher.readDpi(result.jpegBytes))
    }

    @Test
    fun `fixed dimension signature below minKb reports honestly when padding is disabled`() {
        val request = ResizeRequest(
            width = 140,
            height = 60,
            minKb = 10,
            maxKb = 20,
            requiredDpi = 200,
            allowSafeMinKbPadding = false
        )

        val result = engine.compressToRange(request) { _, _, _ ->
            // Crisp white-bg signature compresses to only 5 KB even at Q=100
            fakeJpeg(5 * 1024)
        }

        assertEquals(ResizeStatus.BELOW_MIN_FIXED_DIMENSIONS, result.status)
        assertTrue(result.sizeBytes < 10 * 1024)
    }

    @Test
    fun `fixed dimension signature pads cleanly into range when safe padding is enabled`() {
        val request = ResizeRequest(
            width = 140,
            height = 60,
            minKb = 10,
            maxKb = 20,
            requiredDpi = 300,
            allowSafeMinKbPadding = true
        )

        val result = engine.compressToRange(request) { _, _, _ ->
            fakeJpeg(5 * 1024)
        }

        assertEquals(ResizeStatus.PADDED_TO_MIN_KB, result.status)
        assertTrue("Padded size ${result.sizeBytes} must be >= 10 KB", result.sizeBytes >= 10 * 1024)
        assertTrue("Padded size ${result.sizeBytes} must be <= 20 KB", result.sizeBytes <= 20 * 1024)
        assertTrue(JfifDpiPatcher.isValidJpeg(result.jpegBytes))
        assertEquals(300 to 300, JfifDpiPatcher.readDpi(result.jpegBytes))
    }

    @Test
    fun `reports above max cleanly when even min quality exceeds limit`() {
        val request = ResizeRequest(
            width = 600,
            height = 600,
            minKb = 10,
            maxKb = 20,
            requiredDpi = 200
        )

        val result = engine.compressToRange(request) { _, _, _ ->
            fakeJpeg(35 * 1024)
        }

        assertEquals(ResizeStatus.ABOVE_MAX_EVEN_AT_MIN_QUALITY, result.status)
    }
}
