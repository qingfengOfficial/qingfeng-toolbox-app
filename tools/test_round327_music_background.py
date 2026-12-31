#!/usr/bin/env python3
"""R97 静态核对：Voyage 1.1.5 music_background_*（20 条）后台播放。"""
from __future__ import annotations

import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
BYTECODE = Path("/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml")
MODEL = JAVA / "media/MusicBackground.kt"
CTRL = JAVA / "media/MusicBackgroundController.kt"
SHEET = JAVA / "media/MusicBackgroundSheet.kt"
SERVICE = JAVA / "media/MusicPlaybackService.kt"
MINE = JAVA / "media/MusicMineScreen.kt"
APP_VERSION = JAVA / "core/AppVersion.kt"
OPEN_SOURCE = JAVA / "ui/screens/OpenSourceScreen.kt"
README = ROOT / "README.md"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
GRADLE = ROOT / "app/build.gradle.kts"
TOOLS = JAVA / "ui/screens/ToolsScreen.kt"
BRAND_WORDS = ["Voyage", "彩云", "Open-Meteo", "国家预警", "MeloX", "Moodist"]


def read(p: Path) -> str:
    return p.read_text(encoding="utf-8")


def strip_kotlin_strings_and_comments(src: str) -> str:
    out: list[str] = []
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
    return src[src.index("val toolItems = listOf("):src.index("data class ToolBundle")].count("ToolItem(")


def voyage_strings() -> dict[str, str]:
    text = read(BYTECODE)
    result = {}
    for m in re.finditer(r'<string name="([^"]+)">(.*?)</string>', text):
        result[m.group(1)] = m.group(2).replace("\\'", "'").replace("\\\"", '"').replace("&amp;", "&")
    return result


def check(cond: bool, msg: str) -> None:
    if not cond:
        raise AssertionError(msg)


VOYAGE = voyage_strings()
STATIC_MAP = {
    "AUTOSTART": "music_background_autostart",
    "AUTOSTART_DESC": "music_background_autostart_desc",
    "BATTERY_OPT": "music_background_battery_opt",
    "BATTERY_OPT_OFF": "music_background_battery_opt_off",
    "BATTERY_OPT_ON": "music_background_battery_opt_on",
    "BLOCKED_TEXT": "music_background_blocked_text",
    "DETAILS": "music_background_details",
    "DETAILS_DESC": "music_background_details_desc",
    "NOTIFICATIONS": "music_background_notifications",
    "NOTIFICATIONS_OFF": "music_background_notifications_off",
    "NOTIFICATIONS_ON": "music_background_notifications_on",
    "OK": "music_background_ok",
    "OK_TEXT": "music_background_ok_text",
    "POWER": "music_background_power",
    "POWER_DESC": "music_background_power_desc",
    "RESTRICTED": "music_background_restricted",
    "RESTRICTED_DESC": "music_background_restricted_desc",
    "STEPS": "music_background_steps",
    "TITLE": "music_background_title",
}
TEMPLATE = ("CHANNEL_TEXT", "music_background_channel_text")
bg_keys = {k for k in VOYAGE if k.startswith("music_background_")}
check(len(bg_keys) == 20, f"Voyage should have 20 music_background_* strings, got {len(bg_keys)}")
check(set(STATIC_MAP.values()) | {TEMPLATE[1]} == bg_keys, "map + template must cover all 20 keys")

model_src = read(MODEL)
ctrl_src = read(CTRL)
sheet_src = read(SHEET)
service_src = read(SERVICE)
check("android." not in model_src, "MusicBackground.kt must stay pure Kotlin/JVM")
for key, vk in STATIC_MAP.items():
    expected = VOYAGE[vk]
    check(f'const val {key} = "{expected}"' in model_src,
          f"MusicBackgroundText.{key} must equal {vk}: {expected}")
expected_channel = VOYAGE[TEMPLATE[1]].replace("$", "\\$")
check(f'const val {TEMPLATE[0]} = "{expected_channel}"' in model_src,
      f"CHANNEL_TEXT template must equal {VOYAGE[TEMPLATE[1]]}")
for own in ['REFRESH = "刷新状态"', 'CLOSE = "关闭"', 'CHANNEL_NAME = "音乐播放"']:
    check(own in model_src, f"own string missing: {own}")
for path in [MODEL, CTRL, SHEET]:
    src = read(path)
    for word in BRAND_WORDS:
        check(word not in src, f"{path.name} contains reference brand word: {word}")

