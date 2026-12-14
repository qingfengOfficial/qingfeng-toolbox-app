#!/usr/bin/env python3
"""Round126 contract checks for the YunX workbench embedded in Qingfeng Compose navigation."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

def read(path: str) -> str:
    return (ROOT / path).read_text(encoding="utf-8")

pan = read("app/src/main/java/com/toolbox/allinone/filetools/panresolver/PanResolverScreen.kt")
yunx_main = read("feature-yunx/src/main/kotlin/com/yunx/app/ui/MainScreen.kt")
app_main = read("app/src/main/java/com/toolbox/allinone/MainActivity.kt")
app_nav = read("app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt")
app_gradle = read("app/build.gradle.kts")
toolbox_app = read("app/src/main/java/com/toolbox/allinone/ToolboxApp.kt")
download_entity = read("feature-yunx/src/main/kotlin/com/yunx/app/data/db/DownloadTaskEntity.kt")
database = read("feature-yunx/src/main/kotlin/com/yunx/app/data/db/AppDatabase.kt")

checks = {
    "resolver_destination_embeds_yunx_main_screen": "MainScreen(" in pan and "embeddedInToolbox = true" in pan,
    "resolver_returns_to_host_navigation": "onExitEmbedded = { navController.popBackStack() }" in pan,
    "resolver_does_not_start_a_second_activity": "startActivity(" not in pan and "Intent(" not in pan,
    "host_route_still_registers_pan_resolver": 'composable(QfRoutes.PAN_RESOLVER)' in app_nav,
    "host_application_uses_toolbox_theme": "ToolboxTheme" in app_main and "MainScreen(" in app_main,
    "yunx_embedded_mode_is_opt_in_for_legacy_activity": "embeddedInToolbox: Boolean = false" in yunx_main,
    "embedded_mode_has_qingfeng_brand_header": '"清风网盘解析"' in yunx_main and "YunX 解析引擎" in yunx_main,
    "embedded_mode_has_navigation_back_action": "onExitEmbedded" in yunx_main and "Icons.Filled.ArrowBack" in yunx_main,
    "standalone_onboarding_is_suppressed_when_embedded": "if (showOnboarding && !embeddedInToolbox)" in yunx_main,
    "legacy_yunx_activity_is_retained_for_external_compatibility": "com.yunx.app.MainActivity" in read("feature-yunx/src/main/AndroidManifest.xml"),
    "yunx_runtime_is_installed_by_host_application": "YunXRuntime.install(this)" in toolbox_app,
    "host_keeps_feature_yunx_dependency": 'implementation(project(":feature-yunx"))' in app_gradle,
    "raw_download_url_columns_are_unchanged": all(x in download_entity for x in ("val url: String", "val mergeAudioUrl: String", "val motionUrl: String")),
    "yunx_database_schema_version_remains_24": "version = 24" in database and "MIGRATION_24_25" not in database,
    "no_url_field_encryption_added_in_this_round": "credentialCipher.encrypt(url" not in read("feature-yunx/src/main/kotlin/com/yunx/app/data/download/DownloadManager.kt"),
}

for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + "\t" + name)
print(f"SUMMARY\t{sum(checks.values())}/{len(checks)} passed")
raise SystemExit(0 if all(checks.values()) else 1)
