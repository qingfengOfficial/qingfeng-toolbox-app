#!/usr/bin/env python3
"""Round282 静态验收：图片 OCR、GPU 滤镜、EXIF 编辑。"""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app"
checks: list[tuple[str, bool, str]] = []


def check(name: str, ok: bool, detail: str = "") -> None:
    checks.append((name, bool(ok), detail))


def read(rel: str) -> str:
    return (APP / rel).read_text(encoding="utf-8")


build = read("build.gradle.kts")
toolbox = read("src/main/java/com/toolbox/allinone/filetools/ImageToolbox.kt")
screen = read("src/main/java/com/toolbox/allinone/filetools/ImageToolboxScreen.kt")
filters = read("src/main/java/com/toolbox/allinone/filetools/ImageFilterEngine.kt")
ocr = read("src/main/java/com/toolbox/allinone/filetools/ImageOcrEngine.kt")

check("依赖 Tesseract4Android", "cz.adaptech.tesseract4android:tesseract4android:4.9.0" in build)
check("依赖 android-gpuimage", "jp.co.cyberagent.android:gpuimage:2.1.0" in build)
check("依赖 AndroidX ExifInterface", "androidx.exifinterface:exifinterface:1.4.2" in build)

chi = APP / "src/main/assets/tessdata/chi_sim.traineddata"
eng = APP / "src/main/assets/tessdata/eng.traineddata"
check("内置中文模型", chi.exists() and chi.stat().st_size > 2_000_000, f"{chi.stat().st_size if chi.exists() else 0} bytes")
check("内置英文模型", eng.exists() and eng.stat().st_size > 3_000_000, f"{eng.stat().st_size if eng.exists() else 0} bytes")

check("图片引擎使用 AndroidX EXIF", "import androidx.exifinterface.media.ExifInterface" in toolbox)
check("图片引擎移除平台 EXIF", "import android.media.ExifInterface" not in toolbox)
check("EXIF 数据模型", "data class ExifSpec" in toolbox)
check("EXIF 接入 Options", "val exif: ExifSpec? = null" in toolbox)
check("EXIF 写入实现", "private fun applyExif" in toolbox)
check("EXIF GPS 写入", "setLatLong" in toolbox)
check("EXIF 描述字段", "TAG_IMAGE_DESCRIPTION" in toolbox)
check("EXIF 输出走临时文件", "File.createTempFile(\"qf-exif-\"" in toolbox)
check("EXIF 只支持 JPEG", "EXIF 写入只支持 JPEG 输出" in toolbox)
check("process 接收 cacheDir", "cacheDir: File? = null" in toolbox)

check("界面新增滤镜模式", "FILTER(\"滤镜\"" in screen)
check("界面新增 OCR 模式", "OCR(\"OCR 取字\"" in screen)
check("界面新增 EXIF 模式", "EXIF(\"EXIF 编辑\"" in screen)
check("滤镜设置面板", "private fun FilterSettings" in screen)
check("OCR 设置面板", "private fun OcrSettings" in screen)
check("EXIF 设置面板", "private fun ExifSettings" in screen)
check("滤镜调用 GPUImage 引擎", "ImageFilterEngine.process(" in screen)
check("OCR 调用离线引擎", "ImageOcrEngine.recognize(" in screen)
check("OCR 结果可复制", "clipboardManager.setText" in screen)
check("OCR 状态展示", "status = status" in screen)
check("EXIF 输入校验", "fun validateExifInput" in screen)
check("EXIF 输出分支", "cacheDir = context.cacheDir" in screen)

check("GPUImage 作为滤镜底层", "GPUImage(context)" in filters)
check("GPUImage 结果取回", "getBitmapWithFilterApplied" in filters)
check("滤镜包含灰度", "GPUImageGrayscaleFilter" in filters)
check("滤镜包含怀旧", "GPUImageSepiaToneFilter" in filters)
check("滤镜包含暗角", "GPUImageVignetteFilter" in filters)
preset_block = re.search(r"enum class Preset\(.*?\n    \}", filters, re.S)
preset_count = len(re.findall(r"^\s{8}[A-Z_]+\(", preset_block.group(0), re.M)) if preset_block else 0
check("滤镜预设不少于 10 个", preset_count >= 10, f"{preset_count} presets")

check("OCR 使用 TessBaseAPI", "TessBaseAPI" in ocr)
check("OCR 从 assets 解压模型", "assets.open(\"tessdata/" in ocr)
check("OCR 支持中文模型", "chi_sim" in ocr)
check("OCR 支持英文模型", "eng" in ocr)
check("OCR 取 UTF8 文本", "getUTF8Text" in ocr)
check("OCR 返回置信度", "meanConfidence" in ocr)
check("OCR 限制大图边长", "MAX_OCR_EDGE" in ocr)

failed = [item for item in checks if not item[1]]
for name, ok, detail in checks:
    print(f"{'PASS' if ok else 'FAIL'}  {name}" + (f"  [{detail}]" if detail else ""))
print(f"\n{len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    sys.exit(1)
