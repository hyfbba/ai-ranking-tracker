package com.hyfbba.airanking.data

/**
 * 内置种子快照：全部是 2026-12-06 前实测核实过的真实数据。
 * 用途：首次启动 / 全部数据源不可达时兜底展示，明确标注来源与日期。
 * 绝不虚构分数——没有实测数据的榜（WebDev / Vision / Search / OpenCompass）
 * 不提供种子，界面显示“暂无快照，点击重试”。
 */
object SeedData {
    const val TEXT_DATE = "2026-11-22"
    const val AGENT_DATE = "2026-12-03"
    const val SUPERCLUE_DATE = "2026-11-30"

    private fun e(
        rank: Int, name: String, vendor: String, score: Double,
        index: Double? = null, price: Double? = null, effort: String? = null,
        subscores: Map<String, Double> = emptyMap(),
    ) = BoardEntry(rank, name, vendor, score, index = index, priceUsdPerM = price, effort = effort, subscores = subscores)

    /** 文本榜 2026-11-22（来源：BenchLeader 镜像，实测 200）。前 30 名。 */
    val textTop30: List<BoardEntry> = listOf(
        e(1, "Gemini 4 Carbon", "Google", 1527.0, 80.5, 8.00, "high"),
        e(2, "Gemini 4 Argon", "Google", 1520.0, 73.5, 8.00, "high"),
        e(3, "Gemini 4 Neon", "Google", 1512.0, 77.9, 6.00, "high"),
        e(4, "Muse Wonder", "Meta", 1512.0, 69.2, 8.00, "max"),
        e(5, "Claude Opus 5.5", "Anthropic", 1507.0, 73.0, 8.00, "high"),
        e(6, "Claude Fable 5", "Anthropic", 1504.0, 69.3, 20.00, "high"),
        e(7, "Claude Opus 4.6", "Anthropic", 1503.0, 67.5, 10.00, "high"),
        e(8, "Claude Fable 5.2", "Anthropic", 1502.0, 78.6, 16.00, "max"),
        e(9, "Claude Fable 5.1", "Anthropic", 1502.0, 73.9, 20.00, "max"),
        e(10, "Claude Opus 4.7", "Anthropic", 1501.0, 65.7, 10.00, "high"),
        e(11, "Gemini 3.8 Flash", "Google", 1498.0, 65.4, 1.50, "high"),
        e(12, "Muse Spark 1.3", "Meta", 1498.0, 67.9, 2.00, "max"),
        e(13, "Claude Opus 4.6", "Anthropic", 1497.0, 64.8, 10.00, null),
        e(14, "Claude Opus 4.7", "Anthropic", 1494.0, 65.0, 10.00, null),
        e(15, "Muse Spark 1.2", "Meta", 1493.0, 64.4, 2.00, "xhigh"),
        e(16, "Muse Spark 1.1", "Meta", 1491.0, 67.3, 2.00, null),
        e(17, "Gemini 4 Hydrogen", "Google", 1490.0, 73.7, 3.00, "high"),
        e(18, "Claude Opus 5", "Anthropic", 1490.0, 69.9, 10.00, "high"),
        e(19, "Gemini 3.7 Flash", "Google", 1490.0, 66.2, 1.50, "high"),
        e(20, "Muse Spark", "Meta", 1489.0, 66.4, null, null),
        e(21, "Claude Opus 5", "Anthropic", 1489.0, 70.1, 10.00, "max"),
        e(22, "Kimi K3", "Moonshot AI", 1488.0, 65.8, 6.00, "max"),
        e(23, "Gemini 3.1 Pro", "Google", 1487.0, 62.7, 4.50, null),
        e(24, "Gemini 3 Pro", "Google", 1486.0, 60.8, 4.50, null),
        e(25, "GPT-5.6 Sol", "OpenAI", 1485.0, 67.0, 11.25, "xhigh"),
        e(26, "Qwen3.8 Max", "Alibaba", 1484.0, 65.6, 3.00, null),
        e(27, "Kimi K3.1 Pro", "Moonshot AI", 1483.0, 70.3, 4.00, "max"),
        e(28, "Gemini 3.6 Flash", "Google", 1483.0, 64.2, 1.50, "high"),
        e(29, "GPT-6.1 Sol", "OpenAI", 1482.0, 74.7, 4.00, "max"),
        e(30, "Claude Opus 4.8", "Anthropic", 1482.0, 65.3, 10.00, "high"),
    )

    /** 智能体榜 2026-12-03（来源：LMArena Agent Index）。前 6 名。 */
    val agentTop6: List<BoardEntry> = listOf(
        e(1, "Claude Fable 5.2", "Anthropic", 1435.3),
        e(2, "Claude Opus 5.5", "Anthropic", 1350.7),
        e(3, "Gemini 4 Neon", "Google", 1313.3),
        e(4, "Gemini 4 Carbon", "Google", 1305.2),
        e(5, "GPT-6 Astra", "OpenAI", 1283.3),
        e(6, "Claude Sonnet 5.5", "Anthropic", 1280.6),
    )

