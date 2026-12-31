#!/usr/bin/env python3
"""R95 静态核对：Voyage 1.1.5 music_reminder_*（18 条）收听提醒。"""
from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
BYTECODE = Path("/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml")
MODEL = JAVA / "media/MusicReminder.kt"
STORE = JAVA / "media/MusicReminderStore.kt"
SHEET = JAVA / "media/MusicReminderSheet.kt"
PLAYLIST = JAVA / "media/PlaylistScreen.kt"
MINE = JAVA / "media/MusicMineScreen.kt"
BOOT = JAVA / "clock/BootReceiver.kt"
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


# ---------- 1. 18 条文案逐字 ----------

VOYAGE = voyage_strings()
STATIC_MAP = {
    "CANCEL": "music_reminder_cancel",
    "CANCELLED": "music_reminder_cancelled",
    "DAILY": "music_reminder_daily",
    "DATE": "music_reminder_date",
    "LEAD": "music_reminder_lead",
    "ON_TIME": "music_reminder_on_time",
    "ONCE": "music_reminder_once",
    "PAST": "music_reminder_past",
    "REPEAT": "music_reminder_repeat",
    "SAVE": "music_reminder_save",
    "SAVED": "music_reminder_saved",
    "TIME": "music_reminder_time",
    "TITLE": "music_reminder_title",
    "WEEKDAYS": "music_reminder_weekdays",
    "WEEKENDS": "music_reminder_weekends",
}
TEMPLATES = {
    "NEXT": "music_reminder_next",
    "PREVIEW": "music_reminder_preview",
    "REPEATING": "music_reminder_repeating",
}
reminder_keys = {k for k in VOYAGE if k.startswith("music_reminder_")}
check(len(reminder_keys) == 18, f"Voyage should have 18 music_reminder_* strings, got {len(reminder_keys)}")
check(set(STATIC_MAP.values()) | set(TEMPLATES.values()) == reminder_keys,
      "static map + templates must cover all 18 music_reminder_* keys")

model_src = read(MODEL)
store_src = read(STORE)
sheet_src = read(SHEET)
check("android." not in model_src, "MusicReminder.kt must stay pure Kotlin/JVM without Android imports")
for key_name, voyage_key in STATIC_MAP.items():
    expected = VOYAGE[voyage_key]
    check(f'const val {key_name} = "{expected}"' in model_src,
          f"MusicReminderText.{key_name} must equal {voyage_key} = {expected}")
for key_name, voyage_key in TEMPLATES.items():
    expected = VOYAGE[voyage_key].replace("$", "\\$")
    check(f'const val {key_name} = "{expected}"' in model_src,
          f"MusicReminderText.{key_name} template must equal {voyage_key}: {VOYAGE[voyage_key]}")
check("%1$" not in model_src, "Kotlin placeholder must escape $ as \\$")
for own in ["LEAD_EARLY = \"提前 %1\\$d 分钟\"", "NOTIFY_TEXT = \"现在收听「%1\\$s」\"",
            "LIST_EMPTY = \"暂无收听提醒\"", "SAVE_FAILED = \"保存提醒失败，请重试\""]:
    check(own in model_src, f"own string missing: {own}")

for path, src in [(MODEL, model_src), (STORE, store_src), (SHEET, sheet_src)]:
    for word in BRAND_WORDS:
        check(word not in src, f"{path.name} must not contain reference brand word: {word}")

# ---------- 2. 时间/重复规则静态契约 ----------

for token in [
    "enum class MusicReminderRepeat(val days: List<Int>)",
    "ONCE(emptyList())", "DAILY(listOf(1, 2, 3, 4, 5, 6, 7))",
    "WEEKDAYS(listOf(1, 2, 3, 4, 5))", "WEEKENDS(listOf(6, 7))",
    "data class MusicReminder(", "val leadMinutes: Int = 0", "val triggerAt: Long = 0L",
    "const val LEAD_MIN_MINUTES = 0", "const val LEAD_MAX_MINUTES = 60",
    "listOf(0, 5, 15, 30)",
    "fun idForPlaylist(playlistId: String)", "fun sanitize(reminder: MusicReminder)",
    "fun repeatLabel(repeat: MusicReminderRepeat)", "fun leadLabel(minutes: Int)",
    "fun nextTriggerMillis(", "zone: ZoneId = ZoneId.systemDefault()",
    "val trigger = event - leadMs", "if (trigger > nowMillis) return trigger",
    "for (offset in 0..8)", "date.dayOfWeek.value !in normalized.repeat.days",
    "fun isPast(", "fun previewText(", "fun nextText(", "fun repeatingText(",
    "fun notificationText(title: String)", "fun triggerAtText(",
    "MusicReminderText.PREVIEW", "MusicReminderText.NEXT", "MusicReminderText.REPEATING",
    "MusicReminderText.PAST",
]:
    check(token in model_src, f"MusicReminder.kt missing: {token}")
check("LocalDate.ofEpochDay(normalized.dateEpochDay)" in model_src,
      "ONCE reminder must use local date epoch day")
check("leadMs = normalized.leadMinutes * 60_000L" in model_src,
      "lead minutes must convert to milliseconds")

