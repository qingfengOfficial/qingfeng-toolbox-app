"""R84 静态契约与纯函数镜像测试（不运行 Gradle / 不启动模拟器）。

验证 Voyage 1.1.5 floating_window_* 五条文案在清风影厅视频小窗里的落点、
VideoCenterScreen 的接线、无新增系统悬浮窗权限，以及拖动边界纯函数的行为。
"""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
COMPONENT = ROOT / "app/src/main/java/com/toolbox/allinone/media/VideoFloatingWindow.kt"
SCREEN = ROOT / "app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
APP_VERSION = ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt"
APP_GRADLE = ROOT / "app/build.gradle.kts"

component = COMPONENT.read_text(encoding="utf-8")
screen = SCREEN.read_text(encoding="utf-8")
manifest = MANIFEST.read_text(encoding="utf-8")
app_version = APP_VERSION.read_text(encoding="utf-8")
app_gradle = APP_GRADLE.read_text(encoding="utf-8")


def kotlin_string(name: str, source: str) -> str:
    match = re.search(rf'const val {name}\s*=\s*"([^"]+)"', source)
    assert match, f"missing Kotlin constant {name}"
    return match.group(1)


# --- 1. Voyage 1.1.5 floating_window_* 五条原文 ---
expected_strings = {
    "VIDEO_FLOATING_WINDOW_ENLARGE": "放大小窗",
    "VIDEO_FLOATING_WINDOW_RESTORE": "恢复默认大小",
    "VIDEO_FLOATING_WINDOW_HIDE_CONTROLS": "隐藏控制",
    "VIDEO_FLOATING_WINDOW_SHOW_CONTROLS": "显示控制",
    "VIDEO_FLOATING_WINDOW_TITLE": "视频小窗",
}
for name, text in expected_strings.items():
    assert kotlin_string(name, component) == text, (name, kotlin_string(name, component))
    assert f'"{text}"' in component


# --- 2. 组件契约：同一 ExoPlayer + 可拖动 + 控制显隐 + 恢复/放大 ---
component_checks = {
    "reuses caller ExoPlayer instead of creating a new player": "player: ExoPlayer" in component
    and "ExoPlayer.Builder" not in component,
    "binds Media3 PlayerView without its built-in controller": "PlayerView(viewContext)" in component
    and "useController = false" in component,
    "keeps aspect fit and buffering indicator": "RESIZE_MODE_FIT" in component
    and "SHOW_BUFFERING_WHEN_PLAYING" in component,
    "observes play/pause state from the shared player": "override fun onIsPlayingChanged" in component
    and "player.addListener(listener)" in component
    and "player.removeListener(listener)" in component,
    "supports drag gesture": "detectDragGestures" in component and "change.consume()" in component,
    "uses bounded drag helper": "clampVideoFloatingWindowOffset(" in component
    and "videoFloatingWindowBounds(" in component,
    "default and enlarged widths are constants": "VIDEO_FLOATING_WINDOW_DEFAULT_WIDTH_DP = 184f" in component
    and "VIDEO_FLOATING_WINDOW_ENLARGED_WIDTH_DP = 288f" in component,
    "toggle play/pause uses shared player": "if (player.isPlaying) player.pause() else player.play()" in component,
    "enlarge toggles between enlarge/restore labels": "if (enlarged) VIDEO_FLOATING_WINDOW_RESTORE else VIDEO_FLOATING_WINDOW_ENLARGE" in component,
    "hide controls toggles controlsVisible": "controlsVisible = false" in component
    and "controlsVisible = !controlsVisible" in component
    and "controlsVisible = true" in component,
    "restore full and close callbacks are wired": "onRestoreFull" in component and "onClose" in component,
    "semantic labels include video mini player title": 'contentDescription = "$VIDEO_FLOATING_WINDOW_TITLE' in component,
}
for name, passed in component_checks.items():
    assert passed, name


