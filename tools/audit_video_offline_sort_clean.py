#!/usr/bin/env python3
"""Static checks for Round277: offline queue sort, batch cleanup, cache usage."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
checks: list[tuple[str, bool, str]] = []


def check(name: str, condition: bool, detail: str = "") -> None:
    checks.append((name, bool(condition), detail))


def read(rel: str) -> str:
    path = ROOT / rel
    return path.read_text(encoding="utf-8") if path.exists() else ""


queue = read("app/src/main/java/com/toolbox/allinone/media/VideoDownloadQueue.kt")
screen = read("app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt")
offline = read("app/src/main/java/com/toolbox/allinone/media/VideoOfflineDownloads.kt")

check("刷新结果含缓存占用", "val offlineCacheBytes: Long = 0L" in queue)
check("刷新读取缓存占用", "VideoOfflineDownloads.cacheSizeBytes(context)" in queue)
check("缓存大小方法", "fun cacheSizeBytes(context: Context): Long" in offline)
check("缓存目录不存在返回 0", "CACHE_DIR).exists()) 0L" in offline)
check("缓存空间读取", "cache(context).cacheSpace" in offline)

check("三种排序枚举", "enum class DownloadSort { NEWEST, LARGEST, STATUS }" in queue)
check("最新排序", "DownloadSort.NEWEST -> tasks.sortedByDescending { it.createdAt }" in queue)
check("最大排序", "DownloadSort.LARGEST -> tasks.sortedWith" in queue and "compareByDescending<VideoDownloadTask> { it.totalBytes }" in queue)
check("状态排序", "DownloadSort.STATUS -> tasks.sortedWith" in queue and "downloadStatusRank(it)" in queue)
check("状态优先级", "STATE_RUNNING -> 0" in queue and "STATE_DONE -> 4" in queue)
check("排序只用于展示", "val orderedTasks = when (sortMode)" in queue and "orderedTasks.take(8)" in queue)
check("排序芯片", 'Text("最新")' in queue and 'Text("最大")' in queue and 'Text("状态")' in queue)
check("不改 Store 顺序", "tasks.sorted" in queue and "VideoDownloadStore.save" not in queue.split("val orderedTasks", 1)[1][:500])

check("批量清理函数", "fun clearFinishedVideoDownloads(context: Context): List<VideoDownloadTask>" in queue)
check("只清完成失败", "STATE_DONE || it.state == VideoDownloadTask.STATE_FAILED" in queue)
check("不删进行中", "filterNot { it.downloadId in finishedIds }" in queue)
check("离线清理缓存", "clearFinishedVideoDownloads" in queue and "VideoOfflineDownloads.removeFromCache" in queue)
check("单文件只删记录", "单文件不会删除 Download/清风工具箱/video 中的文件" in queue)
check("清理按钮计数", 'Text("清理完成/失败 $finishedCount")' in queue)
check("清理确认框", "清理已完成/失败任务？" in queue)
check("确认后回调", "onClearFinished()" in queue)
check("空完成不显示", "if (finishedCount > 0)" in queue)
check("页面清理函数", "fun clearFinishedDownloads()" in screen)
check("页面调用批量清理", "clearFinishedVideoDownloads(context)" in screen)
check("页面传入缓存占用", "offlineCacheBytes = offlineCacheBytes" in screen)
check("页面传入清理回调", "onClearFinished = ::clearFinishedDownloads" in screen)
check("取消后同步缓存", "offlineCacheBytes = refreshed.offlineCacheBytes" in screen)
check("标题显示缓存占用", 'append(" · 缓存 ${formatDownloadBytes(offlineCacheBytes)}")' in queue)
check("无清单显示片库说明", 'append(" · 完成后自动加入本地片库")' in queue)

failed = [name for name, ok, _ in checks if not ok]
for name, ok, detail in checks:
    print(f"{'PASS' if ok else 'FAIL'}  {name}{(' · ' + detail) if detail else ''}")
print(f"\n{len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    print("FAILED: " + ", ".join(failed))
    sys.exit(1)
