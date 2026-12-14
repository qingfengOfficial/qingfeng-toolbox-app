#!/usr/bin/env python3
"""Static checks for Round276: video offline task details, speed/ETA, pause-all."""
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

check("任务含速度字段", "val bytesPerSecond: Long" in queue)
check("任务含剩余时间字段", "val etaSeconds: Long" in queue)
check("速度字段持久化", 'put("bytesPerSecond"' in queue and 'optLong("bytesPerSecond"' in queue)
check("剩余时间持久化", 'put("etaSeconds"' in queue and 'optLong("etaSeconds"' in queue)
check("刷新时计算速度", "deltaBytes" in queue and "elapsedSeconds" in queue)
check("刷新时计算 ETA", "remainingBytes" in queue and "etaSeconds = eta" in queue)
check("首次刷新不报假速度", "elapsedSeconds >= 1.0" in queue and "deltaBytes > 0L" in queue)
check("速度只在运行态计算", "task.state == VideoDownloadTask.STATE_RUNNING" in queue)
check("旧时间戳保护", "it.updatedAt > 0L" in queue)
check("行内显示速度", "task.bytesPerSecond" in queue and "formatDownloadBytes(task.bytesPerSecond)" in queue)
check("行内显示剩余时间", "task.etaSeconds" in queue and "formatEta(task.etaSeconds)" in queue)
check("ETA 格式化", "private fun formatEta" in queue and "小时" in queue)

check("详情弹窗", "AlertDialog(" in queue and "离线任务详情" in queue)
check("详情类型", "HLS/DASH 离线缓存" in queue and "单文件下载" in queue)
check("详情进度", 'DownloadDetailLine("进度"' in queue)
check("详情速度", 'DownloadDetailLine(\n                        "速度"' in queue)
check("详情剩余时间", 'DownloadDetailLine(\n                        "剩余时间"' in queue)
check("详情创建时间", "SimpleDateFormat(\"yyyy-MM-dd HH:mm\"" in queue)
check("详情保存位置", 'DownloadDetailLine("保存位置"' in queue)
check("详情地址限制四行", 'DownloadDetailLine("地址", task.url.take(2048), maxLines = 4)' in queue)
check("详情错误", 'DownloadDetailLine("错误"' in queue)
check("复制地址", "ClipboardManager" in queue and "复制地址" in queue)
check("关闭不改任务", 'TextButton(onClick = { detailTask = null }) { Text("关闭") }' in queue)
check("完成可播放", 'Text("播放")' in queue and "onPlay(task)" in queue)
check("进行中可取消", 'Text("取消任务")' in queue and "onCancel(task)" in queue)
check("失败可移除", 'Text("移除记录")' in queue and "onRemove(task)" in queue)

check("暂停全部方法", "fun pauseAll(context: Context)" in offline)
check("继续全部方法", "fun resumeAll(context: Context)" in offline)
check("暂停调用 Media3", "sendPauseDownloads" in offline and "VideoOfflineDownloadService::class.java" in offline)
check("继续调用 Media3", "sendResumeDownloads" in offline and "VideoOfflineDownloadService::class.java" in offline)
check("按钮暂停全部清单", 'Text("暂停全部清单")' in queue and "onPauseAll" in queue)
check("按钮继续全部清单", 'Text("继续全部清单")' in queue and "onResumeAll" in queue)
check("只对清单任务显示", "offlineTasks.isNotEmpty()" in queue and "KIND_OFFLINE" in queue)
check("页面接入暂停回调", "onPauseAll = ::pauseAllOfflineDownloads" in screen)
check("页面接入恢复回调", "onResumeAll = ::resumeAllOfflineDownloads" in screen)
check("页面暂停状态反馈", "已暂停全部 HLS/DASH 清单缓存" in screen)
check("页面恢复状态反馈", "已继续全部 HLS/DASH 清单缓存" in screen)
check("不伪造单任务暂停", "单任务暂停" in queue or "没有单任务暂停" in queue or "全局" in queue)

failed = [name for name, ok, _ in checks if not ok]
for name, ok, detail in checks:
    print(f"{'PASS' if ok else 'FAIL'}  {name}{(' · ' + detail) if detail else ''}")
print(f"\n{len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    print("FAILED: " + ", ".join(failed))
    sys.exit(1)
