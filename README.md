# AI 榜单

[![Android CI](https://github.com/hyfbba/ai-ranking-tracker/actions/workflows/android.yml/badge.svg)](https://github.com/hyfbba/ai-ranking-tracker/actions/workflows/android.yml)

Android 应用：LMArena、SuperCLUE、OpenCompass 模型排名一览。

## 功能

- **今日首页**：今日焦点卡、前三名领奖台、你的关注（迷你趋势线）、变化日报入口、榜单周报解读
- **榜单**：LMArena 文本榜 / 智能体榜 / 网页开发榜 / 视觉榜 / 搜索榜 + SuperCLUE + OpenCompass，7 榜横向滑动切换；前 100 名、分数、95% 置信区间、对战次数、分项分数；厂商筛选；按分数 / 变化幅度 / 厂商排序；下拉刷新；历史快照回看（时间机器）
- **模型详情**：总览 / 分项分数 / 历史曲线（7/30/90 天）/ 参数档案（上下文、价格、许可证、发布日期）
- **对比**：最多同时对比 3 个模型，六维能力雷达重叠对比 + 各榜分数对照
- **收藏**：关注模型、排名变化提醒（跌出前 3/5/10 名可调）
- **创新功能**：排名预测（近 30 天走势外推 + 置信度，下周自动对答案）、预测擂台（本地积分与准确率）、价格-性能散点图、模型家族谱系、新模型雷达、性价比榜、厂商页、自定义榜单、变化日报、分享卡片、桌面小组件
- **设置**：主题（跟随系统 / 深色 / 浅色）、强调色、中英文切换（立即生效）、流畅模式、TG 分级触觉反馈、每日自动刷新（默认关）、缓存管理（上限 + 90 天保留 + 一键清理）、应用内更新检查（GitHub Releases）

## 设计

- Kotlin + Jetpack Compose，minSdk 26，无 Google Play 服务 / Firebase
- Apple HIG 风格：深色底 `#121212`、扁平内容卡、液态玻璃只用在功能层（Tab 栏、顶栏、底部弹出卡片），低内存设备自动降级
- TG 式动效：弹簧物理、共享元素过渡、错峰入场、数字滚动、手势跟手可取消；60/120Hz 不掉帧
- 金标联盟公平运行内存：单进程、无后台服务、无保活、`onTrimMemory` 释放缓存、状态持久化可恢复

## 数据架构（国内可用）

LMArena 官网有 Cloudflare 拦截，App 不直连官网。拉取顺序：

1. **jsDelivr CDN**：仓库 Actions 每 6 小时抓榜单写 `data/<board>-latest.json`，App 从 CDN 拉（国内快）
2. **raw.githubusercontent.com**：备用中转
3. **BenchLeader 镜像站**：直连 HTML 表格解析
4. **wulong.dev 镜像 API**：备用
5. 国内榜：SuperCLUE / OpenCompass 官网直连（最佳努力）

兜底：本地缓存 + 内置真实快照（文本榜 2026-11-22 前 30、智能体榜 2026-12-03 前 6、SuperCLUE 2026-11 前 17，全部实测核实过）。每条数据标注来源与更新时间，绝不虚构分数。

> 注意：Hugging Face 的 rows/splits API 已对 `lmarena-ai/leaderboard-dataset` 停用（2026-12-06 实测 404），只有 parquet 文件可用；抓数工作流用 pyarrow 解析 parquet，App 端不解析 parquet。

## 构建

```bash
# 需要 JDK 17 + Android SDK（API 35）
./gradlew assembleDebug   # 输出 app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest lintDebug
```

CI（`.github/workflows/android.yml`）：push / PR 时自动跑 lint + 单元测试 + 编 debug APK，产物在 Actions 的 Artifacts 里。

抓数工作流（`.github/workflows/fetch-data.yml`）：每 6 小时运行 `scripts/fetch_data.py`，更新 `data/` 下的榜单 JSON。

## 许可证

数据来源于公开榜单（LMArena、SuperCLUE、OpenCompass、BenchLeader、Hugging Face），仅供参考。