    /**
     * SuperCLUE 智能指数 2026 年 11 月（来源：superclueai.com 官网渲染页）。
     * 分项顺序：智能体编程、数理推理、幻觉控制、精准指令跟随、长文本。
     */
    val superclueTop17: List<BoardEntry> = listOf(
        e(1, "Qwen4-Max", "Alibaba", 61.61, subscores = mapOf("智能体编程" to 57.69, "数理推理" to 73.68, "幻觉控制" to 73.61, "精准指令跟随" to 31.03, "长文本" to 77.80)),
        e(2, "Kimi-K3.1-Pro", "Moonshot AI", 61.46, subscores = mapOf("智能体编程" to 57.69, "数理推理" to 63.16, "幻觉控制" to 67.78, "精准指令跟随" to 44.83, "长文本" to 87.25)),
        e(3, "Hy4", "Tencent", 61.01, subscores = mapOf("智能体编程" to 57.69, "数理推理" to 68.42, "幻觉控制" to 52.22, "精准指令跟随" to 50.00, "长文本" to 88.86)),
        e(4, "DeepSeek-V4.1-Flash-1017", "DeepSeek", 58.95, subscores = mapOf("智能体编程" to 65.38, "数理推理" to 71.05, "幻觉控制" to 43.89, "精准指令跟随" to 43.10, "长文本" to 66.25)),
        e(5, "GLM-5.3", "Zhipu AI", 50.66, subscores = mapOf("智能体编程" to 53.85, "数理推理" to 65.79, "幻觉控制" to 43.61, "精准指令跟随" to 17.24, "长文本" to 77.60)),
        e(6, "GLM-5.3-Flash", "Zhipu AI", 47.18, subscores = mapOf("智能体编程" to 50.00, "数理推理" to 57.89, "幻觉控制" to 48.89, "精准指令跟随" to 20.69, "长文本" to 57.61)),
        e(7, "Qwen3.8-Max-0902", "Alibaba", 43.22, subscores = mapOf("智能体编程" to 42.31, "数理推理" to 68.42, "幻觉控制" to 33.05, "精准指令跟随" to 20.69, "长文本" to 44.38)),
        e(7, "Hy4-Preview", "Tencent", 42.96, subscores = mapOf("智能体编程" to 42.31, "数理推理" to 57.89, "幻觉控制" to 33.34, "精准指令跟随" to 31.03, "长文本" to 47.87)),
        e(8, "Doubao-Seed-2.1-Pro-260915", "ByteDance", 42.06, subscores = mapOf("智能体编程" to 38.46, "数理推理" to 60.53, "幻觉控制" to 42.09, "精准指令跟随" to 25.86, "长文本" to 37.68)),
        e(8, "MiniMax M3.1-Flash", "MiniMax", 41.35, subscores = mapOf("智能体编程" to 46.15, "数理推理" to 65.79, "幻觉控制" to 31.11, "精准指令跟随" to 5.17, "长文本" to 51.86)),
        e(8, "Step-5-Preview", "StepFun", 41.23, subscores = mapOf("智能体编程" to 46.15, "数理推理" to 57.89, "幻觉控制" to 38.89, "精准指令跟随" to 8.62, "长文本" to 49.39)),
        e(8, "MiniMax-M3", "MiniMax", 41.17, subscores = mapOf("智能体编程" to 42.31, "数理推理" to 63.16, "幻觉控制" to 39.86, "精准指令跟随" to 10.34, "长文本" to 42.88)),
        e(9, "Qwen3.8-Flash", "Alibaba", 39.81, subscores = mapOf("智能体编程" to 46.15, "数理推理" to 57.89, "幻觉控制" to 32.36, "精准指令跟随" to 12.07, "长文本" to 40.68)),
        e(9, "LongCat-2.5-Preview", "Meituan", 39.59, subscores = mapOf("智能体编程" to 42.31, "数理推理" to 55.26, "幻觉控制" to 36.80, "精准指令跟随" to 15.52, "长文本" to 42.14)),
        e(10, "MiMo-V2.6-Flash", "Xiaomi", 36.40, subscores = mapOf("智能体编程" to 42.31, "数理推理" to 57.89, "幻觉控制" to 27.78, "精准指令跟随" to 6.90, "长文本" to 35.74)),
        e(11, "Spark-X2.6", "iFlytek", 35.39, subscores = mapOf("智能体编程" to 26.92, "数理推理" to 68.42, "幻觉控制" to 31.39, "精准指令跟随" to 12.07, "长文本" to 30.72)),
        e(12, "MiMo-V2.6-Pro", "Xiaomi", 34.57, subscores = mapOf("智能体编程" to 38.46, "数理推理" to 50.00, "幻觉控制" to 25.28, "精准指令跟随" to 15.52, "长文本" to 36.83)),
    )

    fun seedSnapshot(board: BoardId): BoardSnapshot? = when (board) {
        BoardId.TEXT -> BoardSnapshot(
            board.key, "BenchLeader（内置快照）", 1764988800000L, TEXT_DATE, textTop30,
            "内置快照为 2026 年 11 月 22 日数据，联网后自动更新",
        )
        BoardId.AGENT -> BoardSnapshot(
            board.key, "LMArena（内置快照）", 1764806400000L, AGENT_DATE, agentTop6,
            "内置快照为 2026 年 12 月 3 日数据，联网后自动更新",
        )
        BoardId.SUPERCLUE -> BoardSnapshot(
            board.key, "SuperCLUE（内置快照）", 1764547200000L, SUPERCLUE_DATE, superclueTop17,
            "内置快照为 2026 年 11 月数据，联网后自动更新",
        )
        else -> null
    }
}
