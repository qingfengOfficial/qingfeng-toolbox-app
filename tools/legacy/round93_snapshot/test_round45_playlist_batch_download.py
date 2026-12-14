#!/usr/bin/env python3
"""Static regression checks for Round 45 playlist batch-download UX and failure handling."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MEDIA = ROOT / "app/src/main/java/com/toolbox/allinone/media"
CORE = ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt"
online = (MEDIA / "OnlinePlaylistScreenHost.kt").read_text(encoding="utf-8")
account = (MEDIA / "MusicAccountCenterSheet.kt").read_text(encoding="utf-8")
helper = (MEDIA / "MusicPlaylistDownload.kt").read_text(encoding="utf-8")
downloader = (MEDIA / "MusicDownloader.kt").read_text(encoding="utf-8")
download_screen = (MEDIA / "MusicDownloadScreen.kt").read_text(encoding="utf-8")
announcement = CORE.read_text(encoding="utf-8")
checks = [
    ("一键下载整单" in online and "openDownloadDialog(songs)" in online, "online playlist exposes a one-tap full-playlist download action"),
    ("勾选下载" in online and "selectedSongKeys" in online and "下载所选" in online, "online playlist supports multi-select and selected-track downloads"),
    ("distinctBy { songSelectionKey(it) }" in online and "batchDownloading" in online, "online batch downloads deduplicate targets and reject duplicate batch starts"),
    ("forEachIndexed" in online and "成功 $completed 首" in online and "失败 $failed 首" in online, "online batch reports per-batch success/failure/skip totals"),
    ("takePersistableUriPermission" in online and "if (!persisted)" in online, "online playlist does not save an invalid folder grant after picker authorization fails"),
    ("MusicPlaylistDownload.download(context, song, quality, dirUri)" in online, "online single and batch downloads share one implementation"),
    ("一键下载" in account and "勾选下载" in account and "下载所选" in account, "account playlists expose full-playlist and selected-track download controls"),
    ("resolveTrackForDownload" in account and "normalizeSongName(it.title) == normalizedTitle" in account, "non-NetEase account tracks require title matching instead of blindly downloading an arbitrary first search result"),
    ("downloadAccountTracks" in account and "MusicPlaylistDownload.download(context, resolved, quality, directoryUri)" in account, "account playlist downloads use the shared download path"),
    ("Status { COMPLETED, FAILED, ALREADY_RUNNING }" in helper, "download helper returns explicit completion/failure/already-running outcomes"),
    ("uri.scheme.equals(\"https\"" in helper and "!uri.host.isNullOrBlank()" in helper, "download URLs are restricted to HTTP(S) with a host"),
    ("catch (cancelled: CancellationException)" in helper and "throw cancelled" in helper, "download helper preserves structured cancellation semantics"),
    ("mutable.take(120)" in downloader and "A playlist batch can contain 50 tracks" in downloader, "download task history retains a complete typical batch instead of truncating after 30 jobs"),
    ("targetDirUri = dirUri.toString()" in downloader and "targetDirUri = dirUri?.toString()" in downloader and "val directory = task.targetDirUri" in downloader, "retry keeps the user-selected output folder and high-quality metadata"),
    ("val retryable = task.sourceUrl.isNotBlank()" in download_screen and "返回歌单重新匹配" in download_screen, "download manager avoids presenting a dead retry action for account tracks with no resolved source"),
    ("MusicDownloader.recordFailure" in helper and "error = reason" in helper, "URL-resolution failures still appear in the download task list"),
    ("v2_2_playlist_batch_download_2026_10_23" in announcement and "2026-10-23" in announcement and "批量下载" in announcement, "latest user-facing announcement describes batch download and platform matching limits"),
    ("本次公告不变更应用版本号" in announcement and 'const val NAME = "2.2"' in announcement and "const val CODE = 4" in announcement, "announcement update preserves the established app version"),
    ("accountLoadGeneration" in account and "requestGeneration != accountLoadGeneration" in account, "out-of-order platform/playlist responses are ignored to prevent stale list overwrite"),
    ("catch (cancelled: kotlinx.coroutines.CancellationException)" in account and "throw cancelled" in account, "account list/playback coroutines preserve cancellation rather than treating it as a normal error"),
    ("matchAccountPlaylistSong(track, matches)" in account and "阻止播放无关搜索结果" in account, "account-track playback rejects unrelated first search hits when the title does not match"),
    ("忽略过期的列表请求" in announcement and "明显无关的搜索结果" in announcement, "announcement documents the regression and stale-request fixes"),
]
failed = 0
for ok, label in checks:
    print(("PASS" if ok else "FAIL") + "  " + label)
    failed += not ok
print(f"{len(checks) - failed}/{len(checks)} Round 45 static assertions passed")
raise SystemExit(1 if failed else 0)
