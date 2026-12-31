#!/usr/bin/env python3
"""R94 静态核对：Voyage 1.1.5 music_focus_*（27 条）播放方式 / 打断与恢复（音频焦点）。"""
from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
BYTECODE = Path("/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml")
MODEL = JAVA / "media/MusicFocus.kt"
CONTROLLER = JAVA / "media/MusicFocusController.kt"
SHEET = JAVA / "media/MusicFocusSheet.kt"
REPO = JAVA / "data/media/MediaPlaybackRepository.kt"
DOMAIN = JAVA / "domain/MediaRepository.kt"
SERVICE = JAVA / "media/MusicPlaybackService.kt"
MINE = JAVA / "media/MusicMineScreen.kt"
APP_VERSION = JAVA / "core/AppVersion.kt"
OPEN_SOURCE = JAVA / "ui/screens/OpenSourceScreen.kt"
README = ROOT / "README.md"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
GRADLE = ROOT / "app/build.gradle.kts"
TOOLS = JAVA / "ui/screens/ToolsScreen.kt"
R93_TEST = ROOT / "tools/test_round323_music_cache.py"
EXPERIENCE = Path("/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r94-music-focus.md")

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


# ---------- 1. Voyage 27 条文案逐字 ----------

VOYAGE = voyage_strings()
STATIC_MAP = {
    "TITLE": "music_focus_title",
    "MODE": "music_focus_mode",
    "MIX": "music_focus_mix",
    "MIX_DESC": "music_focus_mix_desc",
    "DUCK_OTHERS": "music_focus_duck_others",
    "DUCK_OTHERS_DESC": "music_focus_duck_others_desc",
    "SUMMARY_MIX": "music_focus_summary_mix",
    "SUMMARY_DUCK": "music_focus_summary_duck",
    "SUMMARY_PAUSE": "music_focus_summary_pause",
    "SUMMARY_MIX_DUCK": "music_focus_summary_mix_duck",
    "INTERRUPTIONS": "music_focus_interruptions",
    "OTHERS": "music_focus_others",
    "ON_LOSS": "music_focus_on_loss",
    "ON_DUCK": "music_focus_on_duck",
    "ON_TRANSIENT": "music_focus_on_transient",
    "ACTION_PAUSE": "music_focus_action_pause",
    "ACTION_DUCK": "music_focus_action_duck",
    "ACTION_IGNORE": "music_focus_action_ignore",
    "DUCK_LEVEL": "music_focus_duck_level",
    "CALLS": "music_focus_calls",
    "CALLS_DESC": "music_focus_calls_desc",
    "RESUME": "music_focus_resume",
    "RESUME_DESC": "music_focus_resume_desc",
    "RESUME_OTHERS": "music_focus_resume_others",
    "NOISY": "music_focus_noisy",
    "NOISY_DESC": "music_focus_noisy_desc",
}
TEMPLATE_KEY = "music_focus_resume_others_desc"
TEMPLATE_NAME = "RESUME_OTHERS_DESC"

focus_keys = {k for k in VOYAGE if k.startswith("music_focus_")}
check(len(focus_keys) == 27, f"Voyage should have 27 music_focus_* strings, got {len(focus_keys)}")
check(set(STATIC_MAP.values()) | {TEMPLATE_KEY} == focus_keys,
      "static map + template must cover all 27 music_focus_* keys")

model_src = read(MODEL)
controller_src = read(CONTROLLER)
sheet_src = read(SHEET)
check("android." not in model_src, "MusicFocus.kt must stay pure Kotlin without Android imports")
for key_name, voyage_key in STATIC_MAP.items():
    expected = VOYAGE[voyage_key]
    check(f'const val {key_name} = "{expected}"' in model_src,
          f"MusicFocusText.{key_name} must equal {voyage_key} = {expected}")
expected_template = VOYAGE[TEMPLATE_KEY]
escaped_template = expected_template.replace("$", "\\$")
check(f'const val {TEMPLATE_NAME} = "{escaped_template}"' in model_src,
      f"MusicFocusText.{TEMPLATE_NAME} template must equal {TEMPLATE_KEY}: {expected_template}")
