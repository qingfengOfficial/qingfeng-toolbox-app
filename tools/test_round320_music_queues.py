#!/usr/bin/env python3
"""R90 静态契约：播放列表（多播放队列管理）。

不运行 Gradle、不使用平台浏览器；只做源码/文案/字面量、Python 镜像纯函数与文档/长程节点核对。
"""
from pathlib import Path
import json
import re
import sys

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
MEDIA = JAVA / "media"
QUEUES_MODEL = MEDIA / "MusicQueues.kt"
QUEUES_STORE = MEDIA / "MusicQueueStore.kt"
QUEUES_SHEET = MEDIA / "MusicQueuesSheet.kt"
PLAYER_SCREEN = MEDIA / "MediaPlayerScreen.kt"
APP_VERSION = JAVA / "core/AppVersion.kt"
OPEN_SOURCE = JAVA / "ui/screens/OpenSourceScreen.kt"
TOOLS = JAVA / "ui/screens/ToolsScreen.kt"
README = ROOT / "README.md"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
GRADLE = ROOT / "app/build.gradle.kts"
R89_TEST = ROOT / "tools/test_round319_music_sleep.py"
R88_TEST = ROOT / "tools/test_round318_music_report.py"
VOYAGE_ZH = Path("/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml")

errors: list[str] = []


def check(condition: bool, message: str) -> None:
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


# ---------- Python 镜像：MusicQueues 纯函数 ----------

DEFAULT_ID = "default"
MAX_QUEUES = 10
DEFAULT_NAME = "默认播放列表"


def song(uri: str, title: str = "") -> dict:
    return {
        "uri": uri,
        "title": title,
        "artist": "",
        "album": "",
        "durationMs": 0,
        "coverUrl": "",
        "playbackSource": "",
        "playbackQuality": "",
    }


def profile(pid: str, name: str, songs: list[dict] | None = None, index: int = 0, updated: int = 0) -> dict:
    return {
        "id": pid,
        "name": name,
        "songs": list(songs or []),
        "index": index,
        "updated": updated,
    }


def default_state(initial_songs: list[dict] | None = None, initial_index: int = 0, now: int = 0) -> dict:
    songs = [s for s in (initial_songs or []) if s["uri"].strip()]
    idx = 0 if not songs else max(0, min(initial_index, len(songs) - 1))
    return {
        "activeId": DEFAULT_ID,
        "queues": [profile(DEFAULT_ID, DEFAULT_NAME, songs, idx, now)],
    }


def numbered(number: int) -> str:
    return f"播放列表 {number}"


def sanitize(state: dict) -> dict:
    seen: set[str] = set()
    cleaned: list[dict] = []
    for p in state.get("queues", []):
        pid = p["id"]
        if not pid.strip() or pid in seen:
            continue
        if len(cleaned) >= MAX_QUEUES:
            break
        seen.add(pid)
        songs = [s for s in p.get("songs", []) if s["uri"].strip()]
        idx = 0 if not songs else max(0, min(p.get("index", 0), len(songs) - 1))
        name = p.get("name", "").strip()
        if not name:
            name = DEFAULT_NAME if pid == DEFAULT_ID else numbered(len(cleaned) + 1)
        cleaned.append(profile(pid, name, songs, idx, p.get("updated", 0)))
    if not cleaned:
        cleaned = [profile(DEFAULT_ID, DEFAULT_NAME, [], 0, 0)]
    ids = {q["id"] for q in cleaned}
    active_id = state.get("activeId", DEFAULT_ID)
    if active_id not in ids:
        active_id = cleaned[0]["id"]
    return {"activeId": active_id, "queues": cleaned}


def queue_of(state: dict, pid: str) -> dict | None:
    return next((q for q in state["queues"] if q["id"] == pid), None)


def active_of(state: dict) -> dict | None:
    return queue_of(state, state["activeId"])


def next_queue_number(queues: list[dict]) -> int:
    names = {q["name"] for q in queues}
    candidate = len(queues) + 1
    while numbered(candidate) in names:
        candidate += 1
    return candidate


def add_blank(state: dict, pid: str, now: int = 0, activate: bool = True) -> dict:
    base = sanitize(state)
    if not pid.strip() or len(base["queues"]) >= MAX_QUEUES or queue_of(base, pid) is not None:
        return base
    name = numbered(next_queue_number(base["queues"]))
    p = profile(pid, name, [], 0, now)
    return {
        "activeId": pid if activate else base["activeId"],
        "queues": base["queues"] + [p],
    }


