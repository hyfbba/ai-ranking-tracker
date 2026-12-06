#!/usr/bin/env python3
"""每 6 小时抓一次榜单，写出 data/<board>-latest.json 与日归档。

拉取顺序与 App 内 RelayClient 一致（优先顺序）：
  LMArena 五榜：Hugging Face 官方数据集 parquet（pyarrow 解析；CI 里 pip 安装）
    → BenchLeader 镜像站 → wulong.dev 镜像
  国内榜：SuperCLUE / OpenCompass 官网直连（JS 渲染站，最佳努力；拉不到就跳过，不覆盖旧数据）

注意：HF 的 rows/splits API 已对该数据集停用（2026-12-06 实测 404），
只能走 parquet 文件；App 端不解析 parquet，改走仓库中转 JSON。

输出 JSON 与 App 的 BoardSnapshot 结构一致（kotlinx.serialization 可直接解析）。
只用标准库，无第三方依赖。某路失败重试一次，全部失败则保留旧文件并退出 0
（不把空数据推上去；App 侧有本地缓存 + 内置快照兜底）。
"""
import json
import re
import sys
import time
import urllib.error
import urllib.request
from datetime import date
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DATA_DIR = ROOT / "data"
HISTORY_DIR = DATA_DIR / "history"
UA = {"User-Agent": "AI-Ranking-Tracker-Fetcher/1.0 (GitHub Actions)"}

HF_CONFIG = {
    "text": "text",
    "agent": "agent",
    "webdev": "webdev",
    "vision": "vision",
    "search": "search",
}
BENCHLEADER_PATHS = {
    "text": ["lmarena_text", ""],
    "agent": ["lmarena_agent_index"],
    "webdev": ["lmarena_webdev", "coding"],
    "vision": ["lmarena_vision"],
    "search": ["lmarena_search"],
}
WULONG_NAME = {
    "text": "text",
    "agent": "agent",
    "webdev": "webdev",
    "vision": "vision",
    "search": "search",
}
BOARDS = ["text", "agent", "webdev", "vision", "search", "superclue", "opencompass"]

# 厂商识别（与 App 内 Vendor.kt 同步，顺序很重要：特征词强的在前）
VENDOR_RULES = [
    (r"gemini|palm", "Google"),
    (r"gpt|openai", "OpenAI"),
    (r"claude|opus|sonnet|fable", "Anthropic"),
    (r"muse", "Meta"),
    (r"llama", "Meta"),
    (r"qwen|通义", "Alibaba"),
    (r"kimi|moonshot", "Moonshot AI"),
    (r"deepseek", "DeepSeek"),
    (r"glm|chatglm|智谱", "Zhipu AI"),
    (r"grok", "xAI"),
    (r"doubao|豆包", "ByteDance"),
    (r"ernie|wenxin|文心", "Baidu"),
    (r"minimax", "MiniMax"),
    (r"mimo", "Xiaomi"),
    (r"step", "StepFun"),
    (r"longcat", "Meituan"),
    (r"spark", "iFlytek"),
    (r"^hy\d|hunyuan|混元", "Tencent"),
    (r"darwin", "VIDRAFT"),
    (r"sensechat|sensenova|商汤", "SenseTime"),
    (r"^yi-|零一", "01.AI"),
    (r"baichuan|百川", "Baichuan"),
    (r"internlm|书生", "Shanghai AI Lab"),
    (r"phi", "Microsoft"),
    (r"mistral", "Mistral AI"),
    (r"command", "Cohere"),
]
LOGO_VENDOR = {
    "google": "Google", "meta": "Meta", "anthropic": "Anthropic", "openai": "OpenAI",
    "moonshot": "Moonshot AI", "xai": "xAI", "alibaba": "Alibaba", "qwen": "Alibaba",
    "deepseek": "DeepSeek", "zhipu": "Zhipu AI", "bytedance": "ByteDance", "baidu": "Baidu",
    "minimax": "MiniMax", "xiaomi": "Xiaomi", "stepfun": "StepFun", "meituan": "Meituan",
    "iflytek": "iFlytek", "tencent": "Tencent", "microsoft": "Microsoft",
    "mistral": "Mistral AI", "cohere": "Cohere",
}


def classify(name, hint=""):
    for pattern, vendor in VENDOR_RULES:
        if re.search(pattern, hint or "", re.I):
            return vendor
    for pattern, vendor in VENDOR_RULES:
        if re.search(pattern, name or "", re.I):
            return vendor
    return "其他"