check("%1$" not in model_src, "Kotlin placeholder must escape $ as \\$")
check("CALLS_LOCKED = \"始终开启\"" in model_src and
      "RESUME_WINDOW = \"等待恢复时限\"" in model_src and
      "DONE = \"确定\"" in model_src, "own panel strings missing")

for path, src in [(MODEL, model_src), (CONTROLLER, controller_src), (SHEET, sheet_src)]:
    for word in BRAND_WORDS:
        check(word not in src, f"{path.name} must not contain reference brand word: {word}")

# ---------- 2. Python 镜像：MusicFocusRules ----------

DUCK_MIN, DUCK_MAX, DUCK_DEFAULT = 5, 80, 20
DUCK_PRESETS = [10, 20, 30, 50]
WINDOW_MIN, WINDOW_MAX, WINDOW_DEFAULT = 1, 30, 5
WINDOW_PRESETS = [1, 3, 5, 10]
POLL_MS = 1000

REACTIONS = ["PAUSE", "DUCK", "IGNORE"]
DEFAULTS = {
    "mix": False,
    "duck_others": False,
    "on_loss": "PAUSE",
    "on_duck": "DUCK",
    "on_transient": "PAUSE",
    "duck_percent": DUCK_DEFAULT,
    "resume_interruption": True,
    "resume_others": False,
    "window": WINDOW_DEFAULT,
    "pause_noisy": True,
}


def clamp(value: int, lo: int, hi: int) -> int:
    return max(lo, min(hi, value))


def sanitize(cfg: dict) -> dict:
    out = dict(cfg)
    out["duck_percent"] = clamp(cfg.get("duck_percent", DUCK_DEFAULT), DUCK_MIN, DUCK_MAX)
    out["window"] = clamp(cfg.get("window", WINDOW_DEFAULT), WINDOW_MIN, WINDOW_MAX)
    return out


def mode(cfg: dict) -> str:
    if cfg["mix"] and cfg["duck_others"]:
        return "MIX_DUCK"
    if cfg["mix"]:
        return "MIX"
    if cfg["duck_others"]:
        return "DUCK_OTHERS"
    return "PAUSE_OTHERS"


SUMMARY_KEYS = {
    "MIX": "SUMMARY_MIX",
    "MIX_DUCK": "SUMMARY_MIX_DUCK",
    "DUCK_OTHERS": "SUMMARY_DUCK",
    "PAUSE_OTHERS": "SUMMARY_PAUSE",
}


def summary(cfg: dict) -> str:
    return VOYAGE[STATIC_MAP[SUMMARY_KEYS[mode(cfg)]]]


def duck_scale(cfg: dict) -> float:
    return sanitize(cfg)["duck_percent"] / 100.0


def resume_others_text(minutes: int) -> str:
    return VOYAGE[TEMPLATE_KEY].replace("%1$d", str(clamp(minutes, WINDOW_MIN, WINDOW_MAX)))


def should_auto_resume(cfg: dict, paused_at: int, now: int) -> bool:
    if not cfg["resume_others"]:
        return False
    if paused_at <= 0:
        return False
    elapsed = now - paused_at
    window_ms = sanitize(cfg)["window"] * 60_000
    return 0 <= elapsed <= window_ms


check(sanitize({"duck_percent": 0, "window": 0}) == {"duck_percent": 5, "window": 1})
check(sanitize({"duck_percent": 999, "window": 999}) == {"duck_percent": 80, "window": 30})
check(sanitize({"duck_percent": 35, "window": 12}) == {"duck_percent": 35, "window": 12})
check(mode(DEFAULTS) == "PAUSE_OTHERS" and summary(DEFAULTS) == "其他应用播放时暂停")
check(mode({**DEFAULTS, "duck_others": True}) == "DUCK_OTHERS" and
      summary({**DEFAULTS, "duck_others": True}) == "其他应用播放时降低音量")
check(mode({**DEFAULTS, "mix": True}) == "MIX" and
      summary({**DEFAULTS, "mix": True}) == "与其他应用同时播放")
check(mode({**DEFAULTS, "mix": True, "duck_others": True}) == "MIX_DUCK" and
      summary({**DEFAULTS, "mix": True, "duck_others": True}) == "同时播放，并降低其他应用的音量")
