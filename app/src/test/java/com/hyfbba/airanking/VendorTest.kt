package com.hyfbba.airanking

import com.hyfbba.airanking.data.Vendor
import org.junit.Assert.assertEquals
import org.junit.Test

class VendorTest {

    @Test
    fun classify_knownModels() {
        assertEquals("Google", Vendor.classify("Gemini 4 Carbon"))
        assertEquals("Anthropic", Vendor.classify("Claude Opus 5.5"))
        assertEquals("OpenAI", Vendor.classify("GPT-6 Astra"))
        assertEquals("Meta", Vendor.classify("Muse Wonder"))
        assertEquals("Alibaba", Vendor.classify("Qwen4-Max"))
        assertEquals("Moonshot AI", Vendor.classify("Kimi K3"))
        assertEquals("DeepSeek", Vendor.classify("DeepSeek-V4.1-Flash-1017"))
        assertEquals("Zhipu AI", Vendor.classify("GLM-5.3"))
        assertEquals("xAI", Vendor.classify("Grok 4.20"))
        assertEquals("ByteDance", Vendor.classify("Doubao-1.5"))
    }

    @Test
    fun classify_unknownReturnsOther() {
        assertEquals(Vendor.OTHER, Vendor.classify("SomeRandomModel-9"))
    }
}