def add_copy(state: dict, source_id: str, pid: str, now: int = 0, activate: bool = False) -> dict:
    base = sanitize(state)
    if not pid.strip() or len(base["queues"]) >= MAX_QUEUES or queue_of(base, pid) is not None:
        return base
    source = queue_of(base, source_id)
    if source is None:
        return base
    idx = 0 if not source["songs"] else max(0, min(source["index"], len(source["songs"]) - 1))
    copy = profile(pid, numbered(next_queue_number(base["queues"])), list(source["songs"]), idx, now)
    return {
        "activeId": pid if activate else base["activeId"],
        "queues": base["queues"] + [copy],
    }


def rename(state: dict, pid: str, name: str, now: int = 0) -> dict:
    base = sanitize(state)
    trimmed = name.strip()
    if not trimmed or queue_of(base, pid) is None:
        return base
    queues = [
        {**q, "name": trimmed, "updated": now} if q["id"] == pid else q
        for q in base["queues"]
    ]
    return {"activeId": base["activeId"], "queues": queues}


def switch_to(state: dict, pid: str) -> dict:
    base = sanitize(state)
    if queue_of(base, pid) is None or base["activeId"] == pid:
        return base
    return {"activeId": pid, "queues": base["queues"]}


def delete(state: dict, pid: str) -> dict:
    base = sanitize(state)
    if len(base["queues"]) <= 1:
        return base
    index = next((i for i, q in enumerate(base["queues"]) if q["id"] == pid), -1)
    if index < 0:
        return base
    remaining = [q for q in base["queues"] if q["id"] != pid]
    active_id = base["activeId"]
    if active_id == pid:
        active_id = remaining[index % len(remaining)]["id"]
    return {"activeId": active_id, "queues": remaining}


def sync_active(state: dict, songs: list[dict], index: int) -> dict:
    base = sanitize(state)
    active = active_of(base)
    if active is None:
        return base
    safe_songs = [s for s in songs if s["uri"].strip()]
    if not safe_songs:
        return base
    safe_index = max(0, min(index, len(safe_songs) - 1))
    if active["songs"] == safe_songs and active["index"] == safe_index:
        return base
    queues = [
        {**q, "songs": safe_songs, "index": safe_index} if q["id"] == active["id"] else q
        for q in base["queues"]
    ]
    return {"activeId": base["activeId"], "queues": queues}


# ---------- 1. Voyage 1.1.5 music_queues_* 21 条 ----------

zh = voyage_strings()
keys = sorted(k for k in zh if k.startswith("music_queues_"))
check(len(keys) == 21, f"expected 21 music_queues_* keys in Voyage 1.1.5, got {len(keys)}")

MODEL_CONSTS = {
    "music_queues_all": "ALL",
    "music_queues_created": "CREATED",
    "music_queues_default": "DEFAULT",
    "music_queues_delete": "DELETE",
    "music_queues_delete_active": "DELETE_ACTIVE",
    "music_queues_delete_title": "DELETE_TITLE",
    "music_queues_deleted": "DELETED",
    "music_queues_full": "FULL",
    "music_queues_in_use": "IN_USE",
    "music_queues_last": "LAST",
    "music_queues_manage": "MANAGE",
    "music_queues_name": "NAME",
    "music_queues_new": "NEW",
    "music_queues_new_blank": "NEW_BLANK",
    "music_queues_new_copy": "NEW_COPY",
    "music_queues_numbered": "NUMBERED",
    "music_queues_play_new": "PLAY_NEW",
    "music_queues_rename": "RENAME",
    "music_queues_switch": "SWITCH",
    "music_queues_switched": "SWITCHED",
    "music_queues_title": "TITLE",
}
check(sorted(MODEL_CONSTS) == keys, "mapping must cover every music_queues_* key once")

model_src = read(QUEUES_MODEL)
model_runtime_literals = model_src.replace("\\$", "$")
for key, const in MODEL_CONSTS.items():
    value = zh[key]
    check(f'const val {const} = "{value}"' in model_runtime_literals,
          f"MusicQueuesText missing literal for {key}: {value}")

store_src = read(QUEUES_STORE)
sheet_src = read(QUEUES_SHEET)
for name, text in [
    ("MusicQueues.kt", model_src),
    ("MusicQueueStore.kt", store_src),
    ("MusicQueuesSheet.kt", sheet_src),
]:
    check("Voyage" not in text, f"{name} must not mention reference brand")
