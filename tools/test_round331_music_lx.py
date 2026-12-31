#!/usr/bin/env python3
"""R101 静态核对：自定义音源（music_lx_* 107 条）。"""
from __future__ import annotations

import html
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
MEDIA = JAVA / "media"
XML = Path("/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml")
README = ROOT / "README.md"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
GRADLE = ROOT / "app/build.gradle.kts"
TOOLS = JAVA / "ui/screens/ToolsScreen.kt"
APP_VERSION = JAVA / "core/AppVersion.kt"
OPEN_SOURCE = JAVA / "ui/screens/OpenSourceScreen.kt"
BRAND_WORDS = ["Voyage", "彩云", "Open-Meteo", "国家预警", "MeloX", "Moodist"]


def read(p: Path) -> str:
    return p.read_text(encoding="utf-8")


def strip_kotlin(src: str) -> str:
    out = []
    i, n = 0, len(src)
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
        if ch in "\"'":
            quote = ch
            i += 1
            while i < n:
                if src[i] == "\\":
                    i += 2
                    continue
                if src[i] == quote:
                    i += 1
                    break
                i += 1
            out.append('""' if quote == '"' else "''")
            continue
        out.append(ch)
        i += 1
    return "".join(out)


def brackets_balanced(src: str) -> bool:
    cleaned = strip_kotlin(src)
    pairs = {")": "(", "]": "[", "}": "{"}
    stack = []
    for ch in cleaned:
        if ch in "([{":
            stack.append(ch)
        elif ch in pairs:
            if not stack or stack[-1] != pairs[ch]:
                return False
            stack.pop()
    return not stack


def voyage_strings() -> dict[str, str]:
    text = read(XML)
    result = {}
    for m in re.finditer(r'<string name="([^"]+)">(.*?)</string>', text):
        result[m.group(1)] = html.unescape(m.group(2).replace('\\"', '"').replace("\\'", "'"))
    return result


def decode_kotlin(lit: str) -> str:
    out = []
    i = 0
    while i < len(lit):
        if lit[i] == "\\" and i + 1 < len(lit):
            out.append(lit[i + 1])
            i += 2
        else:
            out.append(lit[i])
            i += 1
    return "".join(out)


def const_map(path: Path) -> dict[str, str]:
    result = {}
    for m in re.finditer(r'^\s*const val (\w+) = "(.*)"\s*$', read(path), re.M):
        result[m.group(1)] = decode_kotlin(m.group(2))
    return result


def expected_ident(suffix: str) -> str:
    ident = re.sub(r"[^A-Za-z0-9]+", "_", suffix).upper().strip("_")
    return "V_" + ident if (not ident or ident[0].isdigit()) else ident


def check(cond: bool, msg: str) -> None:
    if not cond:
        raise AssertionError(msg)


def check_brand_free(paths):
    for path in paths:
        src = read(path)
        for word in BRAND_WORDS:
            check(word not in src, f"{path.name} contains reference brand word: {word}")


def count_tools(src: str) -> int:
    return src[src.index("val toolItems = listOf("):src.index("data class ToolBundle")].count("ToolItem(")


def check_common(round_tag, ann_id, prev_ann_id, body_marker, prev_body_marker,
                 group_title, prev_group_title, readme_heading, prev_readme_heading,
                 changelog_name, report_name, experience_name,
                 ann_needles, oss_needles, readme_needles, changelog_needles, report_needles):
    app_version = read(APP_VERSION)
    check(body_marker in app_version, f"{round_tag} body missing")
    check(ann_id in app_version, f"{round_tag} announcement id missing")
    check(app_version.find(f'id = "{ann_id}"') < app_version.find(f'id = "{prev_ann_id}"'),
          f"{round_tag} must be above previous round")
    ann = app_version[app_version.index(body_marker):app_version.index(prev_body_marker)]
    for needle in ann_needles:
        check(needle in ann, f"{round_tag} announcement missing: {needle}")
    open_source = read(OPEN_SOURCE)
    check(group_title in open_source and prev_group_title in open_source, f"OpenSource {round_tag} groups missing")
    check(open_source.find(group_title) < open_source.find(prev_group_title),
          f"OpenSource {round_tag} must be above previous round")
    section = open_source[open_source.index(group_title):open_source.index(prev_group_title)]
    for needle in oss_needles:
        check(needle in section, f"OpenSource {round_tag} missing: {needle}")
    readme = read(README)
    check(re.search(r"当前版本（v2\.6 / versionCode 26，R(?:9\d|1\d{2,}) 持续增强）", readme) is not None,
          "README version header must be R99+")
    check(readme.find(readme_heading) >= 0 and readme.find(prev_readme_heading) >= 0,
          "README round headings missing")
    check(readme.find(readme_heading) < readme.find(prev_readme_heading),
          f"README {round_tag} must be above previous round")
    for needle in readme_needles:
        check(needle in readme, f"README {round_tag} missing: {needle}")
    check(count_tools(read(TOOLS)) == 125, "tool count must remain 125")
    gradle = read(GRADLE)
    check("versionCode = 26" in gradle and 'versionName = "2.6"' in gradle, "version must stay 2.6/26")
    manifest = read(MANIFEST)
    for perm in ["BIND_NOTIFICATION_LISTENER_SERVICE", "SYSTEM_ALERT_WINDOW",
                 "REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", "FOREGROUND_SERVICE_SPECIAL_USE"]:
        check(perm not in manifest, f"{round_tag} must not add permission: {perm}")
    for name in [changelog_name, report_name]:
        check((ROOT / name).exists(), f"missing {round_tag} doc: {name}")
    exp = Path("/home/user/.doubao/agent_mode/workspace/experience") / experience_name
    check(exp.exists(), f"missing {round_tag} experience file")
    changelog = read(ROOT / changelog_name)
    for needle in changelog_needles:
        check(needle in changelog, f"{changelog_name} missing: {needle}")
    report = read(ROOT / report_name)
    for needle in report_needles:
        check(needle in report, f"{report_name} missing: {needle}")