check(abs(duck_scale(DEFAULTS) - 0.2) < 1e-6 and abs(duck_scale({"duck_percent": 99}) - 0.8) < 1e-6)
check(resume_others_text(5) == "因其他应用播放而暂停后，它在 5 分钟内停止时继续播放")
check(resume_others_text(0) == "因其他应用播放而暂停后，它在 1 分钟内停止时继续播放")
check(resume_others_text(99) == "因其他应用播放而暂停后，它在 30 分钟内停止时继续播放")

base = {**DEFAULTS, "resume_others": True, "window": 5}
check(should_auto_resume(base, 1000, 1000) is True, "same instant should be allowed")
check(should_auto_resume(base, 1000, 1000 + 5 * 60_000) is True, "exact window end should be allowed")
check(should_auto_resume(base, 1000, 1000 + 5 * 60_000 + 1) is False, "1ms past window must fail")
check(should_auto_resume(base, 0, 1000) is False, "pausedAt=0 must fail")
check(should_auto_resume(base, 1000, 999) is False, "negative elapsed must fail")
check(should_auto_resume({**base, "resume_others": False}, 1000, 1000) is False, "toggle off must fail")
check(should_auto_resume({**base, "window": 99}, 1000, 1000 + 30 * 60_000) is True,
      "window must be clamped to 30 minutes")
check(should_auto_resume({**base, "window": 99}, 1000, 1000 + 30 * 60_000 + 1) is False)

for token in [
    "const val DUCK_MIN_PERCENT = 5", "const val DUCK_MAX_PERCENT = 80",
    "const val DUCK_DEFAULT_PERCENT = 20", "listOf(10, 20, 30, 50)",
    "const val RESUME_WINDOW_MIN_MINUTES = 1", "const val RESUME_WINDOW_MAX_MINUTES = 30",
    "const val RESUME_WINDOW_DEFAULT_MINUTES = 5", "listOf(1, 3, 5, 10)",
    "const val RESUME_POLL_INTERVAL_MS = 1_000L",
    "val mixWithOthers: Boolean = false", "val duckOthers: Boolean = false",
    "val onLoss: MusicFocusReaction = MusicFocusReaction.PAUSE",
    "val onDuck: MusicFocusReaction = MusicFocusReaction.DUCK",
    "val onTransient: MusicFocusReaction = MusicFocusReaction.PAUSE",
    "val duckLevelPercent: Int = 20",
    "val resumeAfterInterruption: Boolean = true",
    "val resumeAfterOthers: Boolean = false",
    "val resumeOthersWindowMinutes: Int = 5",
    "val pauseOnNoisy: Boolean = true",
    "fun sanitize(config: MusicFocusConfig)", "fun mode(config: MusicFocusConfig)",
    "fun summary(config: MusicFocusConfig)", "fun duckScale(config: MusicFocusConfig)",
    "fun duckPercentLabel(percent: Int)", "fun resumeWindowLabel(minutes: Int)",
    "fun resumeOthersText(minutes: Int)", "fun reactionLabel(reaction: MusicFocusReaction)",
    "fun reactionOptions()", "fun shouldPauseOnNoisy(config: MusicFocusConfig)",
    "fun shouldResumeAfterInterruption(config: MusicFocusConfig)",
    "fun shouldAutoResumeOthers(", "enum class MusicFocusReaction", "enum class MusicFocusMode",
    "object MusicFocusRuntime", "@Volatile", "private set",
]:
    check(token in model_src, f"MusicFocus.kt missing: {token}")
check("RESUME_OTHERS_DESC.replace(\"%1\\$d\"" in model_src,
      "resumeOthersText must replace the escaped %1$d placeholder")
check("start >= 0" not in model_src and "elapsed in 0L..windowMs" in model_src,
      "shouldAutoResumeOthers should use inclusive 0..window range")
check("MUSIC_FOCUS_POLL" not in model_src, "no stray poll constant")

# ---------- 3. 控制器 / 面板 / 接线契约 ----------

