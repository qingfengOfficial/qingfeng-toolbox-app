#!/usr/bin/env python3
"""Round107 parser/UI handoff checks. Compiles the actual YunX share parser + toolbox detector."""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]

share_parser = ROOT / "feature-yunx/src/main/kotlin/com/yunx/app/data/network/ShareLinkParser.kt"
detector = ROOT / "app/src/main/java/com/toolbox/allinone/filetools/panresolver/PanShareDetector.kt"
contract = ROOT / "app/src/main/java/com/toolbox/allinone/filetools/panresolver/YunXCompanionContract.kt"
deep_links = ROOT / "feature-yunx/src/main/kotlin/com/yunx/app/util/DeepLinks.kt"
smoke = ROOT / "tools/Round107PanResolverSmoke.kt"
main_activity = (ROOT / "feature-yunx/src/main/kotlin/com/yunx/app/MainActivity.kt").read_text()
pan_screen = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/panresolver/PanResolverScreen.kt").read_text()
download_entity = (ROOT / "feature-yunx/src/main/kotlin/com/yunx/app/data/db/DownloadTaskEntity.kt").read_text()
download_manager = (ROOT / "feature-yunx/src/main/kotlin/com/yunx/app/data/download/DownloadManager.kt").read_text()
app_database = (ROOT / "feature-yunx/src/main/kotlin/com/yunx/app/data/db/AppDatabase.kt").read_text()

with tempfile.TemporaryDirectory(prefix="round107-yunx-") as td:
    td = Path(td)
    stubs = {
        "StringRes.kt": "package androidx.annotation\n@Target(AnnotationTarget.PROPERTY, AnnotationTarget.VALUE_PARAMETER, AnnotationTarget.FIELD) annotation class StringRes\n",
        "R.kt": "package com.yunx.app\nobject R { object string { const val platform_quark=1; const val platform_uc=2; const val platform_xunlei=3; const val platform_baidu=4; const val platform_c139=5; const val platform_pan123=6; const val platform_pan115=7; const val platform_guangya=8; const val platform_ilanzou=9; const val platform_lanzou=10; const val platform_github=11 } }\n",
        "AppStrings.kt": "package com.yunx.app.util\nobject AppStrings { fun get(id: Int): String = id.toString() }\n",
        "Intent.kt": "package android.content\nclass Intent { companion object { const val ACTION_VIEW=\"android.intent.action.VIEW\"; const val ACTION_SEND=\"android.intent.action.SEND\"; const val ACTION_PROCESS_TEXT=\"android.intent.action.PROCESS_TEXT\" } }\n",
    }
    stub_paths = []
    for name, content in stubs.items():
        path = td / name
        path.write_text(content)
        stub_paths.append(str(path))
    jar = td / "round107-smoke.jar"
    sources = [str(share_parser), str(detector), str(contract), str(deep_links), str(smoke), *stub_paths]
    subprocess.run(["kotlinc", *sources, "-include-runtime", "-d", str(jar)], check=True)
    result = subprocess.run(["java", "-jar", str(jar)], text=True, capture_output=True, check=True)
    print(result.stdout.strip())

assert 'TAB_RESOLVE -> MainTab.Resolve' in main_activity
assert 'TAB_ACCOUNT -> MainTab.Drive' in main_activity
assert 'TAB_DOWNLOAD -> MainTab.Download' in main_activity
assert 'TAB_SETTINGS -> MainTab.Settings' in main_activity
assert 'const val TAB_ACCOUNT = "account"' in main_activity
assert 'const val TAB_SETTINGS = "settings"' in main_activity
assert 'ShareLinkParser.parse(trimmed)' in detector.read_text()
assert 'MainScreen(' in pan_screen and 'embeddedInToolbox = true' in pan_screen
assert 'onExitEmbedded = { navController.popBackStack() }' in pan_screen
assert 'startActivity(' not in pan_screen and 'Intent(' not in pan_screen
assert 'applyPasswordOverride(url, pwd)' in deep_links.read_text()
# User explicitly declined additional encryption of download URL fields and DB migrations.
assert 'val url: String' in download_entity
assert 'val mergeAudioUrl: String' in download_entity
assert 'val motionUrl: String' in download_entity
assert 'version = 24' in app_database and 'MIGRATION_24_25' not in app_database
assert 'credentialCipher.encrypt(url' not in download_manager
assert 'credentialCipher.encrypt(mergeAudioUrl' not in download_manager
assert 'credentialCipher.encrypt(motionUrl' not in download_manager
print("Round107/126 static checks PASS: canonical parser, embedded YunX Compose route, no secondary Activity, and no URL-field encryption/migration")
