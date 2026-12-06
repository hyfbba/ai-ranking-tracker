package com.hyfbba.airanking

import com.hyfbba.airanking.data.BoardId
import com.hyfbba.airanking.data.remote.BenchLeaderParser
import com.hyfbba.airanking.data.remote.HfRowsParser
import com.hyfbba.airanking.data.remote.WulongParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ParsersTest {

    @Test
    fun hfRows_parsesRowsApi() {
        val json = """
            {"rows":[
              {"row":{"model_name":"Gemini 4 Carbon","organization":"Google","license":"proprietary",
               "rating":1527.5,"rating_lower":1515.0,"rating_upper":1540.0,"vote_count":12345,"rank":1,
               "leaderboard_publish_date":"2026-11-22"}},
              {"row":{"model_name":"Claude Opus 5.5","organization":"Anthropic",
               "rating":1507.0,"rank":2}}
            ]}
        """.trimIndent()
        val snap = HfRowsParser.parse(json, BoardId.TEXT, "Hugging Face 官方数据集")
        assertNotNull(snap)
        assertEquals(2, snap!!.entries.size)
        val first = snap.entries[0]
        assertEquals("Gemini 4 Carbon", first.name)
        assertEquals("Google", first.vendor)
        assertEquals(1527.5, first.score, 0.001)
        assertEquals(1515.0, first.scoreLower!!, 0.001)
        assertEquals(1540.0, first.scoreUpper!!, 0.001)
        assertEquals(12345L, first.battles)
        assertEquals("2026-11-22", snap.resultDate)
    }

    @Test
    fun hfRows_invalidJsonReturnsNull() {
        assertNull(HfRowsParser.parse("not json", BoardId.TEXT, "test"))
        assertNull(HfRowsParser.parse("""{"rows":[]}""", BoardId.TEXT, "test"))
    }

    @Test
    fun wulong_parsesModelsArray() {
        val json = """
            {"models":[
              {"model":"GPT-6 Astra","vendor":"OpenAI","score":1498.0,"rank":1,"license":"proprietary"},
              {"model":"Gemini 4 Neon","score":1512.0,"rank":2}
            ]}
        """.trimIndent()
        val snap = WulongParser.parse(json, BoardId.TEXT, "wulong.dev 镜像")
        assertNotNull(snap)
        assertEquals(2, snap!!.entries.size)
        assertEquals("GPT-6 Astra", snap.entries[0].name)
        assertEquals("OpenAI", snap.entries[0].vendor)
        // 无厂商时按模型名自动识别
        assertEquals("Google", snap.entries[1].vendor)
    }

    @Test
    fun benchLeader_parsesServerRenderedTable() {
        val html = """
            <html><body><table>
            <tr><td>1</td><td><span>Gemini 4 Carbon</span></td><td>1527.0</td><td>80.5</td><td>2026-11-22</td><td>$8.00</td></tr>
            <tr><td>2</td><td><span>Claude Opus 5.5</span></td><td>1507.0</td><td>73.0</td><td>2026-11-22</td><td>$8.00</td></tr>
            <tr><td>Rank</td><td>Model</td><td>Score</td></tr>
            </table></body></html>
        """.trimIndent()
        val result = BenchLeaderParser.parse(html)
        assertEquals(2, result.entries.size)
        val first = result.entries[0]
        assertEquals("Gemini 4 Carbon", first.name)
        assertEquals("Google", first.vendor)
        assertEquals(1527.0, first.score, 0.001)
        assertEquals(80.5, first.index!!, 0.001)
        assertEquals(8.0, first.priceUsdPerM!!, 0.001)
        assertEquals("2026-11-22", result.resultDate)
    }
}
