#!/usr/bin/env python3
"""R89 静态契约：睡眠定时增强（渐弱 / 结束前提醒 / 延长与重新定时）。

不运行 Gradle、不使用平台浏览器；只做源码/文案/字面量、Python 镜像纯函数与文档/长程节点核对。
"""
from pathlib import Path
from datetime import datetime, timezone
import json
import re
import sys

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
MEDIA = JAVA / "media"
SLEEP_MODEL = MEDIA / "MusicSleep.kt"
SLEEP_TIMER = MEDIA / "MusicSleepTimer.kt"
SLEEP_SHEET = MEDIA / "MusicSleepSheet.kt"
PLAYER_SCREEN = MEDIA / "MediaPlayerScreen.kt"
APP_VERSION = JAVA / "core/AppVersion.kt"
OPEN_SOURCE = JAVA / "ui/screens/OpenSourceScreen.kt"
TOOLS = JAVA / "ui/screens/ToolsScreen.kt"
README = ROOT / "README.md"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
GRADLE = ROOT / "app/build.gradle.kts"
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


# ---------- Python 镜像：MusicSleep 纯函数 ----------

MIN_DURATION_MINUTES = 1
MAX_DURATION_MINUTES = 240
MAX_TOTAL_MINUTES = 1440
MAX_FADE_SECONDS = 120
MAX_WARN_MINUTES = 60
DURATION_OPTIONS = [10, 20, 30, 45, 60, 90]
FADE_OPTIONS = [0, 10, 20, 30, 60]
WARN_OPTIONS = [0, 1, 3, 5]
EXTEND_OPTIONS = [5, 10, 20, 30]


def clamp(value: int, low: int, high: int) -> int:
    return max(low, min(value, high))


def sanitize(duration: int, fade: int, warn: int) -> tuple[int, int, int]:
    safe_duration = clamp(duration, MIN_DURATION_MINUTES, MAX_DURATION_MINUTES)
    safe_fade = min(clamp(fade, 0, MAX_FADE_SECONDS), safe_duration * 60)
    safe_warn = min(clamp(warn, 0, MAX_WARN_MINUTES), safe_duration)
    return safe_duration, safe_fade, safe_warn


def end_at(start_ms: int, duration: int) -> int:
    return start_ms + clamp(duration, MIN_DURATION_MINUTES, MAX_DURATION_MINUTES) * 60_000


def remaining(end_ms: int, now_ms: int) -> int:
    return max(0, end_ms - now_ms)


def extended(end_ms: int, total: int, minutes: int) -> tuple[int, int]:
    old_total = clamp(total, MIN_DURATION_MINUTES, MAX_TOTAL_MINUTES)
    if minutes <= 0:
        return end_ms, old_total
    added = min(minutes, MAX_DURATION_MINUTES, MAX_TOTAL_MINUTES - old_total)
    return end_ms + added * 60_000, old_total + added


def effective_fade_ms(fade_seconds: int, duration: int) -> int:
    total_ms = clamp(duration, MIN_DURATION_MINUTES, MAX_DURATION_MINUTES) * 60_000
    fade_ms = clamp(fade_seconds, 0, MAX_FADE_SECONDS) * 1_000
    return min(fade_ms, total_ms)


def should_warn(rem_ms: int, warn_minutes: int, already_warned: bool) -> bool:
    return (not already_warned) and warn_minutes > 0 and rem_ms > 0 and rem_ms <= warn_minutes * 60_000


def fade_volume(rem_ms: int, fade_ms: int) -> float:
    if fade_ms <= 0:
        return 1.0
    return clamp(int(round(max(0, rem_ms) / fade_ms * 1000000)), 0, 1_000_000) / 1_000_000


def tick_delay(rem_ms: int, fade_ms: int) -> int:
    cap = 100 if fade_ms > 0 and rem_ms <= fade_ms else 1000
    return max(1, min(rem_ms, cap))


def clock_text(end_ms: int) -> str:
    return datetime.fromtimestamp(end_ms / 1000, tz=timezone.utc).strftime("%H:%M")


def ends_at(end_ms: int) -> str:
    return f"{clock_text(end_ms)} 停止播放"


