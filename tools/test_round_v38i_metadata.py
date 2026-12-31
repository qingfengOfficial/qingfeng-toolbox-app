#!/usr/bin/env python3
"""Round v38i: verify metadata-extractor wiring for image info."""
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
check("依赖已声明 metadata-extractor 2.22.0", "com.drewnoakes:metadata-extractor:2.22.0" in gradle)

ext = text(APP / "filetools/ImageMetadataExtractor.kt")
for token in ["ImageMetadataReader.readMetadata", "XmpDirectory", "xmpProperties", "MAX_ITEMS = 80", "MAX_VALUE_LENGTH = 180", "priorityOf(", "displayDirectory(", "sanitize(", "hasXmp", "hasIptc", "hasIcc", "colorSpace", "iccDescription", "truncated", "无法解析图片元数据", "图片数据为空"]:
    check(f"元数据提取器包含 {token}", token in ext)

toolbox = text(APP / "filetools/ImageToolbox.kt")
for token in ["val metadata: ImageMetadataSummary? = null", "ImageMetadataExtractor.extract(readMetadataBytes(input))", "private fun readMetadataBytes", "16 * 1024 * 1024", "metadata = metadata"]:
    check(f"图片详情读取接入 {token}", token in toolbox)
for preserved in ["ExifInterface(it)", "TAG_DATETIME_ORIGINAL", "getLatLong", "PhotographicSensitivity", "TAG_SOFTWARE"]:
    check(f"原有 EXIF 读取保留 {preserved}", preserved in toolbox)

screen = text(APP / "filetools/ImageToolboxScreen.kt")
for token in ['"扩展元数据"', "details.metadata", 'if (meta == null) "未检测到或格式不受支持"', 'DetailRow("检测格式"', 'DetailRow("色彩空间"', 'DetailRow("ICC 配置"', 'DetailRow("元数据来源"', "展开元数据明细", "MetadataTagRow(item)", "SelectionContainer", "meta.truncated", "Icons.Default.ExpandMore", "Icons.Default.ExpandLess"]:
    check(f"图片信息界面包含 {token}", token in screen)
for preserved in ['EXIF("EXIF 编辑"', 'INFO("图片信息"', 'OCR("', "ExifSettings(", "InfoSettings(details = details"]:
    check(f"原有图片模式保留 {preserved}", preserved in screen)

oss = text(APP / "ui/screens/OpenSourceScreen.kt")
check("开源合规页登记 Metadata Extractor", "Metadata Extractor 2.22.0" in oss and "drewnoakes/metadata-extractor" in oss)
check("开源合规页登记 XMPCore", "Adobe XMPCore 6.1.11" in oss and "BSD-3-Clause" in oss)
notices = text(ROOT / "THIRD_PARTY_NOTICES.md")
check("第三方声明包含 Round v38i", "Round v38i" in notices and "metadata-extractor" in notices and "xmpcore" in notices)
for lic in ["licenses/MetadataExtractor/Apache-2.0.txt", "licenses/XmpCore/BSD-3-Clause.txt", "app/src/main/assets/licenses/METADATA_EXTRACTOR_APACHE-2.0.txt", "app/src/main/assets/licenses/XMPCORE_BSD-3-CLAUSE.txt"]:
    p = ROOT / lic
    check(f"许可文件存在且非空 {Path(lic).name}", p.is_file() and p.stat().st_size > 0)
for res in ["app/src/test/resources/metadata/sample.jpg", "app/src/test/resources/metadata/sample.png"]:
    p = ROOT / res
    check(f"测试样本存在且非空 {Path(res).name}", p.is_file() and p.stat().st_size > 0)
check("元数据组件单元测试存在", (ROOT / "app/src/test/java/com/toolbox/allinone/filetools/ImageMetadataExtractorTest.kt").is_file())
check("公告包含图片扩展元数据更新", "图片扩展元数据" in text(APP / "core/AppVersion.kt"))
check("变更日志包含 Round v38i", "Round v38i" in text(ROOT / "CHANGELOG_v2.6.md"))
check("图片入口描述同步", "扩展元数据" in text(APP / "ui/screens/ToolHubs.kt") and "XMP" in text(APP / "ui/screens/ToolsScreen.kt") and "EXIF / 元数据" in text(APP / "filetools/FileToolsScreen.kt"))

failed = [n for n, ok in checks if not ok]
print(f"\nRound v38i metadata: {len(checks) - len(failed)}/{len(checks)} PASS")
raise SystemExit(1 if failed else 0)