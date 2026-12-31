#!/usr/bin/env python3
"""Round v38 静态回归：设置页数据修复、单位联动、触觉开关与安全导入导出。"""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"

def read(rel: str) -> str:
    return (APP / rel).read_text(encoding="utf-8")

checks = []
def check(name: str, cond: bool):
    checks.append((name, bool(cond)))

transfer = read("data/settings/SettingsTransfer.kt")
settings = read("ui/screens/SettingsScreen.kt")
units = read("weather/WeatherUnits.kt")
weather = read("ui/screens/WeatherScreenV3.kt")
memo = read("ui/screens/MemoScreen.kt")
contracts = read("domain/FeatureContracts.kt")
memo_repo = read("data/repository/MemoRepository.kt")
theme = read("ui/theme/Theme.kt")
theme_components = read("ui/theme/ThemeComponents.kt")
nav = read("ui/LiquidCapsuleNav.kt")
version = read("core/AppVersion.kt")
changelog = ROOT / "CHANGELOG_v2.6.md"

check("设置导入导出采用信封格式与版本号", 'FORMAT = "qingfeng-toolbox-settings"' in transfer and "VERSION = 1" in transfer and 'put("settings", settings)' in transfer)
check("白名单包含主题/导航/单位/红外/布局键", all(k in transfer for k in ['"theme_accent"', '"nav_style"', '"temp_unit"', '"wind_unit"', '"haptic"', '"ir_repeat_delay"', '"tool_layout_order"']))
check("排除敏感与个人数据键", all(k in transfer for k in ['"token"', '"api_key"', '"memo"', '"session"', '"peer_"']) and "isSensitiveKey" in transfer)
check("导入逐项校验范围与旧版扁平格式", "FLOAT_RANGES" in transfer and "INT_RANGES" in transfer and "isLegacy = !hasFormat" in transfer and "optJSONObject(\"settings\")" in transfer)
check("恢复默认仅清理白名单与壁纸 URI", "RESET_ONLY_BACKGROUND_URI" in transfer and "resetDefaults" in transfer and "ALLOWED_KEYS + RESET_ONLY_BACKGROUND_URI" in transfer)
check("天气单位已保存并通过 WeatherUnits 生效", "setFahrenheit(context" in settings and "WeatherUnits.setFahrenheit" in settings and "fun setWindUnit" in units and "WeatherUnits.setWindUnit" in settings)
check("WeatherUnits 提供风速单位、换算与旧版迁移", "setWindUnit" in units and "windSpeedLabel" in units and 'legacy == "fahrenheit"' in units and 'legacyWind == "ms"' in units)
check("风力卡片显示风速数值", "windSpeedLabel(current.windSpeed)" in weather)
check("清除天气缓存同时清空数据与地图缓存", 'getSharedPreferences("weather_cache", Context.MODE_PRIVATE).edit().clear()' in settings and 'getSharedPreferences("weather_map_cache", Context.MODE_PRIVATE).edit().clear()' in settings)
check("MemoGateway 与 MemoRepository 支持 clearAll", "suspend fun clearAll()" in contracts and "override suspend fun clearAll()" in memo_repo)
check("设置页用 Room Gateway 清空备忘录并写 seeded 标记", "AppContainer.from(context).memo.clearAll()" in settings and 'putBoolean("memo_seeded", true)' in settings)
check("MemoScreen 首次才填充示例备忘录", 'getBoolean("memo_seeded", false)' in memo and "if (alreadySeeded) emptyList() else defaultMemos" in memo)
check("触觉开关提供 CompositionLocal 并接入点击", "LocalHapticEnabled" in theme and "LocalHapticEnabled" in theme_components and "LocalHapticEnabled.current" in nav and "if (hapticEnabled)" in theme_components)
check("设置项改为单选弹窗并有已选计数", "SettingsChoiceDialog(" in settings and "已选 ${navItems.size}/5" in settings and "onCheckedChange = null" in settings)
check("API Key 清空与尾号提示已修复", 'apiKey = ""' in settings and "尾号 ${apiKey.takeLast(4)}" in settings)
check("导出/导入/恢复默认均有确认与安全说明", "pendingImport?.let" in settings and "showResetDialog" in settings and "SettingsTransfer.export(prefs, currentVersion)" in settings and "SettingsTransfer.parse(text)" in settings)
check("公告记录设置信息优化", "设置信息与数据修复" in version)
check("CHANGELOG 记录第十五节", changelog.exists() and "十五、设置信息优化与数据修复" in changelog.read_text(encoding="utf-8"))
root_groups = ['SettingsSection("常用与外观"', 'SettingsSection("通知与交互"', 'SettingsSection("工具与权限"', 'SettingsSection("数据与安全"', 'SettingsSection("系统与关于"']
root_positions = [settings.find(m) for m in root_groups]
check("设置页一级分组按使用频率排列为五组", all(p >= 0 for p in root_positions) and root_positions == sorted(root_positions))
subpage_markers = ['SettingsSection("主题与外观"', 'SettingsSection("天气"', 'SettingsSection("红外遥控"', 'SettingsSection("清理与重置"', 'SettingsSection("调试与诊断"', 'SettingsSection("关于清风工具箱"', 'SettingsSection("作者"']
check("低频与危险设置迁入可返回的二级子页", all(m in settings for m in subpage_markers) and all(p in settings for p in ["SettingsPage.APPEARANCE", "SettingsPage.WEATHER", "SettingsPage.INFRARED", "SettingsPage.CLEANUP", "SettingsPage.SYSTEM", "SettingsPage.ABOUT"]) and "BackHandler(enabled = currentPage != SettingsPage.ROOT)" in settings)
check("数据与安全入口和清理重置子页拆分", "应用数据备份与恢复" in settings and "清除天气缓存" in settings and "currentPage = SettingsPage.CLEANUP" in settings and settings.find('SettingsSection("清理与重置"') > settings.find('SettingsSection("数据与安全"'))
check("通知与触觉合并同组", all(k in settings for k in ["通知开关", "通知历史", "自动化中心", "通知聚合中心", "触觉反馈"]))
check("版本保持 2.6 / 26", 'NAME = "2.6"' in version and "CODE = 26" in version)
check("新增/改动代码无第三方品牌展示名", not any(b in settings + transfer for b in ["Voyage", "MeloX", "Moodist"]))

passed = sum(1 for _, ok in checks if ok)
for name, ok in checks:
    print(("PASS " if ok else "FAIL ") + name)
print(f"\n{passed}/{len(checks)} passed")
sys.exit(0 if passed == len(checks) else 1)