# ---------- 1. Voyage 1.1.5 music_sleep_* 实读 ----------

zh = voyage_strings()
expected_keys = sorted(k for k in zh if k.startswith("music_sleep_"))
check(len(expected_keys) == 13, f"expected 13 music_sleep_* keys, got {len(expected_keys)}")
lines = read(VOYAGE_ZH).splitlines()
line_numbers = [index + 1 for index, line in enumerate(lines) if 'name="music_sleep_' in line]
check(line_numbers == list(range(7657, 7670)), f"music_sleep_* line numbers changed: {line_numbers}")

MODEL_CONSTS = {
    "music_sleep_cancel": "CANCEL",
    "music_sleep_duration": "DURATION",
    "music_sleep_ends_at": "ENDS_AT",
    "music_sleep_extend": "EXTEND",
    "music_sleep_fade": "FADE",
    "music_sleep_fade_desc": "FADE_DESC",
    "music_sleep_fade_length": "FADE_LENGTH",
    "music_sleep_restart": "RESTART",
    "music_sleep_start": "START",
    "music_sleep_title": "TITLE",
    "music_sleep_warn": "WARN",
    "music_sleep_warn_off": "WARN_OFF",
    "music_sleep_warn_off_short": "WARN_OFF_SHORT",
}
check(sorted(MODEL_CONSTS) == expected_keys, "mapping must cover every music_sleep_* key once")

model_src = read(SLEEP_MODEL)
model_runtime_literals = model_src.replace("\\$", "$")
for key in expected_keys:
    value = zh[key]
    const = MODEL_CONSTS[key]
    check(f'const val {const} = "{value}"' in model_runtime_literals,
          f"MusicSleepText missing literal for {key}: {value}")
check("Voyage" not in model_src and "Voyage" not in read(SLEEP_TIMER) and "Voyage" not in read(SLEEP_SHEET),
      "new R89 Kotlin files must not mention reference brand")
check("登录" not in model_src, "sleep timer must not introduce login flow")

# ---------- 2. MusicSleep.kt 静态契约 ----------

for token in [
    "data class MusicSleepConfig",
    "data class MusicSleepStatus",
    "object MusicSleepText",
    "object MusicSleep {",
    "MIN_DURATION_MINUTES = 1",
    "MAX_DURATION_MINUTES = 240",
    "MAX_TOTAL_MINUTES = 1_440",
    "MAX_FADE_SECONDS = 120",
    "MAX_WARN_MINUTES = 60",
    "val DURATION_OPTIONS = listOf(10, 20, 30, 45, 60, 90)",
    "val FADE_OPTIONS = listOf(0, 10, 20, 30, 60)",
    "val WARN_OPTIONS = listOf(0, 1, 3, 5)",
    "val EXTEND_OPTIONS = listOf(5, 10, 20, 30)",
    "fun sanitize(durationMinutes: Int, fadeSeconds: Int, warnMinutes: Int): MusicSleepConfig",
    "fun endAtMs(startAtMs: Long, durationMinutes: Int): Long",
    "fun remainingMs(endAtMs: Long, nowMs: Long): Long",
    "fun extended(endAtMs: Long, totalMinutes: Int, minutes: Int): Pair<Long, Int>",
    "fun effectiveFadeMs(fadeSeconds: Int, durationMinutes: Int): Long",
    "fun shouldWarn(remainingMs: Long, warnMinutes: Int, alreadyWarned: Boolean): Boolean",
    "fun fadeVolume(remainingMs: Long, fadeMs: Long): Float",
    "fun tickDelayMs(remainingMs: Long, fadeMs: Long): Long",
    "fun formatClock(endAtMs: Long, zone: ZoneId = ZoneId.systemDefault()): String",
    "fun endAtLabel(endAtMs: Long, zone: ZoneId = ZoneId.systemDefault()): String",
    "fun durationLabel(minutes: Int): String",
    "fun fadeLabel(seconds: Int): String",
    "fun warnLabel(minutes: Int): String",
    "fun warnLabelShort(minutes: Int): String",
    "MusicSleepText.endsAt(formatClock(endAtMs, zone))",
    "String.format(Locale.ROOT, ENDS_AT, clock)",
    "String.format(Locale.ROOT, EXTEND, minutes)",
    "String.format(Locale.ROOT, WARN_MESSAGE, minutes)",
]:
    check(token in model_src, f"MusicSleep.kt missing token: {token}")

