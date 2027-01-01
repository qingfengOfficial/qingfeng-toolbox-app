#!/usr/bin/env python3
"""R110 静态核对：GitHub 加速下载独立成功能（探活最快）+ 本地更新包优先 + 网站更新附属。"""
from __future__ import annotations

import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    doc_exists,
    JAVA, MEDIA, ROOT, check, check_brand_free, check_common, brackets_balanced, read,
)

accel_src = read(JAVA / "update/GithubAccel.kt")
updater_src = read(JAVA / "update/Updater.kt")
downloader_src = read(JAVA / "update/UpdateDownloader.kt")
auto_src = read(JAVA / "update/AutoUpdateDialog.kt")
local_src = read(JAVA / "update/LocalUpdate.kt")
local_ui = read(JAVA / "update/LocalUpdateDialog.kt")
settings_src = read(JAVA / "ui/screens/SettingsScreen.kt")
cloud_src = read(MEDIA / "MusicCloudSources.kt")

check_brand_free([JAVA / "update/GithubAccel.kt", JAVA / "update/LocalUpdate.kt", JAVA / "update/LocalUpdateDialog.kt"])
for path in [
    JAVA / "update/GithubAccel.kt",
    JAVA / "update/LocalUpdate.kt",
    JAVA / "update/LocalUpdateDialog.kt",
    JAVA / "update/Updater.kt",
    JAVA / "update/UpdateDownloader.kt",
    JAVA / "update/AutoUpdateDialog.kt",
    JAVA / "ui/screens/SettingsScreen.kt",
    MEDIA / "MusicCloudSources.kt",
    JAVA / "core/AppVersion.kt",
    JAVA / "ui/screens/OpenSourceScreen.kt",
]:
    check(brackets_balanced(read(path)), f"{path.name} brackets unbalanced")

# ---- 1. 加速层 ----
for token in [
    "data class AccelRoute(",
    "val latencyMs: Long = -1L,",
    "val failure: String? = null,",
    "object GithubAccel {",
    "const val PROBE_TIMEOUT_MS = 4_000",
    "const val CACHE_TTL_MS = 10 * 60 * 1000L",
    'private const val PROBE_RANGE = "bytes=0-1023"',
    "fun isAccelerable(url: String): Boolean",
    "fun candidates(rawUrl: String): List<AccelRoute>",
    "suspend fun rank(rawUrl: String, force: Boolean = false): List<AccelRoute>",
    "suspend fun orderedUrls(rawUrl: String, force: Boolean = false): List<String>",
    "suspend fun orderedDownloadSources(",
    "fun legacySources(rawUrl: String): List<UpdateDownloadSource>",
    "fun invalidate(rawUrl: String? = null)",
    "Updater.ACCEL_MIRRORS.forEach { mirror ->",
    "429 -> \"限流 429\"",
    "403 -> \"拒绝 403\"",
    "connection.inputStream.use { it.read(buffer) }",
    "probed.filter { it.usable }.sortedBy { it.latencyMs }",
    "cache[rawUrl] = Cached(now, ordered)",
    "ConcurrentHashMap",
]:
    check(token in accel_src, f"GithubAccel.kt missing: {token}")
check("API_LATEST" not in accel_src, "GithubAccel must not depend on Updater private constants")

# ---- 2. Updater 接线 ----
for token in [
    "return GithubAccel.legacySources(raw)",
    "suspend fun orderedDownloadSources(info: UpdateInfo, force: Boolean = false)",
    "return GithubAccel.orderedDownloadSources(raw, force)",
    "GithubAccel.cachedOrder(API_LATEST)",
    "for (endpoint in ordered)",
]:
    check(token in updater_src, f"Updater.kt missing: {token}")

# ---- 3. 下载器先探活 ----
for token in [
    "val sources = Updater.orderedDownloadSources(info)",
    "正在探测加速线路，选最快的一条…",
    "message = \"正在探测加速线路，选最快的一条…\",",
]:
    check(token in downloader_src, f"UpdateDownloader.kt missing: {token}")
order_probe = downloader_src.index("正在探测加速线路，选最快的一条…")
order_pick = downloader_src.index("val sources = Updater.orderedDownloadSources(info)")
check(order_probe < order_pick, "download must announce probing before ordering sources")

# ---- 4. 本地更新层 ----
for token in [
    "enum class LocalUpdateOrigin(",
    "enum class LocalUpdateRelation { NEWER, SAME, OLDER, FOREIGN }",
    "data class LocalUpdatePackage(",
    "object LocalUpdate {",
    'const val FOLDER_NAME = "qingfeng-updates"',
    'add(File(context.filesDir, "updates"))',
    'add(File(context.filesDir, "local_updates"))',
    "context.getExternalFilesDir(null)?.let { add(File(it, FOLDER_NAME)) }",
    "suspend fun scan(context: Context): List<LocalUpdatePackage>",
    "fun inspectFile(context: Context, file: File, origin: LocalUpdateOrigin): LocalUpdatePackage?",
    "suspend fun importUri(context: Context, uri: Uri, displayName: String? = null)",
    "if (info.packageName != context.packageName) return null",
    "info.longVersionCode",
    "GET_SIGNING_CERTIFICATES",
    "fun statusLabel(pkg: LocalUpdatePackage): String",
    "Intent.ACTION_VIEW",
    "application/vnd.android.package-archive",
    "ACTION_MANAGE_UNKNOWN_APP_SOURCES",
    "fun needsInstallPermission(context: Context): Boolean",
]:
    check(token in local_src, f"LocalUpdate.kt missing: {token}")