for banned in ["import android", "java.net", "HttpURLConnection", "okhttp", "Retrofit", "http://", "https://", "Login", "登录"]:
    check(banned not in model_src, f"MusicQueues.kt must stay pure/offline: {banned}")

# ---------- 2. MusicQueues.kt 静态契约 ----------

for token in [
    "object MusicQueuesText",
    "fun created(name: String): String",
    "fun deleteTitle(name: String): String",
    "fun full(max: Int): String",
    "fun numbered(number: Int): String",
    "fun switched(name: String): String",
    "String.format(Locale.ROOT, CREATED, name)",
    "String.format(Locale.ROOT, DELETE_TITLE, name)",
    "String.format(Locale.ROOT, FULL, max)",
    "String.format(Locale.ROOT, NUMBERED, number)",
    "String.format(Locale.ROOT, SWITCHED, name)",
    "data class MusicQueueProfile",
    "val id: String",
    "val name: String",
    "val songs: List<QueueSong> = emptyList()",
    "val currentIndex: Int = 0",
    "val updatedAt: Long = 0L",
    "data class MusicQueuesState",
    "val active: MusicQueueProfile?",
    "fun queue(id: String): MusicQueueProfile?",
    "object MusicQueues {",
    'const val DEFAULT_ID = "default"',
    "const val MAX_QUEUES = 10",
    "fun defaultState(",
    "fun sanitize(state: MusicQueuesState): MusicQueuesState",
    "fun nextQueueNumber(queues: List<MusicQueueProfile>): Int",
    "fun addBlank(",
    "fun addCopy(",
    "fun rename(state: MusicQueuesState, id: String, name: String, now: Long = 0L): MusicQueuesState",
    "fun switchTo(state: MusicQueuesState, id: String): MusicQueuesState",
    "fun delete(state: MusicQueuesState, id: String): MusicQueuesState",
    "fun syncActive(state: MusicQueuesState, songs: List<QueueSong>, index: Int): MusicQueuesState",
    "it.copy(songs = safeSongs, currentIndex = safeIndex)",
    "if (safeSongs.isEmpty()) return base",
    "remaining[index % remaining.size].id",
    "var candidate = queues.size + 1",
    "while (MusicQueuesText.numbered(candidate) in names) candidate++",
]:
    check(token in model_src, f"MusicQueues.kt missing token: {token}")

# Python 镜像：默认列表 / 清洗 / 编号
s1, s2, s3 = song("content://a", "A"), song("content://b", "B"), song("content://c", "C")
st = default_state([s1, song(" "), s2], 5, 123)
check(st["activeId"] == DEFAULT_ID, "default active id")
check(len(st["queues"]) == 1 and st["queues"][0]["name"] == DEFAULT_NAME, "default queue name")
check([s["uri"] for s in st["queues"][0]["songs"]] == ["content://a", "content://b"], "default state filters blank uri")
check(st["queues"][0]["index"] == 1, "default state clamps index")
check(default_state([s1, s2], 1)["queues"][0]["index"] == 1, "default state keeps valid index")
check(default_state()["queues"][0]["songs"] == [], "default state can be empty")

many = {"activeId": "missing", "queues": [profile(f"q{i}", "" if i else "默认播放列表") for i in range(12)]}
clean = sanitize(many)
check(len(clean["queues"]) == MAX_QUEUES, "sanitize caps at 10 queues")
check(clean["activeId"] == "q0", "sanitize falls back active to first")
check(clean["queues"][1]["name"] == "播放列表 2", "sanitize fills blank name with numbered name")
dups = sanitize({"activeId": "x", "queues": [profile("same", "A"), profile("same", "B"), profile("", "C")]})
check(len(dups["queues"]) == 1 and dups["queues"][0]["name"] == "A", "sanitize drops duplicate/blank ids")
check(sanitize({"activeId": "none", "queues": []})["queues"][0]["id"] == DEFAULT_ID, "sanitize falls back default list")
bad_idx = sanitize({"activeId": "q", "queues": [profile("q", "  Q  ", [s1, s2], 99)]})
check(bad_idx["queues"][0]["name"] == "Q" and bad_idx["queues"][0]["index"] == 1, "sanitize trims name and clamps index")

