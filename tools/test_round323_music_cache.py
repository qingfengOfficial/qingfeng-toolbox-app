#!/usr/bin/env python3
"""R93 静态核对：Voyage 1.1.5 music_cache_*（13 条）音乐缓存设置与动态上限。"""
from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
BYTECODE = Path("/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml")
MODEL = JAVA / "media/MusicCache.kt"
EVICTOR = JAVA / "media/MusicCacheEvictor.kt"
SHEET = JAVA / "media/MusicCacheSheet.kt"
REPO = JAVA / "data/media/MediaPlaybackRepository.kt"
DOMAIN = JAVA / "domain/MediaRepository.kt"
MINE = JAVA / "media/MusicMineScreen.kt"
API_SHEET = JAVA / "media/MusicApiSettingsSheet.kt"
APP_VERSION = JAVA / "core/AppVersion.kt"
OPEN_SOURCE = JAVA / "ui/screens/OpenSourceScreen.kt"
README = ROOT / "README.md"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
GRADLE = ROOT / "app/build.gradle.kts"
TOOLS = JAVA / "ui/screens/ToolsScreen.kt"
R92_TEST = ROOT / "tools/test_round322_music_queue_panel.py"
EXPERIENCE = Path("/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r93-music-cache.md")


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def strip_kotlin_strings_and_comments(src: str) -> str:
    out: list[str] = []
    i = 0
    n = len(src)
    while i < n:
        ch = src[i]
        nxt = src[i + 1] if i + 1 < n else ""
        if ch == "/" and nxt == "/":
            i += 2
            while i < n and src[i] != "\n":
                i += 1
            continue
        if ch == "/" and nxt == "*":
            i += 2
            while i + 1 < n and not (src[i] == "*" and src[i + 1] == "/"):
                i += 1
            i += 2
            continue
        if ch == '"':
            i += 1
            while i < n:
                if src[i] == "\\":
                    i += 2
                    continue
                if src[i] == '"':
                    i += 1
                    break
                i += 1
            out.append('""')
            continue
        if ch == "'":
            i += 1
            while i < n:
                if src[i] == "\\":
                    i += 2
                    continue
                if src[i] == "'":
                    i += 1
                    break
                i += 1
            out.append("''")
            continue
        out.append(ch)
        i += 1
    return "".join(out)


def brackets_balanced(src: str) -> bool:
    cleaned = strip_kotlin_strings_and_comments(src)
    pairs = {")": "(", "]": "[", "}": "{"}
    stack: list[str] = []
    for ch in cleaned:
        if ch in "([{":
            stack.append(ch)
        elif ch in pairs:
            if not stack or stack[-1] != pairs[ch]:
                return False
            stack.pop()
    return not stack


def count_tool_items(src: str) -> int:
    start = src.index("val toolItems = listOf(")
    end = src.index("data class ToolBundle")
    return src[start:end].count("ToolItem(")


def voyage_strings() -> dict[str, str]:
    text = read(BYTECODE)
    result: dict[str, str] = {}
    for match in re.finditer(r'<string name="([^"]+)">(.*?)</string>', text):
        name, value = match.group(1), match.group(2)
        value = value.replace("\\'", "'").replace("\\\"", '"').replace("&amp;", "&")
        result[name] = value
    return result


def check(cond: bool, message: str = "check failed") -> None:
    if not cond:
        raise AssertionError(message)


# ---------- 1. Voyage 13 条文案逐字 ----------