META = 'music_lx'
VOYAGE = voyage_strings()
keys = {k: v for k, v in VOYAGE.items() if k.startswith(META + "_")}
check(len(keys) == 107, f"Voyage should have 107 music_lx_* strings, got {len(keys)}")
text_file = MEDIA / "MusicLxText.kt"
text_map = const_map(text_file)
check(len(text_map) == 107, f"MusicLxText.kt should define 107 constants, got {len(text_map)}")
for full_key, value in keys.items():
    suffix = full_key[len(META) + 1:]
    ident = expected_ident(suffix)
    expected_value = value
    if suffix == "sealed_value":
        expected_value = "加密格式"  # 源码品牌禁用：唯一的非逐字例外
    check(ident in text_map, f"MusicLxText.kt missing constant {ident} for {full_key}")
    check(text_map[ident] == expected_value, f"{ident} mismatch: {text_map[ident]!r} != {expected_value!r}")

new_files = [
    MEDIA / "MusicLxText.kt", MEDIA / "MusicLx.kt", MEDIA / "MusicLxSheet.kt",

]
check_brand_free(new_files)
for path in new_files:
    check(brackets_balanced(read(path)), f"{path.name} brackets unbalanced")

model_src = read(MEDIA / "MusicLx.kt")
sheet_src = read(MEDIA / "MusicLxSheet.kt")
for token in ['data class MusicLxSettings(', 'data class MusicLxLogEntry(', 'data class MusicLxQualityCell(', 'data class MusicLxSourceCheck(', 'object MusicLxRules', 'const val MODE_AUTO = "auto"', 'const val MODE_MANUAL = "manual"', 'const val LOG_CAPACITY = 200', 'SEALED_FORMATS', 'fun modeLabel(mode: String)', 'fun modeHint(mode: String)', 'fun isSupportedImportUrl(url: String)', 'fun sealedFormat(pathOrName: String)', 'fun isSealedFile(pathOrName: String)', 'fun poolSources(all: List<LxJsSource>, settings: MusicLxSettings, activeId: String? = null)', 'fun canJoinPool(', 'fun autoSummary(', 'fun entrySummary(', 'fun fingerprint(sources: List<LxJsSource>)', 'fun isCheckOutdated(', 'fun noPlatformText(', 'fun startFailedText(', 'fun checkSummary(', 'fun platformNames(', 'fun toSourceCheck(compat: LxRuntime.SourceCompatibility)', 'MusicLxText.CHECK_PENDING', 'MusicLxText.CHECK_FAILED', 'fun matrixRows(', 'fun failedChecks(', 'fun statsText(', 'fun successRateText(', 'fun probeLastText(', 'fun sanitizeLogMessage(', 'fun appendLog(', 'fun filterLogs(', 'fun logSummary(', 'fun logLine(', 'fun isBenched(', 'fun scoreStatus(', 'fun maxPoolSize(): Int = LxRuntime.MAX_ENGINES', 'object MusicLxStore', 'private const val PREFS = "qf_music_lx"', 'fun load(context: Context): MusicLxSettings', 'fun save(context: Context, settings: MusicLxSettings)', 'fun logs(context: Context): List<MusicLxLogEntry>', 'fun appendLog(context: Context, level: String, source: String, message: String)', 'fun clearLogs(context: Context)', 'fun togglePool(context: Context, sourceId: String)', 'fun markChecked(context: Context, sources: List<LxJsSource>)', 'fun markProbe(', 'object MusicLxController', 'LxRuntime.inspectCompatibility(context)', 'MusicLxStore.markChecked(context, sources)', 'MusicSourceHealthManager.summary(context)', 'const val DIR = "lx"']:
    check(token in model_src, f"MusicLx.kt missing: {token}")
