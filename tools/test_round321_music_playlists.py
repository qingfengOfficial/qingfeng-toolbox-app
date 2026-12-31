#!/usr/bin/env python3
"""R91 静态契约：歌单管理（编辑 / 整理 / 批量选歌）。

不运行 Gradle、不使用平台浏览器；只做源码/文案/字面量、Python 镜像纯函数与文档/长程节点核对。
"""
from pathlib import Path
import json
import re
import sys

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
MEDIA = JAVA / "media"
MODEL = MEDIA / "MusicPlaylist.kt"
REPO = MEDIA / "LocalPlaylistRepository.kt"
EDITOR = MEDIA / "MusicPlaylistEditorSheet.kt"
PICKER = MEDIA / "MusicPlaylistSongPickerSheet.kt"
PLAYLIST_SCREEN = MEDIA / "PlaylistScreen.kt"
CARD_COMP = MEDIA / "MusicVoyageComponents.kt"
APP_VERSION = JAVA / "core/AppVersion.kt"
OPEN_SOURCE = JAVA / "ui/screens/OpenSourceScreen.kt"
TOOLS = JAVA / "ui/screens/ToolsScreen.kt"
README = ROOT / "README.md"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
GRADLE = ROOT / "app/build.gradle.kts"
R90_TEST = ROOT / "tools/test_round320_music_queues.py"
VOYAGE_ZH = Path("/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml")

errors: list[str] = []


def check(condition: bool, message: str = "") -> None:
    if not condition:
        errors.append(message)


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
    text = read(VOYAGE_ZH)
    result: dict[str, str] = {}
    for match in re.finditer(r'<string name="([^"]+)">(.*?)</string>', text):
        name, value = match.group(1), match.group(2)
        value = value.replace("\\'", "'").replace("\\\"", '"').replace("&amp;", "&")
        result[name] = value
    return result


# ---------- Python 镜像：MusicPlaylist 纯规则 ----------

USABLE_PREFIXES = ("content://", "file://", "http://", "https://")


def is_usable_song_uri(uri: str) -> bool:
    trimmed = uri.strip()
    if not trimmed:
        return False
    return trimmed.startswith(USABLE_PREFIXES)


def sanitize_incoming(incoming: list[str]) -> list[str]:
    out: list[str] = []
    for raw in incoming:
        uri = raw.strip()
        if is_usable_song_uri(uri) and uri not in out:
            out.append(uri)
    return out


def default_name(existing_names: list[str]) -> str:
    taken = {name.strip() for name in existing_names}
    n = 1
    while f"歌单 {n}" in taken:
        n += 1
    return f"歌单 {n}"


def normalized_name(value: str, fallback: str = "") -> str:
    trimmed = value.strip()
    return trimmed if trimmed else fallback.strip()


def is_edit_dirty(playlist: dict, draft: dict) -> bool:
    next_name = normalized_name(draft.get("name", ""), playlist.get("name", ""))
    return (
        next_name != playlist.get("name", "")
        or draft.get("description", "").strip() != playlist.get("description", "").strip()
        or draft.get("coverUri", "").strip() != playlist.get("coverUri", "").strip()
    )


def is_create_dirty(initial_name: str, draft: dict) -> bool:
    return (
        normalized_name(draft.get("name", "")) != normalized_name(initial_name)
        or bool(draft.get("description", "").strip())
        or bool(draft.get("coverUri", "").strip())
    )


def add_songs(existing: list[str], incoming: list[str]) -> tuple[list[str], int]:
    merged = list(existing)
    added = 0
    for uri in sanitize_incoming(incoming):
        if uri not in merged:
            merged.append(uri)
            added += 1
    return merged, added


def remove_songs(existing: list[str], removing: list[str]) -> tuple[list[str], int]:
    targets = {raw.strip() for raw in removing if raw.strip()}
    kept = [uri for uri in existing if uri not in targets]
    return kept, len(existing) - len(kept)


def reorder(items: list[str], frm: int, to: int) -> list[str]:
    if frm not in range(len(items)) or to not in range(len(items)) or frm == to:
        return list(items)
    mutable = list(items)
    moved = mutable.pop(frm)
    mutable.insert(to, moved)
    return mutable


def reverse(items: list[str]) -> list[str]:
    return list(reversed(items))


def added_message(count: int, name: str) -> str:
    return f"已添加 {count} 首到「{name}」"


def created_message(name: str) -> str:
    return f"已创建「{name}」"