VOYAGE = voyage_strings()
STATIC_MAP = {
    "CLEAR": "music_cache_clear",
    "CLEARED": "music_cache_cleared",
    "CONFIRM": "music_cache_confirm",
    "CUSTOM": "music_cache_custom",
    "EMPTY": "music_cache_empty",
    "LIMIT": "music_cache_limit",
    "TOGGLE": "music_cache_toggle",
    "TOGGLE_DESC": "music_cache_toggle_desc",
    "UNLIMITED": "music_cache_unlimited",
}
TEMPLATE_MAP = {
    "range": "music_cache_range",
    "reserve": "music_cache_reserve",
    "tooLarge": "music_cache_too_large",
    "tooSmall": "music_cache_too_small",
}
model_src = read(MODEL)
evictor_src = read(EVICTOR)
sheet_src = read(SHEET)
check(len(VOYAGE) > 0, "Voyage zh strings not loaded")
for key_name, voyage_key in STATIC_MAP.items():
    expected = VOYAGE[voyage_key]
    check(f'const val {key_name} = "{expected}"' in model_src,
          f"MusicCacheText.{key_name} must equal {voyage_key} = {expected}")
for key_name, voyage_key in TEMPLATE_MAP.items():
    expected = VOYAGE[voyage_key]
    escaped = expected.replace("$", "\\$")
    check(f'"{escaped}"' in model_src,
          f"MusicCacheText.{key_name} template must equal {voyage_key}: {expected}")
check("%1$" not in model_src, "Kotlin placeholders must escape $ as \\$")

# ---------- 2. Python 镜像：MusicCacheRules ----------

MB = 1024 * 1024
MIN_BYTES = 64 * MB
MAX_BYTES = 2048 * MB
DEFAULT_BYTES = 512 * MB
RESERVE_BYTES = 512 * MB
UNLIMITED_BYTES = -1
PRESETS = [128 * MB, 256 * MB, 512 * MB, 1024 * MB]
DEFAULT_CONFIG = (True, DEFAULT_BYTES)


def normalize_limit(raw: int) -> int:
    if raw <= 0:
        return UNLIMITED_BYTES
    if MIN_BYTES <= raw <= MAX_BYTES:
        return raw
    return DEFAULT_BYTES


def fmt_unit(value: float, unit: str) -> str:
    rounded = round(value, 1)
    text = str(int(rounded)) if rounded == int(rounded) else f"{rounded:.1f}"
    return f"{text} {unit}"


def format_bytes(b: int) -> str:
    if b <= 0:
        return "0 B"
    if b < 1024:
        return f"{b} B"
    kb = b / 1024.0
    if kb < 1024.0:
        return fmt_unit(kb, "KB")
    mb = kb / 1024.0
    if mb < 1024.0:
        return fmt_unit(mb, "MB")
    return fmt_unit(mb / 1024.0, "GB")


def parse_megabytes(text: str) -> int | None:
    t = text.strip()
    if not t or not t.isdigit():
        return None
    mb = int(t)
    if mb <= 0 or mb > 1_048_576:
        return None
    return mb * MB


def validate_megabytes(text: str) -> tuple[int | None, str]:
    t = text.strip()
    if not t:
        return None, "EMPTY"
    bytes_value = parse_megabytes(t)
    if bytes_value is None:
        return None, "INVALID"
    if bytes_value < MIN_BYTES:
        return None, "TOO_SMALL"
    if bytes_value > MAX_BYTES:
        return None, "TOO_LARGE"
    return bytes_value, "OK"


def effective_limit(configured: int, current: int, usable: int) -> int:
    if configured > 0:
        return configured
    return max(0, current + usable - RESERVE_BYTES)


