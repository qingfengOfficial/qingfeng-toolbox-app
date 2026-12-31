#!/usr/bin/env python3
"""R96 静态核对：Voyage 1.1.5 music_import_*（16 条）导入歌单。"""
from __future__ import annotations

import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
BYTECODE = Path("/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml")
MODEL = JAVA / "media/MusicImport.kt"
REPO = JAVA / "media/MusicImportRepository.kt"
SHEET = JAVA / "media/MusicImportSheet.kt"
PLAYLIST = JAVA / "media/PlaylistScreen.kt"
MINE = JAVA / "media/MusicMineScreen.kt"
APP_VERSION = JAVA / "core/AppVersion.kt"
OPEN_SOURCE = JAVA / "ui/screens/OpenSourceScreen.kt"
README = ROOT / "README.md"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
GRADLE = ROOT / "app/build.gradle.kts"
TOOLS = JAVA / "ui/screens/ToolsScreen.kt"

BRAND_WORDS = ["Voyage", "彩云", "Open-Meteo", "国家预警", "MeloX", "Moodist"]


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


# ---------- 1. 16 条文案逐字 ----------

VOYAGE = voyage_strings()
STATIC_MAP = {
    "ANOTHER": "music_import_another",
    "AUTO": "music_import_auto",
    "CONFIRM": "music_import_confirm",
    "ERROR_KUGOU": "music_import_error_kugou",
    "ERROR_LINK": "music_import_error_link",
    "ERROR_PLAYLIST": "music_import_error_playlist",
    "ERROR_SOURCE": "music_import_error_source",
    "INPUT": "music_import_input",
    "OPEN": "music_import_open",
    "PASTE": "music_import_paste",
    "PLATFORM": "music_import_platform",
    "RESOLVE": "music_import_resolve",
    "RESOLVING": "music_import_resolving",
    "TITLE": "music_import_title",
    "UPDATE": "music_import_update",
}
TEMPLATE = ("PROGRESS", "music_import_progress")
import_keys = {k for k in VOYAGE if k.startswith("music_import_")}
check(len(import_keys) == 16, f"Voyage should have 16 music_import_* strings, got {len(import_keys)}")
check(set(STATIC_MAP.values()) | {TEMPLATE[1]} == import_keys,
      "static map + template must cover all 16 music_import_* keys")

model_src = read(MODEL)
repo_src = read(REPO)
sheet_src = read(SHEET)
check("android." not in model_src, "MusicImport.kt must stay pure Kotlin/JVM without Android imports")
for key_name, voyage_key in STATIC_MAP.items():
    expected = VOYAGE[voyage_key]
    check(f'const val {key_name} = "{expected}"' in model_src,
          f"MusicImportText.{key_name} must equal {voyage_key} = {expected}")
expected_progress = VOYAGE[TEMPLATE[1]].replace("$", "\\$")
check(f'const val {TEMPLATE[0]} = "{expected_progress}"' in model_src,
      f"MusicImportText.PROGRESS template must equal {TEMPLATE[1]}: {VOYAGE[TEMPLATE[1]]}")
for own in ["DONE = \"关闭\"", "SAVED_TITLE = \"已导入歌单\"", "IMPORTED = \"已导入「%1\\$s」\"",
            "UPDATED = \"已更新「%1\\$s」\"", "REMOVE = \"删除\"", "REMOVED = \"已删除导入歌单\"",
            "NO_PLAYABLE = \"未找到可播放音源\"", "PLAY_FAILED = \"播放失败，请稍后重试\"",
            "LOGIN_HINT = \"其他平台需先登录并在平台账号页配置账号桥接\""]:
    check(own in model_src, f"own string missing: {own}")
for path in [MODEL, REPO, SHEET]:
    src = read(path)
    for word in BRAND_WORDS:
        check(word not in src, f"{path.name} must not contain reference brand word: {word}")

# ---------- 2. 解析规则静态契约 + 行为镜像 ----------