for banned in ["import android", "java.net", "HttpURLConnection", "okhttp", "Retrofit", "http://", "https://"]:
    check(banned not in model_src, f"MusicSleep.kt must stay pure/offline: {banned}")

# Python 镜像：配置清洗边界
check(sanitize(0, 20, 1) == (1, 20, 1), "duration lower bound")
check(sanitize(-5, -1, -2) == (1, 0, 0), "negative values clamp to bounds")
check(sanitize(500, 999, 999) == (240, 120, 60), "upper bounds")
check(sanitize(1, 120, 5) == (1, 60, 1), "fade/warn cannot exceed short duration")
check(sanitize(30, 20, 1) == (30, 20, 1), "default config unchanged")
check((MIN_DURATION_MINUTES, MAX_DURATION_MINUTES, MAX_TOTAL_MINUTES) == (1, 240, 1440), "constant mirror")
check(DURATION_OPTIONS == [10, 20, 30, 45, 60, 90], "duration options mirror")
check(FADE_OPTIONS == [0, 10, 20, 30, 60], "fade options mirror")
check(WARN_OPTIONS == [0, 1, 3, 5], "warn options mirror")
check(EXTEND_OPTIONS == [5, 10, 20, 30], "extend options mirror")

# Python 镜像：时间 / 延长 / 渐弱 / 提醒
T0 = int(datetime(2026, 12, 25, 15, 40, tzinfo=timezone.utc).timestamp() * 1000)
check(clock_text(T0) == "15:40", f"clock mirror mismatch: {clock_text(T0)}")
check(ends_at(T0) == "15:40 停止播放", "ends_at mirror mismatch")
check(end_at(T0, 30) == T0 + 30 * 60_000, "endAtMs normal")
check(end_at(T0, 0) == T0 + 60_000, "endAtMs clamps duration")
check(remaining(T0 + 5_000, T0) == 5_000, "remaining positive")
check(remaining(T0, T0 + 5_000) == 0, "remaining never negative")

check(extended(T0, 30, 10) == (T0 + 10 * 60_000, 40), "extend 10 min")
check(extended(T0, 30, 0) == (T0, 30), "extend zero is no-op")
check(extended(T0, 30, -10) == (T0, 30), "extend negative is no-op")
check(extended(T0, 30, 999) == (T0 + 240 * 60_000, 270), "extend caps at 240 min per step")
check(extended(T0, 1430, 20) == (T0 + 10 * 60_000, 1440), "extend caps at 1440 total")
check(extended(T0, 1440, 10) == (T0, 1440), "extend no-op at 1440 total")
check(extended(T0, 0, 5) == (T0 + 5 * 60_000, 6), "extend normalizes invalid total to 1")

check(effective_fade_ms(0, 30) == 0, "fade 0 means off")
check(effective_fade_ms(20, 30) == 20_000, "fade 20s")
check(effective_fade_ms(120, 1) == 60_000, "fade capped to duration")
check(effective_fade_ms(999, 30) == 120_000, "fade capped to 120s")
check(effective_fade_ms(-5, 30) == 0, "negative fade clamped to 0")

check(should_warn(60_001, 1, False) is False, "warn just before threshold")
check(should_warn(60_000, 1, False) is True, "warn at threshold")
check(should_warn(60_000, 1, True) is False, "warn only once")
check(should_warn(60_000, 0, False) is False, "warn off when 0")
check(should_warn(0, 1, False) is False, "no warn at end")
check(should_warn(180_000, 3, False) is True, "warn 3 min threshold")
check(should_warn(180_001, 3, False) is False, "warn 3 min just above")

check(fade_volume(20_000, 20_000) == 1.0, "fade start volume 1")
check(fade_volume(10_000, 20_000) == 0.5, "fade midpoint volume 0.5")
check(fade_volume(0, 20_000) == 0.0, "fade end volume 0")
check(fade_volume(10_000, 0) == 1.0, "fade off keeps volume 1")
check(fade_volume(-5, 20_000) == 0.0, "negative remaining clamps to 0")
check(fade_volume(30_000, 20_000) == 1.0, "above fade window clamps to 1")