def removed_message(count: int) -> str:
    return f"已移除 {count} 首"


ADD_FAILED = "添加到歌单失败，请重试"
ADD_INVALID = "所选歌曲信息不完整，无法加入歌单"
ADD_MISSING = "歌单不存在或已被删除"
ADD_NONE = "所选歌曲已在歌单中"
ADD_NOTHING = "未选择歌曲"
CUSTOM = "自建歌单"


def resolve_add_outcome(target_exists: bool, target_name: str, selected: list[str], existing: list[str]) -> tuple[str, int, str]:
    if not selected:
        return "NONE_SELECTED", 0, ADD_NOTHING
    if not target_exists:
        return "MISSING", 0, ADD_MISSING
    valid = sanitize_incoming(selected)
    if not valid:
        return "INVALID", 0, ADD_INVALID
    _, added = add_songs(existing, valid)
    if added == 0:
        return "ALL_PRESENT", 0, ADD_NONE
    return "ADDED", added, added_message(added, target_name.strip() or CUSTOM)


# ---------- 1. Voyage 1.1.5 music_playlist_* 37 条 ----------

strings = voyage_strings()
keys = sorted(k for k in strings if k.startswith("music_playlist_"))
check(len(keys) == 37, f"expected 37 music_playlist_* keys in Voyage 1.1.5, got {len(keys)}")

model_src = read(MODEL)
for key in keys:
    value = strings[key].replace("$", "\\$")
    check(value in model_src, f"Voyage string not found in MusicPlaylist.kt: {key} = {strings[key]}")

for needle in [
    "object MusicPlaylistText",
    "object MusicPlaylistRules",
    "data class MusicPlaylistDraft",
    "enum class PlaylistAddStatus",
    "data class PlaylistAddOutcome",
    "fun added(", "fun created(", "fun defaultName(number: Int)", "fun removed(",
    "fun isUsableSongUri(", "fun sanitizeIncoming(", "fun defaultName(existingNames: Collection<String>)",
    "fun draftOf(", "fun normalizedName(", "fun isEditDirty(", "fun isCreateDirty(",
    "fun addSongs(", "fun removeSongs(", "fun reorder(", "fun reverse(",
    "fun resolveAddOutcome(", "fun failedOutcome(",
    'String.format(Locale.ROOT, "已添加 %1\\$d 首到「%2\\$s」", count, name)',
    'String.format(Locale.ROOT, "已创建「%1\\$s」", name)',
    'String.format(Locale.ROOT, "歌单 %1\\$d", number)',
    'String.format(Locale.ROOT, "已移除 %1\\$d 首", count)',
]:
    check(needle in model_src, f"MusicPlaylist.kt missing contract: {needle}")
check("import java.util.Locale" in model_src and "android." not in model_src,
      "MusicPlaylist.kt must stay pure Kotlin (only java.util.Locale)")
check("Voyage" not in model_src, "MusicPlaylist.kt must not mention reference brand")
check("%1$" not in model_src, "MusicPlaylist.kt must not contain unescaped placeholder dollars")

# ---------- 2. Python 镜像纯函数 ----------

check(is_usable_song_uri("content://media/external/audio/media/1"))
check(is_usable_song_uri("file:///storage/emulated/0/a.mp3"))
check(is_usable_song_uri("https://example.com/a.mp3"))
check(not is_usable_song_uri(""))
check(not is_usable_song_uri("   "))
check(not is_usable_song_uri("javascript:alert(1)"))

check(sanitize_incoming([" content://a ", "", "bad", "content://a", "file://b"]) == ["content://a", "file://b"],
      "sanitizeIncoming mirror failed")
check(default_name([]) == "歌单 1", "defaultName empty failed")
check(default_name(["歌单 1", "歌单 2"]) == "歌单 3", "defaultName skipping failed")
check(default_name(["歌单 2"]) == "歌单 1", "defaultName filling gap failed")
check(normalized_name("  新名字 ", "旧名字") == "新名字", "normalizedName trim failed")
check(normalized_name("   ", "旧名字") == "旧名字", "normalizedName fallback failed")

pl = {"name": "晨跑", "description": "慢跑", "coverUri": "content://cover"}
check(not is_edit_dirty(pl, {"name": " 晨跑 ", "description": "慢跑 ", "coverUri": "content://cover"}),
      "edit dirty should ignore surrounding whitespace")
