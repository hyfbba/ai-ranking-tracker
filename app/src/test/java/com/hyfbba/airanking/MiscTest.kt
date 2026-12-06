package com.hyfbba.airanking

import com.hyfbba.airanking.data.BoardEntry
import com.hyfbba.airanking.data.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MiscTest {

    @Test
    fun isNewer_semverComparison() {
        assertTrue(UpdateChecker.isNewer("1.1.0", "1.0.0"))
        assertTrue(UpdateChecker.isNewer("v2.0", "1.9.9"))
        assertTrue(UpdateChecker.isNewer("1.0.1", "1.0.0"))
        assertFalse(UpdateChecker.isNewer("1.0.0", "1.0.0"))
        assertFalse(UpdateChecker.isNewer("1.0.0", "1.1.0"))
        assertFalse(UpdateChecker.isNewer("0.9.9", "1.0.0"))
    }

    @Test
    fun boardEntryKey_isStableAndNormalized() {
        val entry = BoardEntry(rank = 1, name = "Gemini 4 Carbon", vendor = "Google", score = 1527.0)
        assertEquals("Google::gemini-4-carbon", entry.key)
        val entry2 = BoardEntry(rank = 2, name = "Claude Opus 5.5", vendor = "Anthropic", score = 1507.0)
        assertEquals("Anthropic::claude-opus-5-5", entry2.key)
    }
}
