#!/usr/bin/env python3
"""v83: 根 Tab / 功能页返回按访问历史逐级回退，不再一律回首页（静态契约）。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/toolbox/allinone"


def read(rel: str) -> str:
    return (SRC / rel).read_text(encoding="utf-8")


main = read("ui/MainScreen.kt")
nav = read("ui/Navigation.kt")

checks = []

# 1) 提供 Tab 历史返回的基础设施
checks.append((
    "Navigation 提供根 Tab 返回调度与页面包装",
    "val LocalQfRootTabBackDispatcher = staticCompositionLocalOf<(() -> Boolean)?> { null }" in nav
    and 'const val QF_ROOT_TAB_ENTRY_KEY = "qf_root_tab_entry"' in nav
    and "fun QfRootTabBackScope(navController: NavController, content: @Composable () -> Unit)" in nav
    and "fun rememberQfBackAction(navController: NavController): () -> Unit" in nav,
))
checks.append((
    "根 Tab 包装先注册 BackHandler 再渲染内容，内部临时态仍可优先",
    "BackHandler(enabled = true) {\n        if (dispatcher?.invoke() != true) {\n            navController.popBackStack()\n        }\n    }\n    content()" in nav,
))
checks.append((
    "功能页顶栏返回优先走 Tab 历史，否则退回普通 popBackStack",
    "if (dispatcher?.invoke() != true) {\n            navController.popBackStack()\n        }" in nav.split("fun rememberQfBackAction")[1],
))

# 2) MainScreen 维护访问历史并标记 Tab 切换入口
checks.append((
    "MainScreen 维护 tabHistory / 待标记 Tab 路由",
    "var tabHistory by remember { mutableStateOf<List<String>>(emptyList()) }" in main
    and "var pendingTabEntryRoute by remember { mutableStateOf<String?>(null) }" in main,
))
checks.append((
    "底部 Tab 切换先记录来源 Tab，再导航并标记新 Tab 入口",
    "fun selectRootTab(route: String)" in main
    and "if (from == route) return" in main
    and "route == QfTypedRoute.Home.route -> tabHistory = emptyList()" in main
    and "from in rootTabRoutes" in main
    and "if (tabHistory.lastOrNull() != from) tabHistory = tabHistory + from" in main
    and "navigateToRootTab(navController, route)\n        markRootTabEntry(route)" in main,
))
checks.append((
    "返回调度只在「Tab 切换进入 + 上一栈为首页 + 有历史」时动用历史，不无条件回首页",
    "selectedByTab && previousRoute == QfTypedRoute.Home.route && target != null" in main
    and "navigateBackToRootTab(target)" in main
    and "navigateRootTabTyped(QfTypedRoute.Home)" not in main.split("val rootTabBackDispatcher")[1].split("LaunchedEffect(currentRoute, pendingTabEntryRoute)")[0],
))
checks.append((
    "Tab 历史回退丢弃当前历史项并标记目标 Tab，便于连续回退",
    "fun navigateBackToRootTab(route: String)" in main
    and "tabHistory = if (route == QfTypedRoute.Home.route) emptyList() else tabHistory.dropLast(1)" in main
    and "navigateToRootTab(navController, route)\n        markRootTabEntry(route)" in main.split("fun navigateBackToRootTab")[1],
))
checks.append((
    "Tab 入口标记可从异步路由更新补齐",
    "LaunchedEffect(currentRoute, pendingTabEntryRoute)" in main
    and "entry.savedStateHandle[QF_ROOT_TAB_ENTRY_KEY] = true" in main
    and "pendingTabEntryRoute = null" in main,
))
checks.append((
    "从工具列表 push 进入的功能页不带 Tab 标记，返回仍回到来源页",
    "if (entry?.destination?.route == route) {\n            entry.savedStateHandle[QF_ROOT_TAB_ENTRY_KEY] = true" in main
    and "selectedByTab && previousRoute == QfTypedRoute.Home.route" in main,
))

# 3) 底部导航四个入口全部走 selectRootTab
checks.append((
    "左右滑动、GLASS、CAPSULE、NATIVE 底部导航均走 selectRootTab",
    "selectRootTab(target.route)" in main
    and main.count("onNavigate = { route -> selectRootTab(route) }") >= 2
    and "NativeNavigationBar(currentDestination, { route -> selectRootTab(route) }, bottomTabs)" in main
    and "onClick = { onNavigate(screen.route) }" in main,
))

# 4) 所有可自定义根 Tab（除首页）目的地用 QfRootTabBackScope 包装
root_routes = [
    "Weather", "Clock", "Calendar", "Tools", "Favorites", "Statistics", "Records",
    "Infrared", "Settings", "Automation", "Calculator", "Memo", "ToolDevice", "ToolHealth",
]
missing_wrap = [
    r for r in root_routes
    if f"composable(QfTypedRoute.{r}.route) {{ QfRootTabBackScope(navController)" not in main
]
checks.append(("14 个非首页根 Tab 目的地均包装 QfRootTabBackScope", not missing_wrap))
checks.append((
    "首页仍由 Activity 双击退出处理，不套 Tab 历史包装",
    "BackHandler(enabled = currentRoute == QfTypedRoute.Home.route)" in main
    and "composable(QfTypedRoute.Home.route) { QfRootTabBackScope" not in main,
))
checks.append((
    "CompositionLocal 同时提供底部胶囊可见态与 Tab 返回调度",
    "LocalQfBottomChromeVisible provides showBottomChrome" in main
    and "LocalQfRootTabBackDispatcher provides rootTabBackDispatcher" in main,
))

# 5) 可自定义根 Tab 的 7 个顶栏返回按钮接入 qfBack
topbar_screens = {
    "ui/screens/CalculatorScreen.kt": "onClick = qfBack",
    "ui/screens/DeviceScreen.kt": "onClick = qfBack",
    "ui/screens/HealthScreen.kt": "onClick = qfBack",
    "ui/screens/InfraredRemoteScreen.kt": "onClick = handleInfraredBack",
    "ui/screens/StatisticsScreen.kt": "onClick = qfBack",
    "automation/AutomationScreen.kt": "onBack = qfBack",
}
missing_top = []
for rel, needle in topbar_screens.items():
    src = read(rel)
    extra = rel.endswith("InfraredRemoteScreen.kt")
    if (
        "rememberQfBackAction(navController)" not in src
        or needle not in src
        or (extra and "val handleInfraredBack: () -> Unit = { if (selected != null) selected = null else qfBack() }" not in src)
    ):
        missing_top.append(rel)
memo = read("ui/screens/MemoScreen.kt")
if (
    "val qfBack = rememberQfBackAction(navController)" not in memo
    or "} else {\n            qfBack()\n        }" not in memo
    or "IconButton(onClick = handleMemoBack)" not in memo
):
    missing_top.append("ui/screens/MemoScreen.kt")
checks.append(("7 个可自定义根 Tab 顶栏返回接入 qfBack（备忘录仍搜索态优先）", not missing_top))

# 6) 普通详情/工具页仍逐级 pop
typed = read("ui/QfTypedRoutes.kt")
checks.append((
    "普通页面导航不带 popUpTo(首页)，详情页保持逐级返回",
    "launchSingleTop = true\n        builder()" in typed
    and "navigate(route.route) {\n        popUpTo" not in typed,
))

# 7) Tab 跳转仍保留各 Tab 状态（saveState/restoreState 不删）
checks.append((
    "根 Tab 切换保留 saveState/restoreState，同时移除 popUpTo 之外无额外清栈",
    "popUpTo(graph.findStartDestination().id) { saveState = true }" in typed
    and "restoreState = true" in typed,
))

failed = []
for name, ok in checks:
    print(("PASS  " if ok else "FAIL  ") + name)
    if not ok:
        failed.append(name)
if missing_wrap:
    print("缺少包装: " + ", ".join(missing_wrap))
if missing_top:
    print("缺少顶栏接入: " + ", ".join(missing_top))
print(f"\nRESULT: {len(checks) - len(failed)}/{len(checks)} v83 root-tab back-history checks passed.")
raise SystemExit(1 if failed else 0)
