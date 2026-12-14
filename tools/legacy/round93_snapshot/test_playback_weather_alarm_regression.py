#!/usr/bin/env python3
"""Focused regression guards for the playback/weather/alarm repair pass.

These are source-level contract checks. They do not replace Kotlin compilation or
real-device playback, network, and alarm tests.
"""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
checks = []

def check(name: str, condition: bool) -> None:
    checks.append((name, bool(condition)))
    print(f"{'PASS' if condition else 'FAIL'}  {name}")

cache = (ROOT / "app/src/main/java/com/toolbox/allinone/media/MusicLyricsCache.kt").read_text()
player = (ROOT / "app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt").read_text()
video = (ROOT / "app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt").read_text()
video_store = (ROOT / "app/src/main/java/com/toolbox/allinone/media/VideoCenterStore.kt").read_text()
weather_service = (ROOT / "app/src/main/java/com/toolbox/allinone/weather/WeatherService.kt").read_text()
weather_models = (ROOT / "app/src/main/java/com/toolbox/allinone/weather/WeatherModels.kt").read_text()
weather_cache = (ROOT / "app/src/main/java/com/toolbox/allinone/weather/WeatherCache.kt").read_text()
weather_screen_v3 = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/screens/WeatherScreenV3.kt").read_text()
weather_screen = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/screens/WeatherScreen.kt").read_text()
alarm = (ROOT / "app/src/main/java/com/toolbox/allinone/clock/AlarmScheduler.kt").read_text()
alarm_use_cases = (ROOT / "app/src/main/java/com/toolbox/allinone/domain/alarm/AlarmUseCases.kt").read_text()
clock_screen = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/screens/ClockScreen.kt").read_text()
main_screen = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt").read_text()

# Music cache: memory hits are non-blocking; disk operations are serialized on IO.
check("lyrics cache exposes asynchronous persisted lookup", "suspend fun getAsync(songId: Long)" in cache)
check("lyrics disk JSON is accessed from IO context", "withContext(Dispatchers.IO)" in cache and "Dispatchers.IO" in cache)
check("concurrent cache read/write merge uses a mutex", "private val diskMutex = Mutex()" in cache and "diskMutex.withLock" in cache)
check("lyrics cache size is bounded", "MAX_MEMORY = 64" in cache and "MAX_DISK = 200" in cache)
check("cleared lyric cache cannot be repopulated by stale disk reads", "persistedGeneration" in cache and "prepareDiskGeneration(context)" in cache and "remove(KEY).commit()" in cache and "entry.generation != generation.get()" in cache and "loadDisk(context, operationGeneration)" in cache)
check("all lyrics fetch paths use async cache reads", "MusicLyricsCache.get(" not in player and "MusicLyricsCache.getAsync(" in player)
check("lyric clock interpolates only in active lyric view", "delay(100L)" in player and "if (!state.isPlaying) return@LaunchedEffect" in player)
check("lyric active line follows interpolated clock", "LyricParser.activeIndex(lyrics, wordProgressMs)" in player)

# Video: persistence runs away from the main thread and both history/library snapshots refresh.
progress_start = video.find("LaunchedEffect(currentEntry?.url)")
progress_end = video.find("DisposableEffect(player)", progress_start)
progress_block = video[progress_start:progress_end] if progress_start >= 0 and progress_end > progress_start else ""
check("video progress persistence is dispatched to IO", "withContext(Dispatchers.IO)" in progress_block)
check("video local media library snapshot refreshes after progress writes", "VideoCenterStore.localLibrary(context)" in progress_block and "localLibrary = it" in progress_block)
check("local media library progress is persisted separately", "writeLocalLibrary(" in video_store and "positionMs = updated.positionMs" in video_store and "VideoCenterStore.updateProgress" in progress_block)