check(tick_delay(30_000, 20_000) == 1000, "countdown tick <= 1s")
check(tick_delay(20_000, 20_000) == 100, "fade window tick <= 100ms")
check(tick_delay(5_000, 20_000) == 100, "near end fade tick 100ms")
check(tick_delay(5_000, 0) == 1000, "no fade still 1s tick")
check(tick_delay(0, 20_000) == 1, "zero remaining tick >= 1ms")

# 状态机镜像：10 分钟定时、20 秒渐弱、提前 1 分钟提醒，并在渐弱中延长 5 分钟
duration, fade_s, warn_m = sanitize(10, 20, 1)
timer_end = end_at(T0, duration)
fade_ms = effective_fade_ms(fade_s, duration)
warned = False
rem_9m = remaining(timer_end, T0 + 9 * 60_000)
check(rem_9m == 60_000 and should_warn(rem_9m, warn_m, warned), "warn fires at 1 min left")
warned = True
check(should_warn(remaining(timer_end, T0 + 8 * 60_000), warn_m, warned) is False, "no duplicate warn")
rem_9m50 = remaining(timer_end, T0 + 9 * 60_000 + 50_000)
check(rem_9m50 == 10_000 and fade_volume(rem_9m50, fade_ms) == 0.5, "fade reaches 0.5 at 10s left")
extended_end, extended_total = extended(timer_end, duration, 5)
check(extended_total == 15 and extended_end == timer_end + 5 * 60_000, "extend 5 from active timer")
# 延长后已提醒标记重置，且从渐弱窗口回到等待期（恢复音量 1）
warned = False
after_extend_rem = remaining(extended_end, T0 + 10 * 60_000)
check(after_extend_rem == 300_000, "extended remaining is 5 min")
check(fade_volume(after_extend_rem, fade_ms) == 1.0, "volume recovers after extension")
check(should_warn(after_extend_rem, warn_m, warned) is False, "extended timer not yet within 1 min")
check(should_warn(remaining(extended_end, T0 + 14 * 60_000), warn_m, warned) is True, "warn fires again before new end")
# 到点状态
check(remaining(extended_end, extended_end) == 0, "timer ends at extended end")
check(should_warn(0, warn_m, warned) is False, "no warning at exact end")

# ---------- 3. MusicSleepTimer.kt 静态契约 ----------

timer_src = read(SLEEP_TIMER)
for token in [
    "object MusicSleepStore",
    'private const val PREFS = "qf_music_sleep_v1"',
    "fun load(context: Context): MusicSleepConfig",
    "fun save(context: Context, config: MusicSleepConfig): MusicSleepConfig",
    "object MusicSleepTimer",
    "val activeMinutes: StateFlow<Int>",
    "val status: StateFlow<MusicSleepStatus>",
    "val warningMinutes: StateFlow<Int?>",
    "fun start(media: MediaRepository, minutes: Int)",
    "fun start(context: Context?, media: MediaRepository, config: MusicSleepConfig)",
    "fun restart(context: Context?, media: MediaRepository, config: MusicSleepConfig)",
    "fun extend(media: MediaRepository?, minutes: Int): Boolean",
    "fun cancel(media: MediaRepository?)",
    "MusicSleep.endAtMs(now, safe.durationMinutes)",
    "MusicSleep.extended(oldEnd, current.totalMinutes, minutes)",
    "MusicSleep.effectiveFadeMs(config.fadeSeconds, config.durationMinutes)",
    "MusicSleep.remainingMs(endAtMs, now)",
    "MusicSleep.shouldWarn(remaining, config.warnMinutes, current.warned)",
    "MusicSleep.fadeVolume(remaining, fadeMs)",
    "MusicSleep.tickDelayMs(remaining, fadeMs)",
    "private const val WARNING_NOTIFICATION_ID = 1002",
    "Manifest.permission.POST_NOTIFICATIONS",
    "MusicPlaybackService.ensureChannel(ctx)",
    "MusicSleepText.WARN_CHANNEL_ID",
    "setOnlyAlertOnce(true)",
    "setAutoCancel(true)",
    "media.pause()",
    "media.player.volume = 1f",
    "val fadeStartAt = endAtMs - fadeMs",
    "if (now < fadeStartAt) 1f else MusicSleep.fadeVolume(remaining, fadeMs)",
    "runCatching { media?.player?.volume = 1f }",
]:
    check(token in timer_src, f"MusicSleepTimer.kt missing token: {token}")

