#!/usr/bin/env python3
"""Round272 主题可访问性 / 分享接收与磁贴 / 单模块深化静态契约。

只读源码，不编译、不联网。覆盖：
1. 主题字体缩放与高对比度：偏好键、主题消费、主题工作室 UI、导入导出。
2. 系统分享接收：Manifest 过滤器、MainActivity SEND/SEND_MULTIPLE/PROCESS_TEXT 路由。
3. 快捷设置磁贴：两个 TileService、权限与点击路由。
4. PDF 单模块深化：第 18 种“添加批注”和第 19 种“数字签名”，枚举分组/文案/引擎/设置面板。
"""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"

checks: list[tuple[str, bool, str]] = []


def check(name: str, ok: bool, detail: str = "") -> None:
    checks.append((name, bool(ok), detail))


def read(rel: str) -> str:
    return (JAVA / rel).read_text(encoding="utf-8")


theme = read("ui/theme/Theme.kt")
codec = read("ui/theme/ThemeProfileCodec.kt")
studio = read("ui/screens/ThemeStudioScreen.kt")
main = read("MainActivity.kt")
tiles = read("QuickTileServices.kt")
manifest = MANIFEST.read_text(encoding="utf-8")
pdf_engine = read("filetools/PdfToolbox.kt")
pdf_screen = read("filetools/PdfToolboxScreen.kt")
tools_screen = read("ui/screens/ToolsScreen.kt")

# --- 1. 主题可访问性 ---
check("主题声明字体缩放键", 'const val FONT_SCALE = "theme_font_scale"' in theme)
check("主题声明高对比度键", 'const val HIGH_CONTRAST = "theme_high_contrast"' in theme)
check("主题读取 prefers 字体缩放", "prefs.getFloat(ThemeKeys.FONT_SCALE" in theme)
check("主题读取 prefers 高对比度", "prefs.getBoolean(ThemeKeys.HIGH_CONTRAST" in theme)
check("字体缩放限制在 0.85–1.35", "coerceIn(0.85f, 1.35f)" in theme)
check("字体缩放只改 LocalDensity 的 fontScale", "baseDensity.fontScale * fontScale" in theme)
check("高对比度提升正文与描边", "highContrast" in theme and "onSurfaceVariant" in theme)
check("主题键纳入导入白名单", "ThemeKeys.FONT_SCALE" in codec and "ThemeKeys.HIGH_CONTRAST" in codec)
check("主题工作室有字体缩放滑杆", 'Text("字体缩放：' in studio and "Slider(" in studio)
check("主题工作室有高对比度开关", 'SettingLine("高对比度"' in studio)
check("主题工作室应用时持久化新键", "putFloat(ThemeKeys.FONT_SCALE" in studio and "putBoolean(ThemeKeys.HIGH_CONTRAST" in studio)
check("重置会恢复字体与对比度", "fontScale = 1f" in studio and "highContrast = false" in studio)

# --- 2. 系统分享接收 ---
check("分享空指针保护", "private fun sharedStream(intent: Intent): Uri?" in main)
check("分享文本落备忘录", "noteDao().upsertAll(" in main and 'title = "分享内容"' in main)
check("文件分享路由到文件工具", 'initialRoute.value = "file_tools"' in main)
check("文本分享路由到备忘录", 'initialRoute.value = "tool_memo"' in main)
check("接收 ACTION_SEND", "Intent.ACTION_SEND &&" in main)
check("接收 ACTION_SEND_MULTIPLE", "Intent.ACTION_SEND_MULTIPLE" in main)
check("接收 ACTION_PROCESS_TEXT", "Intent.ACTION_PROCESS_TEXT" in main)
check("Manifest 声明 text/plain 分享", 'android:mimeType="text/plain"' in manifest)
check("Manifest 声明 image/* 分享", 'android:mimeType="image/*"' in manifest)
check("Manifest 声明 PDF 分享", 'android:mimeType="application/pdf"' in manifest)
check("Manifest 声明多文件分享", '"android.intent.action.SEND_MULTIPLE"' in manifest)
check("Manifest 声明划词处理", '"android.intent.action.PROCESS_TEXT"' in manifest)
check("MainActivity 声明 singleTop", 'android:launchMode="singleTop"' in manifest)