check(next_queue_number([]) == 1, "nextQueueNumber empty")
check(next_queue_number([profile("a", DEFAULT_NAME)]) == 2, "nextQueueNumber default")
check(next_queue_number([profile("a", DEFAULT_NAME), profile("b", "播放列表 2")]) == 3, "nextQueueNumber skips occupied")
check(next_queue_number([profile("a", DEFAULT_NAME), profile("c", "播放列表 4")]) == 3,
      "nextQueueNumber finds gap from size+1")
check(next_queue_number([profile("a", DEFAULT_NAME), profile("b", "播放列表 2"), profile("c", "播放列表 4")]) == 5,
      "nextQueueNumber skips occupied run")

# Python 镜像：新建空白 / 复制当前 / 重命名 / 切换 / 删除
base = sanitize(default_state([s1, s2], 1, 10))
blank_on = add_blank(base, "q_b", 100, True)
check(blank_on["activeId"] == "q_b", "addBlank activate")
check(queue_of(blank_on, "q_b")["name"] == "播放列表 2" and queue_of(blank_on, "q_b")["songs"] == [], "addBlank name/content")
check(queue_of(blank_on, "q_b")["updated"] == 100, "addBlank timestamp")
blank_off = add_blank(base, "q_b", 100, False)
check(blank_off["activeId"] == DEFAULT_ID and len(blank_off["queues"]) == 2, "addBlank without activate")
check(add_blank(blank_on, "q_b", 1, True) == blank_on, "addBlank duplicate id no-op")
full = {"activeId": DEFAULT_ID, "queues": [profile(f"q{i}", f"Q{i}") for i in range(10)]}
check(add_blank(full, "new", 1, True) == sanitize(full), "addBlank enforces max 10")
check(add_blank(base, "  ", 1, True) == base, "addBlank blank id no-op")

copy_off = add_copy(base, DEFAULT_ID, "q_c", 200, False)
check(copy_off["activeId"] == DEFAULT_ID, "addCopy keeps active by default")
copied = queue_of(copy_off, "q_c")
check(copied["name"] == "播放列表 2" and [s["uri"] for s in copied["songs"]] == ["content://a", "content://b"],
      "addCopy copies songs/name")
check(copied["index"] == 1 and copied["updated"] == 200, "addCopy copies index/timestamp")
copy_on = add_copy(base, DEFAULT_ID, "q_c", 200, True)
check(copy_on["activeId"] == "q_c", "addCopy activate")
check(add_copy(base, "missing", "q_x", 1, False) == base, "addCopy unknown source no-op")
check(add_copy(full, DEFAULT_ID, "new", 1, False) == sanitize(full), "addCopy enforces max 10")
check(queue_of(add_copy(full, DEFAULT_ID, "new", 1, False), "new") is None, "addCopy max 10 no append")

renamed = rename(base, DEFAULT_ID, "  通勤  ", 300)
check(queue_of(renamed, DEFAULT_ID)["name"] == "通勤", "rename trims name")
check(queue_of(renamed, DEFAULT_ID)["updated"] == 300, "rename updates timestamp")
check(rename(base, DEFAULT_ID, "   ", 300) == base, "rename blank no-op")
check(rename(base, "missing", "X", 300) == base, "rename unknown no-op")

sw = switch_to(blank_on, DEFAULT_ID)
check(sw["activeId"] == DEFAULT_ID, "switchTo changes active")
check(switch_to(sw, DEFAULT_ID) == sw, "switchTo same active no-op")
check(switch_to(sw, "missing") == sw, "switchTo unknown no-op")

three = add_blank(add_blank(base, "q1", 1, False), "q2", 2, True)
check(three["activeId"] == "q2", "three queues active q2")
del_last = delete(three, "q2")
check([q["id"] for q in del_last["queues"]] == [DEFAULT_ID, "q1"], "delete removes queue")
check(del_last["activeId"] == DEFAULT_ID, "delete active last queue wraps to first")
del_mid = delete(three, "q1")
check(del_mid["activeId"] == "q2", "delete active middle queue switches to next")
check(delete(three, "q1")["activeId"] == "q2", "delete inactive keeps active")
# queues: q1, q2, q3; active q3 (last index 2) -> remaining [q1,q2], index 2 % 2 = 0 -> q1
wrap_state = {"activeId": "q3", "queues": [queue_of(three, "q1"), queue_of(three, "q2"), profile("q3", "Q3")]}
check(delete(wrap_state, "q3")["activeId"] == "q1", "delete last active wraps to first")
only_one = sanitize(base)
check(delete(only_one, DEFAULT_ID) == only_one, "delete last remaining queue no-op")
check(delete(three, "missing") == three, "delete unknown no-op")