def get_text(url, timeout=20):
    """GET 文本，失败重试一次，返回 None 表示不可用。"""
    for _ in range(2):
        try:
            req = urllib.request.Request(url, headers={**UA, "Accept": "application/json, text/html, */*"})
            with urllib.request.urlopen(req, timeout=timeout) as resp:
                if resp.status != 200:
                    return None
                return resp.read().decode("utf-8", "replace")
        except (urllib.error.URLError, urllib.error.HTTPError, TimeoutError, OSError) as e:
            print(f"  GET {url} 失败: {e}")
            time.sleep(2)
    return None


def snapshot(board, source, entries, result_date=None):
    return {
        "board": board,
        "source": source,
        "fetchedAt": int(time.time() * 1000),
        "resultDate": result_date,
        "entries": entries,
    }


SUBSCORE_CATEGORIES = {
    "coding": "Coding",
    "math": "Math",
    "creative_writing": "Creative Writing",
    "instruction_following": "Instruction Following",
    "longer_query": "Longer Query",
    "multi_turn": "Multi-Turn",
    "hard_prompts": "Hard Prompts",
}

# 每榜只取有意义的分项维度：文本榜 7 项；网页开发榜 4 项；视觉榜全取；
# 智能体/搜索榜 parquet 只有 overall，无分项。
SUBSCORE_ALLOW = {
    "text": set(SUBSCORE_CATEGORIES),
    "webdev": {"webdev", "webdev-html", "webdev-react", "image_to_webdev"},
    "vision": None,
    "agent": set(),
    "search": set(),
}

EFFORT_SUFFIX_RE = re.compile(r" \((xHigh|High|Max|Low|Medium)\)$")


def fetch_parquet(board):
    """HF 官方数据集 parquet（需 pyarrow；没装就跳过）。
    parquet 按 (模型, 分类) 分行：只取 overall 分类作主榜；其余分类
    归一化为 0–100 分项分数；模型名后的 (High)/(Max) 是推理强度档位，
    剥离后按基础名去重、留最高分、重排 1..N。agent 板的列名不同
    （score / score_ci_* / observation_count），单独兼容。"""
    # 智能体板 parquet 的 score 是任务成功率（0.33 这种），不是 Agent Index Elo（1434.8），
    # 不能用；走 BenchLeader 拿 Elo。
    if board == "agent":
        return None
    config = HF_CONFIG.get(board)
    if not config:
        return None
    try:
        import pyarrow.parquet as pq
    except ImportError:
        print("  pyarrow 未安装，跳过 parquet 路")
        return None
    url = (f"https://huggingface.co/api/datasets/lmarena-ai/leaderboard-dataset"
           f"/parquet/{config}/latest/0.parquet")
    local = Path(f"/tmp/hf-{board}.parquet")
    try:
        req = urllib.request.Request(url, headers=UA)
        with urllib.request.urlopen(req, timeout=90) as resp, open(local, "wb") as f:
            f.write(resp.read())
        table = pq.read_table(local)
    except Exception as e:
        print(f"  parquet 下载/解析失败: {e}")
        return None
    cols = table.column_names
    if "model_name" not in cols:
        return None
    # agent 板列名与其它板不同
    score_col = "rating" if "rating" in cols else ("score" if "score" in cols else None)
    if score_col is None:
        return None
    lower_col = "rating_lower" if "rating_lower" in cols else "score_ci_lower"
    upper_col = "rating_upper" if "rating_upper" in cols else "score_ci_upper"
    votes_col = "vote_count" if "vote_count" in cols else "observation_count"

    def col(name):
        return table.column(name).to_pylist() if name in cols else [None] * table.num_rows

    names = col("model_name")
    ranks = col("rank")
    scores = col(score_col)
    orgs = col("organization")
    lowers = col(lower_col)
    uppers = col(upper_col)
    votes = col(votes_col)
    licenses = col("license")
    dates = col("leaderboard_publish_date")
    cats = col("category") if "category" in cols else ["overall"] * table.num_rows

    rows = []
    result_date = None
    for i in range(table.num_rows):
        if names[i] is None or scores[i] is None:
            continue
        rows.append({
            "name": names[i],
            "category": cats[i] or "overall",
            "score": float(scores[i]),
            "rank": ranks[i],
            "vendor": (orgs[i] or "").strip() if orgs[i] else "",
            "lower": lowers[i],
            "upper": uppers[i],
            "battles": votes[i],
            "license": licenses[i],
            "date": str(dates[i])[:10] if dates[i] else None,
        })
        if result_date is None and dates[i]:
            result_date = str(dates[i])[:10]
    if not rows:
        return None

    # 分项分数：每个非 overall 分类在全榜内 min-max 归一化到 0–100，
    # 按基础名（去档位）建索引，同一模型多个档位取最高分。
    allowed = SUBSCORE_ALLOW.get(board)
    by_cat = {}
    for r in rows:
        if r["category"] == "overall":
            continue
        if allowed is not None and r["category"] not in allowed:
            continue
        by_cat.setdefault(r["category"], []).append(r)
    sub_by_base = {}
    for cat, rs in by_cat.items():
        vals = [x["score"] for x in rs]
        lo, hi = min(vals), max(vals)
        span = (hi - lo) or 1.0
        for x in rs:
            base = EFFORT_SUFFIX_RE.sub("", x["name"])
            key = (base, SUBSCORE_CATEGORIES.get(cat, cat))
            v = round((x["score"] - lo) / span * 100, 1)
            if key not in sub_by_base or v > sub_by_base[key]:
                sub_by_base[key] = v

    # 主榜：overall 分类，剥离强度档位，按基础名去重留最高分
    best = {}
    for r in rows:
        if r["category"] != "overall":
            continue
        m = EFFORT_SUFFIX_RE.search(r["name"])
        base = r["name"][:m.start()] if m else r["name"]
        effort = m.group(1) if m else None
        cur = best.get(base)
        if cur is None or r["score"] > cur["score"]:
            best[base] = dict(r, name=base, effort=effort)
    entries = sorted(best.values(), key=lambda r: -r["score"])
    out = []
    for i, r in enumerate(entries, start=1):
        subs = {
            label: sub_by_base[(r["name"], label)]
            for label in {SUBSCORE_CATEGORIES.get(c, c) for c in by_cat}
            if (r["name"], label) in sub_by_base
        }
        entry = {
            "rank": i,
            "name": r["name"],
            "vendor": r["vendor"] if r["vendor"] else classify(r["name"]),
            "score": round(r["score"], 1),
            "scoreLower": r["lower"],
            "scoreUpper": r["upper"],
            "battles": r["battles"],
            "license": r["license"],
            "effort": r["effort"],
            "url": "https://lmarena.ai/leaderboard",
        }
        if subs:
            entry["subscores"] = subs
        out.append(entry)
    return snapshot(board, "Hugging Face 官方数据集", out, result_date)


