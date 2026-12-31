#!/usr/bin/env python3
"""Round v38e: verify suncalc astronomy card and TAR/XZ extraction wiring."""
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
check("依赖已声明 commons-suncalc 3.11", "org.shredzone.commons:commons-suncalc:3.11" in gradle)
check("依赖已声明 xz 1.12", "org.tukaani:xz:1.12" in gradle)

astro = text(APP / "astronomy/AstronomyCalculator.kt")
for token in [
    "SunTimes.compute", "SunTimes.Twilight.CIVIL", "SunPosition.compute",
    "MoonIllumination.compute", "MoonPosition.compute", "MoonTimes.compute",
    "MoonPhase.compute", "moonIlluminationPercent", "upcomingPhases",
    "directionName", "phaseName", "formatFuture",
]:
    check(f"天文计算接入 {token}", token in astro)

weather = text(APP / "ui/screens/WeatherScreenV3.kt")
for token in ["AstronomyCalculator", "AstronomySnapshot", "日月天象", "city.lat", "city.lon", "后续月相", "民用晨光", "太阳方位"]:
    check(f"天气页接入 {token}", token in weather)
compass = text(APP / "ui/screens/CompassScreen.kt")
check("指南针页不再承载日月天象卡", "AstronomyCalculator" not in compass and "SolarLunarCard" not in compass)

tools = text(APP / "filetools/FileBrowserTools.kt")
for token in [
    "isTarArchiveName", "extractTarSecurely", "extractSingleCompressedSecurely",
    "TarArchiveInputStream", "GzipCompressorInputStream", "XZCompressorInputStream",
    "entry.isSymbolicLink || entry.isLink", "压缩包包含链接条目",
    "safeZipEntryPath", "MAX_ZIP_ENTRIES", "MAX_ZIP_ENTRY_BYTES", "MAX_ZIP_TOTAL_BYTES",
    "copyArchiveStream", "created.asReversed()",
    "lower.endsWith(\".tar.gz\")", "lower.endsWith(\".tar.xz\")",
    "lower.endsWith(\".gz\") || lower.endsWith(\".xz\")",
]:
    check(f"归档解压接入 {token}", token in tools)

parser = text(APP / "filetools/FileParser.kt")
for token in ["TarArchiveInputStream", "XZCompressorInputStream", "parseTar", "TarCompression.GZIP", "TarCompression.XZ", "MAX_ARCHIVE_ENTRIES"]:
    check(f"归档预览接入 {token}", token in parser)

screen = text(APP / "filetools/FileBrowserScreen.kt")
check("解压弹窗说明覆盖 TAR/XZ", "TAR.GZ、TAR.XZ" in screen)
check("复合后缀解压目录名适配", 'lowerArchiveName.endsWith(".tar.gz")' in screen)

oss = text(APP / "ui/screens/OpenSourceScreen.kt")
check("开源合规页登记 SunCalc", "SunCalc 3.11" in oss and "Apache-2.0" in oss)
check("开源合规页登记 XZ for Java", "XZ for Java 1.12" in oss and "0BSD" in oss)

notices = text(ROOT / "THIRD_PARTY_NOTICES.md")
check("第三方声明包含 Round v38e", "Round v38e" in notices and "commons-suncalc" in notices and "org.tukaani:xz" in notices)

for lic in [
    "licenses/SunCalc/Apache-2.0.txt",
    "licenses/XzForJava/COPYING.txt",
    "app/src/main/assets/licenses/SUNCALC_APACHE-2.0.txt",
    "app/src/main/assets/licenses/XZ_FOR_JAVA_0BSD.txt",
]:
    p = ROOT / lic
    check(f"许可文件存在且非空 {Path(lic).name}", p.is_file() and p.stat().st_size > 0)

check("天文与归档 JUnit 测试存在", (ROOT / "app/src/test/java/com/toolbox/allinone/astronomy/AstronomyXzTest.kt").is_file())
check("公告包含本次更新", "日月天象与更多归档格式" in text(APP / "core/AppVersion.kt"))
check("变更日志包含 Round v38e", "Round v38e" in text(ROOT / "CHANGELOG_v2.6.md"))

failed = [n for n, ok in checks if not ok]
print(f"\nRound v38e astronomy/xz: {len(checks) - len(failed)}/{len(checks)} PASS")
raise SystemExit(1 if failed else 0)