for token in [
    "enum class MusicImportPlatform(", "NETEASE(\"netease\"", "QQ(\"qq\"", "KUWO(\"kuwo\"",
    "KUGOU(\"kugou\"", "BILIBILI(\"bilibili\"", "QISHUI(\"qishui\"",
    "data class MusicImportQuery(", "sealed class MusicImportParseResult",
    "data class Resolved(val query: MusicImportQuery)", "data class Error(val message: String)",
    "Regex(\"https?://[^\\\\s]+\", RegexOption.IGNORE_CASE)",
    "fun platformOptions()", "fun platformLabel(", "fun progressText(got: Int, total: Int)",
    "MusicImportText.PROGRESS", "fun extractUrl(rawInput: String): String?",
    "fun hostOf(url: String): String?", "fun detectPlatform(rawInput: String)",
    "fun isValidId(platform: MusicImportPlatform, id: String)",
    "Regex(\"[?&#]$key=([^&#\\\\s]+)\")",
    "private fun extractNetease(", "private fun extractQq(", "private fun extractKuwo(",
    "private fun extractKugou(", "private fun extractBilibili(", "private fun extractQishui(",
    "fun extractPlaylistId(", "fun parse(rawInput: String, selectedPlatform: MusicImportPlatform? = null)",
    "MusicImportText.ERROR_SOURCE", "MusicImportText.ERROR_KUGOU", "MusicImportText.ERROR_LINK",
    "data class MusicImportTrack(",
    "data class MusicImportPlaylist(",
]:
    check(token in model_src, f"MusicImport.kt missing: {token}")
check('ERROR_KUGOU = "暂不支持此类溪语歌单链接，请使用歌单编号"' in model_src,
      "Kugou error string must match Voyage exactly")

# 镜像解析行为（与 Kotlin 正则逐条对应）
URL_RE = re.compile(r"https?://[^\s]+", re.I)
TRAILING = "）)],】，,。.；;！!"


def extract_url(raw: str):
    m = URL_RE.search(raw.strip())
    return m.group(0).rstrip(TRAILING) if m else None


def qp(url: str, key: str):
    m = re.search(r"[?&#]" + re.escape(key) + r"=([^&#\s]+)", url)
    return m.group(1).strip() if m else None


def detect(raw: str):
    url = extract_url(raw)
    if not url:
        return None
    m = re.match(r"https?://([^/?#]+)", url, re.I)
    host = m.group(1).lower().removeprefix("www.") if m else None
    table = {
        "netease": ["music.163.com", "y.music.163.com", "163cn.tv"],
        "qq": ["y.qq.com", "i.y.qq.com", "c6.y.qq.com", "c.y.qq.com"],
        "kuwo": ["kuwo.cn", "m.kuwo.cn"],
        "kugou": ["kugou.com", "m.kugou.com", "t1.kugou.com"],
        "bilibili": ["bilibili.com", "m.bilibili.com"],
        "qishui": ["music.douyin.com", "qishui.douyin.com", "douyin.com"],
    }
    for pid, hosts in table.items():
        for h in hosts:
            if host == h or (host and host.endswith("." + h)):
                return pid
    return None


def valid_id(platform, value):
    if not value:
        return False
    return value.isdigit() and len(value) <= 20 if platform != "qishui" else bool(re.fullmatch(r"[A-Za-z0-9_-]{1,64}", value))