ROW_RE = re.compile(r"<tr[^>]*>(.*?)</tr>", re.S)
CELL_RE = re.compile(r"<td[^>]*>(.*?)</td>", re.S)
NAME_RE = re.compile(r"<span[^>]*>([^<]+)</span>")
EFFORT_RE = re.compile(r'class="effort[^"]*"[^>]*>([^<]+)<')
LOGO_RE = re.compile(r"/logos/([a-z0-9-]+)\.(?:svg|png)")
DATE_RE = re.compile(r"(\d{4}-\d{2}-\d{2})")
PRICE_RE = re.compile(r"\$([0-9]+(?:\.[0-9]+)?)")
TAG_RE = re.compile(r"<[^>]+>")


def fetch_benchleader(board):
    for path in BENCHLEADER_PATHS.get(board, []):
        url = "https://benchleader.com/" if not path else f"https://benchleader.com/benchmarks/{path}"
        html = get_text(url)
        if not html:
            continue
        entries = []
        result_date = None
        for row in ROW_RE.findall(html):
            cells = CELL_RE.findall(row)
            if len(cells) < 3:
                continue
            try:
                rank = int(TAG_RE.sub("", cells[0]).strip())
            except ValueError:
                continue
            model_html = cells[1]
            m = NAME_RE.search(model_html)
            if not m:
                continue
            name = m.group(1).strip()
            try:
                score = float(TAG_RE.sub("", cells[2]).strip())
            except ValueError:
                continue
            effort = (EFFORT_RE.search(model_html) or [None, None])[1]
            logo = LOGO_RE.search(model_html)
            logo_name = logo.group(1) if logo else None
            vendor = LOGO_VENDOR.get(logo_name) if logo_name else None
            vendor = vendor or classify(name, logo_name or "")
            index = None
            if len(cells) > 3:
                try:
                    index = float(TAG_RE.sub("", cells[3]).strip())
                except ValueError:
                    index = None
            if len(cells) > 4 and result_date is None:
                dm = DATE_RE.search(cells[4])
                if dm:
                    result_date = dm.group(1)
            price = None
            if len(cells) > 5:
                pm = PRICE_RE.search(cells[5])
                if pm:
                    price = float(pm.group(1))
            entries.append({
                "rank": rank,
                "name": name,
                "vendor": vendor,
                "score": score,
                "index": index,
                "priceUsdPerM": price,
                "effort": effort.strip() if effort else None,
                "url": "https://benchleader.com/models/" + re.sub(r"[^a-z0-9]+", "-", name.lower()).strip("-"),
            })
        entries.sort(key=lambda e: e["rank"])
        if len(entries) >= 10:
            return snapshot(board, "BenchLeader", entries, result_date)
    return None