# Weather: unavailable service responses are not fabricated as default sunny observations.
check("current weather carries explicit validity", "val isValid: Boolean = false" in weather_models)
check("service rejects malformed current weather payloads", "缺少有效气温字段" in weather_service and "缺少天气状况字段" in weather_service)
check("current weather failure reports an error instead of returning a default sunny value", "主服务和备用服务均不可用" in weather_service and "catch (_: Exception) { CurrentWeather() }" not in weather_service)
check("valid current observation can stand alone without a timestamp", "if (!currentValue.isValid && hourlyValue.isEmpty()" in weather_service)
check("weather parsing rejects nonnumeric temperature and leaves unknown wind blank", "firstOrNull { value -> value.isFinite() && value in -100.0..80.0 }" in weather_service and "rawWindSpeed?.let { speedToScale(it) }.orEmpty()" in weather_service and "degToDir(((rawWindDirection.toInt() % 360) + 360) % 360)" in weather_service and 'else ""' in weather_service)
check("fallback weather observation is explicitly marked valid", "isValid = true" in weather_service)
check("alert API failure is distinct from a successful empty alert list", "WeatherAlertFetchResult(parsed, available = true)" in weather_service and "WeatherAlertFetchResult(emptyList(), available = false)" in weather_service and 'obj.put("alertsAvailable", data.alertsAvailable)' in weather_cache and 'alertsAvailable = obj.optBoolean("alertsAvailable", false)' in weather_cache and "天气预警数据暂不可用" in weather_screen_v3 and "当前暂无天气预警" in weather_screen_v3 and "暂无预警" in weather_screen)
check("partial hourly/air responses do not invent clear-sky or good-air values", 'condition = h.optString("text", "未知")' in weather_service and "aqi < 0 || level.isBlank() || category.isBlank()" in weather_service and 'level: String = "未知"' in weather_models)
check("cache persists weather validity for restart", 'put("observeTime", c.observeTime); put("isValid", c.isValid)' in weather_cache and "isValid = o.optBoolean" in weather_cache and 'o.optString("observeTime").isNotBlank() && o.optString("condition").isNotBlank()' in weather_cache)
check("main weather screen does not display placeholder temperature as real", 'if (current.isValid) "$tempValue°" else "--°"' in weather_screen_v3)
check("legacy weather screen restores/saves cache asynchronously", "WeatherCache.loadAsync(context)" in weather_screen and "WeatherCache.saveAsync(context, result)" in weather_screen)
check("cancelled weather requests do not trigger fallback work", weather_service.count("catch (cancelled: CancellationException)") >= 5)

# Alarm scheduler: caller can distinguish exact vs inexact scheduling and communicate fallback.
check("alarm scheduling exposes detailed result", "enum class AlarmScheduleResult" in alarm and "fun scheduleDetailed" in alarm)
check("Android 12+ no-exact-permission path is explicitly inexact", "AlarmScheduleResult.SCHEDULED_INEXACT" in alarm and "canScheduleExactAlarms()" in alarm)
check("existing boolean scheduling API remains compatible", "fun schedule(context: Context, alarm: AlarmItem): Boolean" in alarm)
check("clock UI informs user when system may delay alarms", "部分提醒可能延迟响铃" in clock_screen)
check("domain alarm save propagates actual scheduling failures", "scheduleResults.any { it == com.toolbox.allinone.clock.AlarmScheduleResult.FAILED }" in alarm_use_cases)

# Navigation shell: customized tabs must not reintroduce chrome over immersive pages.
check("reader/video/music modules are explicitly full-screen", all(token in main_screen for token in ("QfRoutes.READER_HUB", "QfRoutes.VIDEO_CENTER", "QfRoutes.MUSIC_LIBRARY", "MediaPlayerRoute.pattern", "Screen.Infrared.route")))
check("tool/file/life detail routes are kept free of bottom chrome", all(token in main_screen for token in ("route.startsWith(\"tool_\")", "route.startsWith(\"file_\")", "route.startsWith(\"life_\")")))
check("bottom capsule visibility uses full-screen route classifier", "!isFullScreenFeatureRoute(currentRoute)" in main_screen)

failures = [name for name, passed in checks if not passed]
print(f"\n{len(checks) - len(failures)}/{len(checks)} playback/weather/alarm regression assertions passed.")
if failures:
    print("Failed checks:", "; ".join(failures))
    sys.exit(1)