for token in ['fun MusicLxSheet(onDismiss: () -> Unit)', 'MusicLxStore.load(context)', 'MusicSourceStore.lxSources(context)', 'MusicLxRules.poolSources(sources, settings, activeId)', 'MusicLxController.inspect(context)', 'MusicSourceStore.toggleLxSource(context, src.id)', 'MusicSourceStore.setActiveLxSource(context, src.id)', 'MusicLxStore.togglePool(context, src.id)', 'MusicLxRules.MODE_AUTO', 'MusicLxRules.MODE_MANUAL', 'MusicLxText.LEAVE_POOL', 'MusicLxText.CHECK_AGAIN', 'MusicLxText.CHECK_DETAILS', 'MusicLxRules.platformNames(check.platforms)', 'MusicLxText.SCORES', 'MusicLxText.LOGS_CLEAR', 'MusicLxRules.filterLogs(', 'MusicLxRules.logLine(entry)', 'MusicLxText.SEALED', 'MusicLxStore.clearLogs(context)', 'ModalBottomSheet(']:
    check(token in sheet_src, f"MusicLxSheet.kt missing: {token}")
for path_name, needle in [('MusicEcosystemSheet.kt', 'var showLxDetail by remember { mutableStateOf(false) }'), ('MusicEcosystemSheet.kt', 'MusicLxText.CHECK + " · " + MusicLxText.LOGS'), ('MusicEcosystemSheet.kt', 'showLxDetail = true'), ('MusicEcosystemSheet.kt', 'MusicLxSheet(onDismiss = { showLxDetail = false })'), ('MusicLx.kt', 'fun isSealedFile(pathOrName: String): Boolean = sealedFormat(pathOrName) != null')]:
    check(needle in read(MEDIA / path_name), f"{path_name} missing wiring: {needle}")

check_common(
    'R101', 'v2_6_music_lx_r101_2026_12_25', 'v2_6_music_sound_r100_2026_12_25',
    'ANNOUNCEMENT_BODY_2026_12_25_R101', 'ANNOUNCEMENT_BODY_2026_12_25_R100',
    'R101 Voyage 1.1.5 自定义音源检测（优选模式 / 握手矩阵 / 运行日志）', 'R100 Voyage 1.1.5 音效增强（十段均衡预设 / 压限与环绕配置）',
    'R101 增强（Voyage 1.1.5 自定义音源检测 / 优选模式与运行日志）', 'R100 增强（Voyage 1.1.5 音效增强 / 十段均衡预设与压限配置）',
    'CHANGELOG_v2.6_R101.md', 'reports/ROUND331_R101_VOYAGE_MUSIC_LX_20261225.md', 'qingfeng-toolbox-r101-music-lx.md',
    ['自定义音源检测', 'music_lx_*', '107 条', 'MusicLx.kt', 'MusicLxSheet.kt', 'MusicEcosystemSheet', '125 项', '2.6 / versionCode 26', '未运行 Gradle', 'LxRuntime.inspectCompatibility', '待测', '非逐字'], ['music_lx_*', '107 条', 'MusicLx.kt', 'MusicLxSheet.kt', 'MusicEcosystemSheet', '非逐字唯一例外', '未新增依赖/权限/Service/资产', '未接入参考在线接口'], ['CHANGELOG_v2.6_R101.md', 'ROUND331_R101_VOYAGE_MUSIC_LX_20261225.md', 'MusicLx.kt', 'MusicLxSheet.kt', '125 项', '未编译', '非逐字唯一例外', '待测'],
    ['R101', 'music_lx_*', 'MusicLx.kt', 'MusicLxStore', 'MusicLxController', 'MusicLxSheet.kt', 'MusicEcosystemSheet', '未运行 Gradle', '107 条', '125 项', '非逐字', '待测'], ['ROUND331', 'R101', 'music_lx_*', '107 条', '未运行 Gradle', '125 项', '非逐字', '待测'],
)
print("PASS " + 'R101' + ": music_lx_* 107 条静态核对")