# --- 3. VideoCenterScreen 接线契约 ---
screen_checks = {
    "floating-window state exists": "var videoFloatingWindow by rememberSaveable { mutableStateOf(false) }" in screen,
    "starting another video resets mini-window mode": "isFullscreen = false\n        videoFloatingWindow = false" in screen,
    "back from mini-window restores the full player page": "videoFloatingWindow -> videoFloatingWindow = false" in screen,
    "player page is hidden while mini-window is active": "if (currentEntry != null && !videoFloatingWindow)" in screen,
    "full page receives enter-mini callback": "onEnterFloatingWindow = {" in screen
    and "videoFloatingWindow = true" in screen,
    "closing mini-window saves progress and clears current entry": "onClose = {" in screen
    and "currentEntry = null" in screen
    and "videoFloatingWindow = false" in screen,
    "browse UI is wrapped in a full-size Box for overlay": "Box(Modifier.fillMaxSize()) {" in screen,
    "mini-window overlay mounts inside browse branch": "if (videoFloatingWindow && floatingEntry != null) {\n        VideoFloatingWindow(" in screen,
    "overlay is bottom-end with navigation bar padding": ".align(Alignment.BottomEnd)" in screen
    and ".navigationBarsPadding()" in screen
    and ".padding(end = 12.dp, bottom = 92.dp)" in screen,
    "fullscreen bottom row exposes mini-window button": "onEnterFloatingWindow(); revealFullscreenControls()" in screen,
    "normal transport row exposes mini-window button": "IconButton(onClick = onEnterFloatingWindow, modifier = Modifier.size(48.dp))" in screen,
    "both buttons use PictureInPictureAlt icon and shared title": screen.count("Icons.Default.PictureInPictureAlt") == 2
    and screen.count("contentDescription = VIDEO_FLOATING_WINDOW_TITLE") == 2,
}
for name, passed in screen_checks.items():
    assert passed, name


# --- 4. 权限 / 依赖 / 版本未变 ---
contract_checks = {
    "no system alert window permission added": "SYSTEM_ALERT_WINDOW" not in manifest,
    "no overlay service permission added": "FOREGROUND_SERVICE_MEDIA_PROJECTION" not in manifest,
    "existing system PiP declaration is untouched": 'android:supportsPictureInPicture="true"' in manifest,
    "version name remains 2.6": 'versionName = "2.6"' in app_gradle,
    "version code remains 26": "versionCode = 26" in app_gradle,
    "app constants remain 2.6 / 26": 'const val NAME = "2.6"' in app_version and "const val CODE = 26" in app_version,
    "announcement R84 present and newest": "v2_6_video_floating_window_r84_2026_12_24" in app_version
    and app_version.index("v2_6_video_floating_window_r84_2026_12_24")
    < app_version.index("v2_6_short_drama_reservations_r83_2026_12_24"),
}
for name, passed in contract_checks.items():
    assert passed, name


# --- 5. Python 镜像：Kotlin 纯函数行为 ---
def bounds(screen_w, screen_h, win_w, win_h):
    return max(0.0, screen_w - win_w - 24.0), max(0.0, screen_h - win_h - 140.0)


def clamp(cur_x, cur_y, dx, dy, max_left, max_up):
    left = max(0.0, max_left)
    up = max(0.0, max_up)
    return min(0.0, max(-left, cur_x + dx)), min(0.0, max(-up, cur_y + dy))


def window_height(width, controls=True):
    return 30.0 + width * 9.0 / 16.0 + (38.0 if controls else 0.0)


def approx(pair, expected, eps=1e-4):
    return abs(pair[0] - expected[0]) < eps and abs(pair[1] - expected[1]) < eps


default_h = window_height(184.0)
enlarged_h = window_height(288.0)
assert approx((default_h, enlarged_h), (171.5, 230.0))
assert approx(bounds(360.0, 800.0, 184.0, default_h), (152.0, 488.5))
assert approx(bounds(360.0, 800.0, 288.0, enlarged_h), (48.0, 430.0))
assert approx(bounds(320.0, 640.0, 184.0, default_h), (112.0, 328.5))
assert approx(bounds(360.0, 300.0, 288.0, enlarged_h), (48.0, 0.0))
assert approx(bounds(200.0, 500.0, 288.0, enlarged_h), (0.0, 130.0))
hidden_h = window_height(184.0, controls=False)
assert abs(hidden_h - 133.5) < 1e-4
assert approx(bounds(360.0, 800.0, 184.0, hidden_h), (152.0, 526.5))

assert approx(clamp(0.0, 0.0, -300.0, -999.0, 152.0, 488.5), (-152.0, -488.5))
assert approx(clamp(0.0, 0.0, 100.0, 100.0, 152.0, 488.5), (0.0, 0.0))
assert approx(clamp(-100.0, -400.0, -100.0, -100.0, 152.0, 488.5), (-152.0, -488.5))
assert approx(clamp(-100.0, -400.0, 200.0, 200.0, 152.0, 488.5), (0.0, -200.0))
assert approx(clamp(0.0, 0.0, -50.0, -50.0, 0.0, 0.0), (0.0, 0.0))
assert approx(clamp(-152.0, -488.5, -5.0, 0.0, 152.0, 488.5), (-152.0, -488.5))

print("R84 video floating window: all static contracts and mirrored pure-function checks passed")