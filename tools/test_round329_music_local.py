#!/usr/bin/env python3
"""R99 静态核对：本机音乐库（music_local_* 112 条）。"""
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

META = 'music_local'
VOYAGE = voyage_strings()
keys = {k: v for k, v in VOYAGE.items() if k.startswith(META + "_")}
check(len(keys) == 112, f"Voyage should have 112 music_local_* strings, got {len(keys)}")
text_file = MEDIA / "MusicLocalText.kt"
text_map = const_map(text_file)
check(len(text_map) == 112, f"MusicLocalText.kt should define 112 constants, got {len(text_map)}")
for full_key, value in keys.items():
    suffix = full_key[len(META) + 1:]
    ident = expected_ident(suffix)
    expected_value = value

    check(ident in text_map, f"MusicLocalText.kt missing constant {ident} for {full_key}")
    check(text_map[ident] == expected_value, f"{ident} mismatch: {text_map[ident]!r} != {expected_value!r}")

new_files = [
    MEDIA / "MusicLocalText.kt", MEDIA / "MusicLocal.kt", MEDIA / "MusicLocalSheet.kt",
MEDIA / "MusicLocalStore.kt"
]
check_brand_free(new_files)
for path in new_files:
    check(brackets_balanced(read(path)), f"{path.name} brackets unbalanced")

model_src = read(MEDIA / "MusicLocal.kt") + "\n" + read(MEDIA / "MusicLocalStore.kt")
sheet_src = read(MEDIA / "MusicLocalSheet.kt")
for token in ['enum class MusicLocalTab', 'enum class MusicLocalSort', 'data class MusicLocalSettings(', 'data class MusicLocalTrackInfo(', 'object MusicLocalRules', 'const val MIN_DURATION_OPTIONS = "0,15,30,60"', 'fun durationText(durationMs: Long)', 'MusicLocalText.DURATION_HOURS', 'MusicLocalText.DURATION_MINUTES', 'fun isLossless(format: String)', 'fun canWriteTags(format: String)', 'fun isAudioFile(name: String)', 'fun minDurationOptions()', 'fun isFolderHidden(relativePath: String, hiddenFolders: List<String>)', 'fun filterTracks(', 'fun completenessScore(', 'fun needsEnrich(', 'fun enrichStateText(', 'fun scannedText(', 'fun scanningCoversText(', 'fun importedText(', 'fun enrichCountText(', 'fun tagsWrittenText(', 'fun lastScanText(', 'fun lyricsLabel(', 'fun isCreditLine(', 'fun clearOnlineMeta(', 'fun overwriteDecision(', 'object MusicLocalStore', 'private const val PREFS = "qf_music_local"', 'fun load(context: Context): MusicLocalSettings', 'fun save(context: Context, settings: MusicLocalSettings)', 'fun recordScan(context: Context, count: Int', 'fun hideFolder(', 'fun unhideFolder(', 'fun recordEnrich(']:
    check(token in model_src, f"MusicLocal.kt missing: {token}")
for token in ['fun MusicLocalSheet(onDismiss: () -> Unit)', 'MusicLocalStore.load(context)', 'MusicLocalStore.save(context, next)', 'MusicLocalText.AUTO_SCAN', 'MusicLocalText.MEDIA_STORE', 'MusicLocalText.MIN_DURATION', 'MusicLocalRules.minDurationOptions()', 'MusicLocalText.SETTINGS_HIDDEN', 'MusicLocalText.HIDE_FOLDER', 'MusicLocalStore.hideFolder', 'MusicLocalStore.unhideFolder', 'MusicLocalText.WRITE_AFTER', 'MusicLocalText.PRIVACY', 'QfSwitch(', 'ModalBottomSheet(', 'QfPopupDefaults.sheetShape']:
    check(token in sheet_src, f"MusicLocalSheet.kt missing: {token}")
for path_name, needle in [('MusicLibraryScreen.kt', 'var showLocalSettings by remember { mutableStateOf(false) }'), ('MusicLibraryScreen.kt', 'localSettings = MusicLocalStore.recordScan(context, it.size)'), ('MusicLibraryScreen.kt', 'MusicLocalRules.isFolderHidden(it.relativePath, localSettings.hiddenFolders)'), ('MusicLibraryScreen.kt', 'it.durationMs >= minMs'), ('MusicLibraryScreen.kt', 'Icon(Icons.Default.Settings, "本地音乐设置")'), ('MusicLibraryScreen.kt', 'showLocalSettings = true'), ('MusicLibraryScreen.kt', 'MusicLocalSheet(onDismiss = {')]:
    check(needle in read(MEDIA / path_name), f"{path_name} missing wiring: {needle}")

check_common(
    'R99', 'v2_6_music_local_r99_2026_12_25', 'v2_6_music_status_lyrics_r98_2026_12_25',
    'ANNOUNCEMENT_BODY_2026_12_25_R99', 'ANNOUNCEMENT_BODY_2026_12_25_R98',
    'R99 Voyage 1.1.5 本机音乐库（扫描设置 / 最短时长 / 隐藏文件夹）', 'R98 Voyage 1.1.5 状态栏歌词（常驻通知歌词 / 逐字与制作信息过滤 / SuperLyric 探测）',
    'R99 增强（Voyage 1.1.5 本机音乐库 / 扫描设置与筛选）', 'R98 增强（Voyage 1.1.5 状态栏歌词 / 常驻通知歌词与 SuperLyric 探测）',
    'CHANGELOG_v2.6_R99.md', 'reports/ROUND329_R99_VOYAGE_MUSIC_LOCAL_20261225.md', 'qingfeng-toolbox-r99-music-local.md',
    ['本机音乐库', 'music_local_*', '112 条', 'MusicLocal.kt', 'MusicLocalStore.kt', 'MusicLocalSheet.kt', '125 项', '2.6 / versionCode 26', '未运行 Gradle', '最短时长', '隐藏文件夹', 'MediaStore'], ['music_local_*', '112 条', 'MusicLocal.kt', 'MusicLocalStore.kt', 'MusicLocalSheet.kt', 'MediaStore', '未新增依赖/权限/Service/资产', '未接入参考在线接口'], ['CHANGELOG_v2.6_R99.md', 'ROUND329_R99_VOYAGE_MUSIC_LOCAL_20261225.md', 'MusicLocal.kt', 'MusicLocalStore.kt', 'MusicLocalSheet.kt', '125 项', '未编译', '最短时长'],
    ['R99', 'music_local_*', 'MusicLocal.kt', 'MusicLocalStore.kt', 'MusicLocalSheet.kt', 'MusicLibraryScreen', '未运行 Gradle', '112 条', '125 项', '最短时长', '隐藏文件夹'], ['ROUND329', 'R99', 'music_local_*', '112 条', '未运行 Gradle', '125 项', '隐藏文件夹'],
)
print("PASS " + 'R99' + ": music_local_* 112 条静态核对")
