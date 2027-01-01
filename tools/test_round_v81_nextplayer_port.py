#!/usr/bin/env python3
"""v81 回归：清风影厅 NextPlayer 控制层移植的署名、许可文件与组件边界。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
base = ROOT / "app/src/main/java/com/toolbox/allinone"
controls = (base / "media/onlinecinema/NextPlayerCinemaControls.kt").read_text(encoding="utf-8")
player = (base / "media/onlinecinema/OnlineCinemaPlayerScreen.kt").read_text(encoding="utf-8")
ios_controls = (base / "ui/theme/QfIosControls.kt").read_text(encoding="utf-8")
assets = ROOT / "app/src/main/assets/licenses"
notices = (ROOT / "THIRD_PARTY_NOTICES.md").read_text(encoding="utf-8")

checks = []
def check(name, ok):
    checks.append((name, bool(ok)))

check("NextPlayer GPL-3.0 许可全文随 APK 资产分发", (assets / "NEXTPLAYER_GPL-3.0.txt").exists() and "GNU GENERAL PUBLIC LICENSE" in (assets / "NEXTPLAYER_GPL-3.0.txt").read_text(encoding="utf-8", errors="ignore") and "Version 3" in (assets / "NEXTPLAYER_GPL-3.0.txt").read_text(encoding="utf-8", errors="ignore"))
notice = (assets / "NEXTPLAYER_NOTICE.txt").read_text(encoding="utf-8") if (assets / "NEXTPLAYER_NOTICE.txt").exists() else ""
check("NextPlayer NOTICE 含上游仓库、提交、版权、AGPL 兼容说明", all(t in notice for t in [
    "https://github.com/anilbeesetti/nextplayer",
    "472ef50b42858d08f2250287136461067a2cd39c",
    "Copyright (C) Anil Kumar Beesetti and NextPlayer contributors",
    "GNU General Public License v3.0",
    "AGPL-3.0",
    "NEXTPLAYER_GPL-3.0.txt",
]))
check("THIRD_PARTY_NOTICES 新增 v81 移植条目", "## 五十七、v81 清风影厅播放控制层移植 NextPlayer UI" in notices and "anilbeesetti/nextplayer" in notices and "472ef50b42858d08f2250287136461067a2cd39c" in notices)
check("控制层文件头保留修改说明与许可声明", all(t in controls for t in [
    "Control-layer UI adapted from NextPlayer",
    "Modifications for 清风工具箱",
    "https://github.com/anilbeesetti/nextplayer",
    "GNU General Public License v3.0",
    "AGPL-3.0 as part of 清风工具箱",
]))
check("NextPlayer 控件入口完整：顶栏/中央/底栏/进度条/按钮/锁屏", all(t in controls for t in [
    "internal fun CinemaPlayerButton(",
    "internal enum class CinemaPlayerTopAction(",
    "internal fun CinemaNextControlsTop(",
    "internal fun CinemaNextControlsMiddle(",
    "internal fun CinemaNextSeekbar(",
    "internal fun CinemaNextControlsBottom(",
    "internal fun CinemaNextLockedControls(",
]))
check("清风影厅只通过 NextPlayer 组件绘制控制层，不再保留旧自研工具轨", all(t in player for t in [
    "CinemaNextControlsTop(",
    "CinemaNextControlsMiddle(",
    "CinemaNextControlsBottom(",
    "CinemaNextLockedControls(",
]) and "CinemaToolbarAction" not in player and "CinemaTransportButton" not in player)
check("NextPlayer 进度条经 QfSeekBar 统一入口，业务文件无 Material3 Slider 直导入", "fun QfSeekBar(" in ios_controls and "QfSeekBar(" in controls and "import androidx.compose.material3.Slider" not in controls)
check("控制层不含参考品牌等禁用词", not any(x in controls.lower() for x in ["voyage", "voyages"]) and not any(x in player.lower() for x in ["voyage", "voyages"]))
check("未改动本地视频中心 VideoCenterScreen 播放器", "useController = true" in (base / "media/VideoCenterScreen.kt").read_text(encoding="utf-8") and "NextPlayerCinemaControls" not in (base / "media/VideoCenterScreen.kt").read_text(encoding="utf-8"))

for name, ok in checks:
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(ok for _, ok in checks)}/{len(checks)} passed")
if not all(ok for _, ok in checks):
    raise SystemExit(1)
