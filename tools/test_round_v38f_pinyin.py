#!/usr/bin/env python3
"""Round v38f: verify pinyin4j component wiring and astronomy placement."""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
checks = []


def check(name, cond):
    checks.append((name, bool(cond)))
    print(("PASS: " if cond else "FAIL: ") + name)


def text(path):
    return path.read_text(encoding="utf-8")


gradle = text(ROOT / "app/build.gradle.kts")
check("依赖已声明 pinyin4j 2.5.1", "com.belerweb:pinyin4j:2.5.1" in gradle)

conv = text(APP / "texttools/PinyinConverter.kt")
for token in [
    "PinyinHelper.toHanyuPinyinStringArray", "HanyuPinyinToneType.WITH_TONE_MARK",
    "HanyuPinyinToneType.WITH_TONE_NUMBER", "HanyuPinyinVCharType.WITH_V",
    "HanyuPinyinVCharType.WITH_U_UNICODE", "PinyinStyle.INITIALS",
    "PinyinSeparator", "uppercase", "isHan",
]:
    check(f"拼音转换接入 {token}", token in conv)
check("拼音样式包含数字声调与声调符号", "数字声调" in conv and "声调符号" in conv)

tools = text(APP / "ui/screens/TextToolsScreen.kt")
for token in ["PinyinConverter", "PinyinStyle", "PinyinSeparator", "PinyinPanel", '"拼音"', "生成拼音", "style.label", "separator.label", "多音字取常用首选读音"]:
    check(f"文字工具界面接入 {token}", token in tools)

weather = text(APP / "ui/screens/WeatherScreenV3.kt")
for token in ["AstronomyCalculator.compute", "AstronomySnapshot", "city.lat", "city.lon", "太阳方位", "民用晨光", "月升", "后续月相", "日月天象"]:
    check(f"天气页日月天象接入 {token}", token in weather)
compass = text(APP / "ui/screens/CompassScreen.kt")
check("指南针页已移除日月天象", "AstronomyCalculator" not in compass and "SolarLunarCard" not in compass)

oss = text(APP / "ui/screens/OpenSourceScreen.kt")
check("开源合规页登记 pinyin4j", "pinyin4j 2.5.1" in oss and "BSD-2-Clause" in oss)

notices = text(ROOT / "THIRD_PARTY_NOTICES.md")
check("第三方声明包含 pinyin4j", "Round v38f" in notices and "pinyin4j" in notices)

for lic in ["licenses/Pinyin4j/BSD-2-Clause.txt", "app/src/main/assets/licenses/PINYIN4J_BSD-2-CLAUSE.txt"]:
    p = ROOT / lic
    check(f"许可文件存在且非空 {Path(lic).name}", p.is_file() and p.stat().st_size > 0)

check("拼音单元测试存在", (ROOT / "app/src/test/java/com/toolbox/allinone/texttools/PinyinConverterTest.kt").is_file())
check("公告包含拼音更新", "文字工具拼音" in text(APP / "core/AppVersion.kt"))
check("变更日志包含 Round v38f", "Round v38f" in text(ROOT / "CHANGELOG_v2.6.md"))

failed = [n for n, ok in checks if not ok]
print(f"\nRound v38f pinyin: {len(checks) - len(failed)}/{len(checks)} PASS")
raise SystemExit(1 if failed else 0)