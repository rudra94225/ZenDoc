package com.zendoc.studio.engine

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PresetParserTest {

    @Test
    fun `bundled presets json parses cleanly and has valid dimensions and ranges`() {
        val assetFile = listOf(
            File("src/main/assets/presets.json"),
            File("app/src/main/assets/presets.json")
        ).firstOrNull { it.exists() }

        assertTrue("presets.json must exist in assets", assetFile != null)

        val presets = PresetParser.parseList(assetFile!!.readText())
        assertTrue("Expected at least 5 built-in presets", presets.size >= 5)

        val ids = mutableSetOf<String>()
        for (p in presets) {
            assertTrue("Duplicate preset id: ${p.id}", ids.add(p.id))
            assertTrue("Invalid width for ${p.id}", p.width > 0)
            assertTrue("Invalid height for ${p.id}", p.height > 0)
            assertTrue("Invalid KB range for ${p.id}", p.minKb in 1..p.maxKb)
            assertTrue("Missing lastVerified date for ${p.id}", p.lastVerified.isNotBlank())
        }
    }
}
