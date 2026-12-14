#!/usr/bin/env python3
"""Round106 static integration checks. No Android build/runtime claims are made here."""
from pathlib import Path
import re
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
checks = []

def check(name, condition, detail=''):
    checks.append((name, bool(condition), detail))

# Module and Gradle wiring
settings = (ROOT / 'settings.gradle.kts').read_text()
app_gradle = (ROOT / 'app/build.gradle.kts').read_text()
module_gradle = (ROOT / 'feature-yunx/build.gradle.kts').read_text()
root_gradle = (ROOT / 'build.gradle.kts').read_text()
check('feature-yunx included in Gradle settings', 'include(":app", ":module-chart", ":feature-yunx")' in settings)
check('host app depends on feature-yunx', 'implementation(project(":feature-yunx"))' in app_gradle)
check('YunX module is Android Library', 'id("com.android.library")' in module_gradle)
check('Kotlin/Compose toolchain uses supported 2.4.21 line', 'id("org.jetbrains.kotlin.android") version "2.4.21"' in root_gradle and 'id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"' in root_gradle)
check('KSP version matches current Kotlin toolchain', 'id("com.google.devtools.ksp") version "2.3.12"' in root_gradle)
check('AGP 8.13.2 is pinned', 'id("com.android.application") version "8.13.2"' in root_gradle)
check('Compose compiler plugin applied to embedded module', 'id("org.jetbrains.kotlin.plugin.compose")' in module_gradle)
check('YunX complete Kotlin source present (>=280 files)', sum(1 for _ in (ROOT/'feature-yunx/src/main/kotlin').rglob('*.kt')) >= 280)

# Manifest merging and internal Activity
manifest_path = ROOT/'feature-yunx/src/main/AndroidManifest.xml'
manifest = ET.parse(manifest_path).getroot()
ns = {'a':'http://schemas.android.com/apk/res/android'}
app_node = manifest.find('application')
activities = {e.attrib.get('{%s}name'%ns['a']): e for e in app_node.findall('activity')}
main_activity = activities.get('com.yunx.app.MainActivity')
check('YunX MainActivity declared internal', main_activity is not None and main_activity.attrib.get('{%s}exported'%ns['a']) == 'false')
check('library manifest does not declare its own Application', not any(e.tag == 'application' and '{%s}name'%ns['a'] in e.attrib for e in [app_node]))
check('launcher activity removed from module primary activity', main_activity is not None and not any(f.find("a:action[@{http://schemas.android.com/apk/res/android}name='android.intent.action.MAIN']", ns) is not None for f in main_activity.findall('intent-filter')))
aliases = {e.attrib.get('{%s}name'%ns['a']) for e in app_node.findall('activity-alias')}
link_targets = (ROOT/'feature-yunx/src/main/kotlin/com/yunx/app/data/prefs/LinkOpenTarget.kt').read_text()
expected_aliases = set(re.findall(r'"(com\.yunx\.app\.[^"]+)"', link_targets))
check('all configurable deep-link aliases exist in merged module manifest', expected_aliases.issubset(aliases), f'{len(expected_aliases)} expected / {len(expected_aliases & aliases)} found')
check('FileProvider authority is host applicationId-scoped', '${applicationId}.fileprovider' in manifest_path.read_text())

# Runtime integration
runtime = (ROOT/'feature-yunx/src/main/kotlin/com/yunx/app/YunXApp.kt').read_text()
main = (ROOT/'feature-yunx/src/main/kotlin/com/yunx/app/MainActivity.kt').read_text()
toolbox_app = (ROOT/'app/src/main/java/com/toolbox/allinone/ToolboxApp.kt').read_text()
pan_screen = (ROOT/'app/src/main/java/com/toolbox/allinone/filetools/panresolver/PanResolverScreen.kt').read_text()
check('Toolbox Application installs YunX runtime', 'YunXRuntime.install(this)' in toolbox_app)
check('embedded runtime omits upstream applicationId anti-tamper calls', not any(x in runtime + main for x in ('entryMismatch(', 'scheduleDeepScan(', 'CrashHandler.install(')))
check('PanResolver embeds YunX MainScreen directly in Compose navigation', 'MainScreen(' in pan_screen and 'embeddedInToolbox = true' in pan_screen)
check('PanResolver does not launch a secondary YunX Activity', 'startActivity(' not in pan_screen and 'Intent(' not in pan_screen)
main_ui = (ROOT/'feature-yunx/src/main/kotlin/com/yunx/app/ui/MainScreen.kt').read_text()
check('embedded YunX suppresses the standalone onboarding flow', 'if (showOnboarding && !embeddedInToolbox)' in main_ui)
check('embedded YunX uses Qingfeng brand title and navigation return', '清风网盘解析' in main_ui and 'onExitEmbedded' in main_ui and 'Icons.Filled.ArrowBack' in main_ui)
check('upstream standalone APK updater is disabled in embedded build', 'fetchLatestRelease(ThemeController.acceptPrereleaseUpdate)' not in main_ui and 'UpdateSheet(' not in main_ui)
check('embedded YunX version is not read from host app package metadata', 'EmbeddedYunXInfo.UPSTREAM_VERSION_NAME' in (ROOT/'feature-yunx/src/main/kotlin/com/yunx/app/ui/screens/AboutScreen.kt').read_text() and 'EmbeddedYunXInfo.UPSTREAM_VERSION_NAME' in (ROOT/'feature-yunx/src/main/kotlin/com/yunx/app/ui/screens/OnboardingScreen.kt').read_text())

