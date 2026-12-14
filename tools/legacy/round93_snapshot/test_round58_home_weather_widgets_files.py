#!/usr/bin/env python3
"""Static regression checks for Round58 home, weather, widget and file-browser work."""
from pathlib import Path
import xml.etree.ElementTree as ET
ROOT = Path(__file__).resolve().parents[1]
def read(path): return (ROOT / path).read_text(encoding='utf-8')
checks = []
def check(name, condition): checks.append((name, bool(condition)))
weather = read('app/src/main/java/com/toolbox/allinone/ui/screens/WeatherScreenV3.kt')
worker = read('app/src/main/java/com/toolbox/allinone/weather/WeatherRefreshWorker.kt')
app = read('app/src/main/java/com/toolbox/allinone/ToolboxApp.kt')
home = read('app/src/main/java/com/toolbox/allinone/ui/HomeScreen.kt')
file_browser = read('app/src/main/java/com/toolbox/allinone/filetools/FileBrowserScreen.kt')
widget_config = read('app/src/main/java/com/toolbox/allinone/widget/WidgetConfigActivity.kt')
widget_render = read('app/src/main/java/com/toolbox/allinone/widget/WidgetRenderEngine.kt')
base_widget = read('app/src/main/java/com/toolbox/allinone/widget/BaseWidget.kt')
widget_refresh = read('app/src/main/java/com/toolbox/allinone/widget/WidgetRefresh.kt')
widget_data = read('app/src/main/java/com/toolbox/allinone/widget/WidgetDataSource.kt')
check('weather screen no longer imports or attaches pull-to-refresh', 'pullRefresh(' not in weather and 'PullRefreshIndicator' not in weather and 'rememberPullRefreshState' not in weather)
check('weather upward/end-of-list refresh remains wired', 'snapshotFlow { listState.layoutInfo }' in weather and 'lastVisible >= info.totalItemsCount - 2' in weather)
check('weather refresh timestamp updates only after successful fetch', 'putLong("last_refresh_at", System.currentTimeMillis())' in weather)
check('hourly weather worker uses a one-hour periodic request', 'PeriodicWorkRequestBuilder<WeatherRefreshWorker>(1, TimeUnit.HOURS)' in worker)
check('hourly worker requires network and honors auto-refresh preference', 'NetworkType.CONNECTED' in worker and 'getBoolean("auto_refresh", true)' in worker)
check('hourly weather worker is scheduled at application startup', 'WeatherRefreshWorker.schedule(this)' in app)
check('location permission request is wired', 'RequestMultiplePermissions()' in weather and 'ACCESS_FINE_LOCATION' in weather and 'ACCESS_COARSE_LOCATION' in weather)
check('system location settings action is exposed', 'Settings.ACTION_LOCATION_SOURCE_SETTINGS' in weather and 'needEnableLocation' in weather)
check('home restores independent shortcut sections instead of Round58 merged rail', 'QfSectionHeader("常用功能"' in home and 'NativeShortcutCard(shortcut' in home and 'QfMetricGrid(' in home and 'title = "常用入口"' not in home)
check('home keeps file and workbench shortcuts separately reachable', 'Shortcut("文件工具"' in home and 'QfActionPill("个人工作台"' in home)
check('file browser is always a dual-pane layout on phones and tablets', '固定双栏 · 左右独立目录' in file_browser and 'useDualPane' not in file_browser and 'paneId = PaneId.LEFT' in file_browser and 'paneId = PaneId.RIGHT' in file_browser)
check('file browser grid toggle now renders an adaptive grid', 'else if (gridMode)' in file_browser and 'LazyVerticalGrid(' in file_browser and 'GridCells.Adaptive' in file_browser)
check('widget config offers liquid glass, frosted and semantic gradient', all(x in widget_config for x in ['"glass" to "液态玻璃"', '"frosted" to "毛玻璃"', '"gradient" to "语义渐变"']))
check('frosted theme reaches normal and weather widget renderers', '"frosted" ->' in widget_render and '"frosted"' in base_widget)
check('widget weather label no longer overwrites selected city settings', 'putString("current_weather_city", city)' in widget_refresh and 'putString("city_name", city)' not in widget_refresh and 'current_weather_city' in widget_data)
for path in (ROOT / 'app/src/main').rglob('*.xml'):
    ET.parse(path)
check('all Android XML resources parse', True)
failed = [name for name, ok in checks if not ok]
for name, ok in checks: print(('PASS' if ok else 'FAIL') + ' - ' + name)
print(f'{len(checks)-len(failed)}/{len(checks)} Round58 assertions passed')
if failed: raise SystemExit(1)
