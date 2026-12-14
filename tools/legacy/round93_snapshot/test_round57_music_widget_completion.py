#!/usr/bin/env python3
"""Static regression checks for Round 57 finishing work (build/device validation intentionally external)."""
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
checks: list[tuple[str, bool]] = []

def read(rel: str) -> str:
    return (ROOT / rel).read_text(encoding="utf-8")

def check(name: str, ok: bool) -> None:
    checks.append((name, bool(ok)))
    print(f"{'PASS' if ok else 'FAIL'}  {name}")

account = read("app/src/main/java/com/toolbox/allinone/media/MusicAccountCenterSheet.kt")
api = read("app/src/main/java/com/toolbox/allinone/media/MusicApiClient.kt")
direct = read("app/src/main/java/com/toolbox/allinone/media/NcmDirectClient.kt")
catalog = read("app/src/main/java/com/toolbox/allinone/media/MusicCatalogScreens.kt")
render = read("app/src/main/java/com/toolbox/allinone/widget/WidgetRenderEngine.kt")
provider = read("app/src/main/java/com/toolbox/allinone/widget/WidgetProviderBase.kt")
center = read("app/src/main/java/com/toolbox/allinone/widget/WidgetCenterScreen.kt")
glance = read("app/src/main/java/com/toolbox/allinone/widget/QfGlancePilotWidget.kt")
manifest = read("app/src/main/AndroidManifest.xml")
gradle = read("app/build.gradle.kts")
widget_xml = read("app/src/main/res/xml/qingfeng_widget_glance_pilot_info.xml")

check("login surface occupies almost the whole phone viewport", "DialogProperties(usePlatformDefaultWidth = false)" in account and "fillMaxHeight(0.94f)" in account)
check("desktop UA keeps installed WebView Chromium version where possible", "desktopUserAgentFrom(settings.userAgentString.orEmpty())" in account and 'contains("Chrome/", ignoreCase = true)' in account)
check("login cannot save an empty cookie set", "if (cookies.isEmpty())" in account and "还没有检测到" in account)
check("category recommendations use the ordinary hot category list in direct mode", '"/api/playlist/list"' in direct and '"order" to "hot"' in direct and '"/api/playlist/highquality"' not in direct)
check("category request failure never substitutes unrelated daily recommendations", "return runCatching { NcmDirectClient.playlistCategory(category, safeLimit) }.getOrDefault(emptyList())" in api)
check("ranking category switch immediately invalidates stale requests", "requestGeneration++ // prevent the previous category response" in catalog and "songs = emptyList()" in catalog)
check("playlist category switch immediately invalidates stale requests", "requestGeneration++ // invalidate the previous category request immediately" in catalog and "playlists = emptyList()" in catalog)
check("recommendation layout uses a responsive two-column cover grid", "items(playlists.chunked(2)" in catalog and "size = 112.dp" in catalog)
check("ranking catalog reuses loaded official charts across category changes", "if (!forceCatalogRefresh && officialCharts.isNotEmpty()) officialCharts" in catalog)
check("narrow music widget controls switch to compact glyph labels", 'views.setTextViewText(R.id.widget_music_prev, "‹")' in render and 'views.setTextViewText(R.id.widget_music_next, "›")' in render)
check("widget size rules accept and apply the music-specific flag", "isMusic: Boolean = false" in render and "isMusic = isMusic ||" in render and "isMusic = providerName == MusicWidgetReceiver::class.java.name" in provider)
check("Glance pilot uses responsive size buckets", "SizeMode.Responsive" in glance and "DpSize(110.dp, 100.dp)" in glance and "DpSize(260.dp, 160.dp)" in glance)
check("Glance pilot uses the correct appwidget corner-radius API package", "import androidx.glance.appwidget.cornerRadius" in glance and "import androidx.glance.cornerRadius" not in glance)
check("Glance pilot is opt-in and does not replace RemoteViews providers", "QfGlancePilotReceiver" in manifest and "Isolated Glance pilot" in manifest and "androidx.glance:glance-appwidget:1.2.0" in gradle)
check("widget center exposes a separate responsive pilot preview", 'WidgetOption("glance_pilot"' in center and "GlancePilotPreviewCard" in center)

# Parse every XML resource and validate the app widget provider declaration.
xml_paths = list((ROOT / "app/src/main").rglob("*.xml"))
xml_parse_ok = True
for path in xml_paths:
    try:
        ET.parse(path)
    except Exception as exc:
        print(f"XML parse failure: {path.relative_to(ROOT)}: {exc}")
        xml_parse_ok = False
check(f"all Android XML resources parse ({len(xml_paths)} files)", xml_parse_ok)

try:
    root = ET.fromstring(widget_xml)
    android_ns = "{http://schemas.android.com/apk/res/android}"
    valid_provider = (
        root.tag == "appwidget-provider"
        and root.attrib.get(android_ns + "initialLayout") == "@layout/glance_default_loading_layout"
        and root.attrib.get(android_ns + "resizeMode") == "horizontal|vertical"
        and root.attrib.get(android_ns + "updatePeriodMillis") == "0"
    )
except Exception:
    valid_provider = False
check("Glance provider XML declares resizable non-polling widget metadata", valid_provider)

passed = sum(ok for _, ok in checks)
print(f"\nRound 57 completion checks: {passed}/{len(checks)} passed")
sys.exit(0 if passed == len(checks) else 1)