# ---------- 3. 持久化 / 调度 / 接收器 / 界面 / 接线 ----------

for token in [
    'private const val PREFS = "qf_music_reminders"',
    'private const val KEY_LIST = "reminders"',
    "object MusicReminderStore", "fun all(context: Context): List<MusicReminder>",
    "fun get(context: Context, id: String): MusicReminder?",
    "fun active(context: Context): List<MusicReminder>",
    "fun save(context: Context, reminder: MusicReminder): MusicReminder",
    "fun remove(context: Context, id: String)",
    "MusicReminderScheduler.cancel(context, saved.id)",
    "if (saved.enabled) MusicReminderScheduler.schedule(context, saved)",
    "internal fun handleFired(context: Context, reminder: MusicReminder)",
    "internal fun rescheduleAfterBoot(context: Context)",
    "object MusicReminderScheduler",
    'const val ACTION_REMINDER = "com.toolbox.allinone.action.MUSIC_REMINDER"',
    "AlarmManager::class.java",
    "manager.canScheduleExactAlarms()",
    "manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pending)",
    "manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pending)",
    "class MusicReminderReceiver : BroadcastReceiver()",
    "StatusNotifier.show(", "route = \"music_library\"",
    "StatusNotifier.Feature.MUSIC",
    "MusicReminderStore.handleFired(context, reminder)",
    "MusicReminderStore.get(context, id) ?: return",
]:
    check(token in store_src, f"MusicReminderStore.kt missing: {token}")
check("exported" not in store_src, "receiver export flag belongs to manifest, not code")

for token in [
    "fun MusicReminderSheet(", "playlistId: String", "playlistTitle: String",
    "MusicReminderStore.get(context, reminderId)", "MusicReminderStore.save(context, draft)",
    "MusicReminderStore.remove(context, reminderId)",
    "MusicReminderRules.nextTriggerMillis(", "MusicReminderRules.previewText(draft)",
    "MusicReminderText.PAST", "MusicReminderText.SAVE", "MusicReminderText.SAVED",
    "MusicReminderText.CANCELLED", "MusicReminderText.CANCEL", "MusicReminderText.DATE",
    "MusicReminderText.TIME", "MusicReminderText.REPEAT", "MusicReminderText.LEAD",
    "MusicReminderRules.repeatOptions()", "MusicReminderRules.LEAD_PRESETS",
    "MusicReminderRules.repeatLabel(option)", "MusicReminderRules.leadLabel(option)",
    "QfDatePickerDialog(", "TimePickerDialog(", "rememberTimePickerState(",
    "FilterChip(", "ModalBottomSheet(", "QfPopupDefaults.sheetShape",
    "fun MusicRemindersSheet(", "MusicReminderStore.active(context)",
    "MusicReminderRules.nextText(reminder)", "MusicReminderRules.repeatingText(reminder.repeat)",
    "onOpenPlaylist(reminder.playlistId)", "MusicReminderText.OPEN_PLAYLIST",
    "MusicReminderText.LIST_EMPTY", "MusicReminderText.SAVE_FAILED",
]:
    check(token in sheet_src, f"MusicReminderSheet.kt missing: {token}")

playlist_src = read(PLAYLIST)
for token in [
    "var showReminder by remember { mutableStateOf(false) }",
    "MusicReminderStore.get(context, MusicReminderRules.idForPlaylist(playlistId))",
    "OutlinedButton(onClick = { showReminder = true })",
    "Text(MusicReminderText.TITLE)",
    "MusicReminderRules.nextText(active)",
    "if (showReminder && pl != null)",
    "MusicReminderSheet(",
    "MusicReminderText.TITLE" if False else "onChanged = { reminderTick += 1 }",
]:
    check(token in playlist_src, f"PlaylistScreen missing: {token}")

mine_src = read(MINE)
for token in [
    "var showReminders by remember { mutableStateOf(false) }",
    "MusicReminderStore.active(context).size",
    "MusicVoyageEntry(",
    "MusicReminderText.TITLE",
    "Icons.Default.Notifications",
    "if (showReminders)", "MusicRemindersSheet(",
    'navController.navigate("playlist_detail/$id")',
]:
    check(token in mine_src, f"MusicMineScreen missing: {token}")

boot_src = read(BOOT)
check("import com.toolbox.allinone.media.MusicReminderStore" in boot_src,
      "BootReceiver must import MusicReminderStore")
check("MusicReminderStore.rescheduleAfterBoot(context)" in boot_src,
      "BootReceiver must reschedule music reminders")
check(boot_src.find("MusicReminderStore.rescheduleAfterBoot(context)") >= 0 and
      boot_src.count("rescheduleAfterBoot") == 1, "BootReceiver reschedule call should be once")

manifest_src = read(MANIFEST)
check('android:name=".media.MusicReminderReceiver"' in manifest_src,
      "manifest must register MusicReminderReceiver")
receiver_block = manifest_src[manifest_src.index(".media.MusicReminderReceiver") - 120:
                              manifest_src.index(".media.MusicReminderReceiver") + 140]
check('android:exported="false"' in receiver_block,
      "MusicReminderReceiver must be exported=false")