check(is_edit_dirty(pl, {"name": "夜跑", "description": "慢跑", "coverUri": "content://cover"}),
      "edit dirty should detect name change")
check(is_edit_dirty(pl, {"name": "晨跑", "description": "夜跑", "coverUri": "content://cover"}),
      "edit dirty should detect description change")
check(is_edit_dirty(pl, {"name": "晨跑", "description": "慢跑", "coverUri": ""}),
      "edit dirty should detect cover reset")
check(not is_create_dirty("歌单 1", {"name": " 歌单 1 ", "description": "", "coverUri": ""}),
      "create dirty should ignore untouched default name")
check(is_create_dirty("歌单 1", {"name": "歌单 2", "description": "", "coverUri": ""}),
      "create dirty should detect name edit")
check(is_create_dirty("歌单 1", {"name": "歌单 1", "description": "简介", "coverUri": ""}),
      "create dirty should detect description")
check(is_create_dirty("歌单 1", {"name": "歌单 1", "description": "", "coverUri": "content://cover"}),
      "create dirty should detect cover")

merged, added = add_songs(["content://a"], ["content://a", " content://b ", "bad", "content://b"])
check(merged == ["content://a", "content://b"] and added == 1, "addSongs dedupe/count failed")
merged2, added2 = add_songs(["content://a"], ["bad", ""])
check(merged2 == ["content://a"] and added2 == 0, "addSongs invalid-only failed")
kept, removed = remove_songs(["content://a", "content://b", "content://c"], ["content://b", "bad"])
check(kept == ["content://a", "content://c"] and removed == 1, "removeSongs count/order failed")
check(reorder(["a", "b", "c"], 0, 2) == ["b", "c", "a"], "reorder down failed")
check(reorder(["a", "b", "c"], 2, 0) == ["c", "a", "b"], "reorder up failed")
check(reorder(["a", "b"], 9, 0) == ["a", "b"], "reorder invalid should no-op")
check(reverse(["a", "b", "c"]) == ["c", "b", "a"], "reverse failed")

status, count, msg = resolve_add_outcome(True, "晨跑", [], ["content://a"])
check(status == "NONE_SELECTED" and count == 0 and msg == ADD_NOTHING, "outcome none selected failed")
status, count, msg = resolve_add_outcome(False, "晨跑", ["content://a"], [])
check(status == "MISSING" and msg == ADD_MISSING, "outcome missing failed")
status, count, msg = resolve_add_outcome(True, "晨跑", ["bad", ""], ["content://a"])
check(status == "INVALID" and msg == ADD_INVALID, "outcome invalid failed")
status, count, msg = resolve_add_outcome(True, "晨跑", ["content://a", "bad"], ["content://a"])
check(status == "ALL_PRESENT" and count == 0 and msg == ADD_NONE, "outcome all present failed")
status, count, msg = resolve_add_outcome(True, " 晨跑 ", ["content://a", "content://b", "content://a"], ["content://a"])
check(status == "ADDED" and count == 1 and msg == added_message(1, "晨跑"), "outcome added failed")
status, count, msg = resolve_add_outcome(True, "   ", ["content://a"], [])
check(status == "ADDED" and count == 1 and msg == added_message(1, CUSTOM), "outcome blank target fallback failed")
check(created_message("歌单 1") == "已创建「歌单 1」", "created message failed")
check(removed_message(2) == "已移除 2 首", "removed message failed")

# ---------- 3. 本地仓库与数据兼容 ----------

repo_src = read(REPO)
for needle in [
    "data class LocalPlaylist(",
    "val description: String = \"\"",
    "val coverUri: String = \"\"",
    "val updatedAt: Long = createdAt",
    "fun update(id: String, name: String, description: String, coverUri: String): Boolean",
    "fun addSongs(id: String, uris: List<String>): Int?",
    "fun removeSongs(id: String, uris: Collection<String>): Int?",
    "fun replaceSongs(id: String, songs: List<String>): Boolean",
    "fun moveSong(id: String, from: Int, to: Int): Boolean",
    "fun reverseSongs(id: String): Boolean",
    "fun copy(id: String, newName: String = \"\"): LocalPlaylist?",
    'put("description", p.description)',
    'put("coverUri", p.coverUri)',
    'put("updatedAt", p.updatedAt)',
    'o.optString("description", "")',
    'o.optString("coverUri", "")',
    'o.optLong("updatedAt", created)',
    'getSharedPreferences("local_playlists", Context.MODE_PRIVATE)',
    'keyPrefix = "playlist_"',
    "MusicPlaylistRules.addSongs",
    "MusicPlaylistRules.removeSongs",
    "MusicPlaylistRules.reorder",
    "MusicPlaylistRules.reverse",
    "MusicPlaylistRules.defaultName",
]:
    check(needle in repo_src, f"LocalPlaylistRepository.kt missing contract: {needle}")
