package com.fleetpulse.app.data.update

/**
 * Extracts one short, plain-text update description from markdown release
 * notes for the Home update chip. Headings, code fences and blockquotes are
 * skipped, list markers/markdown emphasis are stripped, and the result is
 * capped so the chip stays compact.
 */
fun summarizeUpdateNotes(notes: String?, maxChars: Int = 160): String {
    val candidate = notes
        ?.lineSequence()
        ?.map { it.trim() }
        ?.filter { line ->
            line.isNotEmpty() &&
                !line.startsWith("#") &&
                !line.startsWith("```") &&
                !line.startsWith(">")
        }
        ?.map { line ->
            line
                .replace(Regex("^([-*+]\\s+|\\d+[.)]\\s+)"), "")
                .replace("**", "")
                .replace("__", "")
                .replace("`", "")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
        ?.firstOrNull { it.isNotEmpty() }
    val text = candidate?.take(maxChars)?.trim().orEmpty()
    return text.ifEmpty { "A newer FleetPulse release is available." }
}