def parse(raw: str, selected=None):
    cleaned = raw.strip()
    if not cleaned:
        return ("error", "请选择歌单所在平台" if selected is None else "未能识别该链接")
    url = extract_url(cleaned)
    if url is None:
        if selected is None:
            return ("error", "请选择歌单所在平台")
        value = cleaned.rstrip(TRAILING).strip()
        if not valid_id(selected, value):
            return ("error", "暂不支持此类溪语歌单链接，请使用歌单编号" if selected == "kugou" else "未能识别该链接")
        return ("id", selected, value)
    detected = detect(url)
    if detected is None:
        return ("error", "请选择歌单所在平台" if selected is None else "未能识别该链接")
    platform = selected or detected
    if selected is not None and selected != detected:
        return ("error", "未能识别该链接")
    if platform == "netease":
        if "playlist" not in url.lower():
            return ("error", "未能识别该链接")
        pid = qp(url, "id") or (re.search(r"/playlist/(\d+)", url).group(1) if re.search(r"/playlist/(\d+)", url) else None)
    elif platform == "qq":
        m = re.search(r"/playlist/(\d+)", url)
        pid = m.group(1) if m else qp(url, "id") or qp(url, "disstid")
    elif platform == "kuwo":
        m = re.search(r"/playlist_detail/(\d+)", url) or re.search(r"/playlist/(\d+)", url)
        pid = m.group(1) if m else qp(url, "id")
    elif platform == "kugou":
        m = (re.search(r"/special/single/(\d+)", url) or re.search(r"/plist/list/(\d+)", url)
             or re.search(r"/special/(\d+)", url))
        pid = m.group(1) if m else qp(url, "specialid")
    elif platform == "bilibili":
        m = (re.search(r"/audio/am(\d+)", url) or re.search(r"/(?:mycollection|playlist)/(\d+)", url))
        pid = m.group(1) if m else qp(url, "sid")
    else:
        m = re.search(r"/playlist/([A-Za-z0-9_-]+)", url)
        pid = m.group(1) if m else qp(url, "playlist_id") or qp(url, "id")
    if not pid or not valid_id(platform, pid):
        return ("error", "暂不支持此类溪语歌单链接，请使用歌单编号" if platform == "kugou" else "未能识别该链接")
    return ("ok", platform, pid)


cases = [
    ("https://music.163.com/playlist?id=123456", None, ("ok", "netease", "123456")),
    ("分享歌单 https://music.163.com/#/playlist?id=777&userid=1 快听", None, ("ok", "netease", "777")),
    ("https://y.qq.com/n/ryqq/playlist/90123", None, ("ok", "qq", "90123")),
    ("https://www.kuwo.cn/playlist_detail/4321", None, ("ok", "kuwo", "4321")),
    ("https://www.kugou.com/yy/special/single/5555.html", None, ("ok", "kugou", "5555")),
    ("https://www.kugou.com/share/abc.html", None, ("error", "暂不支持此类溪语歌单链接，请使用歌单编号")),
    ("https://www.bilibili.com/audio/am6789", None, ("ok", "bilibili", "6789")),
    ("https://music.douyin.com/playlist/PL_abc-1", None, ("ok", "qishui", "PL_abc-1")),
    ("https://example.com/abc", None, ("error", "请选择歌单所在平台")),
    ("https://example.com/abc", "netease", ("error", "未能识别该链接")),
    ("abc", "netease", ("error", "未能识别该链接")),
    ("abc", "kugou", ("error", "暂不支持此类溪语歌单链接，请使用歌单编号")),
    ("987654", "netease", ("id", "netease", "987654")),
    ("987654", None, ("error", "请选择歌单所在平台")),
    ("", "netease", ("error", "未能识别该链接")),
]
for raw, sel, want in cases:
    got = parse(raw, sel)
    check(got == want, f"parse({raw!r}, {sel!r}) = {got}, want {want}")

# ---------- 3. 取数 / 存储 / 界面 / 接线 ----------

for token in [
    "object MusicImportStore", 'private const val PREFS = "qf_music_imports"',
    'private const val KEY_LIST = "playlists"', "private const val MAX_PLAYLISTS = 30",
    "private const val MAX_TRACKS = 500", "fun all(context: Context): List<MusicImportPlaylist>",
    "fun get(context: Context, platformId: String, playlistId: String): MusicImportPlaylist?",
    "fun save(context: Context, playlist: MusicImportPlaylist): MusicImportPlaylist",
    "fun remove(context: Context, platformId: String, playlistId: String)",
    "data class MusicImportFetchResult(", "object MusicImportRepository",
    "suspend fun fetch(", "onProgress: (Int, Int) -> Unit = { _, _ -> }",
    "MusicApiClient.playlistDetailPageAny(id, 200)",
    "MusicAccountRepository.session(context, accountPlatform)",
    "MusicAccountRepository.playlists(context, accountPlatform)",
    "MusicAccountRepository.tracks(context, playlist)",
    "MusicImportText.ERROR_PLAYLIST",
    "suspend fun resolvePlayable(", "MusicApiClient.rememberAccountTrack(context, accountTrack)",
    "MusicApiClient.searchAny(query, 8)", "private fun normalizeTitle(", "private fun artistMatches(",
    "MusicAccountPlatform.NETEASE", "MusicAccountPlatform.QISHUI",
]:
    check(token in repo_src, f"MusicImportRepository.kt missing: {token}")