for token in [
    "internal interface MusicFocusCallbacks",
    "fun onFocusPause()", "fun onFocusResume()", "fun onFocusDuck(scale: Float)",
    "internal class MusicFocusController(",
    "appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager",
    "AudioFocusRequest.Builder(gain)",
    ".setWillPauseWhenDucked(false)",
    ".setOnAudioFocusChangeListener(focusListener, handler)",
    "manager.requestAudioFocus(request)",
    "audioManager?.abandonAudioFocusRequest(request)",
    "AudioManager.AUDIOFOCUS_GAIN",
    "AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK",
    "AudioManager.AUDIOFOCUS_LOSS",
    "AudioManager.AUDIOFOCUS_LOSS_TRANSIENT",
    "AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK",
    "AudioManager.MODE_IN_CALL",
    "AudioManager.MODE_IN_COMMUNICATION",
    "AudioManager.MODE_RINGTONE",
    "AudioManager.MODE_NORMAL",
    "manager.isMusicActive",
    "handler.postDelayed(resumeOthersRunnable, MusicFocusRules.RESUME_POLL_INTERVAL_MS)",
    "fun onUserPlay(): Boolean", "fun onUserPause()", "fun onUserStop()",
    "fun onPlaybackEnded()", "fun refresh()", "fun setPlaying(playing: Boolean)",
    "pendingPlayAfterFocus = forPlaybackStart && !config.mixWithOthers",
    "return allowed && !pausedByLoss && !pausedByInterruption && !pausedByCall",
    "MusicFocusRules.shouldAutoResumeOthers(config, pausedAt, SystemClock.elapsedRealtime())",
    "MusicFocusRules.shouldResumeAfterInterruption(config)",
    "MusicFocusRules.shouldPauseOnNoisy",
]:
    check(token in (controller_src if "MusicFocusRules.shouldPauseOnNoisy" not in token else
                    controller_src + read(REPO)), f"MusicFocusController missing: {token}")
check("setWillPauseWhenDucked(true)" not in controller_src, "must not let system auto-pause on duck")
check("exoPlayer" not in controller_src, "controller must not touch the player directly")
check("AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK" in controller_src and
      "AudioManager.AUDIOFOCUS_GAIN\n" in controller_src.replace("            ", ""),
      "gain modes must map to GAIN / TRANSIENT_MAY_DUCK")

for token in [
    'private const val PREFS = "qf_music_focus"',
    'private const val KEY_MIX = "mix_with_others"',
    'private const val KEY_DUCK_OTHERS = "duck_others"',
    'private const val KEY_ON_LOSS = "on_loss"',
    'private const val KEY_ON_DUCK = "on_duck"',
    'private const val KEY_ON_TRANSIENT = "on_transient"',
    'private const val KEY_DUCK_PERCENT = "duck_level_percent"',
    'private const val KEY_RESUME_INTERRUPTION = "resume_after_interruption"',
    'private const val KEY_RESUME_OTHERS = "resume_after_others"',
    'private const val KEY_RESUME_WINDOW = "resume_others_window_minutes"',
    'private const val KEY_NOISY = "pause_on_noisy"',
    "object MusicFocusStore", "fun load(context: Context): MusicFocusConfig",
    "fun save(context: Context, config: MusicFocusConfig): MusicFocusConfig",
    "MusicFocusRules.sanitize(config)", "MusicFocusRuntime.update(normalized)",
    "MusicFocusReaction.values().firstOrNull { it.name == raw } ?: fallback",
    "fun saveAndApplyMusicFocusConfig(context: Context, config: MusicFocusConfig): MusicFocusConfig",
    "AppContainer.from(context).media.refreshMusicFocusPolicy()",
    "fun MusicFocusSheet(onDismiss: () -> Unit)",
    "ModalBottomSheet(", "QfPopupDefaults.sheetShape",
    "MusicFocusText.TITLE", "MusicFocusText.MODE", "MusicFocusText.MIX", "MusicFocusText.MIX_DESC",
    "MusicFocusText.DUCK_OTHERS", "MusicFocusText.DUCK_OTHERS_DESC",
    "MusicFocusRules.summary(config)", "MusicFocusRules.duckPercentLabel(config.duckLevelPercent)",
    "MusicFocusRules.DUCK_PRESETS", "MusicFocusText.INTERRUPTIONS", "MusicFocusText.OTHERS",
    "MusicFocusText.ON_LOSS", "MusicFocusText.ON_DUCK", "MusicFocusText.ON_TRANSIENT",
    "MusicFocusRules.reactionOptions()", "MusicFocusRules.reactionLabel(reaction)",
    "MusicFocusText.CALLS", "MusicFocusText.CALLS_DESC", "MusicFocusText.CALLS_LOCKED",
    "QfSwitch(\n                    checked = true,\n                    onCheckedChange = null,\n                    enabled = false,\n                )",
    "MusicFocusText.RESUME", "MusicFocusText.RESUME_DESC",
    "MusicFocusRules.resumeOthersText(config.resumeOthersWindowMinutes)",
    "MusicFocusText.RESUME_OTHERS", "MusicFocusText.RESUME_WINDOW",
    "MusicFocusRules.resumeWindowLabel(config.resumeOthersWindowMinutes)",
    "MusicFocusRules.RESUME_WINDOW_PRESETS", "MusicFocusText.NOISY", "MusicFocusText.NOISY_DESC",
    "MusicFocusText.DONE", "check" if False else "config.copy(mixWithOthers = it)",
    "config.copy(duckOthers = it)", "config.copy(onLoss = it)", "config.copy(onDuck = it)",
    "config.copy(onTransient = it)", "config.copy(duckLevelPercent = it)",
    "config.copy(resumeAfterInterruption = it)", "config.copy(resumeAfterOthers = it)",
    "config.copy(resumeOthersWindowMinutes = it)", "config.copy(pauseOnNoisy = it)",
]:
    check(token in sheet_src, f"MusicFocusSheet missing: {token}")

