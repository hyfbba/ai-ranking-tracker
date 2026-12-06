package com.hyfbba.airanking.data

/**
 * 厂商归类：从模型名自动识别厂商。模型名、厂商名保持英文原文。
 * 顺序很重要：先匹配特征词强的，再匹配通用词。
 */
object Vendor {
    const val OTHER = "其他"

    private val rules: List<Pair<Regex, String>> = listOf(
        Regex("gemini|palm", RegexOption.IGNORE_CASE) to "Google",
        Regex("gpt|openai", RegexOption.IGNORE_CASE) to "OpenAI",
        Regex("claude|opus|sonnet|fable", RegexOption.IGNORE_CASE) to "Anthropic",
        Regex("muse", RegexOption.IGNORE_CASE) to "Meta",
        Regex("llama", RegexOption.IGNORE_CASE) to "Meta",
        Regex("qwen|通义", RegexOption.IGNORE_CASE) to "Alibaba",
        Regex("kimi|moonshot", RegexOption.IGNORE_CASE) to "Moonshot AI",
        Regex("deepseek", RegexOption.IGNORE_CASE) to "DeepSeek",
        Regex("glm|chatglm|智谱", RegexOption.IGNORE_CASE) to "Zhipu AI",
        Regex("grok", RegexOption.IGNORE_CASE) to "xAI",
        Regex("doubao|豆包", RegexOption.IGNORE_CASE) to "ByteDance",
        Regex("ernie|wenxin|文心", RegexOption.IGNORE_CASE) to "Baidu",
        Regex("minimax", RegexOption.IGNORE_CASE) to "MiniMax",
        Regex("mimo", RegexOption.IGNORE_CASE) to "Xiaomi",
        Regex("step", RegexOption.IGNORE_CASE) to "StepFun",
        Regex("longcat", RegexOption.IGNORE_CASE) to "Meituan",
        Regex("spark", RegexOption.IGNORE_CASE) to "iFlytek",
        Regex("^hy\\d|hunyuan|混元", RegexOption.IGNORE_CASE) to "Tencent",
        Regex("darwin", RegexOption.IGNORE_CASE) to "VIDRAFT",
        Regex("sensechat|sensenova|商汤", RegexOption.IGNORE_CASE) to "SenseTime",
        Regex("^yi-|零一", RegexOption.IGNORE_CASE) to "01.AI",
        Regex("baichuan|百川", RegexOption.IGNORE_CASE) to "Baichuan",
        Regex("internlm|书生", RegexOption.IGNORE_CASE) to "Shanghai AI Lab",
        Regex("phi", RegexOption.IGNORE_CASE) to "Microsoft",
        Regex("mistral", RegexOption.IGNORE_CASE) to "Mistral AI",
        Regex("command", RegexOption.IGNORE_CASE) to "Cohere",
    )

    fun classify(modelName: String, logoHint: String? = null): String {
        val hint = logoHint?.lowercase().orEmpty()
        if (hint.isNotBlank()) {
            val byLogo = rules.firstOrNull { (re, _) -> re.containsMatchIn(hint) }
            if (byLogo != null) return byLogo.second
        }
        for ((re, vendor) in rules) {
            if (re.containsMatchIn(modelName)) return vendor
        }
        return OTHER
    }

    /** 厂商首字母头像色（固定映射，保证同一厂商颜色一致）。 */
    fun colorSeed(vendor: String): Int = vendor.hashCode()
}
