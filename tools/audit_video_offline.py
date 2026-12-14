#!/usr/bin/env python3
"""Static checks for Round275: HLS/DASH offline cache pipeline."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
checks: list[tuple[str, bool, str]] = []


def check(name: str, condition: bool, detail: str = "") -> None:
    checks.append((name, bool(condition), detail))


def read(rel: str) -> str:
    path = ROOT / rel
    return path.read_text(encoding="utf-8") if path.exists() else ""


offline = read("app/src/main/java/com/toolbox/allinone/media/VideoOfflineDownloads.kt")
service = read("app/src/main/java/com/toolbox/allinone/media/VideoOfflineDownloadService.kt")
download = read("app/src/main/java/com/toolbox/allinone/media/VideoDownload.kt")
queue = read("app/src/main/java/com/toolbox/allinone/media/VideoDownloadQueue.kt")
screen = read("app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt")
manifest = read("app/src/main/AndroidManifest.xml")

check("离线缓存器存在", bool(offline), "VideoOfflineDownloads.kt")
check("使用 DownloadManager", "DownloadManager(" in offline and "downloadManager" in offline)
check("使用 DownloadHelper", "DownloadHelper.forMediaItem" in offline and "getDownloadRequest" in offline)
check("使用 SimpleCache", "SimpleCache(" in offline and "NoOpCacheEvictor" in offline)
check("使用 DownloadService", "DownloadService.sendAddDownload" in offline and "sendRemoveDownload" in offline)
check("清单 MIME 映射", "application/x-mpegURL" in offline and "application/dash+xml" in offline)
check("离线播放源", "DownloadHelper.createMediaSource" in offline and "CacheDataSource.Factory" in offline)
check("离线协议", 'SCHEME = "offline://"' in offline)
check("请求头按 origin 复用", "headersByOrigin" in offline and "withRequestHeaders" in offline)

check("前台服务存在", bool(service), "VideoOfflineDownloadService.kt")
check("通知渠道", "DownloadNotificationHelper" in service and "createNotificationChannel" in service)
check("服务注册", 'android:name=".media.VideoOfflineDownloadService"' in manifest)
check("服务私有", 'android:exported="false"' in manifest.split('android:name=".media.VideoOfflineDownloadService"', 1)[-1][:220])
check("前台类型", 'android:foregroundServiceType="dataSync"' in manifest.split('android:name=".media.VideoOfflineDownloadService"', 1)[-1][:220])

check("单文件下载仍拒绝清单", "HLS/DASH 清单请使用离线缓存下载" in download)
check("清单识别函数", "fun isManifestVideoUrl" in download)
check("队列任务带 kind", "KIND_OFFLINE" in queue and "offlineId" in queue)
check("队列读回真实状态", "Download.STATE_COMPLETED" in queue and "downloadIndex" in offline)
check("队列刷新离线状态", "VideoOfflineDownloads.states" in queue)
check("取消清理缓存", "VideoOfflineDownloads.remove(context, task.offlineId)" in queue)
check("移除清理缓存", "removeFromCache" in queue)
check("播放页识别离线 URI", "VideoOfflineDownloads.SCHEME" in screen and "createMediaSource" in screen)
check("下载入口分流", "isManifestVideoUrl(target.url)" in screen and "VideoOfflineDownloads.enqueue" in screen)
check("旧文案已移除", "HLS/DASH 暂不进入离线队列" not in queue)
check("新文案明确私有缓存", "应用私有空间" in queue)

failed = [name for name, ok, _ in checks if not ok]
for name, ok, detail in checks:
    print(f"{'PASS' if ok else 'FAIL'}  {name}{(' · ' + detail) if detail else ''}")
print(f"\n{len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    print("FAILED: " + ", ".join(failed))
    sys.exit(1)
