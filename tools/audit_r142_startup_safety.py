#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""R142 启动安全与设计逻辑静态审计。

背景：R140 release 包在真机启动时因 QfTypedRoute.<clinit> 循环初始化闪退；R141 修复后
R142 继续做全量设计逻辑审计，并把可复现的检查固化成本脚本：

1. 类型路由表完整性：QfTypedRoute.all 与实际 data object 一一对应，无漏项、无重复路由值；
2. QfRoutes / Screen / MainScreen NavHost 三方路由闭合，参数化路由有 .PATTERN 注册；
3. 启动关键路径的 SharedPreferences 读取全部走 SafePrefs（避免旧数据类型冲突导致闪退）；
4. MainActivity 外部入口白名单包含全部类型路由（通知/自动化/小组件深链不再被误拦）；
5. ToolboxApp 每个初始化步骤独立 try/catch 且 LogGuard 最先安装；
6. Manifest / 版本号 / release 单包配置符合约定。

用法（在 src 目录下）：
    python3 tools/audit_r142_startup_safety.py
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MAIN = ROOT / "app/src/main/java/com/toolbox/allinone"
UI = MAIN / "ui"


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def parse_routes() -> tuple[dict[str, str], dict[str, str], dict[str, str]]:
    qf_routes: dict[str, str] = {}
    qf_text = read(UI / "QfRoutes.kt")
    for name, value in re.findall(r'const val (\w+)\s*=\s*"([^"]*)"', qf_text):
        qf_routes[name] = value
    # 解析常量别名（如 TRANSFER_CENTER = FILE_SHARE）
    for name, target in re.findall(r'const val (\w+)\s*=\s*([A-Z][A-Z0-9_]+)\s*$', qf_text, re.M):
        if target in qf_routes:
            qf_routes[name] = qf_routes[target]

    screen_routes: dict[str, str] = {}
    nav_text = read(UI / "Navigation.kt")
    for name, value in re.findall(r'object (\w+)\s*:\s*Screen\("([^"]+)"', nav_text):
        screen_routes[name] = value
    return qf_routes, screen_routes, {"nav": nav_text}


def resolve_expr(expr: str, qf_routes: dict[str, str], screen_routes: dict[str, str]) -> str | None:
    expr = expr.strip()
    m = re.fullmatch(r'"([^"]*)"', expr)
    if m:
        return m.group(1)
    m = re.fullmatch(r"Screen\.(\w+)\.route", expr)
    if m:
        return screen_routes.get(m.group(1))
    m = re.fullmatch(r"QfRoutes\.(\w+)", expr)
    if m:
        return qf_routes.get(m.group(1))
    return None