for forbidden in ["exported", "android.permission"]:
    check(forbidden not in repo_src, f"repository must not declare {forbidden}")

for token in [
    "fun MusicImportSheet(", "navController: NavController", "container: AppContainer",
    "onDismiss: () -> Unit", "ModalBottomSheet(", "QfPopupDefaults.sheetShape",
    "MusicImportText.TITLE", "MusicImportText.PLATFORM", "MusicImportText.AUTO",
    "MusicImportRules.platformOptions()", "FilterChip(",
    "MusicImportText.INPUT", "OutlinedTextField(", "LocalClipboardManager",
    "MusicImportText.PASTE", "MusicImportText.RESOLVE", "MusicImportText.RESOLVING",
    "MusicImportRules.progressText(",
    "MusicImportRules.parse(", "MusicImportText.ERROR_PLAYLIST", "MusicImportText.CONFIRM", "MusicImportText.UPDATE",
    "MusicImportText.OPEN", "MusicImportText.ANOTHER", "MusicImportText.DONE",
    "MusicImportText.SAVED_TITLE", "MusicImportText.REMOVE", "MusicImportText.REMOVED",
    "MusicImportRepository.fetch(", "MusicImportStore.save(context, source)",
    "MusicImportStore.all(context)", "MusicImportStore.get(", "MusicImportStore.remove(",
    "MusicImportRepository.resolvePlayable(", "MusicPlaybackController(", "startSong(song, listOf(song))",
    "MediaPlayerRoute.create(", "LazyColumn(", "MusicImportText.NO_PLAYABLE",
    "MusicImportText.PLAY_FAILED", "MusicImportText.LOGIN_HINT",
]:
    check(token in sheet_src, f"MusicImportSheet.kt missing: {token}")
check("return@ModalBottomSheet" not in sheet_src, "sheet must avoid early return in composable lambda")

playlist_src = read(PLAYLIST)
for token in [
    "var showImport by remember { mutableStateOf(false) }",
    "OutlinedButton(onClick = { showImport = true })", "Text(MusicImportText.TITLE)",
    "if (showImport)", "MusicImportSheet(", "container = AppContainer.from(context)",
    "onDismiss = { showImport = false }",
]:
    check(token in playlist_src, f"PlaylistScreen missing: {token}")
mine_src = read(MINE)
for token in [
    "var showImport by remember { mutableStateOf(false) }",
    "MusicVoyageEntry(MusicImportText.TITLE,", "if (showImport)", "MusicImportSheet(",
]:
    check(token in mine_src, f"MusicMineScreen missing: {token}")

manifest_src = read(MANIFEST)
for perm in ["REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", "SYSTEM_ALERT_WINDOW",
             "BIND_NOTIFICATION_LISTENER_SERVICE"]:
    check(perm not in manifest_src, f"R96 must not add permission: {perm}")
check("MusicImport" not in manifest_src, "R96 must not add manifest service/receiver")

# ---------- 4. 公告 / 开源 / README / 版本 ----------

app_version = read(APP_VERSION)
check("ANNOUNCEMENT_BODY_2026_12_25_R96" in app_version, "R96 body missing")
check("v2_6_music_import_r96_2026_12_25" in app_version, "R96 announcement id missing")
check(app_version.find('id = "v2_6_music_import_r96_2026_12_25"') <
      app_version.find('id = "v2_6_music_reminder_r95_2026_12_25"'), "R96 must be above R95")