check("Voyage" not in repo_src, "LocalPlaylistRepository.kt must not mention reference brand")

# ---------- 4. 界面接线与弹层 ----------

screen_src = read(PLAYLIST_SCREEN)
editor_src = read(EDITOR)
picker_src = read(PICKER)
card_src = read(CARD_COMP)
for needle in [
    "internal fun addSongsToPlaylist(",
    "MusicPlaylistEditorSheet(",
    "MusicPlaylistTargetPickerSheet(",
    "MusicPlaylistSongPickerSheet(",
    "MusicPlaylistText.ADD_ALL_TO",
    "MusicPlaylistText.CREATE_WITH_SELECTION",
    "MusicPlaylistText.ADD_SONGS",
    "MusicPlaylistText.MANAGE",
    "MusicPlaylistText.COPY",
    "MusicPlaylistText.SORT_REVERSE",
    "MusicPlaylistText.CUSTOM_ORDER",
    "MusicPlaylistText.REMOVE",
    "MusicPlaylistText.SAVED",
    "MusicPlaylistText.CONTAINS_ALL",
    "repo.reverseSongs(",
    "repo.moveSong(",
    "repo.removeSongs(",
    "repo.copy(",
]:
    check(needle in screen_src, f"PlaylistScreen.kt missing wiring: {needle}")
for needle in [
    "fun MusicPlaylistEditorSheet(",
    "ActivityResultContracts.OpenDocument()",
    "takePersistableUriPermission(",
    "MusicPlaylistText.DISCARD_TITLE",
    "MusicPlaylistText.DISCARD",
    "MusicPlaylistText.COVER",
    "MusicPlaylistText.COVER_AUTO",
    "MusicPlaylistText.DESCRIPTION",
    "MusicPlaylistText.NAME",
    "MusicPlaylistText.SAVE",
    "MusicPlaylistRules.isEditDirty",
    "MusicPlaylistRules.isCreateDirty",
    "QfPopupDefaults.sheetShape",
    "verticalScroll",
]:
    check(needle in editor_src, f"MusicPlaylistEditorSheet.kt missing: {needle}")
for needle in [
    "fun MusicPlaylistTargetPickerSheet(",
    "fun MusicPlaylistSongPickerSheet(",
    "scanAudioLibrary(context)",
    "Checkbox(",
    "existingSongs",
    "MusicPlaylistText.PICK",
    "MusicPlaylistText.PICK_SONGS",
    "MusicPlaylistText.PRESENT",
    "MusicPlaylistText.SOURCE_EMPTY",
    "MusicPlaylistText.SOURCE_LOCAL",
    "MusicPlaylistText.SOURCE_PENDING",
    "MusicPlaylistText.ADD_NOTHING",
    "MusicPlaylistText.ADD_INVALID",
    "MusicPlaylistRules.sanitizeIncoming",
    "runCatching",
]:
    check(needle in picker_src, f"MusicPlaylistSongPickerSheet.kt missing: {needle}")
for needle in [
    "fun MusicVoyagePlaylistCard(",
    "description: String = \"\"",
    "coverUri: String = \"\"",
    "SongCoverImage(",
    "if (description.isNotBlank())",
]:
    check(needle in card_src, f"MusicVoyageComponents.kt missing card upgrade: {needle}")
for path in [EDITOR, PICKER, REPO, MODEL]:
    check("Voyage" not in read(path), f"{path.name} must not mention reference brand")

