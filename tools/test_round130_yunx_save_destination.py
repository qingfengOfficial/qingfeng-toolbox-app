#!/usr/bin/env python3
"""Round130 source-contract checks for YunX embedded save destinations."""
import re
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
base = root / "feature-yunx/src/main/kotlin/com/yunx/app/ui/screens"
providers = {
    "SaveToCloudSheet.kt": "QuarkCloudUiState",
    "XunleiSaveSheet.kt": "XunleiCloudUiState",
    "BaiduSaveSheet.kt": "BaiduCloudUiState",
    "C139SaveSheet.kt": "C139CloudUiState",
    "UCSaveSheet.kt": "UCCloudUiState",
    "Pan123SaveSheet.kt": "Pan123CloudUiState",
    "Pan115SaveSheet.kt": "Pan115CloudUiState",
    "GuangYaSaveSheet.kt": "GuangYaCloudUiState",
}
checks: dict[str, bool] = {}
for filename, state in providers.items():
    source = (base / filename).read_text(encoding="utf-8")
    checks[f"{filename}: embedded mode remains opt-in"] = "embeddedInToolbox: Boolean = false" in source
    checks[f"{filename}: destination path comes from current loaded state"] = (
        f"{state}.Loaded)?.pathNames.orEmpty()" in source
    )
    checks[f"{filename}: folder count comes from current directory"] = (
        f"{state}.Loaded)?.files?.count {{ it.isdir }}" in source
    )
    checks[f"{filename}: directory rows use embedded Qingfeng style"] = "embeddedInToolbox = embeddedInToolbox" in source

scaffold = (base / "CloudFileSheets.kt").read_text(encoding="utf-8")
checks["shared scaffold gates the destination summary by embedded mode"] = (
    "if (embeddedInToolbox)" in scaffold and "R.string.sh_save_destination" in scaffold
)
checks["destination subfolder count has an explanatory localized label"] = (
    "R.string.sh_save_folder_count" in scaffold
)
checks["original directory step back remains available"] = "IconButton(onClick = onBack" in scaffold

detail = (root / "feature-yunx/src/main/kotlin/com/yunx/app/ui/resolve/ShareDetailScreen.kt").read_text(encoding="utf-8")
checks["share detail propagates embedded mode to all eight save destinations"] = all(
    f"{name}(viewModel," in detail and "onBack, embeddedInToolbox)" in detail
    for name in ["XunleiSaveContent", "BaiduSaveContent", "C139SaveContent", "UCSaveContent", "Pan123SaveContent", "Pan115SaveContent", "GuangYaSaveContent"]
) and "SaveToCloudContent(viewModel, quarkCloudViewModel, onBack, embeddedInToolbox)" in detail
checks["original saveToCloud ViewModel call remains in all eight destination screens"] = all(
    "resolveViewModel.saveToCloud(" in (base / filename).read_text(encoding="utf-8")
    for filename in providers
)

app_version = (root / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt").read_text(encoding="utf-8")
checks["announcement list stays reverse-chronological with newest first"] = (
    "ANNOUNCEMENT_ID = \"v2_5_full_viewer_2026_12_14\"" in app_version
    and "id = \"v2_5_full_viewer_2026_12_14\"" in app_version
    and app_version.index("v2_5_full_viewer_2026_12_14")
        < app_version.index("v2_3_ios_music_2026_12_13")
        < app_version.index("v2_3_experience_2026_12_12")
)
app_gradle = (root / "app/build.gradle.kts").read_text(encoding="utf-8")
gradle_name = re.search(r'versionName\s*=\s*"([^"]+)"', app_gradle).group(1)
gradle_code = re.search(r'versionCode\s*=\s*(\d+)', app_gradle).group(1)
checks["application version matches build.gradle"] = f'const val NAME = "{gradle_name}"' in app_version and f"const val CODE = {gradle_code}" in app_version
checks["Round130 release docs are updated"] = all(
    "Round130" in (root / path).read_text(encoding="utf-8")
    for path in ["README.md", "CHANGELOG_v2.3.md", "docs/release/RELEASE_NOTES_v2.3.md"]
)

resource_root = root / "feature-yunx/src/main/res"
for folder in ["values", "values-en", "values-fr", "values-ja", "values-b+zh+Hant"]:
    path = resource_root / folder / "strings_sheets.xml"
    parsed = ET.parse(path).getroot()
    names = {child.attrib.get("name") for child in parsed}
    checks[f"{folder}: destination labels are localized and XML parses"] = {
        "sh_save_destination", "sh_save_destination_hint", "sh_save_folder_count"
    }.issubset(names)

for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + " " + name)
assert all(checks.values()), "Round130 save destination source-contract failed"
print(f"Round130 save destination contract: {sum(checks.values())}/{len(checks)}")