for banned in ["AlarmManager", "WorkManager", "BroadcastReceiver", "startService", "startForegroundService", "setExactAndAllowWhileIdle"]:
    check(banned not in timer_src, f"MusicSleepTimer.kt must not add scheduling/component API: {banned}")
check("POST_NOTIFICATIONS" in timer_src and "checkSelfPermission" in timer_src, "notification permission must be checked, not requested")
check("requestPermission" not in timer_src, "SleepTimer must not request permission")
check("createNotificationChannel" not in timer_src and "NotificationChannel(" not in timer_src,
      "must reuse existing playback channel instead of creating new channel")
check("LocalContext" not in timer_src, "timer must not depend on Compose")
check("WARNING_NOTIFICATION_ID" in timer_src and "cancel(WARNING_NOTIFICATION_ID)" in timer_src,
      "warning notification cancellation missing")

manifest = read(MANIFEST)
check("MusicSleep" not in manifest, "manifest must not add sleep timer component")
check("POST_NOTIFICATIONS" in manifest, "existing POST_NOTIFICATIONS baseline missing")

# ---------- 4. MusicSleepSheet.kt 与播放页接线 ----------

sheet_src = read(SLEEP_SHEET)
for banned in ["SCHEDULE_EXACT_ALARM", "WAKE_LOCK", "AlarmManager"]:
    check(banned not in timer_src and banned not in sheet_src, f"R89 sleep code must not reference {banned}")
for token in [
    "fun MusicSleepSheet(",
    "status: MusicSleepStatus",
    "initialConfig: MusicSleepConfig",
    "onStart: (MusicSleepConfig) -> Unit",
    "onExtend: (Int) -> Unit",
    "onRestart: () -> Unit",
    "onCancel: () -> Unit",
    "if (status.active)",
    "MusicSleepText.TITLE",
    "MusicSleepText.DURATION",
    "MusicSleepText.START",
    "MusicSleepText.FADE",
    "MusicSleepText.FADE_DESC",
    "MusicSleepText.FADE_LENGTH",
    "MusicSleepText.WARN",
    "MusicSleepText.RESTART",
    "MusicSleepText.CANCEL",
    "MusicSleep.DURATION_OPTIONS",
    "MusicSleep.FADE_OPTIONS",
    "MusicSleep.WARN_OPTIONS",
    "MusicSleep.EXTEND_OPTIONS",
    "MusicSleep.endAtLabel(status.endAtMs)",
    "MusicSleep.durationLabel(status.totalMinutes)",
    "MusicSleep.fadeLabel",
    "MusicSleep.warnLabel",
    "MusicSleep.warnLabelShort",
    "MusicSleepText.extend(it)",
    "MusicSleepConfig(duration, fade, warn).sanitized()",
    "QfPopupDefaults.sheetShape",
]:
    check(token in sheet_src, f"MusicSleepSheet.kt missing token: {token}")
check("FlowRow" not in sheet_src, "sheet should avoid experimental FlowRow")