repo_src = read(REPO)
domain_src = read(DOMAIN)
service_src = read(SERVICE)
mine_src = read(MINE)
app_version = read(APP_VERSION)
open_source = read(OPEN_SOURCE)

for token in [
    "MusicFocusRuntime.update(MusicFocusStore.load(appContext))",
    "setAudioAttributes(attrs, false)",
    "private val focusCallbacks = object : MusicFocusCallbacks",
    "private val focusController = MusicFocusController(appContext, focusCallbacks)",
    "pauseForFocus()", "resumeForFocus()", "applyFocusDuck(scale)",
    "focusController.setPlaying(isPlaying)", "focusController.onPlaybackEnded()",
    "if (!focusController.onUserPlay())", "focusController.onUserPause()",
    "focusController.onUserStop()", "focusController.refresh()",
    "override fun refreshMusicFocusPolicy()",
    "override fun onAudioBecomingNoisy()",
    "MusicFocusRules.shouldPauseOnNoisy(config)", "MusicSleepTimer.status.value.active",
    "MusicFocusRules.duckScale(scale)" if False else "scale.coerceIn(0f, 1f)",
]:
    check(token in repo_src, f"MediaPlaybackRepository missing: {token}")
check("setAudioAttributes(attrs, true)" not in repo_src,
      "Media3 built-in focus handling must stay disabled")
check(repo_src.count("focusController.onUserPlay()") >= 2,
      "both user play and network resume must gate playback on onUserPlay()")
check("focusController.onUserPlay()" in repo_src[repo_src.index("private fun restoreOnlinePlayback") if
                                                      "private fun restoreOnlinePlayback" in repo_src else 0:],
      "online restore path should call onUserPlay()")
check("if (MusicSleepTimer.status.value.active)" in repo_src and
      "睡眠渐弱" in repo_src, "duck must skip during sleep fade")
for token in ["fun refreshMusicFocusPolicy() {}", "fun onAudioBecomingNoisy() { pause() }"]:
    check(token in domain_src, f"MediaRepository missing: {token}")
check("media().onAudioBecomingNoisy()" in service_src, "noisy receiver must delegate to repository")
check("ACTION_AUDIO_BECOMING_NOISY" in service_src, "noisy receiver action should remain")
for token in [
    "var showFocusSettings by remember { mutableStateOf(false) }",
    'MusicVoyageEntry("播放方式", "与其他应用一起播放、打断与恢复", Icons.Default.Headphones)',
    "if (showFocusSettings)", "MusicFocusSheet(onDismiss = { showFocusSettings = false })",
]:
    check(token in mine_src, f"MusicMineScreen missing: {token}")