# Python 镜像：syncActive
synced = sync_active(base, [s1, s3], 99)
check([s["uri"] for s in active_of(synced)["songs"]] == ["content://a", "content://c"], "syncActive replaces songs")
check(active_of(synced)["index"] == 1, "syncActive clamps index")
check(sync_active(base, [], 0) == base, "syncActive empty queue must not overwrite")
check(sync_active(base, [song(" ")], 0) == base, "syncActive blank uri must not overwrite")
check(sync_active(base, [s1, s2], 1) == base, "syncActive unchanged returns same state")
two = add_blank(base, "q_b", 1, False)
synced2 = sync_active(two, [s3], 0)
check(queue_of(synced2, "q_b")["songs"] == [] and queue_of(synced2, DEFAULT_ID)["songs"] != [],
      "syncActive only touches active queue")

# 状态机：默认列表 -> 新建空白 -> 同步当前队列 -> 在新列表播放（复制激活）-> 删除当前顺延
flow = default_state([s1, s2], 0, 1)
flow = add_blank(flow, "q_b", 2, True)
check(active_of(flow)["id"] == "q_b" and active_of(flow)["songs"] == [], "flow blank active")
flow = sync_active(flow, [s1, s2], 1)
check([s["uri"] for s in active_of(flow)["songs"]] == ["content://a", "content://b"], "flow syncs active blank")
check(queue_of(flow, DEFAULT_ID)["index"] == 0 and queue_of(flow, DEFAULT_ID)["songs"][0]["uri"] == "content://a",
      "flow keeps default list untouched")
flow = switch_to(flow, DEFAULT_ID)
flow = add_copy(flow, DEFAULT_ID, "q_c", 3, True)
check(active_of(flow)["id"] == "q_c" and active_of(flow)["index"] == 0, "flow copy active")
check(len(flow["queues"]) == 3 and active_of(flow)["name"] == "播放列表 3", "flow copy gets numbered name")
# 队列顺序 default, q_b, q_c；当前 q_c 在末尾删除后回到第一个 default
flow = delete(flow, "q_c")
check(flow["activeId"] == DEFAULT_ID and [q["id"] for q in flow["queues"]] == [DEFAULT_ID, "q_b"],
      "flow delete active last wraps to first")
flow = add_blank(flow, "q_d", 4, True)
check(active_of(flow)["name"] == "播放列表 3", "flow numbering reuses free number after deletion")
flow = rename(flow, "q_d", "夜间", 5)
check(active_of(flow)["name"] == "夜间", "flow rename active")
check(delete(switch_to(flow, "q_b"), "q_d")["activeId"] == "q_b", "flow delete inactive keeps active")

# ---------- 3. MusicQueueStore.kt 静态契约 ----------

for token in [
    "object MusicQueueStore",
    'private const val PREFS = "qf_music_queues_v1"',
    'private const val KEY_STATE = "state_json"',
    "fun newId(): String",
    'fun newId(): String = "q_" + UUID.randomUUID().toString().take(12)',
    "fun load(",
    "fun save(context: Context, state: MusicQueuesState)",
    "fun encode(state: MusicQueuesState): String",
    "fun decode(raw: String): MusicQueuesState?",
    'put("version", 1)',
    'put("activeId", state.activeId)',
    'put("queues", JSONArray().apply',
    'put("currentIndex", queue.currentIndex)',
    'put("updatedAt", queue.updatedAt)',
    'put("uri", song.uri)',
    'put("title", song.title)',
    'put("artist", song.artist)',
    'put("album", song.album)',
    'put("durationMs", song.durationMs)',
    'put("coverUrl", song.coverUrl)',
    'put("playbackSource", song.playbackSource)',
    'put("playbackQuality", song.playbackQuality)',
    "MusicQueues.sanitize(state)",
    "MusicQueuesState(activeId = activeId, queues = queues)",
    "MusicQueues.sanitize(decoded)",
    "MusicQueues.defaultState(fallbackSongs, fallbackIndex, now)",
    ".putString(KEY_STATE, encode(safe))",
    ".apply()",
]:
    check(token in store_src, f"MusicQueueStore.kt missing token: {token}")
for banned in ["HttpURLConnection", "okhttp", "Retrofit", "http://", "https://", "import java.net"]:
    check(banned not in store_src, f"MusicQueueStore.kt must stay offline: {banned}")