player_src = read(PLAYER_SCREEN)
for token in [
    "val sleepStatus by MusicSleepTimer.status.collectAsStateWithLifecycle()",
    "val sleepWarningMinutes by MusicSleepTimer.warningMinutes.collectAsStateWithLifecycle()",
    "var sleepConfig by remember { mutableStateOf(MusicSleepStore.load(context)) }",
    "LaunchedEffect(sleepWarningMinutes)",
    "MusicSleepText.warning(minutes)",
    "fun startSleep(config: MusicSleepConfig)",
    "MusicSleepStore.save(context, config)",
    "MusicSleepTimer.start(context, container.media, safe)",
    "MusicSleep.endAtLabel(MusicSleepTimer.status.value.endAtMs)",
    "MusicSleepTimer.extend(container.media, minutes)",
    "fun extendSleep(minutes: Int)",
    "MusicSleepTimer.cancel(container.media)",
    "MusicSleepSheet(",
    "onExtend = { minutes -> extendSleep(minutes) }",
    "onRestart = {",
    "onCancel = {",
    "onOpenSleepSettings = { showAdjust = false; showTimer = true }",
    "MusicSleepText.TITLE",
    "MusicSleep.DURATION_OPTIONS.take(5)",
    "MusicSleepText.MORE",
    "已取消睡眠定时",
]:
    check(token in player_src, f"MediaPlayerScreen.kt missing token: {token}")
check("fun TimerSheet(" not in player_src and "TimerSheet(" not in player_src, "old TimerSheet must be removed")
check("MusicSleepTimer.start(container.media, minutes)" not in player_src, "old start(media, minutes) call must be removed from player")
check("MusicSleepTimer.start(container.media" not in player_src, "player must use context/config start overload")
check("MusicSleep.endAtLabel(status.endAtMs)" in sheet_src, "active sheet must read status.endAtMs")
check("applySleep(0)" in player_src, "cancel path must go through applySleep(0)")

# ---------- 5. 文档 / 公告 / 开源页 / 版本 / 工具数 ----------

app_version = read(APP_VERSION)
r89_id = "v2_6_music_sleep_r89_2026_12_25"
r88_id = "v2_6_music_report_r88_2026_12_25"
check(r89_id in app_version and r88_id in app_version, "R89/R88 announcement ids missing")
check(app_version.find(r89_id) < app_version.find(r88_id), "R89 announcement must be above R88")
check("2.6 增强：睡眠定时（渐弱 / 结束前提醒 / 延长与重新定时）" in app_version, "R89 announcement title missing")
check("ANNOUNCEMENT_BODY_2026_12_25_R89" in app_version and "CHANGELOG_v2.6_R89.md" in app_version,
      "R89 announcement body missing")
for needle in ["13 条", "未新增工具（工具中心仍 125 项）", "版本号仍为 2.6 / versionCode 26", "未运行 Gradle 编译与打包", "POST_NOTIFICATIONS"]:
    check(needle in app_version, f"R89 announcement missing: {needle}")
check("睡眠定时将在 %1$d 分钟后结束播放" not in app_version, "announcement must escape placeholder dollar in Kotlin source")

open_source = read(OPEN_SOURCE)
r89_group = "R89 Voyage 1.1.5 睡眠定时增强"
r88_group = "R88 Voyage 1.1.5 听歌报告"
check(r89_group in open_source and r88_group in open_source, "OpenSource R89/R88 groups missing")
check(open_source.find(r89_group) < open_source.find(r88_group), "OpenSource R89 must be above R88")
for needle in ["music_sleep_*", "qf_music_sleep_v1", "不联网", "不新增权限/Service/依赖"]:
    check(needle in open_source, f"OpenSource R89 description missing: {needle}")
check("13 条" in open_source, "OpenSource R89 should mention 13 strings")
check("music_sleep_* 共 13 条" in open_source, "OpenSource R89 string table missing")

readme = read(README)
check(re.search(r"当前版本（v2\.6 / versionCode 26，R(?:8[9]|9\d+|1\d{2,}) 持续增强）", readme) is not None, "README version header not updated to R89+")
check(readme.find("R89 增强（Voyage 1.1.5 睡眠定时增强）") < readme.find("R88 增强（Voyage 1.1.5 听歌报告）"),
      "README R89 must be above R88")
check("CHANGELOG_v2.6_R89.md" in readme and "reports/ROUND319_R89_VOYAGE_MUSIC_SLEEP_20261225.md" in readme,
      "README R89 doc links missing")
for needle in ["未新增工具（工具中心仍 125 项）", "未新增依赖/权限/Service/资产", "qf_music_sleep_v1", "13 条"]:
    check(needle in readme, f"README R89 missing: {needle}")