def main() -> int:
    errors: list[str] = []
    checks: list[str] = []

    def ok(msg: str) -> None:
        checks.append(msg)

    qf_routes, screen_routes, _ = parse_routes()
    typed_text = read(UI / "QfTypedRoutes.kt")
    typed_lines = typed_text.splitlines()

    # ---------- 1. QfTypedRoute 完整性 ----------
    if not re.search(r"val all:\s*List<QfTypedRoute>\s+by lazy", typed_text):
        errors.append("QfTypedRoute.all 必须保持 by lazy，禁止在 companion 静态初始化阶段急切构造 data object")
    if not re.search(r"val byRoute:\s*Map<String,\s*QfTypedRoute>\s+by lazy", typed_text):
        errors.append("QfTypedRoute.byRoute 必须保持 by lazy")

    objects: dict[str, str | None] = {}
    for line in typed_lines:
        m = re.search(r"data object (\w+)\s*:\s*QfTypedRoute\((.+)\)", line)
        if not m:
            continue
        name, expr = m.group(1), m.group(2).strip()
        # 忽略 sealed class 自身构造行（不存在）；只收 data object
        objects[name] = resolve_expr(expr, qf_routes, screen_routes)
        if objects[name] is None:
            errors.append(f"无法解析 QfTypedRoute.{name} 的路由表达式：{expr}")

    all_block_m = re.search(r"val all:\s*List<QfTypedRoute>\s+by lazy\s*\{\s*listOf\((.*?)\)\s*\}", typed_text, re.S)
    if not all_block_m:
        errors.append("无法定位 QfTypedRoute.all 的 listOf(...) 列表")
        all_names: list[str] = []
    else:
        body = all_block_m.group(1)
        body = re.sub(r"//.*", "", body)
        body = re.sub(r"/\*.*?\*/", "", body, flags=re.S)
        all_names = [x.strip() for x in body.split(",") if x.strip()]

    dup_all = sorted({n for n in all_names if all_names.count(n) > 1})
    if dup_all:
        errors.append(f"QfTypedRoute.all 存在重复项：{dup_all}")
    missing_in_all = sorted(set(objects) - set(all_names))
    extra_in_all = sorted(set(all_names) - set(objects))
    if missing_in_all:
        errors.append(f"QfTypedRoute.all 漏掉 data object：{missing_in_all}")
    if extra_in_all:
        errors.append(f"QfTypedRoute.all 含未定义对象：{extra_in_all}")
    if "WidgetCenter" not in objects or "WidgetCenter" not in all_names:
        errors.append("WidgetCenter 必须定义并纳入 all（负责 widget_center 路由解析）")
    for legacy in ("Health", "Device"):
        if legacy in objects:
            errors.append(f"重复路由对象 QfTypedRoute.{legacy} 必须移除（统一使用 ToolHealth/ToolDevice）")
        for kt in MAIN.rglob("*.kt"):
            if re.search(rf"QfTypedRoute\.{legacy}\b", kt.read_text(encoding="utf-8")):
                errors.append(f"{kt.relative_to(ROOT)} 仍引用已移除的 QfTypedRoute.{legacy}")
    for required in ("ToolHealth", "ToolDevice", "Home", "MusicLibrary"):
        if required not in objects:
            errors.append(f"缺失必需类型路由：{required}")

    route_to_names: dict[str, list[str]] = {}
    for name, route in objects.items():
        if route is None:
            continue
        route_to_names.setdefault(route, []).append(name)
    dup_routes = {r: ns for r, ns in route_to_names.items() if len(ns) > 1}
    if dup_routes:
        errors.append(f"QfTypedRoute 存在重复路由值：{dup_routes}")
    ok(f"类型路由对象 {len(objects)} 个，all {len(all_names)} 项，无漏项/重复路由")

    # ---------- 2. QfRoutes / Screen 覆盖 ----------
    qf_missing: list[str] = []
    for name, value in qf_routes.items():
        if not value or "{" in value or value.endswith("/"):
            continue
        if name in {"LIFE_TOOL", "TOOL_HUB"}:
            continue
        if value not in route_to_names:
            qf_missing.append(f"{name}={value}")
    if qf_missing:
        errors.append(f"QfRoutes 中有路由未被 QfTypedRoute 覆盖：{qf_missing}")

    screen_missing = [f"Screen.{n}={v}" for n, v in screen_routes.items() if v not in route_to_names]
    if screen_missing:
        errors.append(f"Screen 中有路由未映射到 QfTypedRoute：{screen_missing}")
    ok(f"QfRoutes 静态路由 {len(qf_routes)} 个、Screen {len(screen_routes)} 个均有类型路由映射")

    # ---------- 3. MainScreen NavHost 注册覆盖 ----------
    main_text = read(UI / "MainScreen.kt")
    if "startDestination = QfTypedRoute.Home.route" not in main_text:
        errors.append("NavHost startDestination 必须为 QfTypedRoute.Home.route")
    typed_registered = set(re.findall(r"composable\s*\(\s*(?:route\s*=\s*)?QfTypedRoute\.(\w+)\.(?:route|PATTERN)", main_text))
    pattern_classes = {"LifeTool", "ToolHub", "PlaylistDetail", "MusicAlbum", "MusicArtist", "OnlinePlaylist"}
    string_registered = {
        "MusicSearch": "music_search?kw={kw}",
        "OnlineCinemaPlay": '"${QfRoutes.ONLINE_CINEMA_PLAY}?token=',
        "ShortDramaPlay": '"${QfRoutes.SHORT_DRAMA_PLAY}?payload=',
    }
    for name, marker in string_registered.items():
        if marker not in main_text:
            errors.append(f"{name} 的字符串路由注册缺失（期望标记 {marker}）")
    expected = set(objects) | pattern_classes
    # ToolHubTime / ToolHubSensor 等静态入口共用 ToolHub.PATTERN（tool_hub/{hubId}）注册。
    pattern_prefixes = {
        "LifeTool": "life_tool/",
        "ToolHub": "tool_hub/",
        "PlaylistDetail": "playlist_detail/",
        "MusicAlbum": "music_album/",
        "MusicArtist": "music_artist/",
        "OnlinePlaylist": "online_playlist/",
    }
    for obj_name, obj_route in objects.items():
        if not obj_route:
            continue
        for cls, prefix in pattern_prefixes.items():
            if cls in typed_registered and obj_route.startswith(prefix):
                typed_registered.add(obj_name)
    missing_reg = sorted(expected - typed_registered - set(string_registered))
    if missing_reg:
        errors.append(f"MainScreen 未注册这些类型路由：{missing_reg}")
    for p in pattern_classes:
        if p not in typed_registered:
            errors.append(f"参数化路由 {p} 必须使用 QfTypedRoute.{p}.PATTERN 注册")
    ok(f"MainScreen 注册类型路由 {len(typed_registered)} 个 + 3 个查询参数路由，覆盖全部路由对象")

    # ---------- 4. 启动关键路径 SharedPreferences 安全读取 ----------
    startup_files = [
        UI / "HomeScreen.kt",
        UI / "MainScreen.kt",
        UI / "Navigation.kt",
        UI / "theme/Theme.kt",
        UI / "screens/ToolLayoutStore.kt",
        MAIN / "health/WaterIntakeStore.kt",
        MAIN / "media/MusicGlass.kt",
        MAIN / "reader/ReaderReadingStatsStore.kt",
    ]
    unsafe_re = re.compile(r"\b(?:prefs(?:\([^)]*\))?|p)\.(?:getString|getInt|getBoolean|getFloat|getStringSet)\s*\(")
    for path in startup_files:
        text = read(path)
        bad = [f"{path.name}:{i + 1}:{line.strip()}" for i, line in enumerate(text.splitlines()) if unsafe_re.search(line)]
        if bad:
            errors.append("启动关键路径仍有裸 SharedPreferences 强类型读取：\n    " + "\n    ".join(bad))
    safe_prefs = MAIN / "core/storage/SafePrefs.kt"
    if not safe_prefs.exists():
        errors.append("缺少 core/storage/SafePrefs.kt")
    else:
        safe_text = read(safe_prefs)
        for fn in ("safeString", "safeStringSet", "safeInt", "safeBoolean", "safeFloat"):
            if f"fun SharedPreferences.{fn}" not in safe_text:
                errors.append(f"SafePrefs 缺少 {fn}")
    ok(f"启动关键路径 {len(startup_files)} 个文件已全部改用 SafePrefs 安全读取")

    # ---------- 5. MainActivity 深链白名单 ----------
    activity_text = read(MAIN / "MainActivity.kt")
    if "QfTypedRoute.all.map { it.route }" not in activity_text:
        errors.append("MainActivity.sanitizeRoute 白名单未纳入 QfTypedRoute.all，通知/自动化深链可能被误拦")
    for route_needed in ("BatchTasks", "ReaderSourceCenter", "FileCleaner", "FileInsights", "Automation"):
        if route_needed not in objects:
            errors.append(f"MainActivity 白名单所需类型路由缺失：{route_needed}")
    if "sanitizeRoute(intent?.getStringExtra" not in activity_text:
        errors.append("MainActivity.onCreate 必须调用 sanitizeRoute 校验入口路由")
    ok("MainActivity 入口白名单已纳入全部类型路由，覆盖通知/自动化/小组件深链")

    # ---------- 6. ToolboxApp 启动步骤隔离 ----------
    app_text = read(MAIN / "ToolboxApp.kt")
    step_names = re.findall(r'step\("([^"]+)"\)', app_text)
    if len(step_names) < 10:
        errors.append(f"ToolboxApp 启动步骤数量异常：{len(step_names)}")
    if not step_names or step_names[0] != "LogGuard.install":
        errors.append(f"LogGuard.install 必须是第一个启动步骤，实际：{step_names[:1]}")
    for needed in ("MusicThemeState.init", "YunXRuntime.install", "MusicApiClient.appContext"):
        if needed not in step_names:
            errors.append(f"ToolboxApp 缺少启动步骤：{needed}")
    if "writeStartupReport(steps.toString())" not in app_text:
        errors.append("ToolboxApp.onCreate 末尾缺少启动报告写入")
    if "catch (t: Throwable)" not in app_text:
        errors.append("ToolboxApp 初始化步骤必须 catch Throwable 隔离失败")
    ok(f"ToolboxApp 启动步骤 {len(step_names)} 个，LogGuard 最先安装，单步失败不阻断启动")

    # ---------- 7. Manifest / 版本 / 单包配置 ----------
    manifest = read(ROOT / "app/src/main/AndroidManifest.xml")
    for needle, desc in [
        ('android:name=".ToolboxApp"', "Manifest 必须声明应用入口 ToolboxApp"),
        ('android:exported="true"', "MainActivity 必须 exported=true 才能接收 launcher/分享入口"),
        ("android.intent.action.MAIN", "Manifest 缺少 MAIN intent-filter"),
        ("android.intent.category.LAUNCHER", "Manifest 缺少 LAUNCHER intent-filter"),
    ]:
        if needle not in manifest:
            errors.append(desc)
    if not re.search(r'<activity[^>]*android:name="\.MainActivity"', manifest, re.S):
        errors.append("Manifest 缺少 .MainActivity 声明")
    gradle = read(ROOT / "app/build.gradle.kts")
    if not re.search(r"versionCode\s*=\s*26\b", gradle):
        errors.append("versionCode 必须保持 26")
    if not re.search(r'versionName\s*=\s*"2\.6"', gradle):
        errors.append('versionName 必须保持 "2.6"')
    # R157：Chaquopy 与 splits.abi 互斥，单 64 位改为 defaultConfig.ndk.abiFilters = arm64-v8a；
    # 两种单 ABI 配法任一成立即可，但仍禁止出现 x86_64 或 universal APK。
    splits_single_arm = re.search(r'include\("arm64-v8a"\)\s*\n\s*isUniversalApk\s*=\s*false', gradle)
    ndk_single_arm = re.search(r'ndk\s*\{\s*abiFilters\s*\+?=\s*"arm64-v8a"\s*\}', gradle)
    if not (splits_single_arm or ndk_single_arm):
        errors.append("release 必须只构建 arm64-v8a（splits include arm64-v8a + isUniversalApk=false，或 ndk.abiFilters=arm64-v8a）")
    if re.search(r'include\([^)]*x86_64', gradle) or "isUniversalApk = true" in gradle:
        errors.append("release 不应再包含 x86_64 或 universal APK")
    ok("Manifest 入口/版本号（v2.6 / versionCode 26）/单 arm64 打包配置符合约定")

    for c in checks:
        print("PASS -", c)
    if errors:
        print("\nFAIL - 共", len(errors), "项：")
        for e in errors:
            print("  -", e)
        return 1
    print("\nR142 启动安全静态审计通过")
    return 0


if __name__ == "__main__":
    sys.exit(main())