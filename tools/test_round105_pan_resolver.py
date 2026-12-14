#!/usr/bin/env python3
"""Round126 regression checks for the native Qingfeng YunX Compose destination."""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
ANDROID = "{http://schemas.android.com/apk/res/android}"

def read(rel: str) -> str:
    return (ROOT / rel).read_text(encoding="utf-8")

routes = read("app/src/main/java/com/toolbox/allinone/ui/QfRoutes.kt")
main = read("app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt")
tools = read("app/src/main/java/com/toolbox/allinone/ui/screens/ToolsScreen.kt")
file_tools = read("app/src/main/java/com/toolbox/allinone/filetools/FileToolsScreen.kt")
screen = read("app/src/main/java/com/toolbox/allinone/filetools/panresolver/PanResolverScreen.kt")
contract = read("app/src/main/java/com/toolbox/allinone/filetools/panresolver/YunXCompanionContract.kt")
manifest = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot()

checks = {
    "separate_pan_resolver_route": 'const val PAN_RESOLVER = "pan_resolver"' in routes,
    "legacy_cloud_drive_alias_unchanged": 'const val CLOUD_DRIVE = CLOUD_LAN_SHARE' in routes,
    "resolver_not_aliased_to_lan_share": 'const val PAN_RESOLVER = CLOUD_LAN_SHARE' not in routes,
    "resolver_is_fullscreen_feature": "QfRoutes.PAN_RESOLVER" in main.split("private fun isFullScreenFeatureRoute", 1)[1].split("@Composable", 1)[0],
    "resolver_destination_registered": 'composable(QfRoutes.PAN_RESOLVER)' in main,
    "tools_center_entry": 'ToolItem("网盘解析"' in tools,
    "file_tools_entry": 'FileToolAction("网盘解析"' in file_tools,
    "quick_action_entry": 'QfQuickAction("网盘解析"' in file_tools and 'QfQuickAction("局域网传输", Icons.Default.Share) { navController.navigate(QfRoutes.FILE_SHARE) },\n                        QfQuickAction("网盘解析"' in file_tools,
    "embedded_yunx_activity_declared": 'com.yunx.app.MainActivity' in read("feature-yunx/src/main/AndroidManifest.xml"),
    "deep_link_contract_retained_for_internal_prefill": 'const val PACKAGE_NAME = "com.toolbox.allinone"' in contract and 'yunx://resolve?url=$encodedInput$suffix' in contract,
    "screen_embeds_yunx_compose_workbench": 'MainScreen(' in screen and 'embeddedInToolbox = true' in screen,
    "embedded_screen_returns_to_toolbox_navigation": 'onExitEmbedded = { navController.popBackStack() }' in screen,
    "embedded_screen_does_not_launch_secondary_activity": 'startActivity(' not in screen and 'Intent(' not in screen,
    "no_video_parser_coupling": "VideoParse" not in screen and "Video" not in screen,
    "no_lan_transfer_repository_coupling": "CloudLanShare" not in screen and "LocalSend" not in screen,
    "no_credentials_persisted_by_feature": "import androidx.room" not in screen and "AppDatabase" not in screen and "getSharedPreferences(" not in screen and ".putString(" not in screen,
    "full_yunx_source_is_in_separate_feature_module": sum(1 for _ in (ROOT / "feature-yunx/src/main/kotlin").rglob("*.kt")) >= 280,
}

for name, passed in checks.items():
    print(("PASS" if passed else "FAIL") + " " + name)
if not all(checks.values()):
    raise SystemExit(1)
print(f"Round106 migrated resolver checks: {sum(checks.values())}/{len(checks)} PASS")