tools_src = read(TOOLS)
check(count_tool_items(tools_src) == 125, "tool count must remain 125")
gradle = read(GRADLE)
check("versionCode = 26" in gradle and 'versionName = "2.6"' in gradle, "app version must stay 2.6/26")
check("MusicSleep" not in gradle and "music_sleep" not in gradle, "sleep timer must not add build dependency/config")
r88_test = read(R88_TEST)
check("R(8[8-9]|9\\d+" in r88_test or "R(8[8-9]|9\\d+|1\\d{2,})" in r88_test, "R88 test README regex should allow R89")

changelog = ROOT / "CHANGELOG_v2.6_R89.md"
report = ROOT / "reports/ROUND319_R89_VOYAGE_MUSIC_SLEEP_20261225.md"
ex = Path("/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r89-music-sleep.md")
for path in [changelog, report, ex]:
    check(path.exists(), f"missing R89 doc/experience: {path}")
if changelog.exists():
    cl = read(changelog)
    for needle in ["R89", "睡眠定时", "MusicSleep.kt", "MusicSleepSheet.kt", "MusicSleepTimer.kt", "未运行 Gradle", "未编译", "music_sleep_", "未新增工具", "125", "13 条", "POST_NOTIFICATIONS"]:
        check(needle in cl, f"CHANGELOG R89 missing: {needle}")
if report.exists():
    rp = read(report)
    for needle in ["ROUND319", "R89", "MusicSleep.kt", "MusicSleepTimer.kt", "MusicSleepSheet.kt", "test_round319_music_sleep.py", "未运行 Gradle", "未使用平台浏览器", "限制", "13 条"]:
        check(needle in rp, f"R89 report missing: {needle}")
if ex.exists():
    ex_text = read(ex)
    for needle in ["R89", "MusicSleep.kt", "MusicSleepTimer.kt", "MusicSleepSheet.kt", "踩坑记录", "未编译"]:
        check(needle in ex_text, f"R89 experience missing: {needle}")

# ---------- 6. Kotlin 词法括号配平 ----------

for path in [SLEEP_MODEL, SLEEP_TIMER, SLEEP_SHEET, PLAYER_SCREEN, APP_VERSION, OPEN_SOURCE]:
    check(brackets_balanced(read(path)), f"unbalanced brackets: {path.relative_to(ROOT)}")

# ---------- 7. 长程节点与 loop-state ----------

nodes = [
    "task-20261225-r89sleep",
    "decision-20261225-e89a01",
    "pattern-20261225-g89c03",
    "milestone-20261225-h89d04",
]
graph_path = ROOT / ".long-horizon/brain/graph-index.json"
if graph_path.exists():
    graph = json.loads(read(graph_path))
    node_ids = set(graph.get("nodes", {}).keys())
    for node_id in nodes:
        check(node_id in node_ids, f"R89 node missing in graph-index: {node_id}")
else:
    check(False, "graph-index.json missing")

loop_path = ROOT / ".long-horizon/loop-state.json"
if loop_path.exists():
    loop = json.loads(read(loop_path)).get("loop", {})
    check(loop.get("status") == "complete", "loop-state should be complete after R89")
    task_id = str(loop.get("task_id", ""))
    check(task_id == "task-20261225-r89sleep" or re.match(r"task-\d{8}-r\d{2,}", task_id) is not None, "loop-state task_id should be R89 or later")
    checks = loop.get("completion_checks", [])
    check(len(checks) >= 4 and all(bool(item.get("passed")) for item in checks), "R89 completion_checks must all pass")
else:
    check(False, "loop-state.json missing")

for node in [
    ".long-horizon/brain/tasks/task-20261225-r89sleep.md",
    ".long-horizon/brain/decisions/decision-20261225-e89a01.md",
    ".long-horizon/brain/patterns/pattern-20261225-g89c03.md",
    ".long-horizon/brain/milestones/milestone-20261225-h89d04.md",
]:
    check((ROOT / node).exists(), f"missing R89 brain node: {node}")

if errors:
    print(f"R89 music sleep: {len(errors)} check(s) failed", file=sys.stderr)
    for error in errors:
        print(f"  - {error}", file=sys.stderr)
    sys.exit(1)
print("R89 music sleep: all static contracts and mirrored pure-function checks passed")