check(normalize_limit(-1) == UNLIMITED_BYTES, "normalize -1")
check(normalize_limit(0) == UNLIMITED_BYTES, "normalize 0")
check(normalize_limit(1024) == DEFAULT_BYTES, "normalize too small")
check(normalize_limit(MIN_BYTES) == MIN_BYTES, "normalize min")
check(normalize_limit(MAX_BYTES) == MAX_BYTES, "normalize max")
check(normalize_limit(MAX_BYTES + 1) == DEFAULT_BYTES, "normalize too large")
check(PRESETS == [128 * MB, 256 * MB, 512 * MB, 1024 * MB], "presets drift")
check(format_bytes(0) == "0 B", "format 0")
check(format_bytes(1023) == "1023 B", "format bytes")
check(format_bytes(1024) == "1 KB", "format kb")
check(format_bytes(10 * MB) == "10 MB", "format mb")
check(format_bytes(1536 * 1024) == "1.5 MB", "format 1.5mb")
check(format_bytes(64 * MB) == "64 MB", "format 64mb")
check(format_bytes(512 * MB) == "512 MB", "format 512mb")
check(format_bytes(MAX_BYTES) == "2 GB", "format 2gb")
check(parse_megabytes("") is None, "parse empty")
check(parse_megabytes("-1") is None, "parse negative")
check(parse_megabytes("12.5") is None, "parse decimal")
check(parse_megabytes("0") is None, "parse zero")
check(parse_megabytes("64") == 64 * MB, "parse 64")
check(parse_megabytes(" 512 ") == 512 * MB, "parse trim")
check(parse_megabytes("99999999") is None, "parse overflow guard")
check(validate_megabytes("") == (None, "EMPTY"), "validate empty")
check(validate_megabytes("abc") == (None, "INVALID"), "validate invalid")
check(validate_megabytes("63") == (None, "TOO_SMALL"), "validate too small")
check(validate_megabytes("64") == (64 * MB, "OK"), "validate min ok")
check(validate_megabytes("2048") == (2048 * MB, "OK"), "validate max ok")
check(validate_megabytes("2049") == (None, "TOO_LARGE"), "validate too large")
check(effective_limit(512 * MB, 200 * MB, 10_000 * MB) == 512 * MB, "effective fixed")
check(effective_limit(UNLIMITED_BYTES, 200 * MB, 10_000 * MB) == 200 * MB + 10_000 * MB - RESERVE_BYTES,
      "effective unlimited")
check(effective_limit(UNLIMITED_BYTES, 800 * MB, 100 * MB) == 388 * MB, "effective unlimited low space")
check(effective_limit(UNLIMITED_BYTES, 100 * MB, 0) == 0, "effective unlimited clamps zero")
check(DEFAULT_CONFIG == (True, 512 * MB), "default config must preserve old behavior")

# ---------- 3. 纯模型 / 驱逐器源码契约 ----------

model_imports = [line.strip() for line in model_src.splitlines() if line.strip().startswith("import ")]
check(model_imports == ["import java.util.Locale", "import kotlin.math.roundToInt"],
      f"MusicCache.kt must stay pure Kotlin: {model_imports}")
for bad in ["android.", "System.currentTimeMillis", "Http", "URL", "File("]:
    check(bad not in model_src, f"MusicCache.kt should not use {bad}")
for needle in [
    "object MusicCacheText",
    "object MusicCacheRules",
    "data class MusicCacheConfig(",
    "val enabled: Boolean = true,",
    "val limitBytes: Long = MusicCacheRules.DEFAULT_BYTES,",
    "const val MIN_BYTES = 64L * MB",
    "const val MAX_BYTES = 2L * 1024L * MB",
    "const val DEFAULT_BYTES = 512L * MB",
    "const val RESERVE_BYTES = 512L * MB",
    "const val UNLIMITED_BYTES = -1L",
    "val PRESETS_BYTES: List<Long> = listOf(128L * MB, 256L * MB, 512L * MB, 1024L * MB)",
    "fun normalizeLimitBytes(raw: Long): Long",
    "fun formatBytes(bytes: Long): String",
    "fun parseMegabytes(text: String): Long?",
    "fun validateMegabytes(text: String): MusicCacheLimitCheck",
    "fun errorMessage(error: MusicCacheLimitError?): String?",
    "fun rangeText(): String",
    "fun reserveText(): String",
    "fun effectiveLimitBytes(",
    "object MusicCacheRuntime",
    "@Volatile",
    "var enabled: Boolean = true",
    "var limitBytes: Long = MusicCacheRules.DEFAULT_BYTES",
    "fun snapshot(): MusicCacheConfig",
]:
    check(needle in model_src, f"MusicCache.kt missing: {needle}")
