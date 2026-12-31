#!/usr/bin/env python3
"""Round v42 静态回归：文件快传视觉增强与已接收文件打开/分享/再发送闭环。"""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
SHOT = ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/FileShareShowcaseScreenshotTest.kt"

def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")

checks = []
def check(name: str, cond: bool):
    checks.append((name, bool(cond)))

service = read(APP / "filetools/LanShareService.kt")
server = read(APP / "filetools/direct/DirectServer.kt")
actions = read(APP / "filetools/TransferFileActions.kt")
ui = read(APP / "filetools/FileShareUi.kt")
screen = read(APP / "filetools/FileShareScreen.kt")
shot = read(SHOT)
version = read(APP / "core/AppVersion.kt")

# 传输结果模型与回调
for token in ["val savedUri: String = \"\"", "val sourceUri: String = \"\"", "val mimeType: String = \"\"",
              "val direction: String = DIRECTION_RECEIVED", "val peerName: String = \"\"",
              "val relativeFolder: String = \"\"", "val timestamp: Long = 0L",
              "const val DIRECTION_RECEIVED", "const val DIRECTION_SENT"]:
    check(f"TransferResult 字段 {token[:28]}", token in service)
check("接收回调记录保存 URI/MIME/对端/目录", "savedUri = savedUri" in service and "mimeType = mimeType" in service and "peerName = senderName" in service and "relativeFolder = relativeFolder" in service)
check("发送结果记录源 URI 与方向", "sourceUri = file.uri?.toString().orEmpty()" in service and "direction = DIRECTION_SENT" in service)
check("发送失败按文件落历史并保留源 URI", "files.map { file ->" in service and "sourceUri = file.uri?.toString().orEmpty()" in service)
check("DirectServer 回调扩展保存结果参数", "fun onFileReceived(fileName: String, bytes: Long, savedUri: String, mimeType: String, senderName: String, relativeFolder: String)" in server)
check("DirectServer 调用传入 MIME/发送方/目录", "savedUri = uri.toString()" in server and "mimeType = file.mimeType" in server and "senderName = senderName" in server and "relativeFolder = DirectProtocol.safeFolder(file.folder).orEmpty()" in server)

# 文件动作
check("TransferFileActions 打开与系统分享", "fun open(" in actions and "fun share(" in actions)
check("打开使用 ACTION_VIEW 并授权读", "Intent.ACTION_VIEW" in actions and "setDataAndType(uri, resolveMime(name, mimeType))" in actions and "FLAG_GRANT_READ_URI_PERMISSION" in actions)
check("打开/分享携带 ClipData 授权", actions.count("ClipData.newUri(") >= 2)
check("分享使用 ACTION_SEND/chooser 与 EXTRA_STREAM", "Intent.ACTION_SEND" in actions and "Intent.createChooser(" in actions and "Intent.EXTRA_STREAM" in actions)
check("MIME 兜底解析扩展名与 octet-stream", 'clean == "application/octet-stream"' in actions and "getMimeTypeFromExtension(extension)" in actions)
check("无查看应用/无权限给出中文错误", "没有可打开此文件的应用" in actions and "没有权限访问该文件" in actions)

# 快传 UI 组件
for fn in ["ShareHeroCard", "ShareProtocolStrip", "ShareTabSelector", "ShareSectionCard", "FileTypeBadge",
           "ShareSelectedFileRow", "ShareFolderSummaryRow", "ShareEmptyHint", "ShareDeviceRow",
           "ShareHistoryFilterRow", "ShareHistoryRow", "ReceivedFileCard", "ShareReceivePanel"]:
    check(f"组件存在：{fn}", f"fun {fn}(" in ui)
check("历史筛选支持 全部/接收/发送/失败", 'ALL("全部")' in ui and 'RECEIVED("已接收")' in ui and 'SENT("已发送")' in ui and 'FAILED("失败")' in ui)
check("筛选胶囊短标签并计数", 'filter.label.removePrefix("已")' in ui and 'Text("${filter.label.removePrefix("已")} $count")' in ui)
check("进度组件保留波浪进度与加载态", "QfWavyProgress(" in ui and "QfWavyLoadingProgress(" in ui)
check("历史卡片区分方向与打开/分享/再发送", "HistoryBadge" in ui and 'ShareActionButton("打开"' in ui and 'ShareActionButton("分享"' in ui and 'ShareActionButton("再发送"' in ui)
check("接收面板展示最近接收文件动作", "ReceivedFileCard(" in ui and "onOpenReceived" in ui and "onShareReceived" in ui and "onResendReceived" in ui)
check("保存位置与时间辅助函数", "fun LanShareService.TransferResult.savedLocationLabel()" in ui and "fun formatShareTimestamp(" in ui and "fun LanShareService.TransferResult.resendUri()" in ui)

# 快传页面接线
check("页面接入打开/分享/再发送/清空", "fun openFile(" in screen and "fun shareFile(" in screen and "fun resendFile(" in screen and "fun clearHistory(" in screen)
check("已接收文件 URI 授权持久化", "takePersistableUriPermission" in screen)
check("历史保留 50 条", "private const val MAX_SHARE_HISTORY = 50" in screen)
check("发送/接收历史写入截断 50", screen.count(".take(MAX_SHARE_HISTORY)") >= 3 and "minOf(array.length(), MAX_SHARE_HISTORY)" in screen)
check("旧版已接收校验记录兼容解析", 'message.startsWith("已接收并校验：")' in screen and 'legacyReceivedUri' in screen)
check("历史序列化新字段", all(f'put("{k}"' in screen for k in ["savedUri", "sourceUri", "mimeType", "direction", "peerName", "relativeFolder", "timestamp"]))
check("接收计数只在成功时累加", "if (result.success) receivedCount++" in screen)
check("历史筛选与清空确认框", "filteredHistory" in screen and "showClearHistoryConfirm" in screen and "清空传输记录？" in screen)
check("文件元数据后台预取且选中行不逐次 IPC", "metaMap[uri] ?: ShareMeta(" in screen and "mimeType.ifBlank { \"application/octet-stream\" }" in screen and "withContext(Dispatchers.IO)" in screen)
check("列表选中行不再在组合期 getType", "mimeType = context.contentResolver.getType(uri)" not in screen)

# 预览与版本
check("新增三张快传预览函数", all(f"fun {n}(" in shot for n in ["FileShareSendShowcaseScreenshot", "FileShareReceiveShowcaseScreenshot", "FileShareHistoryShowcaseScreenshot"]))
check("预览不含失效导入", "SafeProgressPreview" not in shot)
check("版本冻结 2.6 / 26", 'NAME = "2.6"' in version and "CODE = 26" in version)
ann = version[version.index("val ANNOUNCEMENTS = listOf("):]
check("新增快传公告并置顶", 'id = "v2_6_file_share_2026_12_19"' in ann and ann.index('v2_6_file_share_2026_12_19') < ann.index('v2_6_weather_music_accounts_2026_12_19') and "清风快传视觉与已收文件分享" in version)

passed = sum(1 for _, ok in checks if ok)
for name, ok in checks:
    print(("PASS " if ok else "FAIL ") + name)
print(f"\n{passed}/{len(checks)} passed")
sys.exit(0 if passed == len(checks) else 1)
