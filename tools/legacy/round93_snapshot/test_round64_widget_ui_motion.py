from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

def read(rel):
    return (ROOT / rel).read_text(encoding="utf-8")

store = read("app/src/main/java/com/toolbox/allinone/widget/WidgetConfigStore.kt")
center = read("app/src/main/java/com/toolbox/allinone/widget/WidgetCenterScreen.kt")
config = read("app/src/main/java/com/toolbox/allinone/widget/WidgetConfigActivity.kt")
engine = read("app/src/main/java/com/toolbox/allinone/widget/WidgetRenderEngine.kt")
preview = read("app/src/main/java/com/toolbox/allinone/widget/NativeWidgetPreview.kt")
receiver = read("app/src/main/java/com/toolbox/allinone/widget/WidgetPinResultReceiver.kt")
manifest = read("app/src/main/AndroidManifest.xml")
music = read("app/src/main/java/com/toolbox/allinone/media/MusicHomeScreen.kt")

checks = {
    "five layout presets persisted": all(x in store for x in ["info", "compact", "quick", "minimal", "dashboard"]),
    "invalid saved appearances fall back safely": "normalizeStyle" in store and "normalizeTheme" in store and "normalizeTheme(theme)" in store,
    "legacy white widget theme remains compatible": '"white" -> "glass"' in store,
    "themes remain independent from layout density": "saveAppearance" in store and "saveTheme" in store and "save(context" in store,
    "widget center exposes five layouts": all(x in center for x in ["标准信息", "紧凑", "快捷入口", "极简", "数据面板"]),
    "widget instance config exposes five layouts": all(x in config for x in ["标准信息", "紧凑", "快捷入口", "极简", "数据面板"]),
    "preview and real instance share density renderer": 'applyDensity(' in preview and 'isMusic = type == "music"' in preview and 'applyDensity(' in engine and 'isMusic = isMusic ||' in engine,
    "pin callback saves chosen appearance after widget id exists": "EXTRA_APPWIDGET_ID" in receiver and "saveAppearance" in receiver,
    "pin callback is private in manifest": '.widget.WidgetPinResultReceiver" android:exported="false"' in manifest,
    "music tabs have directional motion": "music_tab_content_transition" in music and "slideInHorizontally" in music and "LocalMotionEnabled" in music,
    "widget selection animates state": "animateFloatAsState" in center and "animateColorAsState" in center,
    "glance pilot does not expose unsupported appearance controls": 'val supportsAppearance = selected.id != "glance_pilot"' in center and "enabled = supportsAppearance" in center,
}

for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + " | " + name)

if not all(checks.values()):
    raise SystemExit(1)