check("MusicCacheLimitError { OK, EMPTY, INVALID, TOO_SMALL, TOO_LARGE }" in model_src,
      "limit error enum drift")

for needle in [
    "class DynamicMusicCacheEvictor(",
    "maxBytesProvider: (currentCacheBytes: Long) -> Long",
    ") : CacheEvictor {",
    "TreeSet<CacheSpan>",
    "a.lastTouchTimestamp.compareTo(b.lastTouchTimestamp)",
    "override fun requiresCacheSpanTouches(): Boolean = true",
    "override fun onStartFile(cache: Cache, key: String, position: Long, length: Long)",
    "if (length != C.LENGTH_UNSET.toLong()) {",
    "override fun onSpanAdded(cache: Cache, span: CacheSpan)",
    "override fun onSpanRemoved(cache: Cache, span: CacheSpan)",
    "override fun onSpanTouched(cache: Cache, oldSpan: CacheSpan, newSpan: CacheSpan)",
    "maxBytesProvider(currentSize).coerceAtLeast(0L)",
    "cache.removeSpan(span)",
]:
    check(needle in evictor_src, f"MusicCacheEvictor.kt missing: {needle}")
check("LeastRecentlyUsedCacheEvictor" not in evictor_src, "evictor must not delegate to fixed LRU class")

# 新文件不得出现参考品牌词
for name, src in [("MusicCache.kt", model_src), ("MusicCacheEvictor.kt", evictor_src),
                  ("MusicCacheSheet.kt", sheet_src)]:
    for bad in ["Voyage", "彩云", "Open-Meteo", "国家预警", "MeloX", "Moodist"]:
        check(bad not in src, f"{name} must not contain brand token: {bad}")

# ---------- 4. 设置面板 / 仓库 / 我的页接线契约 ----------

for needle in [
    "object MusicCacheStore",
    'private const val PREFS = "qf_music_cache"',
    'private const val KEY_ENABLED = "enabled"',
    'private const val KEY_LIMIT = "limit_bytes"',
    "getBoolean(KEY_ENABLED, true)",
    "getLong(KEY_LIMIT, MusicCacheRules.DEFAULT_BYTES)",
    "MusicCacheRules.normalizeLimitBytes(rawLimit)",
    "MusicCacheRuntime.update(normalized)",
    "fun saveAndApplyMusicCacheConfig(context: Context, config: MusicCacheConfig): MusicCacheConfig",
    "AppContainer.from(context).media.refreshMusicCachePolicy()",
    "fun MusicCacheSheet(onDismiss: () -> Unit)",
    "ModalBottomSheet(",
    "QfSwitch(",
    "MusicCacheText.TOGGLE",
    "MusicCacheText.TOGGLE_DESC",
    "MusicCacheText.DISABLED_HINT",
    "MusicCacheText.LIMIT",
    "MusicCacheText.CUSTOM",
    "MusicCacheText.UNLIMITED",
    "MusicCacheText.EMPTY",
    "MusicCacheText.CLEAR",
    "MusicCacheText.CLEARED",
    "MusicCacheText.CLEAR_CONFIRM_TITLE",
    "MusicCacheText.CLEAR_CONFIRM_TEXT",
    "MusicCacheText.CONFIRM",
    "MusicCacheText.CUSTOM_TITLE",
    "MusicCacheText.LIMIT_SAVED",
    "MusicCacheRules.PRESETS_BYTES.map",
    "MusicCacheRules.validateMegabytes(customInput)",
    "MusicCacheRules.errorMessage(check.error)",
    "MusicCacheRules.rangeText()",
    "MusicCacheRules.reserveText()",
    "MusicCacheRules.formatBytes(cacheSize)",
    "OutlinedTextField(",
    "AlertDialog(",
    "enabled = cacheSize > 0L",
    "container.media.clearMusicCache()",
    "container.media.musicCacheSizeBytes()",
    "refreshSize()",
]:
    check(needle in sheet_src, f"MusicCacheSheet.kt missing: {needle}")