# ---------- 4. MusicQueuesSheet.kt 与播放页接线 ----------

for token in [
    "fun MusicQueuesSheet(",
    "state: MusicQueuesState",
    "currentQueueCount: Int",
    "notice: String?",
    "onSwitch: (String) -> Unit",
    "onCreateBlank: () -> Unit",
    "onCreateCopy: () -> Unit",
    "onPlayNew: () -> Unit",
    "onRename: (String, String) -> Unit",
    "onDelete: (String) -> Unit",
    "onDismiss: () -> Unit",
    "QfPopupDefaults.sheetShape",
    "MusicQueuesText.TITLE",
    "MusicQueuesText.MANAGE",
    "MusicQueuesText.DONE",
    "MusicQueuesText.NEW",
    "MusicQueuesText.ALL",
    "MusicQueues.MAX_QUEUES",
    "MusicQueuesText.full",
    "MusicQueuesText.IN_USE",
    "MusicQueuesText.SWITCH",
    "MusicQueuesText.NEW_BLANK",
    "MusicQueuesText.NEW_COPY",
    "MusicQueuesText.PLAY_NEW",
    "MusicQueuesText.RENAME",
    "MusicQueuesText.DELETE",
    "MusicQueuesText.LAST",
    "MusicQueuesText.CLOSE",
    "MusicQueuesText.EMPTY_QUEUE",
    "MusicQueuesText.deleteTitle(target.name)",
    "MusicQueuesText.DELETE_ACTIVE",
    "MusicQueuesText.DELETE_INACTIVE",
    "MusicQueuesText.NAME",
    "MusicQueuesText.SAVE",
    "MusicQueuesText.CANCEL",
    "OutlinedTextField(",
    "AlertDialog(",
    "enabled = !atLimit",
    "enabled = !onlyOne",
    "onConfirm(text.trim())",
]:
    check(token in sheet_src, f"MusicQueuesSheet.kt missing token: {token}")

player_src = read(PLAYER_SCREEN)
for token in [
    "var showQueues by remember { mutableStateOf(false) }",
    "var queueNotice by remember { mutableStateOf<String?>(null) }",
    "MusicQueueStore.load(",
    "LaunchedEffect(state.queue, state.queueIndex)",
    "MusicQueues.syncActive(queuesState, state.queue, state.queueIndex)",
    "MusicQueueStore.save(context, synced)",
    "fun saveQueueProfiles(next: MusicQueuesState)",
    "MusicQueues.sanitize(next)",
    "fun showQueueNotice(message: String)",
    "fun syncedQueueProfiles(): MusicQueuesState",
    "fun loadQueueProfile(target: MusicQueueProfile, autoPlay: Boolean)",
    "container.media.setQueue(",
    "queue = target.songs",
    "startIndex = index",
    "playbackSource = source",
    "playbackQuality = quality",
    "container.media.play()",
    "container.media.stop()",
    "fun switchQueueProfile(id: String)",
    "MusicQueues.switchTo(current, id)",
    "MusicQueuesText.switched(target.name)",
    "fun createBlankQueueProfile()",
    "MusicQueues.addBlank(",
    "MusicQueueStore.newId()",
    "fun copyCurrentQueueProfile()",
    "MusicQueues.addCopy(",
    "fun playInNewQueueProfile()",
    "fun renameQueueProfile(id: String, name: String)",
    "MusicQueues.rename(current, id, name, System.currentTimeMillis())",
    "MusicQueuesText.RENAMED",
    "fun deleteQueueProfile(id: String)",
    "MusicQueues.delete(current, id)",
    "MusicQueuesText.DELETED",
    "MusicQueuesText.LAST",
    "MusicQueuesText.EMPTY_QUEUE",
    "MusicQueuesText.full(MusicQueues.MAX_QUEUES)",
    "MusicQueuesText.created(",
    "onOpenQueues = {",
    "showQueues = true",
    "if (showQueues) {",
    "MusicQueuesSheet(",
    "currentQueueCount = state.queue.size",
    "onSwitch = { id -> switchQueueProfile(id) }",
    "onCreateBlank = { createBlankQueueProfile() }",
    "onCreateCopy = { copyCurrentQueueProfile() }",
    "onPlayNew = { playInNewQueueProfile() }",
    "onRename = { id, name -> renameQueueProfile(id, name) }",
    "onDelete = { id -> deleteQueueProfile(id) }",
]:
    check(token in player_src, f"MediaPlayerScreen.kt missing token: {token}")
