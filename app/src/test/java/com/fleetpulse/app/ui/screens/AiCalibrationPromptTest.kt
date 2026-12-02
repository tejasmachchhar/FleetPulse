package com.fleetpulse.app.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiCalibrationPromptTest {

    @Test
    fun `prompt embeds the nominal voltage and an approximate range`() {
        val prompt = aiCalibrationPrompt(60.0)
        assertTrue(prompt.contains("60.0 V"))
        assertTrue(prompt.contains("51.0-67.8 V"))
        assertFalse(prompt.contains("[60V"))
    }

    @Test
    fun `prompt keeps the exact JSON contract used by the importer`() {
        val prompt = aiCalibrationPrompt(48.0)
        assertTrue(prompt.contains("""{"voltage": 54.2, "percent": 90.0}"""))
        assertTrue(prompt.contains("one per line"))
        assertTrue(prompt.contains("0% to 100%"))
    }

    @Test
    fun `prompt asks for rest voltages and plain JSON only`() {
        val prompt = aiCalibrationPrompt(72.0)
        assertTrue(prompt.contains("rest"))
        assertTrue(prompt.contains("ONLY a JSON array"))
        assertTrue(prompt.contains("temperature 0"))
    }

    @Test
    fun `prompt scales with a non-standard pack`() {
        val prompt = aiCalibrationPrompt(72.0)
        assertTrue(prompt.contains("72.0 V"))
        assertTrue(prompt.contains("61.2-81.4 V"))
    }
}