ann = app_version[app_version.index("ANNOUNCEMENT_BODY_2026_12_25_R96"):
                   app_version.index("ANNOUNCEMENT_BODY_2026_12_25_R95")]
for needle in ["导入歌单", "music_import_*", "16 条", "MusicImport.kt", "MusicImportRepository.kt",
               "MusicImportSheet.kt", "qf_music_imports", "30 个歌单", "500 首", "125 项",
               "2.6 / versionCode 26", "未运行 Gradle", "溪语"]:
    check(needle in ann, f"R96 announcement missing: {needle}")

open_source = read(OPEN_SOURCE)
r96_group = "R96 Voyage 1.1.5 导入歌单（分享链接识别 / 跨平台编号 / 打开与更新）"
r95_group = "R95 Voyage 1.1.5 收听提醒（歌单定时提醒 / 重复与提前通知）"
check(r96_group in open_source and r95_group in open_source, "OpenSource R96/R95 groups missing")
check(open_source.find(r96_group) < open_source.find(r95_group), "OpenSource R96 must be above R95")
r96_section = open_source[open_source.index(r96_group):open_source.index(r95_group)]
for needle in ["music_import_*", "16 条", "MusicImport.kt", "MusicImportRepository.kt",
               "MusicImportSheet.kt", "qf_music_imports", "不新增依赖/权限/Service"]:
    check(needle in r96_section, f"OpenSource R96 missing: {needle}")

readme = read(README)
check(re.search(r"当前版本（v2\.6 / versionCode 26，R(?:9\d|1\d{2,}) 持续增强）", readme) is not None,
      "README version header not updated to R96+")
check(readme.find("R96 增强（Voyage 1.1.5 导入歌单 / 分享链接识别与跨平台导入）") <
      readme.find("R95 增强（Voyage 1.1.5 收听提醒 / 歌单定时与重复提醒）"),
      "README R96 must be above R95")
for needle in ["CHANGELOG_v2.6_R96.md", "ROUND326_R96_VOYAGE_MUSIC_IMPORT_20261225.md",
               "MusicImport.kt", "MusicImportRepository.kt", "MusicImportSheet.kt",
               "qf_music_imports", "125 项", "未编译", "溪语"]:
    check(needle in readme, f"README R96 missing: {needle}")

check(count_tool_items(read(TOOLS)) == 125, "tool count must remain 125")
gradle = read(GRADLE)
check("versionCode = 26" in gradle and 'versionName = "2.6"' in gradle,
      "app version must stay 2.6/26")
check("MusicImport" not in gradle, "R96 must not add gradle dependency/config")

# ---------- 5. 文档与经验 ----------

for name in ["CHANGELOG_v2.6_R96.md", "reports/ROUND326_R96_VOYAGE_MUSIC_IMPORT_20261225.md"]:
    check((ROOT / name).exists(), f"missing R96 doc: {name}")
experience = Path("/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r96-music-import.md")
check(experience.exists(), "missing R96 experience file")

changelog = read(ROOT / "CHANGELOG_v2.6_R96.md")
for needle in ["R96", "music_import_*", "MusicImport.kt", "MusicImportRepository.kt",
               "MusicImportSheet.kt", "PlaylistScreen.kt", "MusicMineScreen.kt",
               "qf_music_imports", "未运行 Gradle", "16 条", "125 项", "溪语"]:
    check(needle in changelog, f"CHANGELOG R96 missing: {needle}")
report = read(ROOT / "reports/ROUND326_R96_VOYAGE_MUSIC_IMPORT_20261225.md")
for needle in ["ROUND326", "R96", "music_import_*", "16 条", "qf_music_imports",
               "未运行 Gradle", "MusicImportSheet.kt", "MusicImportRepository.kt"]:
    check(needle in report, f"ROUND326 report missing: {needle}")

# ---------- 6. 括号配平 ----------

for path in [MODEL, REPO, SHEET, PLAYLIST, MINE, APP_VERSION, OPEN_SOURCE]:
    check(brackets_balanced(read(path)), f"unbalanced brackets: {path.relative_to(ROOT)}")

print("R96 music import: all static contracts passed")