check("pendingQueueLoadId" not in player_src, "obsolete pendingQueueLoadId guard must be removed")
check("old QueueSheet(\n" not in player_src, "sanity")
# 播放队列面板底部必须有「播放列表」入口，而不是只有关闭按钮（R92 起移到 MusicQueuePanelSheet.kt）
queue_panel_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/MusicQueuePanelSheet.kt"
queue_sheet_src = read(queue_panel_path) if queue_panel_path.exists() else ""
if not queue_sheet_src and "private fun QueueSheet(" in player_src:
    queue_sheet_start = player_src.index("private fun QueueSheet(")
    queue_sheet_src = player_src[queue_sheet_start:queue_sheet_start + 12000]
check("onOpenQueues" in queue_sheet_src and "MusicQueuesText.TITLE" in queue_sheet_src,
      "QueueSheet must expose playlist entry")
check("onOpenQueues" in queue_sheet_src and "TextButton(onClick = onDismiss)" in queue_sheet_src,
      "QueueSheet footer must keep close button alongside playlist entry")
check("onOpenQueues: () -> Unit," in queue_sheet_src,
      "QueueSheet must accept onOpenQueues callback")

manifest = read(MANIFEST)
check("MusicQueues" not in manifest and "qf_music_queues" not in manifest,
      "R90 must not add manifest component or permission")
gradle = read(GRADLE)
check("MusicQueues" not in gradle and "music_queues" not in gradle,
      "R90 must not add build dependency/config")
check("versionCode = 26" in gradle and 'versionName = "2.6"' in gradle,
      "app version must stay 2.6/26")

# ---------- 5. 文档 / 公告 / 开源页 / 版本 / 工具数 ----------

check(count_tool_items(read(TOOLS)) == 125, "tool count must remain 125")

app_version = read(APP_VERSION)
r90_id = "v2_6_music_queues_r90_2026_12_25"
r89_id = "v2_6_music_sleep_r89_2026_12_25"
check(r90_id in app_version and r89_id in app_version, "R90/R89 announcement ids missing")
check(app_version.find(r90_id) < app_version.find(r89_id), "R90 announcement must be above R89")
check("2.6 增强：播放列表（多播放队列管理）" in app_version, "R90 announcement title missing")
check("ANNOUNCEMENT_BODY_2026_12_25_R90" in app_version and "CHANGELOG_v2.6_R90.md" in app_version,
      "R90 announcement body missing")
for needle in ["21 条", "未新增工具（工具中心仍 125 项）", "版本号仍为 2.6 / versionCode 26",
               "未运行 Gradle 编译与打包", "qf_music_queues_v1", "播放进度不随列表保存"]:
    check(needle in app_version, f"R90 announcement missing: {needle}")
r90_announcement = app_version[app_version.index("ANNOUNCEMENT_BODY_2026_12_25_R90"):
                               app_version.index("ANNOUNCEMENT_BODY_2026_12_25_R89")]
check("%1$" not in r90_announcement, "R90 announcement must not contain unescaped placeholder dollars")

open_source = read(OPEN_SOURCE)
r90_group = "R90 Voyage 1.1.5 播放列表（多播放队列）"
r89_group = "R89 Voyage 1.1.5 睡眠定时增强"
check(r90_group in open_source and r89_group in open_source, "OpenSource R90/R89 groups missing")
check(open_source.find(r90_group) < open_source.find(r89_group), "OpenSource R90 must be above R89")
for needle in ["music_queues_*", "21 条", "qf_music_queues_v1", "不联网", "不新增权限/Service/依赖"]:
    check(needle in open_source, f"OpenSource R90 description missing: {needle}")

readme = read(README)
check(re.search(r"当前版本（v2\.6 / versionCode 26，R(?:9\d|1\d{2,}) 持续增强）", readme) is not None,
      "README version header not updated to R90+")
check(readme.find("R90 增强（Voyage 1.1.5 播放列表 / 多播放队列）") <
      readme.find("R89 增强（Voyage 1.1.5 睡眠定时增强）"), "README R90 must be above R89")
check("CHANGELOG_v2.6_R90.md" in readme and
      "reports/ROUND320_R90_VOYAGE_MUSIC_QUEUES_20261225.md" in readme, "README R90 doc links missing")