repo_src = read(REPO)
for needle in [
    "LeastRecentlyUsedCacheEvictor" not in repo_src,
    "DynamicMusicCacheEvictor" in repo_src,
    "MusicCacheRuntime.update(MusicCacheStore.load(appContext))" in repo_src,
    "private val musicEvictor = DynamicMusicCacheEvictor" in repo_src,
    "SimpleCache(" in repo_src,
    "DataSource.Factory {" in repo_src,
    "if (MusicCacheRuntime.enabled) {" in repo_src,
    "musicCacheDataSourceFactory.createDataSource()" in repo_src,
    "musicCacheUpstreamFactory.createDataSource()" in repo_src,
    "private val musicCacheDataSourceFactory = CacheDataSource.Factory()" in repo_src,
    "private val musicCacheUpstreamFactory = DefaultDataSource.Factory(" in repo_src,
    "override fun refreshMusicCachePolicy(): Long" in repo_src,
    "trimMusicCacheToLimit(config.limitBytes)" in repo_src,
    "while (musicCache.cacheSpace > limitBytes && index < keys.size)" in repo_src,
    "musicCache.removeResource(keys[index])" in repo_src,
    "MusicCacheRules.effectiveLimitBytes(" in repo_src,
    "usableSpaceBytes = runCatching { appContext.cacheDir.usableSpace }.getOrDefault(0L)" in repo_src,
    "configuredLimitBytes = configured" in repo_src,
]:
    if isinstance(needle, bool):
        check(needle, "MediaPlaybackRepository must not use LeastRecentlyUsedCacheEvictor")
    else:
        check(needle in repo_src, f"MediaPlaybackRepository.kt missing: {needle}")

domain_src = read(DOMAIN)
check("fun refreshMusicCachePolicy(): Long = musicCacheSizeBytes()" in domain_src,
      "MediaRepository must expose refreshMusicCachePolicy default")

mine_src = read(MINE)
for needle in [
    "var showCacheSettings by remember { mutableStateOf(false) }",
    'MusicVoyageEntry("缓存设置", "边听边缓存、缓存上限与清理", Icons.Default.Storage)',
    "MusicCacheSheet(onDismiss = { showCacheSettings = false })",
    "container.media.clearMusicCache()",
    'if (file.name != "music_cache") file.deleteRecursively()',
]:
    check(needle in mine_src, f"MusicMineScreen.kt missing: {needle}")
check("context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }" not in mine_src,
      "old recursive cache delete bypassing SimpleCache must be removed")
api_sheet_src = read(API_SHEET)
check("R93 起上限可在「缓存设置」动态调整" in api_sheet_src, "MusicApiSettingsSheet stale comment not updated")

# ---------- 5. 文档 / 公告 / 开源页 / 版本 / 工具数 ----------

app_version = read(APP_VERSION)
r93_id = "v2_6_music_cache_r93_2026_12_25"
r92_id = "v2_6_music_queue_panel_r92_2026_12_25"
check(r93_id in app_version and r92_id in app_version, "R93/R92 announcement ids missing")
check(app_version.find(r93_id) < app_version.find(r92_id), "R93 announcement must be above R92")
check("2.6 增强：音乐缓存设置（边听边缓存 / 动态上限 / 无上限与清理）" in app_version,
      "R93 announcement title missing")
check("ANNOUNCEMENT_BODY_2026_12_25_R93" in app_version and "CHANGELOG_v2.6_R93.md" in app_version,
      "R93 announcement body missing")
r93_announcement = app_version[app_version.index("ANNOUNCEMENT_BODY_2026_12_25_R93"):
                               app_version.index("ANNOUNCEMENT_BODY_2026_12_25_R92")]
