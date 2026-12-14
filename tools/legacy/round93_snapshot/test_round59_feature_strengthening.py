from pathlib import Path
import xml.etree.ElementTree as ET
import re
ROOT = Path(__file__).resolve().parents[1]

def source(path):
    return (ROOT / path).read_text(encoding='utf-8')

qr = source('app/src/main/java/com/toolbox/allinone/ui/screens/QRCodeScreen.kt')
assert 'QRCodeWriter().encode' in qr and 'MultiFormatReader()' in qr
assert 'decode(BinaryBitmap(HybridBinarizer(source))).text == expected' in qr
assert 'image.cropRect' in qr and 'plane.rowStride' in qr and 'plane.pixelStride' in qr
assert 'image.imageInfo.rotationDegrees' in qr and 'RotatedQrLuminanceSource(' in qr and 'private fun normalizeQrRotation' in qr
assert '再次扫描' in qr and 'scanLocked.set(false)' in qr
assert 'MediaStore.Images.Media.IS_PENDING' in qr and 'check(bitmap.compress' in qr

files_tools = source('app/src/main/java/com/toolbox/allinone/filetools/FileBrowserTools.kt')
assert 'safeZipEntryPath' in files_tools and 'normalized.startsWith' in files_tools
assert 'MAX_ZIP_ENTRY_BYTES' in files_tools and 'MAX_ZIP_TOTAL_BYTES' in files_tools
assert 'MAX_ZIP_ENTRIES' in files_tools and 'ensureActive()' in files_tools
assert 'qf-compress-' in files_tools and 'tempZip?.delete()' in files_tools
assert 'createUniqueFile' in files_tools and 'CancellationException' in files_tools

browser = source('app/src/main/java/com/toolbox/allinone/filetools/FileBrowserScreen.kt')
for needle in ['全部', '图片', '视频', '音频', '文档', '压缩包', '隐藏项', 'showDeleteConfirm', 'allFilesGranted = Build.VERSION.SDK_INT', 'GridCells.Adaptive']:
    assert needle in browser, needle
assert '${property.size}' in browser
assert 'joinToString(" / ")' in browser and '"安装包"' in browser and '"代码"' in browser and '"字体"' in browser
assert 'getOrDefault(false)' in browser and 'if (!completed) target.delete()' in browser
assert 'directories.reversed()' in browser

converter = source('app/src/main/java/com/toolbox/allinone/filetools/FileConverter.kt')
for needle in ['CountingOutputStream', 'UTF_16LE', 'UTF_16BE', 'libmp3lame', 'libvpx-vp9', 'mpeg4', 'fps=12,scale=640', 'paint.measureText', 'pdf-pages.zip']:
    assert needle in converter, needle
assert 'else -> throw IllegalArgumentException("不支持将' in converter
assert '-c:v mpeg4' in converter and 'libx264' not in converter
assert 'return result.copy(bytes = counted.count' not in converter

widget_config = source('app/src/main/java/com/toolbox/allinone/widget/WidgetConfigActivity.kt')
widget_engine = source('app/src/main/java/com/toolbox/allinone/widget/WidgetRenderEngine.kt')
widget_center = source('app/src/main/java/com/toolbox/allinone/widget/WidgetCenterScreen.kt')
for theme in ['glass', 'frosted', 'gradient', 'aurora', 'crystal']:
    assert theme in widget_config and theme in widget_engine and theme in widget_center
for drawable in ['widget_bg_aurora.xml', 'widget_bg_aurora_dark.xml', 'widget_bg_crystal.xml', 'widget_bg_crystal_dark.xml']:
    ET.parse(ROOT / 'app/src/main/res/drawable' / drawable)
assert 'selectedDensity' in widget_center and 'selectedTheme' in widget_center and 'animateContentSize' in widget_center

gradle = source('app/build.gradle.kts')
assert 'dev.ffmpegkit-maintained:ffmpeg-kit-full:8.1.7' in gradle
assert 'ffmpeg-kit-min:8.1.7' not in gradle

device = source('app/src/main/java/com/toolbox/allinone/ui/screens/DeviceScreen.kt')
for needle in ['CPU可用核心数', '主要传感器', '硬件能力', '温控状态', '网络连接', '支持刷新率', '电池电流', '电池温度', '电池健康', 'CreateDocument', 'ContentCopy', 'delay(30_000L)']:
    assert needle in device, needle

# Parse all Android XML resource and manifest files.
xml_files = list((ROOT / 'app/src/main').rglob('*.xml'))
for path in xml_files:
    ET.parse(path)
print(f'PASS: QR validation/camera rotation, file manager/archive safety, converter, widget themes, device details, and {len(xml_files)} Android XML files')