# ---------- 4. 文档 / 公告 / 开源分组 / README / 版本约束 ----------

r94_id = "v2_6_music_focus_r94_2026_12_25"
r93_id = "v2_6_music_cache_r93_2026_12_25"
check(r94_id in app_version and r93_id in app_version, "R94/R93 announcement ids missing")
check(app_version.find(r94_id) < app_version.find(r93_id), "R94 announcement must be above R93")
check("ANNOUNCEMENT_BODY_2026_12_25_R94" in app_version, "R94 body constant missing")
ann = app_version[app_version.index("ANNOUNCEMENT_BODY_2026_12_25_R94"):
                   app_version.index("private const val ANNOUNCEMENT_BODY_2026_12_25_R93")]
for needle in ["播放方式", "music_focus_*", "27 条", "MusicFocus.kt", "MusicFocusController.kt",
               "MusicFocusSheet.kt", "qf_music_focus", "125 项", "2.6 / versionCode 26",
               "未运行 Gradle"]:
    check(needle in ann, f"R94 announcement missing: {needle}")
check("%1$" not in ann, "R94 announcement must not contain unescaped placeholder dollars")

r94_group = "R94 Voyage 1.1.5 播放方式（与其他应用一起播放 / 打断与恢复）"
r93_group = "R93 Voyage 1.1.5 音乐缓存设置（边听边缓存 / 动态上限 / 无上限与清理）"
check(r94_group in open_source and r93_group in open_source, "OpenSource R94/R93 groups missing")
check(open_source.find(r94_group) < open_source.find(r93_group), "OpenSource R94 must be above R93")
r94_section = open_source[open_source.index(r94_group):open_source.index(r93_group)]
for needle in ["music_focus_*", "27 条", "MusicFocus.kt", "MusicFocusController.kt",
               "MusicFocusSheet.kt", "MediaPlaybackRepository", "MusicPlaybackService",
               "MusicMineScreen", "不联网", "不新增权限/Service/依赖"]:
    check(needle in r94_section, f"OpenSource R94 description missing: {needle}")

readme = read(README)
check(re.search(r"当前版本（v2\.6 / versionCode 26，R(?:9\d|1\d{2,}) 持续增强）", readme) is not None,
      "README version header not updated to R94+")
check(readme.find("R94 增强（Voyage 1.1.5 播放方式 / 打断与恢复）") <
      readme.find("R93 增强（Voyage 1.1.5 音乐缓存设置 / 边听边缓存与动态上限）"),
      "README R94 must be above R93")
check("CHANGELOG_v2.6_R94.md" in readme and
      "reports/ROUND324_R94_VOYAGE_MUSIC_FOCUS_20261225.md" in readme,
      "README R94 doc links missing")
for needle in ["未新增工具（工具中心仍 125 项）", "未新增依赖/权限/Service/资产", "qf_music_focus",
               "27 条", "MusicFocus.kt", "MusicFocusController.kt", "MusicFocusSheet.kt",
               "不联网", "AudioFocusRequest", "未编译"]:
    check(needle in readme, f"README R94 missing: {needle}")

check(count_tool_items(read(TOOLS)) == 125, "tool count must remain 125")
manifest_src = read(MANIFEST)
check("MusicFocus" not in manifest_src and "music_focus" not in manifest_src,
      "R94 must not add manifest component or permission")
check("SYSTEM_ALERT_WINDOW" not in manifest_src, "R94 must not add overlay permission")
gradle = read(GRADLE)
check("MusicFocus" not in gradle and "music_focus" not in gradle,
      "R94 must not add build dependency/config")
check("versionCode = 26" in gradle and 'versionName = "2.6"' in gradle,
      "app version must stay 2.6/26")

r93_test_src = read(R93_TEST)
check("R(?:9\\d|1\\d{2,})" in r93_test_src and
      'stats.get("total_nodes", 0) >= 73' in r93_test_src,
      "R93 test must allow R94+ README header and graph growth")

changelog = ROOT / "CHANGELOG_v2.6_R94.md"
report = ROOT / "reports/ROUND324_R94_VOYAGE_MUSIC_FOCUS_20261225.md"
for path in [changelog, report, EXPERIENCE]:
    check(path.exists(), f"missing R94 doc/experience: {path}")
