#!/usr/bin/env python3
"""Offline regression checks for Round 56 music UX and widget efficiency changes."""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java"
checks = []


def check(name: str, ok: bool) -> None:
    checks.append((name, bool(ok)))
    print(f"{'PASS' if ok else 'FAIL'}  {name}")


def read(rel: str) -> str:
    return (ROOT / rel).read_text(encoding="utf-8")


def find(rel: str) -> Path:
    return ROOT / rel

music_sources = list((APP / "com/toolbox/allinone/media").rglob("*.kt"))
all_kt_text = "\n".join(p.read_text(encoding="utf-8", errors="replace") for p in APP.rglob("*.kt"))
discover = read("app/src/main/java/com/toolbox/allinone/media/MusicDiscoverScreen.kt")
search = read("app/src/main/java/com/toolbox/allinone/media/MusicSearchScreen.kt")
account = read("app/src/main/java/com/toolbox/allinone/media/MusicAccountCenterSheet.kt")
api = read("app/src/main/java/com/toolbox/allinone/media/MusicApiClient.kt")
catalog = read("app/src/main/java/com/toolbox/allinone/media/MusicCatalogScreens.kt")
online_playlist = read("app/src/main/java/com/toolbox/allinone/media/OnlinePlaylistScreenHost.kt")
routes = read("app/src/main/java/com/toolbox/allinone/ui/QfRoutes.kt")
main = read("app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt")
step = read("app/src/main/java/com/toolbox/allinone/health/StepCounterService.kt")
widgets = read("app/src/main/java/com/toolbox/allinone/widget/ExtraWidgets.kt")

# User-requested removal of Music Messages.
check("music message route/screen removed", "MUSIC_MESSAGES" not in all_kt_text and "music_messages" not in all_kt_text and not find("app/src/main/java/com/toolbox/allinone/media/MusicMessageCenterScreen.kt").exists())
check("discover and mine no longer expose music-message entries", "MusicMessageEntryCard" not in discover and "我的消息" not in read("app/src/main/java/com/toolbox/allinone/media/MusicMineScreen.kt"))
check("download notification opens download manager rather than removed messages", "QfRoutes.MUSIC_DOWNLOADS" in discover and "QfRoutes.MUSIC_MESSAGES" not in discover)

# Search bar behavior and refresh.
bar_start = discover.find("private fun DiscoverSearchBar(")
bar_end = discover.find("@Composable\nprivate fun rememberGreeting", bar_start)
bar = discover[bar_start:bar_end] if bar_start >= 0 and bar_end > bar_start else ""
check("discover search surface is fully clickable", "Surface(" in bar and "onClick = { onOpenSearch() }" in bar)
check("discover search bar has only one leading search icon", bar.count("Icons.Default.Search") == 1 and "trailingIcon" not in bar)
check("discover/search/catalog/online-playlist lists support pull-to-refresh", all("PullToRefreshBox(" in src for src in (discover, search, catalog, online_playlist)))
check("refreshing a search reruns query or reloads hot words/history", "fun refreshSearchContent()" in search and "hotSearchAny(10)" in search)

# Desktop login page.
check("account login uses a desktop UA derived from the current WebView Chromium", "desktopUserAgentFrom" in account and "settings.userAgentString = desktopUserAgentFrom(settings.userAgentString.orEmpty())" in account)
check("desktop web login enables desktop viewport and QR zoom", "settings.useWideViewPort = true" in account and "settings.setSupportZoom(true)" in account and "settings.builtInZoomControls = true" in account)
check("desktop login still collects platform cookies and encrypts the saved session", "cookieManager.getCookie(" in account and "saveCookies(context, platform, cookies)" in account and "encrypt(obj.toString())" in read("app/src/main/java/com/toolbox/allinone/media/MusicAccountRepository.kt"))

# Rankings and playlist recommendation flows.
check("rankings and recommendation routes are declared and full-screen", "MUSIC_RANKINGS" in routes and "MUSIC_RECOMMENDATIONS" in routes and "QfRoutes.MUSIC_RANKINGS" in main and "QfRoutes.MUSIC_RECOMMENDATIONS" in main)
check("rankings page includes all official charts and selected-platform categories", "toplistListAny()" in catalog and "rankingForCurrentPlatform(categoryId, 50)" in catalog and "officialCharts" in catalog)
check("playlist recommendation page exposes category chips and retry state", "playlistRecommendationCategories" in catalog and "重新加载" in catalog)
check("online playlist refresh ignores stale load responses", "fun reloadPlaylist()" in online_playlist and "generation == loadGeneration" in online_playlist and "下拉可重新加载" in online_playlist)
check("category playlist API uses encoded cat/order/limit parameters", 'get(\n                    "/top/playlist"' in api and '"cat" to category' in api and '"order" to "hot"' in api)
check("playlist category lookup has direct-provider fallback when proxy/direct path is unavailable", "NcmDirectClient.playlistCategory(category, safeLimit)" in api and "suspend fun playlistCategory(category: String, limit: Int = 40)" in read("app/src/main/java/com/toolbox/allinone/media/NcmDirectClient.kt"))
check("discover section links to full rankings and playlist recommendation pages", "QfRoutes.MUSIC_RANKINGS" in discover and "QfRoutes.MUSIC_RECOMMENDATIONS" in discover)
check("custom proxy ranking list falls back to direct provider", 'get("/toplist")' in api and "NcmDirectClient.toplistListGet()" in api and "自定义代理模式先走兼容 API 的 /toplist" in api)

# Widget state correctness/performance.
check("step widget refresh is coalesced by delta/time/goal/reset", "steps - lastWidgetRefreshSteps >= 50" in step and "15_000L" in step and "reachedGoal" in step and "stepCountReset" in step)
check("weather availability is shared by widget data source and all real/preview renderers", "val available: Boolean = false" in read("app/src/main/java/com/toolbox/allinone/widget/WidgetDataSource.kt") and widgets.count("weather.available") >= 3 and read("app/src/main/java/com/toolbox/allinone/widget/NativeWidgetPreview.kt").count("weather.available") >= 4)
check("overview widget uses an unavailable placeholder when weather has no data", 'else "—"' in widgets and 'else "天气待同步"' in widgets)

widget_config = read("app/src/main/java/com/toolbox/allinone/widget/WidgetConfigActivity.kt")
render_engine = read("app/src/main/java/com/toolbox/allinone/widget/WidgetRenderEngine.kt")
check("per-instance widget route selection persists and applies to desktop widget", "点击行为" in widget_config and "initialRoute = WidgetConfigStore.route" in widget_config and "WidgetConfigStore.route(context, appWidgetId)" in render_engine and "setOnClickPendingIntent(R.id.widget_root" in render_engine)
check("widget route whitelist accepts ranking and recommendation destinations", '"music_rankings", "music_recommendations"' in read("app/src/main/java/com/toolbox/allinone/MainActivity.kt"))

passed = sum(ok for _, ok in checks)
print(f"\nRound 56 music/widget checks: {passed}/{len(checks)} passed")
sys.exit(0 if passed == len(checks) else 1)