for perm in ["REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", "SYSTEM_ALERT_WINDOW", "BIND_NOTIFICATION_LISTENER_SERVICE"]:
    check(perm not in manifest_src, f"R95 must not add permission: {perm}")

# ---------- 4. 公告 / 开源 / README / 版本 ----------

app_version = read(APP_VERSION)
check("ANNOUNCEMENT_BODY_2026_12_25_R95" in app_version, "R95 body missing")
check("v2_6_music_reminder_r95_2026_12_25" in app_version, "R95 announcement id missing")
check(app_version.find('id = "v2_6_music_reminder_r95_2026_12_25"') <
      app_version.find('id = "v2_6_music_focus_r94_2026_12_25"'), "R95 must be above R94")
ann = app_version[app_version.index("ANNOUNCEMENT_BODY_2026_12_25_R95"):
                   app_version.index("ANNOUNCEMENT_BODY_2026_12_25_R94")]
for needle in ["收听提醒", "music_reminder_*", "18 条", "MusicReminder.kt", "MusicReminderStore.kt",
               "MusicReminderSheet.kt", "qf_music_reminders", "AlarmManager", "MusicReminderReceiver",
               "125 项", "2.6 / versionCode 26", "未运行 Gradle"]:
    check(needle in ann, f"R95 announcement missing: {needle}")
check("%1$" not in ann, "R95 announcement must not contain unescaped placeholder dollars")

open_source = read(OPEN_SOURCE)
r95_group = "R95 Voyage 1.1.5 收听提醒（歌单定时提醒 / 重复与提前通知）"
r94_group = "R94 Voyage 1.1.5 播放方式（与其他应用一起播放 / 打断与恢复）"
check(r95_group in open_source and r94_group in open_source, "OpenSource R95/R94 groups missing")
check(open_source.find(r95_group) < open_source.find(r94_group), "OpenSource R95 must be above R94")
r95_section = open_source[open_source.index(r95_group):open_source.index(r94_group)]
for needle in ["music_reminder_*", "18 条", "MusicReminder.kt", "MusicReminderStore.kt",
               "MusicReminderSheet.kt", "qf_music_reminders", "AlarmManager", "不联网",
               "不新增权限/Service/依赖"]:
    check(needle in r95_section, f"OpenSource R95 missing: {needle}")

readme = read(README)
check(re.search(r"当前版本（v2\.6 / versionCode 26，R(?:9\d|1\d{2,}) 持续增强）", readme) is not None,
      "README version header not updated to R95+")
check(readme.find("R95 增强（Voyage 1.1.5 收听提醒 / 歌单定时与重复提醒）") <
      readme.find("R94 增强（Voyage 1.1.5 播放方式 / 打断与恢复）"),
      "README R95 must be above R94")
for needle in ["CHANGELOG_v2.6_R95.md", "ROUND325_R95_VOYAGE_MUSIC_REMINDER_20261225.md",
               "MusicReminder.kt", "MusicReminderStore.kt", "MusicReminderSheet.kt",
               "qf_music_reminders", "不新增权限", "125 项", "未编译"]:
    check(needle in readme, f"README R95 missing: {needle}")

check(count_tool_items(read(TOOLS)) == 125, "tool count must remain 125")
gradle = read(GRADLE)
check("versionCode = 26" in gradle and 'versionName = "2.6"' in gradle,
      "app version must stay 2.6/26")
check("MusicReminder" not in gradle and "music_reminder" not in gradle,
      "R95 must not add gradle dependency/config")

# ---------- 5. 文档与经验 ----------

for name in ["CHANGELOG_v2.6_R95.md", "reports/ROUND325_R95_VOYAGE_MUSIC_REMINDER_20261225.md"]:
    check((ROOT / name).exists(), f"missing R95 doc: {name}")
experience = Path("/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r95-music-reminder.md")
check(experience.exists(), "missing R95 experience file")

changelog = read(ROOT / "CHANGELOG_v2.6_R95.md")
for needle in ["R95", "music_reminder_*", "MusicReminder.kt", "MusicReminderStore.kt",
               "MusicReminderSheet.kt", "PlaylistScreen.kt", "BootReceiver.kt",
               "MusicReminderReceiver", "qf_music_reminders", "未编译", "18 条", "125 项"]:
    check(needle in changelog, f"CHANGELOG R95 missing: {needle}")
report = read(ROOT / "reports/ROUND325_R95_VOYAGE_MUSIC_REMINDER_20261225.md")
for needle in ["ROUND325", "R95", "music_reminder_*", "18 条", "AlarmManager", "qf_music_reminders",
               "未运行 Gradle", "MusicReminderReceiver", "MusicReminderSheet.kt"]:
    check(needle in report, f"ROUND325 report missing: {needle}")

# ---------- 6. 括号配平 ----------

for path in [MODEL, STORE, SHEET, PLAYLIST, MINE, BOOT, APP_VERSION, OPEN_SOURCE]:
    check(brackets_balanced(read(path)), f"unbalanced brackets: {path.relative_to(ROOT)}")

print("R95 music reminder: all static contracts passed")
