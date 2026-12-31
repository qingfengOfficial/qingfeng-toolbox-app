import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
settings = (ROOT / 'app/src/main/java/com/toolbox/allinone/ui/screens/SettingsScreen.kt').read_text(encoding='utf-8')
announcement_ui = (ROOT / 'app/src/main/java/com/toolbox/allinone/ui/AnnouncementSheet.kt').read_text(encoding='utf-8')
updater = (ROOT / 'app/src/main/java/com/toolbox/allinone/update/Updater.kt').read_text(encoding='utf-8')
auto_dialog = (ROOT / 'app/src/main/java/com/toolbox/allinone/update/AutoUpdateDialog.kt').read_text(encoding='utf-8')
main_activity = (ROOT / 'app/src/main/java/com/toolbox/allinone/MainActivity.kt').read_text(encoding='utf-8')
version = (ROOT / 'app/src/main/java/com/toolbox/allinone/core/AppVersion.kt').read_text(encoding='utf-8')
manifest = (ROOT / 'app/src/main/AndroidManifest.xml').read_text(encoding='utf-8')
wrapper = (ROOT / 'gradle/wrapper/gradle-wrapper.properties').read_text(encoding='utf-8')
app_gradle = (ROOT / 'app/build.gradle.kts').read_text(encoding='utf-8')
gradle_name = re.search(r'versionName\s*=\s*"([^"]+)"', app_gradle).group(1)
gradle_code = re.search(r'versionCode\s*=\s*(\d+)', app_gradle).group(1)

about_start = settings.index('SettingsSection("关于清风工具箱"')
author_start = settings.index('SettingsSection("作者"', about_start)
toolbox_area = settings[about_start:author_start]
author_area = settings[author_start:]

checks = {
    'toolbox launcher mark belongs to the toolbox section': 'R.drawable.ic_app_mark' in toolbox_area,
    'author portrait is moved to the author section': 'R.drawable.author_avatar' not in toolbox_area and 'R.drawable.author_avatar' in author_area,
    'toolbox section contains a product introduction': '产品介绍' in toolbox_area and '一站式 Android 工具应用' in toolbox_area,
    'about page exposes core module descriptions': all(x in toolbox_area for x in ['文件与传输', '阅读与媒体', '日常工具', '个性化']),
    'about page exposes package and Android baseline': 'com.toolbox.allinone' in toolbox_area and 'Android 10（API 29）及以上' in toolbox_area,
    'about page exposes architecture and license': 'Jetpack Compose' in toolbox_area and 'AGPL-3.0' in toolbox_area,
    'project repo opens its actual repository URL': 'PROJECT_GITHUB_URL = "https://github.com/qingfengOfficial/qingfeng-kit"' in settings and 'openProjectPage(context)' in toolbox_area,
    'author links remain in the author section': '作者主页' in author_area and 'GitHub 主页' in author_area,
    'update release channel is documented': '更新通道' in toolbox_area and 'GitHub Releases' in toolbox_area,
    'announcement sheet gives the latest notice a dedicated card': 'LatestAnnouncementCard(latest)' in announcement_ui and '最新公告' in announcement_ui,
    'history announcements are expandable': 'HistoryAnnouncementCard(' in announcement_ui and 'expandedIds' in announcement_ui and 'ExpandMore' in announcement_ui,
    'announcement history has a bounded LazyColumn': 'LazyColumn(' in announcement_ui and '.weight(1f)' in announcement_ui,
    'all announcements can be marked read in one exit action': '全部标记已读' in announcement_ui and 'putBoolean(it.id, true)' in announcement_ui and 'PREF_LAST_SEEN_ANNOUNCEMENT_CODE' in announcement_ui and '}.apply()' in announcement_ui,
    'update result distinguishes available up-to-date and failed': all(x in updater for x in ['data class Available', 'data class UpToDate', 'data class Failed']),
    'manual update check distinguishes outdated public repo from latest': 'installedIsNewerThanPublished' in settings and '检查更新失败' in settings,
    'startup check observes each Activity foreground resume': 'Lifecycle.Event.ON_RESUME' in auto_dialog and 'foregroundEntry' in auto_dialog,
    'startup observer uses the host Activity LifecycleOwner without dependency upgrades': 'context as? LifecycleOwner' in auto_dialog and 'import androidx.lifecycle.LifecycleOwner' in auto_dialog and 'lifecycle-runtime-compose:2.7.0' in app_gradle,
    'startup check actually calls the GitHub release checker': 'Updater.checkDetailed(currentVersion)' in auto_dialog,
    'same release prompt is not reopened repeatedly in a single process': 'promptedVersion != result.info.version' in auto_dialog and 'promptedVersion = result.info.version' in auto_dialog,
    'startup update observer is mounted in the app root': 'AutoUpdateDialog()' in main_activity,
    'update prompt contains current and remote versions and release notes': all(x in auto_dialog for x in ['当前 v$currentVersion', '最新 v${info.version}', 'info.body']),
    'download action falls back to the release page': 'info.downloadUrl ?: info.releaseUrl' in auto_dialog,
    'network/API errors are not swallowed as up-to-date': 'UpdateCheckResult.Failed' in auto_dialog and '自动更新检查失败' in auto_dialog,
    'release and download URLs are restricted to HTTPS GitHub hosts': 'isTrustedReleaseUrl' in updater and 'isTrustedDownloadUrl' in updater and 'https' in updater and 'URI(value)' in updater,
    'version comparison handles numeric segments and prerelease precedence': 'fun compareVersion' in updater and 'left.core' in updater and 'leftPre' in updater and '2.10 > 2.9' in updater,
    'internet permission exists for update requests': 'android.permission.INTERNET' in manifest,
    'app version matches build.gradle': f'const val NAME = "{gradle_name}"' in version and f'const val CODE = {gradle_code}' in version,
    'announcement list stays reverse-chronological with newest first': 'v2_5_full_viewer_2026_12_14' in version and 'v2_3_ios_music_2026_12_13' in version and version.index('v2_5_full_viewer_2026_12_14') < version.index('v2_3_ios_music_2026_12_13'),
    'announcement bodies stay as named Kotlin string constants': 'const val ANNOUNCEMENT = ANNOUNCEMENT_BODY_2026_12_14_V25' in version and 'body = ANNOUNCEMENT_BODY_2026_12_14_V25,' in version,
    'Gradle distribution mirror is unchanged': 'mirrors.cloud.tencent.com/gradle/gradle-9.0.0-all.zip' in wrapper,
    'reading Rhino and music QuickJS remain isolated': 'com.toolbox.allinone.reader' not in updater and 'quickjs' not in updater.lower(),
}
for name, passed in checks.items():
    print(('PASS' if passed else 'FAIL') + ' ' + name)
assert all(checks.values()), [name for name, passed in checks.items() if not passed]
print(f'{len(checks)}/{len(checks)} Round118 source-contract assertions passed')