for needle in ["未新增工具（工具中心仍 125 项）", "未新增依赖/权限/Service/资产", "qf_music_queues_v1",
               "21 条", "不持久化播放进度"]:
    check(needle in readme, f"README R90 missing: {needle}")

r89_test = read(R89_TEST)
check("R(?:8[9]|9\\d+|1\\d{2,})" in r89_test, "R89 test README regex should allow R90+")
check('task-20261225-r9\\d' in r89_test or 'task-\\d{8}-r\\d{2,}' in r89_test, "R89 test loop-state task check should allow R90+")
check("R(8[8-9]|9\\d+" in read(R88_TEST) or "1\\d{2,}" in read(R88_TEST), "R88 test README regex should allow R90")

changelog = ROOT / "CHANGELOG_v2.6_R90.md"
report = ROOT / "reports/ROUND320_R90_VOYAGE_MUSIC_QUEUES_20261225.md"
ex = Path("/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r90-music-queues.md")
for path in [changelog, report, ex]:
    check(path.exists(), f"missing R90 doc/experience: {path}")
if changelog.exists():
    cl = read(changelog)
    for needle in ["R90", "播放列表", "MusicQueues.kt", "MusicQueueStore.kt", "MusicQueuesSheet.kt",
                   "未运行 Gradle", "未编译", "music_queues_", "未新增工具", "125", "21 条",
                   "qf_music_queues_v1", "不持久化播放进度"]:
        check(needle in cl, f"CHANGELOG R90 missing: {needle}")
if report.exists():
    rp = read(report)
    for needle in ["ROUND320", "R90", "MusicQueues.kt", "MusicQueueStore.kt", "MusicQueuesSheet.kt",
                   "test_round320_music_queues.py", "未运行 Gradle", "未使用平台浏览器", "限制", "21 条"]:
        check(needle in rp, f"R90 report missing: {needle}")
if ex.exists():
    ex_text = read(ex)
    for needle in ["R90", "MusicQueues.kt", "MusicQueueStore.kt", "MusicQueuesSheet.kt", "踩坑记录", "未编译"]:
        check(needle in ex_text, f"R90 experience missing: {needle}")

# ---------- 6. Kotlin 词法括号配平 ----------

for path in [QUEUES_MODEL, QUEUES_STORE, QUEUES_SHEET, PLAYER_SCREEN, APP_VERSION, OPEN_SOURCE]:
    check(brackets_balanced(read(path)), f"unbalanced brackets: {path.relative_to(ROOT)}")

# ---------- 7. 长程节点与 loop-state ----------

nodes = [
    "task-20261225-r90queues",
    "decision-20261225-e90a01",
    "pattern-20261225-g90c03",
    "milestone-20261225-h90d04",
]
graph_path = ROOT / ".long-horizon/brain/graph-index.json"
if graph_path.exists():
    graph = json.loads(read(graph_path))
    node_ids = set(graph.get("nodes", {}).keys())
    for node_id in nodes:
        check(node_id in node_ids, f"R90 node missing in graph-index: {node_id}")
else:
    check(False, "graph-index.json missing")

loop_path = ROOT / ".long-horizon/loop-state.json"
if loop_path.exists():
    loop = json.loads(read(loop_path)).get("loop", {})
    check(loop.get("status") == "complete", "loop-state should be complete after R90")
    task_id = str(loop.get("task_id", ""))
    check(task_id == "task-20261225-r90queues" or re.match(r"task-\d{8}-r\d{2,}", task_id) is not None,
          "loop-state task_id should be R90 or later")
    checks = loop.get("completion_checks", [])
    check(len(checks) >= 4 and all(bool(item.get("passed")) for item in checks),
          "R90 completion_checks must all pass")
else:
    check(False, "loop-state.json missing")

for node in [
    ".long-horizon/brain/tasks/task-20261225-r90queues.md",
    ".long-horizon/brain/decisions/decision-20261225-e90a01.md",
    ".long-horizon/brain/patterns/pattern-20261225-g90c03.md",
    ".long-horizon/brain/milestones/milestone-20261225-h90d04.md",
]:
    check((ROOT / node).exists(), f"missing R90 brain node: {node}")

if errors:
    print(f"R90 music queues: {len(errors)} check(s) failed", file=sys.stderr)
    for error in errors:
        print(f"  - {error}", file=sys.stderr)
    sys.exit(1)
print("R90 music queues: all static contracts and mirrored pure-function checks passed")