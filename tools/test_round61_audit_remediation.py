from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
def read(rel):
    return (ROOT / rel).read_text(encoding='utf-8')

checks = {
    'permission denial does not re-open explanation': 'refresh(promptIfNeeded = false)' in read('app/src/main/java/com/toolbox/allinone/core/permission/PermissionGate.kt') and 'explanationShown' in read('app/src/main/java/com/toolbox/allinone/core/permission/PermissionGate.kt'),
    'SAF root saved only after persistable grant': read('app/src/main/java/com/toolbox/allinone/filetools/FileBrowserScreen.kt').index('if (!persistable)') < read('app/src/main/java/com/toolbox/allinone/filetools/FileBrowserScreen.kt').index('saveBrowserRoot(context, uri)'),
    'widget provider allowlist enforced': 'supportedProviders' in read('app/src/main/java/com/toolbox/allinone/widget/WidgetConfigActivity.kt') and 'provider !in supportedProviders' in read('app/src/main/java/com/toolbox/allinone/widget/WidgetConfigActivity.kt'),
    'exact alarm permission broadcast registered': 'ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED' in read('app/src/main/java/com/toolbox/allinone/clock/BootReceiver.kt') and 'android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED' in read('app/src/main/AndroidManifest.xml'),
    'full-screen alarm intent has Android 14 permission fallback': 'canUseFullScreenIntent()' in read('app/src/main/java/com/toolbox/allinone/notify/StatusNotifier.kt') and 'if (canUseFullScreen) builder.setFullScreenIntent' in read('app/src/main/java/com/toolbox/allinone/notify/StatusNotifier.kt'),
    'step reset updates sensor baseline on next event': 'resetBaselineOnNextSensorEvent' in read('app/src/main/java/com/toolbox/allinone/health/StepCounterService.kt') and 'StepCounterService.resetToday(context)' in read('app/src/main/java/com/toolbox/allinone/ui/screens/HealthScreen.kt'),
    'step UI restores persisted service state': 'prefs.getBoolean("step_service_enabled", false)' in read('app/src/main/java/com/toolbox/allinone/ui/screens/HealthScreen.kt'),
    'book source ajax rejects private targets and bounds body': 'isAllowedReaderUrl(current)' in read('app/src/main/java/com/toolbox/allinone/reader/ReaderRhinoEngine.kt') and 'MAX_AJAX_RESPONSE_BYTES' in read('app/src/main/java/com/toolbox/allinone/reader/ReaderRhinoEngine.kt'),
    'book source redirect revalidation': 'instanceFollowRedirects = false' in read('app/src/main/java/com/toolbox/allinone/reader/ReaderRhinoEngine.kt') and 'current = runCatching { java.net.URL(current, location)' in read('app/src/main/java/com/toolbox/allinone/reader/ReaderRhinoEngine.kt'),
    'Reader Rhino evaluation is serialized per source': 'synchronized(executionLock)' in read('app/src/main/java/com/toolbox/allinone/reader/ReaderRhinoEngine.kt') and 'entry.mutex.lock()' in read('app/src/main/java/com/toolbox/allinone/reader/ReaderBookSourceRepository.kt'),
    'QR encode/decode moved off main thread': 'withContext(Dispatchers.Default) { generateQR(content) }' in read('app/src/main/java/com/toolbox/allinone/ui/screens/QRCodeScreen.kt') and 'withContext(Dispatchers.Default) { verifyQR(generated, content) }' in read('app/src/main/java/com/toolbox/allinone/ui/screens/QRCodeScreen.kt'),
    'AGPL root license and separate third-party license inventory are explicit': 'GNU AFFERO GENERAL PUBLIC LICENSE' in read('LICENSE') and '第三方组件仍分别遵守其自身许可证' in read('COPYING.md') and '本清单是核查台账，不是授权证明' in read('THIRD_PARTY_NOTICES.md'),
    'third-party inventory includes unresolved native wrapper warning': '阻塞发布' in read('THIRD_PARTY_NOTICES.md') and 'libquickjs-android-wrapper.so' in read('THIRD_PARTY_NOTICES.md'),
    'maintenance docs added': all((ROOT / f).exists() for f in ['README.md','ARCHITECTURE.md','PRIVACY.md','SECURITY.md','THIRD_PARTY_NOTICES.md','docs/COMPATIBILITY.md','docs/RELEASE_CHECKLIST.md','docs/SOURCE_HEADER_TEMPLATE.md']),
}

manifest = ET.fromstring(read('app/src/main/AndroidManifest.xml'))
checks['manifest XML parses'] = manifest.tag == 'manifest'

for label, ok in checks.items():
    print(('PASS' if ok else 'FAIL') + ' ' + label)
print(f'{sum(checks.values())}/{len(checks)} checks passed')
if not all(checks.values()):
    raise SystemExit(1)