# 37 条文案常量均被界面/规则真实引用（定义 + 至少一次使用）
constants = [
    "ADD_ALL_TO", "ADD_FAILED", "ADD_INVALID", "ADD_MISSING", "ADD_NONE", "ADD_NOTHING",
    "ADD_SONGS", "ADD_TO", "CONTAINS_ALL", "COPY", "COVER", "COVER_AUTO", "CREATE",
    "CREATE_WITH_SELECTION", "CUSTOM", "CUSTOM_NONE", "CUSTOM_ORDER", "DESCRIPTION",
    "DISCARD", "DISCARD_TITLE", "EDIT", "MANAGE", "NAME", "PICK", "PICK_SONGS",
    "PRESENT", "REMOVE", "SAVE", "SAVED", "SORT_REVERSE", "SOURCE_EMPTY",
    "SOURCE_LOCAL", "SOURCE_PENDING",
]
all_code = "\n".join([model_src, editor_src, picker_src, screen_src])
for name in constants:
    token = f"MusicPlaylistText.{name}"
    check(all_code.count(token) >= 1, f"MusicPlaylistText.{name} must be referenced")
    check(f"const val {name} =" in model_src, f"MusicPlaylistText missing constant {name}")

# ---------- 5. 文档 / 公告 / 开源页 / 版本 / 工具数 ----------

check(count_tool_items(read(TOOLS)) == 125, "tool count must remain 125")
manifest_src = read(MANIFEST)
check("READ_MEDIA_IMAGES" not in manifest_src and "SYSTEM_ALERT_WINDOW" not in manifest_src,
      "R91 must not add media image / overlay permission")
gradle = read(GRADLE)
check("versionCode = 26" in gradle and 'versionName = "2.6"' in gradle,
      "app version must stay 2.6/26")
check("music_playlist" not in gradle, "R91 must not add build dependency/config")

app_version = read(APP_VERSION)
r91_id = "v2_6_music_playlists_r91_2026_12_25"
r90_id = "v2_6_music_queues_r90_2026_12_25"
check(r91_id in app_version and r90_id in app_version, "R91/R90 announcement ids missing")
check(app_version.find(r91_id) < app_version.find(r90_id), "R91 announcement must be above R90")
check("2.6 增强：歌单管理（编辑 / 整理 / 批量选歌）" in app_version, "R91 announcement title missing")
check("ANNOUNCEMENT_BODY_2026_12_25_R91" in app_version and "CHANGELOG_v2.6_R91.md" in app_version,
      "R91 announcement body missing")
for needle in ["37 条", "未新增工具（工具中心仍 125 项）", "版本号仍为 2.6 / versionCode 26",
               "未运行 Gradle 编译与打包", "MusicPlaylist.kt", "MusicPlaylistEditorSheet.kt",
               "MusicPlaylistSongPickerSheet.kt", "不联网", "旧版本地歌单记录保持兼容"]:
    check(needle in app_version, f"R91 announcement missing: {needle}")
r91_announcement = app_version[app_version.index("ANNOUNCEMENT_BODY_2026_12_25_R91"):
                               app_version.index("ANNOUNCEMENT_BODY_2026_12_25_R90")]
check("%1$" not in r91_announcement, "R91 announcement must not contain unescaped placeholder dollars")

open_source = read(OPEN_SOURCE)
r91_group = "R91 Voyage 1.1.5 歌单管理（编辑 / 整理 / 批量选歌）"
r90_group = "R90 Voyage 1.1.5 播放列表（多播放队列）"
check(r91_group in open_source and r90_group in open_source, "OpenSource R91/R90 groups missing")
check(open_source.find(r91_group) < open_source.find(r90_group), "OpenSource R91 must be above R90")
for needle in ["music_playlist_*", "37 条", "MusicPlaylist", "MusicPlaylistEditorSheet",
               "MusicPlaylistSongPickerSheet", "PlaylistScreen", "不联网", "不新增权限/Service/依赖"]:
    check(needle in open_source, f"OpenSource R91 description missing: {needle}")

readme = read(README)
check(re.search(r"当前版本（v2\.6 / versionCode 26，R(?:9\d|1\d{2,}) 持续增强）", readme) is not None,
      "README version header not updated to R91+")
check(readme.find("R91 增强（Voyage 1.1.5 歌单管理") <
      readme.find("R90 增强（Voyage 1.1.5 播放列表"), "README R91 must be above R90")
check("CHANGELOG_v2.6_R91.md" in readme and
      "reports/ROUND321_R91_VOYAGE_MUSIC_PLAYLISTS_20261225.md" in readme, "README R91 doc links missing")
for needle in ["未新增工具（工具中心仍 125 项）", "未新增依赖/权限/Service/资产", "music_playlist_*",
               "37 条", "MusicPlaylist.kt", "MusicPlaylistEditorSheet.kt",
               "MusicPlaylistSongPickerSheet.kt", "不联网", "本地歌单 JSON"]:
    check(needle in readme, f"README R91 missing: {needle}")