# Data separation and existing Round104 compatibility
routes = (ROOT/'app/src/main/java/com/toolbox/allinone/ui/QfRoutes.kt').read_text()
nav = (ROOT/'app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt').read_text()
check('legacy CLOUD_DRIVE alias retained unchanged', 'const val CLOUD_DRIVE = CLOUD_LAN_SHARE' in routes)
check('Pan Resolver owns a separate route', 'const val PAN_RESOLVER = "pan_resolver"' in routes and 'composable(QfRoutes.PAN_RESOLVER)' in nav)
check('transfer center route remains separate from resolver', 'composable(QfRoutes.CLOUD_LAN_SHARE) { com.toolbox.allinone.filetools.LocalTransferCenterScreen' in nav)
check('YunX keeps a separate Room database filename', '"yunx.db"' in (ROOT/'feature-yunx/src/main/kotlin/com/yunx/app/data/db/AppDatabase.kt').read_text())
check('YunX settings use separate preference namespace', 'getSharedPreferences("yunx_settings"' in (ROOT/'feature-yunx/src/main/kotlin/com/yunx/app/data/prefs/SettingsRepository.kt').read_text())

# Credential at-rest protection
cipher = (ROOT/'feature-yunx/src/main/kotlin/com/yunx/app/data/security/CredentialCipher.kt').read_text()
secure_daos = (ROOT/'feature-yunx/src/main/kotlin/com/yunx/app/data/db/SecureAccountDaos.kt').read_text()
download_manager = (ROOT/'feature-yunx/src/main/kotlin/com/yunx/app/data/download/DownloadManager.kt').read_text()
check('Keystore AES/GCM cipher configured', 'AES/GCM/NoPadding' in cipher and 'BLOCK_MODE_GCM' in cipher and 'setKeySize(256)' in cipher)
check('purpose-bound AAD applied', 'cipher.updateAAD(purpose.toByteArray(Charsets.UTF_8))' in cipher)
check('v1 legacy key is read-only', 'legacyKeyReadOnly()' in cipher and 'V1_KEY_ALIAS' in cipher)
check('account DAO writes are encrypted', 'return "$V2_PREFIX:${Base64.encodeToString(cipher.iv, Base64.NO_WRAP)}:${Base64.encodeToString(encrypted, Base64.NO_WRAP)}"' in cipher and 'seal(account.cookie' in secure_daos)
check('video account credentials encrypted', 'video.cookie' in secure_daos)
check('download headers encrypted before persistence', 'encodeHeaders(headers)' in download_manager and 'credentialCipher.encrypt(json, purpose)' in download_manager)
check('alternate sources encrypted', 'download.altSources' in download_manager and 'credentialCipher.encrypt(array.toString()' in download_manager)
check('old plaintext cipher implementation removed', not any('PlaintextCredentialCipher' in p.read_text(errors='ignore') for p in (ROOT/'feature-yunx/src/main').rglob('*.kt')))

# Licensing and completeness caveats
license_text = (ROOT/'LICENSE').read_text(errors='ignore')
check('root license is GNU AGPL v3', 'GNU AFFERO GENERAL PUBLIC LICENSE' in license_text and 'Version 3, 19 November 2007' in license_text)
check('pre-Round106 toolbox license preserved as history', (ROOT/'licenses/Toolbox/LIMITED_LICENSE_PRE_ROUND106.txt').exists())
check('YunX upstream license copy preserved', (ROOT/'licenses/YunX/LICENSE').exists())
check('license combination and source notices documented', (ROOT/'COPYING.md').exists() and 'AGPL-3.0' in (ROOT/'THIRD_PARTY_NOTICES.md').read_text())
check('Gopeed limitation documented', ('Gopeed' in (ROOT/'README.md').read_text() and '`.so`' in (ROOT/'README.md').read_text()))

# Age-rating safety boundary for imported media resolver
pixiv = (ROOT/'feature-yunx/src/main/kotlin/com/yunx/app/data/network/video/PixivParser.kt').read_text()
check('Pixiv adult/restricted rating is blocked before media URLs are created', 'body.optInt("xRestrict", -1) != 0' in pixiv and 'em_pixiv_age_restricted_blocked' in pixiv)
check('age-rating block message exists in all bundled locales', all('em_pixiv_age_restricted_blocked' in (ROOT/'feature-yunx/src/main/res'/d/'strings_err_misc.xml').read_text() for d in ['values','values-en','values-fr','values-ja','values-b+zh+Hant']))

# Parse all Android XML resources/manifests in host app and YunX module
xml_files = list((ROOT/'app/src/main').rglob('*.xml')) + list((ROOT/'feature-yunx/src/main').rglob('*.xml'))
xml_errors = []
for path in xml_files:
    try:
        ET.parse(path)
    except Exception as exc:
        xml_errors.append((str(path.relative_to(ROOT)), str(exc)))
check('all app and feature Android XML files parse', not xml_errors, f'{len(xml_files)} parsed; errors={len(xml_errors)}')

for name, ok, detail in checks:
    print(f"{'PASS' if ok else 'FAIL'}\t{name}" + (f"\t{detail}" if detail else ''))
print(f"SUMMARY\t{sum(ok for _, ok, _ in checks)}/{len(checks)} passed")
if xml_errors:
    for path, error in xml_errors:
        print(f'XML_ERROR\t{path}\t{error}')
raise SystemExit(0 if all(ok for _, ok, _ in checks) else 1)
