#!/usr/bin/env python3
"""Round v38c 静态回归：Voyage 开源清单称骨组件接入。"""
from pathlib import Path
import json, sys
ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
def read(p): return p.read_text(encoding="utf-8")
checks = []
def check(n, c): checks.append((n, bool(c)))
gradle = read(ROOT / "app/build.gradle.kts")
calc = read(APP / "bazi/BaziCalculator.kt")
screen = read(APP / "ui/screens/BaziScreen.kt")
oss = read(APP / "ui/screens/OpenSourceScreen.kt")
version = read(APP / "core/AppVersion.kt")
changelog = read(ROOT / "CHANGELOG_v2.6.md")
notices = read(ROOT / "THIRD_PARTY_NOTICES.md")
data = json.loads(read(ROOT / "app/src/main/assets/bazi/classics.json"))["chenggu"]

check("引入 lunar-java 1.7.9 依赖", '"cn.6tail:lunar:1.7.9"' in gradle)
check("计算模型含 BaziChenggu 与 result 字段", "data class BaziChenggu(" in calc and "val chenggu: BaziChenggu? = null" in calc)
check("使用 Solar 转农历并按四段求和", "Solar.fromYmdHms(" in calc and "yearQian + monthQian + dayQian + hourQian" in calc)
check("闰月按本月计", "val lunarMonth = abs(lunar.month)" in calc and "isLeapMonth = lunar.month < 0" in calc and "闰月按本月计" in screen)
check("男命/女命歌诀读取与缺省处理", 'getAsJsonObject("male")' in calc and 'getAsJsonObject("female")' in calc)
check("八字页面接入称骨卡片", "BaziChengguCard(result)" in screen and "称骨 · 袁天罡歌诀" in screen)
check("卡片展示分项与另一性别歌诀", "年重" in screen and "月重" in screen and "日重" in screen and "时重" in screen and "查看${otherLabel}歌诀" in screen)
check("八字数据含称骨表与 21..72 歌诀", len(data["year"]) == 60 and len(data["month"]) == 12 and len(data["day"]) == 30 and len(data["hour"]) == 12 and len(data["male"]) == 52 and len(data["female"]) == 51)
# 2024-02-10 农历甲辰年正月初一午时：8 + 6 + 5 + 10 = 29 钱
y = data["year"][(2024 - 4) % 60]; m = data["month"][0]; d = data["day"][0]; h = data["hour"][6]
check("样例 2024-02-10 午时骨重 29 钱（2两9钱）", y + m + d + h == 29 and "29" in data["male"] and "29" in data["female"])
check("开源合规页登记 lunar-java 与称骨", "lunar-java 1.7.9" in oss and "称骨" in oss)
check("许可文件与 THIRD_PARTY 记录", (ROOT / "app/src/main/assets/licenses/LUNAR_JAVA_MIT.txt").exists() and "lunar-java 1.7.9" in notices)
check("公告与 CHANGELOG 记录称骨组件", "称骨组件" in version and "称骨" in changelog)
check("版本保持 2.6 / 26", 'NAME = "2.6"' in version and "CODE = 26" in version)
passed = sum(1 for _, ok in checks if ok)
for n, ok in checks: print(("PASS " if ok else "FAIL ") + n)
print(f"\n{passed}/{len(checks)} passed")
sys.exit(0 if passed == len(checks) else 1)