# 规则静态契约 + 镜像
for token in [
    "data class MusicBackgroundState(", "val notificationsEnabled: Boolean = true",
    "val channelEnabled: Boolean = true", "val ignoringBatteryOptimizations: Boolean = false",
    "val backgroundRestricted: Boolean = false", "object MusicBackgroundRules",
    "fun isHealthy(state: MusicBackgroundState)", "state.notificationsEnabled &&",
    "state.channelEnabled &&", "state.ignoringBatteryOptimizations &&", "!state.backgroundRestricted",
    "fun statusLabel(state: MusicBackgroundState)",
    "fun statusText(state: MusicBackgroundState)",
    "fun notificationLabel(enabled: Boolean)",
    "fun batteryOptLabel(enabled: Boolean)",
    "fun channelText(channelName: String = MusicBackgroundText.CHANNEL_NAME)",
    "fun pendingSteps(state: MusicBackgroundState): List<String> = buildList",
    "fun overviewText(state: MusicBackgroundState): String",
    "MusicBackgroundText.OK", "MusicBackgroundText.RESTRICTED", "MusicBackgroundText.RESTRICTED_DESC",
    "MusicBackgroundText.OK_TEXT", "MusicBackgroundText.NOTIFICATIONS_ON",
    "MusicBackgroundText.NOTIFICATIONS_OFF", "MusicBackgroundText.BATTERY_OPT_ON",
    "MusicBackgroundText.BATTERY_OPT_OFF", "MusicBackgroundText.CHANNEL_TEXT.replace(\"%1\\$s\", channelName)",
]:
    check(token in model_src, f"MusicBackground.kt missing: {token}")


def is_healthy(n, c, b, r):
    return n and c and b and not r


def pending(n, c, b, r):
    out = []
    if not n or not c:
        out.append("播放通知")
    if not b:
        out.append("忽略电池优化")
    if r:
        out.append("省电策略")
    return out


assert is_healthy(True, True, True, False) and not is_healthy(True, True, False, False)
assert not is_healthy(False, True, True, False) and not is_healthy(True, False, True, False)
assert not is_healthy(True, True, True, True)
assert pending(True, True, True, False) == []
assert pending(False, False, False, True) == ["播放通知", "忽略电池优化", "省电策略"]

# 控制器：真实系统 API、无新增权限、可回退
for token in [
    "object MusicBackgroundController", "fun readState(context: Context): MusicBackgroundState",
    "app.getSystemService(NotificationManager::class.java)", "notificationManager?.areNotificationsEnabled()",
    "notificationManager?.getNotificationChannel(MusicPlaybackService.CHANNEL_ID)",
    "channel.importance != NotificationManager.IMPORTANCE_NONE",
    "app.getSystemService(PowerManager::class.java)",
    "isIgnoringBatteryOptimizations(app.packageName)",
    "app.getSystemService(ActivityManager::class.java)", "isBackgroundRestricted",
    "Settings.ACTION_APPLICATION_DETAILS_SETTINGS", "Uri.parse(\"package:${context.packageName}\")",
    "Settings.ACTION_APP_NOTIFICATION_SETTINGS", "Settings.EXTRA_APP_PACKAGE",
    "Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS", "Settings.EXTRA_CHANNEL_ID",
    "Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS",
    "Intent.FLAG_ACTIVITY_NEW_TASK", "fun openAutostartSettings(context: Context): Boolean",
    "private fun launch(context: Context, intent: Intent): Boolean",
]:
    check(token in ctrl_src, f"MusicBackgroundController.kt missing: {token}")
check("ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" not in ctrl_src,
      "must not launch battery-optimization exemption dialog")
check("private const val CHANNEL_ID" not in service_src and
      'const val CHANNEL_ID = "media_playback"' in service_src,
      "MusicPlaybackService.CHANNEL_ID must be public const")
check('const val NOTIFICATION_ID = 1001' in service_src, "existing playback notification id must remain")

# 面板
for token in [
    "fun MusicBackgroundSheet(onDismiss: () -> Unit)", "MusicBackgroundController.readState(context)",
    "MusicBackgroundRules.isHealthy(state)", "MusicBackgroundRules.statusLabel(state)",
    "MusicBackgroundRules.statusText(state)", "MusicBackgroundText.TITLE",
    "MusicBackgroundRules.notificationLabel(state.notificationsEnabled)",
    "MusicBackgroundRules.batteryOptLabel(state.ignoringBatteryOptimizations)",
    "MusicBackgroundRules.channelText()", "MusicBackgroundText.BLOCKED_TEXT",
    "MusicBackgroundText.STEPS", "MusicBackgroundRules.pendingSteps(state)",
    "MusicBackgroundText.REFRESH", "MusicBackgroundText.CLOSE", "onClick = onDismiss",
    "MusicBackgroundController.openNotificationSettings(context)",
    "MusicBackgroundController.openChannelSettings(context)",
    "MusicBackgroundController.openBatteryOptimizationSettings(context)",
    "MusicBackgroundController.openAppDetails(context)",
    "MusicBackgroundController.openAutostartSettings(context)",
    "MusicBackgroundText.NOTIFICATIONS", "MusicBackgroundText.BATTERY_OPT",
    "MusicBackgroundText.POWER", "MusicBackgroundText.AUTOSTART", "MusicBackgroundText.DETAILS",
    "ModalBottomSheet(", "QfPopupDefaults.sheetShape",
]:
    check(token in sheet_src, f"MusicBackgroundSheet.kt missing: {token}")