# --- 3. 快捷设置磁贴 ---
check("搜索磁贴类存在", "class SearchQuickTileService" in tiles)
check("备忘磁贴类存在", "class MemoQuickTileService" in tiles)
check("磁贴继承 TileService 基类", "abstract class BaseQuickTileService : TileService()" in tiles)
check("磁贴点击路由搜索", 'route: String = "global_search"' in tiles)
check("磁贴点击路由备忘", 'route: String = "tool_memo"' in tiles)
check("磁贴使用 PendingIntent（Android 14）", "PendingIntent.getActivity(" in tiles and "startActivityAndCollapse(pending)" in tiles)
check("Manifest 注册两个磁贴", manifest.count("android.service.quicksettings.action.QS_TILE") == 2)
check("Manifest 磁贴权限", manifest.count('android:permission="android.permission.BIND_QUICK_SETTINGS_TILE"') == 2)
check("Manifest 注册搜索磁贴", 'android:name=".SearchQuickTileService"' in manifest)
check("Manifest 注册备忘磁贴", 'android:name=".MemoQuickTileService"' in manifest)

# --- 4. PDF 批注与数字签名 ---
check("PDF 引擎实现文本批注", "suspend fun addTextAnnotation(" in pdf_engine)
check("批注写入 PDAnnotationText", "PDAnnotationText()" in pdf_engine and "page.annotations.add(annotation)" in pdf_engine)
check("批注按页码与百分比定位", "xPercent.coerceIn" in pdf_engine and "yPercent.coerceIn" in pdf_engine)
check("PDF 引擎实现数字签名", "suspend fun signDocument(" in pdf_engine)
check("签名使用自签名证书", "JcaX509v3CertificateBuilder(" in pdf_engine and "JcaX509CertificateConverter()" in pdf_engine)
check("签名使用可见签名域", "PDVisibleSignDesigner(document, bitmap, pageNumber)" in pdf_engine)
check("签名使用 PKCS#7 CMS", "CMSSignedDataGenerator()" in pdf_engine and "CMSTypedData" in pdf_engine)
check("签名增量保存", "document.saveIncremental(counter)" in pdf_engine)
check("PDF 模式含添加批注", 'ANNOTATE("添加批注"' in pdf_screen)
check("PDF 模式含数字签名", 'SIGN("数字签名"' in pdf_screen)
check("PDF 页文案为 19 种操作", "19 种操作" in pdf_screen)
check("工具卡文案为 19 种操作", "19 种操作" in tools_screen)
check("工具卡列出批注/签名", "批注 / 数字签名" in tools_screen)
check("批注归入模式分组", "PdfMode.ANNOTATE," in pdf_screen)
check("签名归入模式分组", "PdfMode.SIGN," in pdf_screen)
check("PDF 页调用 addTextAnnotation", "PdfToolbox.addTextAnnotation(" in pdf_screen)
check("PDF 页调用 signDocument", "PdfToolbox.signDocument(" in pdf_screen)
check("批注有页码/横纵/内容输入", all(x in pdf_screen for x in ["annotationPage", "annotationX", "annotationY", "annotationText"]))
check("签名有签名人/用途/地点/页码输入", all(x in pdf_screen for x in ["signerName", "signerReason", "signerLocation", "signerPage"]))
check("批注文件名", '"清风_加批注"' in pdf_screen)
check("签名文件名", '"清风_已签名"' in pdf_screen)

# 枚举数量与分组覆盖：19 个模式都必须出现在 pdfModeGroups。
mode_block = pdf_screen.split("private enum class PdfMode(", 1)[1].split("private val pdfModeGroups", 1)[0]
mode_names = re.findall(r"^\s{4}([A-Z_]+)\(", mode_block, re.M)
group_block = pdf_screen.split("private val pdfModeGroups", 1)[1].split("private fun defaultFileName", 1)[0]
grouped = set(re.findall(r"PdfMode\.([A-Z_]+)", group_block))
check("PDF 模式数量为 19", len(mode_names) == 19, f"count={len(mode_names)}")
check("PDF 每个模式都在分组中", set(mode_names) == grouped, f"missing={sorted(set(mode_names) - grouped)}")

failed = [item for item in checks if not item[1]]
for name, ok, detail in checks:
    suffix = f"  [{detail}]" if detail else ""
    print(("PASS  " if ok else "FAIL  ") + name + suffix)
print(f"\n{len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    sys.exit(1)