for needle in ["13 条", "未新增工具（工具中心仍 125 项）", "版本号仍为 2.6 / versionCode 26",
               "未运行 Gradle 编译与打包", "qf_music_cache", "64 MB 至 2 GB", "动态 LRU", "MusicCacheEvictor.kt"]:
    check(needle in r93_announcement, f"R93 announcement missing: {needle}")
check("%1$" not in r93_announcement, "R93 announcement must not contain unescaped placeholder dollars")

open_source = read(OPEN_SOURCE)
r93_group = "R93 Voyage 1.1.5 音乐缓存设置（边听边缓存 / 动态上限 / 无上限与清理）"
r92_group = "R92 Voyage 1.1.5 播放队列面板（查找 / 分组 / 上限 / 收藏存歌单）"
check(r93_group in open_source and r92_group in open_source, "OpenSource R93/R92 groups missing")
check(open_source.find(r93_group) < open_source.find(r92_group), "OpenSource R93 must be above R92")
r93_section = open_source[open_source.index(r93_group):open_source.index(r92_group)]
for needle in ["music_cache_*", "13 条", "MusicCache.kt", "MusicCacheEvictor.kt", "MusicCacheSheet.kt",
               "MediaPlaybackRepository", "MusicMineScreen", "不联网", "不新增权限/Service/依赖"]:
    check(needle in r93_section, f"OpenSource R93 description missing: {needle}")

readme = read(README)
check(re.search(r"当前版本（v2\.6 / versionCode 26，R(?:9\d|1\d{2,}) 持续增强）", readme) is not None,
      "README version header not updated to R93+")
check(readme.find("R93 增强（Voyage 1.1.5 音乐缓存设置 / 边听边缓存与动态上限）") <
      readme.find("R92 增强（Voyage 1.1.5 播放队列面板 / 查找分组与上限）"), "README R93 must be above R92")
check("CHANGELOG_v2.6_R93.md" in readme and
      "reports/ROUND323_R93_VOYAGE_MUSIC_CACHE_20261225.md" in readme, "README R93 doc links missing")
for needle in ["未新增工具（工具中心仍 125 项）", "未新增依赖/权限/Service/资产", "qf_music_cache",
               "13 条", "64 MB–2 GB", "不联网", "MusicCacheEvictor.kt", "MusicCacheSheet.kt"]:
    check(needle in readme, f"README R93 missing: {needle}")

check(count_tool_items(read(TOOLS)) == 125, "tool count must remain 125")
manifest_src = read(MANIFEST)
check("MusicCache" not in manifest_src and "music_cache" not in manifest_src,
      "R93 must not add manifest component or permission")
check("SYSTEM_ALERT_WINDOW" not in manifest_src, "R93 must not add overlay permission")
gradle = read(GRADLE)
check("MusicCache" not in gradle and "music_cache" not in gradle,
      "R93 must not add build dependency/config")
check("versionCode = 26" in gradle and 'versionName = "2.6"' in gradle,
      "app version must stay 2.6/26")
r92_test_src = read(R92_TEST)
check("task-20261225-r9\\d" in r92_test_src or "task-20261225-r(?:9\\d|1\\d{2,})" in r92_test_src
      or "task-\\d{8}-r\\d{2,}" in r92_test_src,
      "R92 test loop-state check should allow R93+")

changelog = ROOT / "CHANGELOG_v2.6_R93.md"
report = ROOT / "reports/ROUND323_R93_VOYAGE_MUSIC_CACHE_20261225.md"
for path in [changelog, report, EXPERIENCE]:
    check(path.exists(), f"missing R93 doc/experience: {path}")
