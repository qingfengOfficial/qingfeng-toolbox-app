#!/usr/bin/env python3
"""Offline static checks for Round47 personal workbench integration."""
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
def read(path: str) -> str:
    return (ROOT / path).read_text(encoding="utf-8")
checks: list[tuple[str, bool]] = []
def check(name: str, condition: bool) -> None:
    checks.append((name, bool(condition)))
nav = read("app/src/main/java/com/toolbox/allinone/ui/Navigation.kt")
main = read("app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt")
home = read("app/src/main/java/com/toolbox/allinone/ui/HomeScreen.kt")
workbench = read("app/src/main/java/com/toolbox/allinone/ui/screens/WorkbenchScreen.kt")
version = read("app/src/main/java/com/toolbox/allinone/core/AppVersion.kt")
check("workbench route is declared once", 'object Workbench : Screen("workbench"' in nav and main.count('composable(Screen.Workbench.route)') == 1)
check("workbench is registered as a full-screen feature", 'Screen.Workbench.route' in main.split('private fun isFullScreenFeatureRoute')[1].split('@OptIn')[0])
check("home retains a separate personal-workbench shortcut", 'QfActionPill("个人工作台"' in home and 'Screen.Workbench.route' in home)
check("recent tools use deterministic existing usage order", 'recentToolRoutes(context)' in workbench and 'distinctBy { it.route }' in workbench)
check("workbench combines recent operations and favorite tools", 'RecentOperationManager.readAll(context).take(5)' in workbench and 'getStringSet("favorite_tools"' in workbench and 'toolItems.filter { it.route in favoriteRoutes }' in workbench)
check("global search, favorites, records and backup shortcuts are wired", all(f'Screen.{route}.route' in workbench for route in ['GlobalSearch','Favorites','Records','BackupRestore']))
check("music and reader routes are normalized to their dedicated hubs", '"tool_music" -> QfRoutes.MUSIC_LIBRARY' in workbench and '"tool_reader" -> QfRoutes.READER_HUB' in workbench)
check("workbench refreshes on lifecycle resume", 'Lifecycle.Event.ON_RESUME' in workbench and 'lifecycleOwner.lifecycle.addObserver(observer)' in workbench)
check("Round47 announcement does not change app version", 'v2_2_workbench_recent_tools_2026_10_24' in version and 'const val NAME = "2.2"' in version and 'const val CODE = 4' in version)
failed = [name for name, passed in checks if not passed]
for name, passed in checks:
    print(("PASS" if passed else "FAIL") + "  " + name)
print(f"{len(checks)-len(failed)}/{len(checks)} Round47 static assertions passed")
if failed:
    raise SystemExit(1)