def fetch_wulong(board):
    name = WULONG_NAME.get(board)
    if not name:
        return None
    text = get_text(f"https://api.wulong.dev/arena-ai-leaderboards/v1/leaderboard?name={name}")
    if not text:
        return None
    try:
        root = json.loads(text)
    except json.JSONDecodeError:
        return None
    arr = root if isinstance(root, list) else (root.get("models") or root.get("data") or [])
    entries = []
    for o in arr:
        if not isinstance(o, dict):
            continue
        model = o.get("model") or o.get("model_name") or o.get("name")
        rank = o.get("rank")
        score = o.get("score") if o.get("score") is not None else o.get("rating")
        if model is None or rank is None or score is None:
            continue
        vendor = (o.get("vendor") or o.get("organization") or "").strip()
        entries.append({
            "rank": int(rank),
            "name": model,
            "vendor": vendor if vendor else classify(model),
            "score": float(score),
            "license": o.get("license"),
            "url": "https://lmarena.ai/leaderboard",
        })
    if not entries:
        return None
    entries.sort(key=lambda e: e["rank"])
    return snapshot(board, "wulong.dev 镜像", entries)


def fetch_domestic(board):
    """国内榜官网直连（JS 渲染站，最佳努力）。"""
    if board == "superclue":
        html = get_text("https://www.superclueai.com/")
        if not html:
            return None
        m = re.search(r'"models"\s*:\s*(\[.+?\])', html, re.S)
        if not m:
            return None
        try:
            arr = json.loads(m.group(1))
        except json.JSONDecodeError:
            return None
        entries = []
        for o in arr:
            if not isinstance(o, dict):
                continue
            name, rank, score = o.get("model"), o.get("rank"), o.get("score")
            if name is None or rank is None or score is None:
                continue
            entries.append({
                "rank": int(rank), "name": name,
                "vendor": (o.get("org") or "").strip() or classify(name),
                "score": float(score),
            })
        entries.sort(key=lambda e: e["rank"])
        return snapshot(board, "SuperCLUE 官网", entries) if entries else None
    if board == "opencompass":
        html = get_text("https://rank.opencompass.org.cn/leaderboard-llm")
        if not html:
            return None
        m = re.search(r'"data"\s*:\s*(\[.+?\])', html, re.S)
        if not m:
            return None
        try:
            arr = json.loads(m.group(1))
        except json.JSONDecodeError:
            return None
        entries = []
        for o in arr:
            if not isinstance(o, dict):
                continue
            name = o.get("model") or o.get("name")
            rank = o.get("rank")
            score = o.get("score") if o.get("score") is not None else o.get("total")
            if name is None or rank is None or score is None:
                continue
            entries.append({
                "rank": int(rank), "name": name,
                "vendor": classify(name), "score": float(score),
            })
        entries.sort(key=lambda e: e["rank"])
        return snapshot(board, "OpenCompass 官网", entries) if entries else None
    return None


def fetch_board(board):
    if board in HF_CONFIG:
        for label, fn in [
            ("Hugging Face 官方数据集", fetch_parquet),
            ("BenchLeader", fetch_benchleader),
            ("wulong.dev 镜像", fetch_wulong),
        ]:
            print(f"[{board}] 尝试 {label}…")
            snap = fn(board)
            if snap and snap["entries"]:
                print(f"[{board}] 成功：{label}，{len(snap['entries'])} 条")
                return snap
    else:
        snap = fetch_domestic(board)
        if snap and snap["entries"]:
            print(f"[{board}] 成功：{snap['source']}，{len(snap['entries'])} 条")
            return snap
    print(f"[{board}] 全部来源失败，保留旧数据")
    return None


def write_snapshot(board, snap):
    DATA_DIR.mkdir(parents=True, exist_ok=True)
    HISTORY_DIR.mkdir(parents=True, exist_ok=True)
    latest = DATA_DIR / f"{board}-latest.json"
    latest.write_text(json.dumps(snap, ensure_ascii=False, indent=2), encoding="utf-8")
    day = snap.get("resultDate") or date.today().isoformat()
    hist = HISTORY_DIR / f"{board}-{day}.json"
    if not hist.exists():
        hist.write_text(json.dumps(snap, ensure_ascii=False, indent=2), encoding="utf-8")
        print(f"[{board}] 归档 {hist.name}")
    print(f"[{board}] 已写 {latest.name}")


def main():
    ok = 0
    for board in BOARDS:
        snap = fetch_board(board)
        if snap:
            write_snapshot(board, snap)
            ok += 1
    print(f"完成：{ok}/{len(BOARDS)} 个榜更新成功")
    return 0


if __name__ == "__main__":
    sys.exit(main())
