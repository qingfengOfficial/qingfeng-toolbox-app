#!/usr/bin/env python3
"""Static regression checks for the enriched simple-tools pages."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / "app/src/main/java/com/toolbox/allinone/ui/screens"

checks = []


def check(name, condition, detail=""):
    checks.append((name, condition, detail))


level = (BASE / "LevelScreen.kt").read_text()
check("level uses real accelerometer sensor", "Sensor.TYPE_ACCELEROMETER" in level and "registerListener" in level and "unregisterListener" in level)
check("level has bubble canvas and low-pass filter", "Canvas(" in level and "0.16f" in level and "atan2" in level)
check("level supports calibration and no fake-only slider path", "校准归零" in level and "恢复默认" in level and "Simulated values" not in level)
check("level detects missing sensor gracefully", "未检测到加速度传感器" in level and "registerListener" in level and "runCatching" in level)

flash = (BASE / "FlashScreen.kt").read_text()
check("flash has normal/SOS/strobe modes", '"常亮"' in flash and '"SOS 求救"' in flash and '"爆闪"' in flash and "sosSteps" in flash)
check("flash has screen white light with brightness and keep-screen-on", "屏幕白光" in flash and "screenBrightness = 1f" in flash and "keepScreenOn = true" in flash)
check("flash manages torch lifecycle", "setTorchMode" in flash and "finally" in flash and "DisposableEffect" in flash)
check("flash holds normal torch on until cancelled", "awaitCancellation()" in flash)
check("flash has strobe interval control", "strobeMs" in flash and "80f..500f" in flash)

color = (BASE / "ColorScreen.kt").read_text()
check("color computes HSL/HSV/CMYK", "rgbToHsl" in color and "rgbToHsv" in color and "rgbToCmyk" in color)
check("color supports copying codes", "ClipboardManager" in color and "copyText(" in color and "ContentCopy" in color)
check("color has contrast checking", "contrastWhite" in color and "contrastBlack" in color and "对比度检测" in color and "AAA" in color)
check("color has harmony and saved palette", "harmonyColors" in color and "savedHexes" in color and "COLOR_PREFS" in color and "配色方案" in color)
check("color keeps hex validation", "hexError" in color and "支持 #RGB / #RRGGBB" in color)

speed = (BASE / "SpeedScreen.kt").read_text()
check("speed has latency tab with jitter and loss", "延迟与抖动" in speed and "jitter" in speed and "lossPercent" in speed and "probeTcp" in speed)
check("speed has real download throughput test", "下载测速" in speed and "__down?bytes=" in speed and "HttpURLConnection" in speed and "avgMbps" in speed)
check("speed download test supports size choice and cancel", "sizeOptions = listOf(2, 5, 10)" in speed and "停止测速" in speed and "job?.cancel()" in speed)
check("speed uses monotonic time and neutral UI labels", "System.nanoTime()" in speed and "国内站点 1" in speed and "公共解析 A" in speed)
for banned in ["Google DNS", "B站", "百度", "腾讯", "淘宝", "京东", "Cloudflare"]:
    check(f"speed UI avoids brand text: {banned}", banned not in speed)

magnifier = (BASE / "MagnifierScreen.kt").read_text()
check("magnifier supports pinch zoom and zoom presets", "detectTransformGestures" in magnifier and "presetZoom" in magnifier and "listOf(1, 2, 5, 10)" in magnifier)
check("magnifier supports freezing and restoring preview", "frozenBitmap" in magnifier and "冻结画面" in magnifier and "恢复预览" in magnifier)
check("magnifier saves PNG off main thread with cleanup", "withContext(Dispatchers.IO)" in magnifier and "saveMagnifierPng" in magnifier and "IS_PENDING" in magnifier and "contentResolver.delete" in magnifier)
check("magnifier handles camera errors with retry", "cameraError" in magnifier and "重试" in magnifier and "retryKey" in magnifier)

converter = (BASE / "ConverterScreen.kt").read_text()
for cat in ["能量", "功率", "频率", "数据速率"]:
    check(f"converter adds category: {cat}", f'"{cat}"' in converter)
check("converter persists recent history", "ConversionRecord" in converter and "CONVERTER_HISTORY_KEY" in converter and "saveConverterHistory" in converter and "最近换算" in converter)
check("converter history supports restore and delete", "restoreRecord" in converter and "DeleteOutline" in converter and "清空" in converter)
check("converter avoids stale category description", "18 类常用单位" in converter and "10 类单位" not in converter)

garbage = (BASE / "GarbageSortScreen.kt").read_text()
check("garbage dictionary comment is brand-neutral", "Voyage APK" not in garbage and "GB/T 19095-2019" in garbage)

active_texts = "".join([level, flash, color, speed, magnifier, converter, garbage])
for banned in ["Voyage", "voyages", "MeloX"]:
    check(f"enriched pages avoid reference brand: {banned}", banned not in active_texts)

passed = 0
for name, ok, detail in checks:
    print(("PASS  " if ok else "FAIL  ") + name + (f"  {detail}" if detail else ""))
    if ok:
        passed += 1

print(f"{passed}/{len(checks)} enrich-tools static checks passed")
raise SystemExit(0 if passed == len(checks) else 1)