mine_src = read(MINE)
for token in [
    "var showBackground by remember { mutableStateOf(false) }",
    "MusicBackgroundText.TITLE", "showBackground = true",
    "if (showBackground)", "MusicBackgroundSheet(onDismiss = { showBackground = false })",
]:
    check(token in mine_src, f"MusicMineScreen missing: {token}")

manifest_src = read(MANIFEST)
for perm in ["REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", "SYSTEM_ALERT_WINDOW",
             "BIND_NOTIFICATION_LISTENER_SERVICE", "FOREGROUND_SERVICE_SPECIAL_USE"]:
    check(perm not in manifest_src, f"R97 must not add permission: {perm}")

# 公告 / 开源 / README / 版本
app_version = read(APP_VERSION)
check("ANNOUNCEMENT_BODY_2026_12_25_R97" in app_version, "R97 body missing")
check("v2_6_music_background_r97_2026_12_25" in app_version, "R97 announcement id missing")
check(app_version.find('id = "v2_6_music_background_r97_2026_12_25"') <
      app_version.find('id = "v2_6_music_import_r96_2026_12_25"'), "R97 must be above R96")
ann = app_version[app_version.index("ANNOUNCEMENT_BODY_2026_12_25_R97"):
                   app_version.index("ANNOUNCEMENT_BODY_2026_12_25_R96")]
for needle in ["后台播放", "music_background_*", "20 条", "MusicBackground.kt",
               "MusicBackgroundController.kt", "MusicBackgroundSheet.kt", "MusicMineScreen",
               "125 项", "2.6 / versionCode 26", "未运行 Gradle", "自启动"]:
    check(needle in ann, f"R97 announcement missing: {needle}")

open_source = read(OPEN_SOURCE)
r97_group = "R97 Voyage 1.1.5 后台播放（播放通知 / 忽略电池优化 / 省电策略 / 自启动检查）"
r96_group = "R96 Voyage 1.1.5 导入歌单（分享链接识别 / 跨平台编号 / 打开与更新）"
check(r97_group in open_source and r96_group in open_source, "OpenSource R97/R96 groups missing")
check(open_source.find(r97_group) < open_source.find(r96_group), "OpenSource R97 must be above R96")
r97_section = open_source[open_source.index(r97_group):open_source.index(r96_group)]
for needle in ["music_background_*", "20 条", "MusicBackground.kt", "MusicBackgroundController.kt",
               "MusicBackgroundSheet.kt", "未新增依赖/权限/Service", "未接入参考在线接口"]:
    check(needle in r97_section, f"OpenSource R97 missing: {needle}")

readme = read(README)
check(re.search(r"当前版本（v2\.6 / versionCode 26，R(?:9\d|1\d{2,}) 持续增强）", readme) is not None,
      "README version header must be R97+")
check(readme.find("R97 增强（Voyage 1.1.5 后台播放 / 通知、电池优化与自启动状态检查）") <
      readme.find("R96 增强（Voyage 1.1.5 导入歌单 / 分享链接识别与跨平台导入）"),
      "README R97 must be above R96")
for needle in ["CHANGELOG_v2.6_R97.md", "ROUND327_R97_VOYAGE_MUSIC_BACKGROUND_20261225.md",
               "MusicBackground.kt", "MusicBackgroundController.kt", "MusicBackgroundSheet.kt",
               "125 项", "未编译", "自启动"]:
    check(needle in readme, f"README R97 missing: {needle}")

check(count_tool_items(read(TOOLS)) == 125, "tool count must remain 125")
gradle = read(GRADLE)
check("versionCode = 26" in gradle and 'versionName = "2.6"' in gradle, "version must stay 2.6/26")
check("MusicBackground" not in gradle, "R97 must not add gradle dependency/config")

for name in ["CHANGELOG_v2.6_R97.md", "reports/ROUND327_R97_VOYAGE_MUSIC_BACKGROUND_20261225.md"]:
    check((ROOT / name).exists(), f"missing R97 doc: {name}")
check(Path("/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r97-music-background.md").exists(),
      "missing R97 experience file")
changelog = read(ROOT / "CHANGELOG_v2.6_R97.md")
for needle in ["R97", "music_background_*", "MusicBackground.kt", "MusicBackgroundController.kt",
               "MusicBackgroundSheet.kt", "MusicMineScreen.kt", "MusicPlaybackService",
               "未运行 Gradle", "20 条", "125 项", "自启动"]:
    check(needle in changelog, f"CHANGELOG R97 missing: {needle}")
report = read(ROOT / "reports/ROUND327_R97_VOYAGE_MUSIC_BACKGROUND_20261225.md")
for needle in ["ROUND327", "R97", "music_background_*", "20 条", "未运行 Gradle",
               "MusicBackgroundSheet.kt", "MusicBackgroundController.kt", "isBackgroundRestricted"]:
    check(needle in report, f"ROUND327 report missing: {needle}")

for path in [MODEL, CTRL, SHEET, SERVICE, MINE, APP_VERSION, OPEN_SOURCE]:
    check(brackets_balanced(read(path)), f"unbalanced brackets: {path.relative_to(ROOT)}")

print("R97 music background: all static contracts passed")