cl = read(changelog)
for needle in ["R93", "music_cache_*", "MusicCache.kt", "MusicCacheEvictor.kt", "MusicCacheSheet.kt",
               "MediaPlaybackRepository.kt", "MusicMineScreen.kt", "未编译", "13 条", "64 MB", "2 GB",
               "未新增工具（125 项）", "CHANGELOG_v2.6_R93.md"]:
    check(needle in cl, f"CHANGELOG R93 missing: {needle}")
rp = read(report)
for needle in ["ROUND323", "R93", "music_cache_*", "music_reminder_*", "DynamicMusicCacheEvictor",
               "未运行 Gradle", "13 条", "Media3 1.5.1"]:
    check(needle in rp, f"ROUND323 report missing: {needle}")

if EXPERIENCE.exists():
    ex = read(EXPERIENCE)
    for needle in ["R93", "MusicCache.kt", "MusicCacheEvictor.kt", "MusicCacheSheet.kt", "踩坑记录", "未编译"]:
        check(needle in ex, f"R93 experience missing: {needle}")

# ---------- 6. 括号配平 ----------

for path in [MODEL, EVICTOR, SHEET, REPO, DOMAIN, MINE, API_SHEET, APP_VERSION, OPEN_SOURCE]:
    check(brackets_balanced(read(path)), f"unbalanced brackets: {path.relative_to(ROOT)}")

# ---------- 7. 长程节点与 loop-state ----------

nodes = [
    ".long-horizon/brain/tasks/task-20261225-r93cache.md",
    ".long-horizon/brain/decisions/decision-20261225-e93a01.md",
    ".long-horizon/brain/patterns/pattern-20261225-g93c03.md",
    ".long-horizon/brain/milestones/milestone-20261225-h93d04.md",
]
for node in nodes:
    check((ROOT / node).exists(), f"missing R93 brain node: {node}")

graph_path = ROOT / ".long-horizon/brain/graph-index.json"
if graph_path.exists():
    graph = json.loads(read(graph_path))
    for nid in ["task-20261225-r93cache", "decision-20261225-e93a01",
                "pattern-20261225-g93c03", "milestone-20261225-h93d04"]:
        check(nid in graph.get("nodes", {}), f"R93 node missing in graph-index: {nid}")
    stats = graph.get("stats", {})
    check(stats.get("total_nodes", 0) >= 73 and stats.get("total_edges", 0) >= 121,
          f"graph stats should reach at least 73 nodes / 121 edges after R93: {stats}")
    edges = {(e.get("source"), e.get("target"), e.get("relation")) for e in graph.get("edges", [])}
    for edge in [
        ("task-20261225-r93cache", "decision-20261225-e93a01", "implements"),
        ("task-20261225-r93cache", "milestone-20261225-h93d04", "leads_to"),
        ("task-20261225-r93cache", "context-20261224-qfroot", "related"),
        ("decision-20261225-e93a01", "context-20261224-qfroot", "related"),
        ("pattern-20261225-g93c03", "decision-20261225-e93a01", "related"),
        ("milestone-20261225-h93d04", "task-20261225-r93cache", "related"),
        ("milestone-20261225-h93d04", "context-20261224-qfroot", "related"),
    ]:
        check(edge in edges, f"R93 graph edge missing: {edge}")
else:
    check(False, "graph-index.json missing")

loop_path = ROOT / ".long-horizon/loop-state.json"
if loop_path.exists():
    loop = json.loads(read(loop_path)).get("loop", {})
    check(loop.get("status") == "complete", "loop-state should be complete after R93")
    task_id = str(loop.get("task_id", ""))
    check(task_id == "task-20261225-r93cache" or re.match(r"task-\d{8}-r\d{2,}", task_id) is not None,
          "loop-state task_id should be R93 or later")
    checks = loop.get("completion_checks", [])
    check(len(checks) >= 4 and all(bool(item.get("passed")) for item in checks),
          "R93 completion_checks must all pass")
else:
    check(False, "loop-state.json missing")

print("R93 music cache: all static contracts and mirrored pure-function checks passed")