for token in [
    "fun LocalUpdateDialog(onDismiss: () -> Unit = {})",
    "ActivityResultContracts.OpenDocument()",
    "LocalUpdate.scan(context)",
    "LocalUpdate.importUri(context, uri)",
    "LocalUpdate.install(context, pkg)",
    "LocalUpdate.needsInstallPermission(context)",
    "本地更新包",
    "网站（GitHub Releases）更新是附属渠道",
]:
    check(token in local_ui, f"LocalUpdateDialog.kt missing: {token}")

# ---- 5. 设置页：本地入口 + 附属渠道标注 ----
for token in [
    'SettingsItem(\n                        "本地更新包"',
    "本地更新包",
    "检查更新（网站 · 附属渠道）",
    "LocalUpdateDialog(onDismiss = { showLocalUpdate = false })",
    "var showLocalUpdate by remember { mutableStateOf(false) }",
    "更新通道",
    "加速下载",
]:
    check(token in settings_src, f"SettingsScreen.kt missing: {token}")

# ---- 6. 音源复用同一层 ----
for token in [
    "import com.toolbox.allinone.update.GithubAccel",
    "GithubAccel.candidates(url).map { it.url }",
    "suspend fun orderedUrls(source: MusicCloudSource): List<String>",
    "val candidates = orderedUrls(cloud)",
]:
    check(token in cloud_src, f"MusicCloudSources.kt missing: {token}")
check("Updater.ACCEL_MIRRORS.forEach { mirror -> out.add" not in cloud_src,
      "cloud sources must not duplicate mirror prefix logic")

# ---- 7. 弹窗文案 ----
claim = "并发探活"
check(claim in auto_src, "AutoUpdateDialog must describe probe-first downloading")

# ---- 8. 排序与关系判定镜像 ----
mirrors = re.findall(r'UpdateMirror\(\s*"([^"]+)",\s*"([^"]+)"\)', updater_src)
check(len(mirrors) == 6, f"expected 6 accel mirrors, got {len(mirrors)}")


def rank(probes):
    """probes: list of (label, accelerated, latency or None) -> ordered labels"""
    usable = sorted([p for p in probes if p[2] is not None], key=lambda p: p[2])
    dead = sorted([p for p in probes if p[2] is None], key=lambda p: 0 if p[1] else 1)
    return [p[0] for p in usable + dead]


probes = [
    ("direct", False, 640), ("gh-proxy.com", True, 867), ("ghproxy.net", True, 1456),
    ("gh-proxy.org", True, 1703), ("tvv.tw", True, 1811), ("gh.monlor.com", True, 2395),
    ("ghfile", True, None),
]
ordered = rank(probes)
check(ordered[0] == "direct", "fastest route must be first after probing")
check(ordered[1] == "gh-proxy.com", "second fastest must follow")
check(ordered[-1] == "ghfile", "dead route must stay last")
check(len(ordered) == 7, "all routes must be kept (no route dropped)")
check(rank([("a", True, 100), ("b", True, 50)])[0] == "b", "smaller latency must win")


def relation(remote, current):
    return "NEWER" if remote > current else ("SAME" if remote == current else "OLDER")


check(relation(27, 26) == "NEWER", "versionCode 27 > 26 must be NEWER")
check(relation(26, 26) == "SAME", "same versionCode must be SAME")
check(relation(25, 26) == "OLDER", "older versionCode must be OLDER")

# ---- 9. 文档与门禁 ----
check(doc_exists("CHANGELOG_v2.6_R110.md"), "missing CHANGELOG_v2.6_R110.md")
check((ROOT / "reports/ROUND340_R110_ACCEL_LOCAL_UPDATE_20261226.md").exists(), "missing ROUND340 report")

check_common(
    "R110", "v2_6_github_accel_local_update_r110_2026_12_26", "v2_6_music_cloud_sources_r109_2026_12_26",
    "ANNOUNCEMENT_BODY_2026_12_26_R110", "ANNOUNCEMENT_BODY_2026_12_26_R109",
    "R110 GitHub 加速下载独立功能（探活最快线路 / 本地更新包优先）",
    "R109 音源云端获取（清单在云端 / GitHub 加速 / 不随包内置）",
    "R110 增强（GitHub 加速下载独立成功能 / 探活最快线路 / 本地更新包优先）",
    "R109 增强（音源改为云端获取 / GitHub 加速 / 进音乐提醒）",
    "CHANGELOG_v2.6_R110.md", "reports/ROUND340_R110_ACCEL_LOCAL_UPDATE_20261226.md",
    "qingfeng-toolbox-r110-github-accel-local-update.md",
    ["GithubAccel.kt", "LocalUpdate.kt", "LocalUpdateDialog.kt", "探活", "本地更新包", "附属渠道",
     "125 项", "2.6 / versionCode 26", "未运行 Gradle"],
    ["GithubAccel.kt", "探活", "ACCEL_MIRRORS", "本地更新包", "LocalUpdate.kt", "自有实现"],
    ["CHANGELOG_v2.6_R110.md", "ROUND340_R110_ACCEL_LOCAL_UPDATE_20261226.md", "GithubAccel.kt",
     "LocalUpdate.kt", "LocalUpdateDialog.kt", "探活", "125 项", "未运行 Gradle", "附属渠道"],
    ["R110", "GithubAccel.kt", "LocalUpdate.kt", "LocalUpdateDialog.kt", "探活", "附属渠道",
     "未运行 Gradle", "125 项"],
    ["ROUND340", "R110", "GithubAccel.kt", "LocalUpdate.kt", "探活", "未运行 Gradle", "125 项"],
)
print("PASS R110: 加速层 + 本地更新静态核对")
