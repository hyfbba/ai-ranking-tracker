package com.hyfbba.airanking

import com.hyfbba.airanking.data.Analytics
import com.hyfbba.airanking.data.BoardEntry
import com.hyfbba.airanking.data.BoardId
import com.hyfbba.airanking.data.BoardSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyticsTest {

    private fun entry(rank: Int, name: String, score: Double) =
        BoardEntry(rank = rank, name = name, vendor = "Test", score = score)

    private fun snapshot(entries: List<BoardEntry>, date: String = "2026-12-01") =
        BoardSnapshot("text", "test", 0L, date, entries)

    @Test
    fun computeDeltas_marksNewEntriesAndDeltas() {
        val prev = snapshot(listOf(entry(1, "A", 1500.0), entry(2, "B", 1490.0)))
        val curr = snapshot(
            listOf(entry(1, "B", 1495.0), entry(2, "A", 1498.0), entry(3, "C", 1480.0)),
        )
        val deltas = Analytics.computeDeltas(prev, curr)
        assertEquals(3, deltas.size)
        val b = deltas.first { it.entry.name == "B" }
        assertEquals(1, b.rankDelta)
        assertFalse(b.isNew)
        val a = deltas.first { it.entry.name == "A" }
        assertEquals(-1, a.rankDelta)
        val c = deltas.first { it.entry.name == "C" }
        assertTrue(c.isNew)
        assertNull(c.rankDelta)
    }

    @Test
    fun buildDigest_detectsNewTop10AndDropped() {
        val prev = snapshot(
            listOf(entry(1, "A", 1500.0), entry(2, "B", 1490.0), entry(3, "C", 1480.0)),
        )
        val curr = snapshot(
            listOf(entry(1, "B", 1495.0), entry(2, "A", 1498.0), entry(3, "D", 1485.0)),
        )
        val digest = Analytics.buildDigest(BoardId.TEXT, prev, curr)
        assertEquals(listOf("B"), digest.rises.map { it.entry.name })
        assertEquals(listOf("A"), digest.falls.map { it.entry.name })
        assertEquals(listOf("D"), digest.newEntries.map { it.name })
        assertEquals(listOf("D"), digest.newTop10.map { it.name })
        assertEquals(listOf("C"), digest.droppedTop10.map { it.name })
        assertEquals("B", digest.biggestRise?.entry?.name)
        assertEquals("A", digest.biggestFall?.entry?.name)
    }

    @Test
    fun predictScore_linearTrendExtrapolates() {
        val day = 86_400_000L
        val points = listOf(0L to 1000.0, day to 1010.0, 2 * day to 1020.0)
        val p = Analytics.predictScore(points, 7 * day)
        assertNotNull(p)
        // 每天 +10，7 天后约 1070
        assertTrue(p!!.predictedScore > 1060.0 && p.predictedScore < 1080.0)
        assertTrue(p.confidence in 0.30..0.95)
    }

    @Test
    fun predictScore_tooFewPointsReturnsNull() {
        assertNull(Analytics.predictScore(listOf(0L to 1000.0, 1L to 1001.0), 7L))
        assertNull(Analytics.predictScore(emptyList(), 7L))
    }

    @Test
    fun predictTop10_reordersByPredictedScore() {
        val day = 86_400_000L
        val current = listOf(entry(1, "Slow", 1500.0), entry(2, "Fast", 1490.0))
        val history = mapOf(
            "Test::slow" to listOf(0L to 1500.0, day to 1500.0, 2 * day to 1500.0),
            "Test::fast" to listOf(0L to 1400.0, day to 1450.0, 2 * day to 1490.0),
        )
        val predicted = Analytics.predictTop10(current, history, 9 * day)
        assertEquals("Fast", predicted.first().name)
        assertEquals(1, predicted.first().predictedRank)
        assertEquals(2, predicted.last().predictedRank)
    }

    @Test
    fun valueScore_dividesByPrice() {
        val priced = entry(1, "A", 1527.0).copy(priceUsdPerM = 8.0)
        assertEquals(1527.0 / 8.0, Analytics.valueScore(priced)!!, 0.001)
        assertNull(Analytics.valueScore(entry(1, "B", 1500.0)))
        assertNull(Analytics.valueScore(entry(1, "C", 1500.0).copy(priceUsdPerM = 0.0)))
    }

    @Test
    fun weeklySummary_stableWhenNoChanges() {
        val text = Analytics.weeklySummary(emptyList())
        assertTrue(text.contains("稳定"))
    }

    @Test
    fun weeklySummary_namesBiggestWinner() {
        val prev = snapshot(listOf(entry(1, "A", 1500.0), entry(2, "B", 1490.0)))
        val curr = snapshot(listOf(entry(1, "B", 1495.0), entry(2, "A", 1498.0)))
        val digest = Analytics.buildDigest(BoardId.TEXT, prev, curr)
        val text = Analytics.weeklySummary(listOf(digest))
        assertTrue(text.contains("B"))
        assertTrue(text.contains("上升"))
    }

    @Test
    fun families_nonEmpty() {
        val families = Analytics.families()
        assertTrue(families.isNotEmpty())
        assertTrue(families.any { it.family == "GPT" })
        assertTrue(families.any { it.family == "Claude" })
    }
}
