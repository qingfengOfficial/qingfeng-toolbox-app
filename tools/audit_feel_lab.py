#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""手感实验室自检：12 个控件齐全、参数与 controls-catalog.json 一致、入口已接。

只查源码文本，不跑 Gradle（编译由任务卡的 compileDebugKotlin 负责）。
"""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

BASE = Path(__file__).resolve().parent.parent          # src/
APP = BASE / "app/src/main/java/com/toolbox/allinone"
FEEL = APP / "feel"
CATALOG = Path("/home/user/Doubao/chats/38443900363289858/controls-catalog.json")

DEMOS = [
    "HoldToConfirmDemo", "SwipeToConfirmDemo", "SnapGridDemo", "PullRefreshDemo",
    "DetentDialDemo", "OdometerDemo", "NotchSliderDemo", "PebbleRatingDemo",
    "LikeBurstDemo", "CopyMorphDemo", "BellToggleDemo", "CodeShakeDemo",
]


def read(p: Path) -> str:
    return p.read_text(encoding="utf-8") if p.exists() else ""


def main() -> int:
    errs, notes = [], []
    controls = read(FEEL / "FeelLabControls.kt")
    screen = read(FEEL / "FeelLabScreen.kt")
    spec = read(FEEL / "FeelSpec.kt")

    for demo in DEMOS:
        if f"fun {demo}(" not in controls:
            errs.append(f"缺实现 {demo}")
        if f"{demo}()" not in screen:
            errs.append(f"页面没引用 {demo}")
    if len(re.findall(r"LabEntry\(", screen)) - 1 != 12:  # 减去 data class 定义
        errs.append(f"LabEntry 条数 {len(re.findall(r'LabEntry\\(', screen)) - 1} ≠ 12")

    # 参数与 catalog 对齐
    if not CATALOG.exists():
        errs.append(f"找不到 {CATALOG}")
    else:
        g = json.loads(CATALOG.read_text(encoding="utf-8"))["global"]
        pairs = [
            ("PRESS_MS", g["pressMs"], r"const val PRESS_MS = (\d+)"),
            ("RUBBER_FACTOR", g["rubberFactor"], r"const val RUBBER_FACTOR = ([\d.]+)f"),
            ("RUBBER_LIMIT_DP", g["rubberLimitPx"], r"const val RUBBER_LIMIT_DP = ([\d.]+)f"),
            ("SPRING_STIFFNESS", g["springStiffness"], r"const val SPRING_STIFFNESS = ([\d.]+)f"),
        ]
        for name, expect, pattern in pairs:
            m = re.search(pattern, spec)
            if not m:
                errs.append(f"FeelSpec 缺 {name}")
            elif abs(float(m.group(1)) - float(expect)) > 0.01:
                errs.append(f"{name} {m.group(1)} ≠ catalog {expect}")
        m = re.search(r"const val SPRING_DAMPING = ([\d.]+)f", spec)
        if not m:
            errs.append("FeelSpec 缺 SPRING_DAMPING")
        elif abs(float(m.group(1)) - float(g["springDampingRatio"])) > 0.005:
            errs.append(f"SPRING_DAMPING {m.group(1)} ≠ catalog {g['springDampingRatio']}")
        notes.append(f"参数对齐 catalog：按压 {g['pressMs']}ms、越界 {g['rubberFactor']}/{g['rubberLimitPx']}、"
                     f"弹簧 {g['springStiffness']}/{g['springDampingRatio']}")

    # 动效开关必须被读取（不能自己做无限动画还不理系统设置）
    if "LocalMotionEnabled" not in spec:
        errs.append("FeelSpec 没读 LocalMotionEnabled")
    if "rememberFeelConfig()" not in screen and "LocalMotionEnabled.current" not in screen:
        errs.append("实验室页没读动效开关")

    # 入口
    routes = read(APP / "ui/QfRoutes.kt")
    main_screen = read(APP / "ui/MainScreen.kt")
    tools = read(APP / "ui/screens/ToolsScreen.kt")
    if 'FEEL_LAB = "feel_lab"' not in routes:
        errs.append("QfRoutes 缺 FEEL_LAB")
    if "QfRoutes.FEEL_LAB" not in main_screen:
        errs.append("MainScreen 没注册 feel_lab")
    if "手感实验室" not in tools:
        errs.append("工具列表没有「手感实验室」入口")

    # 版本
    gradle = read(BASE / "app/build.gradle.kts")
    appver = read(APP / "core/AppVersion.kt")
    code_m = re.search(r"versionCode\s*=\s*(\d+)", gradle)
    name_m = re.search(r'versionName\s*=\s*"([^"]+)"', gradle)
    if not code_m or not name_m:
        errs.append("build.gradle.kts 读不到版本号")
    else:
        code, name = code_m.group(1), name_m.group(1)
        if f"const val CODE = {code}" not in appver or f'const val NAME = "{name}"' not in appver:
            errs.append(f"AppVersion 没跟到 {name}/{code}")
        notes.append(f"版本 {name}/{code}")

    # 开关/滑块已全量切到 Qf 包装
    import pathlib
    raw_switch, raw_slider, qf_switch, qf_slider = [], [], 0, 0
    for kt in pathlib.Path(APP).rglob("*.kt"):
        if kt.name == "QfIosControls.kt":
            continue
        text = kt.read_text(encoding="utf-8")
        if re.search(r"(?<![\w.])Switch\(", text):
            raw_switch.append(str(kt))
        if re.search(r"(?<![\w.])Slider\(", text):
            raw_slider.append(str(kt))
        qf_switch += len(re.findall(r"QfSwitch\(", text))
        qf_slider += len(re.findall(r"QfSlider\(", text))
    if raw_switch:
        errs.append(f"仍有裸 Switch(：{', '.join(raw_switch[:3])}")
    if raw_slider:
        errs.append(f"仍有裸 Slider(：{', '.join(raw_slider[:3])}")
    if qf_switch < 40 or qf_slider < 60:
        errs.append(f"QfSwitch/QfSlider 调用数异常：{qf_switch}/{qf_slider}")

    if errs:
        print("✗ 手感实验室自检失败：")
        for e in errs:
            print("  -", e)
        return 1
    print("✓ 手感实验室自检通过：12 个控件齐全并全部上页；" + "；".join(notes) + "；入口与版本一致")
    return 0


if __name__ == "__main__":
    sys.exit(main())