cl = read(changelog)
for needle in ["R94", "music_focus_*", "MusicFocus.kt", "MusicFocusController.kt", "MusicFocusSheet.kt",
               "MediaPlaybackRepository.kt", "MusicPlaybackService.kt", "MusicMineScreen.kt",
               "未编译", "27 条", "qf_music_focus", "AudioFocusRequest", "isMusicActive",
               "未新增工具（125 项）", "CHANGELOG_v2.6_R94.md"]:
    check(needle in cl, f"CHANGELOG R94 missing: {needle}")
rp = read(report)
for needle in ["ROUND324", "R94", "music_focus_*", "music_reminder_*", "AudioFocusRequest",
               "未运行 Gradle", "27 条", "isMusicActive", "MODE_IN_CALL", "MusicFocusController.kt"]:
    check(needle in rp, f"ROUND324 report missing: {needle}")
ex = read(EXPERIENCE)
for needle in ["R94", "MusicFocus.kt", "MusicFocusController.kt", "MusicFocusSheet.kt",
               "踩坑记录", "未编译"]:
    check(needle in ex, f"R94 experience missing: {needle}")

# ---------- 5. 括号配平 ----------

for path in [MODEL, CONTROLLER, SHEET, REPO, DOMAIN, SERVICE, MINE, APP_VERSION, OPEN_SOURCE]:
    check(brackets_balanced(read(path)), f"unbalanced brackets: {path.relative_to(ROOT)}")

# ---------- 6. 长程节点与 loop-state ----------

nodes = [
    ".long-horizon/brain/tasks/task-20261225-r94focus.md",
    ".long-horizon/brain/decisions/decision-20261225-e94a01.md",
    ".long-horizon/brain/patterns/pattern-20261225-g94c03.md",
    ".long-horizon/brain/milestones/milestone-20261225-h94d04.md",
]
for node in nodes:
    check((ROOT / node).exists(), f"missing R94 brain node: {node}")

graph_path = ROOT / ".long-horizon/brain/graph-index.json"
if graph_path.exists():
    graph = json.loads(read(graph_path))
    for nid in ["task-20261225-r94focus", "decision-20261225-e94a01",
                "pattern-20261225-g94c03", "milestone-20261225-h94d04"]:
        check(nid in graph.get("nodes", {}), f"R94 node missing in graph-index: {nid}")
    stats = graph.get("stats", {})
    check(stats.get("total_nodes", 0) >= 77 and stats.get("total_edges", 0) >= 128,
          f"graph stats should reach at least 77 nodes / 128 edges after R94: {stats}")
    edges = {(e.get("source"), e.get("target"), e.get("relation")) for e in graph.get("edges", [])}
    for edge in [
        ("task-20261225-r94focus", "decision-20261225-e94a01", "implements"),
        ("task-20261225-r94focus", "milestone-20261225-h94d04", "leads_to"),
        ("task-20261225-r94focus", "context-20261224-qfroot", "related"),
        ("decision-20261225-e94a01", "context-20261224-qfroot", "related"),
        ("pattern-20261225-g94c03", "decision-20261225-e94a01", "related"),
        ("milestone-20261225-h94d04", "task-20261225-r94focus", "related"),
        ("milestone-20261225-h94d04", "context-20261224-qfroot", "related"),
    ]:
        check(edge in edges, f"R94 graph edge missing: {edge}")
else:
    check(False, "graph-index.json missing")

loop_path = ROOT / ".long-horizon/loop-state.json"
if loop_path.exists():
    loop = json.loads(read(loop_path)).get("loop", {})
    check(loop.get("status") == "complete", "loop-state should be complete after R94")
    task_id = str(loop.get("task_id", ""))
    check(task_id == "task-20261225-r94focus" or re.match(r"task-\d{8}-r\d{2,}", task_id) is not None,
          "loop-state task_id should be R94 or later")
    checks = loop.get("completion_checks", [])
    check(len(checks) >= 4 and all(bool(item.get("passed")) for item in checks),
          "R94 completion_checks must all pass")
else:
    check(False, "loop-state.json missing")

print("R94 music focus: all static contracts and mirrored pure-function checks passed")