r90_test = read(R90_TEST)
check("R(?:9\\\\d|1\\\\d{2,})" in r90_test or "R(?:9\\d|1\\d{2,})" in r90_test,
      "R90 test README regex should allow R91+")
check('task-20261225-r9\\d' in r90_test or 'task-\\d{8}-r\\d{2,}' in r90_test, "R90 test loop-state task check should allow R91+")

changelog = ROOT / "CHANGELOG_v2.6_R91.md"
report = ROOT / "reports/ROUND321_R91_VOYAGE_MUSIC_PLAYLISTS_20261225.md"
ex = Path("/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r91-music-playlists.md")
for path in [changelog, report, ex]:
    check(path.exists(), f"missing R91 doc/experience: {path}")
if changelog.exists():
    cl = read(changelog)
    for needle in ["R91", "歌单管理", "MusicPlaylist.kt", "LocalPlaylistRepository.kt",
                   "MusicPlaylistEditorSheet.kt", "MusicPlaylistSongPickerSheet.kt",
                   "PlaylistScreen.kt", "未运行 Gradle", "未编译", "music_playlist_", "37 条",
                   "未新增工具", "125", "不联网"]:
        check(needle in cl, f"CHANGELOG R91 missing: {needle}")
if report.exists():
    rp = read(report)
    for needle in ["ROUND321", "R91", "MusicPlaylist.kt", "LocalPlaylistRepository.kt",
                   "MusicPlaylistEditorSheet.kt", "MusicPlaylistSongPickerSheet.kt",
                   "PlaylistScreen.kt", "test_round321_music_playlists.py",
                   "未运行 Gradle", "未使用平台浏览器", "限制", "37 条"]:
        check(needle in rp, f"R91 report missing: {needle}")
if ex.exists():
    ex_text = read(ex)
    for needle in ["R91", "MusicPlaylist.kt", "LocalPlaylistRepository.kt",
                   "MusicPlaylistEditorSheet.kt", "MusicPlaylistSongPickerSheet.kt",
                   "踩坑记录", "未编译"]:
        check(needle in ex_text, f"R91 experience missing: {needle}")

# ---------- 6. Kotlin 词法括号配平 ----------

for path in [MODEL, REPO, EDITOR, PICKER, PLAYLIST_SCREEN, CARD_COMP, APP_VERSION, OPEN_SOURCE]:
    check(brackets_balanced(read(path)), f"unbalanced brackets: {path.relative_to(ROOT)}")

# ---------- 7. 长程节点与 loop-state ----------

nodes = [
    "task-20261225-r91playlists",
    "decision-20261225-e91a01",
    "pattern-20261225-g91c03",
    "milestone-20261225-h91d04",
]
graph_path = ROOT / ".long-horizon/brain/graph-index.json"
if graph_path.exists():
    graph = json.loads(read(graph_path))
    node_ids = set(graph.get("nodes", {}).keys())
    for node_id in nodes:
        check(node_id in node_ids, f"R91 node missing in graph-index: {node_id}")
else:
    check(False, "graph-index.json missing")

loop_path = ROOT / ".long-horizon/loop-state.json"
if loop_path.exists():
    loop = json.loads(read(loop_path)).get("loop", {})
    check(loop.get("status") == "complete", "loop-state should be complete after R91")
    task_id = str(loop.get("task_id", ""))
    check(task_id == "task-20261225-r91playlists" or re.match(r"task-\d{8}-r\d{2,}", task_id) is not None,
          "loop-state task_id should be R91 or later")
    checks = loop.get("completion_checks", [])
    check(len(checks) >= 4 and all(bool(item.get("passed")) for item in checks),
          "R91 completion_checks must all pass")
else:
    check(False, "loop-state.json missing")

for node in [
    ".long-horizon/brain/tasks/task-20261225-r91playlists.md",
    ".long-horizon/brain/decisions/decision-20261225-e91a01.md",
    ".long-horizon/brain/patterns/pattern-20261225-g91c03.md",
    ".long-horizon/brain/milestones/milestone-20261225-h91d04.md",
]:
    check((ROOT / node).exists(), f"missing R91 brain node: {node}")

if errors:
    print(f"R91 music playlists: {len(errors)} check(s) failed", file=sys.stderr)
    for error in errors:
        print(f"  - {error}", file=sys.stderr)
    sys.exit(1)
print("R91 music playlists: all static contracts and mirrored pure-function checks passed")