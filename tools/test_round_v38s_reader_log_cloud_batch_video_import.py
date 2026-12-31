from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/toolbox/allinone"
reader = SRC / "reader"
media = SRC / "media"
log = (reader / "ReaderLog.kt").read_text(encoding="utf-8")
log_screen = (reader / "ReaderLogScreen.kt").read_text(encoding="utf-8")
hub = (reader / "ReaderHubScreen.kt").read_text(encoding="utf-8")
cloud = (reader / "ReaderCloudBookSource.kt").read_text(encoding="utf-8")
repo = (reader / "ReaderBookSourceRepository.kt").read_text(encoding="utf-8")
app = (SRC / "ToolboxApp.kt").read_text(encoding="utf-8")
video_sheet = (media / "VideoSourceImportSheet.kt").read_text(encoding="utf-8")
video_center = (media / "VideoCenterScreen.kt").read_text(encoding="utf-8")
video_bulk = (media / "VideoApiImport.kt").read_text(encoding="utf-8")
video_home = (media / "VideoApiHome.kt").read_text(encoding="utf-8")

checks = {
    "阅读日志支持持久化文件与应用启动恢复": all(x in log for x in [
        'fun init(context: Context)', 'reader.log', 'loadPersisted', 'persist(entry)', 'MAX_FILE_BYTES',
    ]) and 'ReaderLog.init(applicationContext)' in app,
    "日志开关可持久化，关闭后不再记录新日志": 'KEY_ENABLED' in log and 'putBoolean(KEY_ENABLED, value)' in log and 'if (!enabled) return' in log,
    "日志支持级别+关键词过滤与统计摘要": 'fun entries(level: Level?, query: String)' in log and 'fun summary(): String' in log and 'fun counts()' in log,
    "清空日志同时删除持久化文件": 'takeIf { file -> file.exists() }?.delete()' in log,
    "日志页支持搜索、复制单条、导出文件与清空确认": all(x in log_screen for x in [
        '搜索标签或日志内容', 'CreateDocument("text/plain")', '已导出', '已复制该条日志', '清空全部日志？', 'ReaderLog.subscribe',
    ]),
    "日志入口已从书源管理移到阅读设置": 'onOpenLog' not in hub[hub.index('private fun BookSourceManagementPage('):hub.index('private fun ReaderHubSettingsPage(')] and 'ReaderHubSettingsPage(context, onOpenLog = { showReaderLog = true })' in hub,
    "阅读设置包含日志开关、查看、清空与大小说明": all(x in hub for x in [
        '阅读日志', '记录运行日志', '查看运行日志', '清空日志', 'ReaderLog.setEnabled(it)', 'ReaderLog.clear()', '约 512 KB',
    ]),
    "云端书源支持一键导入全部（当前筛选最新 100 条，合并预览确认）": all(x in cloud for x in [
        'READER_CLOUD_BOOK_SOURCE_BATCH_MAX = 100', 'fun importAll()', '一键导入全部书源', '正在读取书源',
        'repository.cloudBookSourceImportText(item.id)', 'JSONTokener(raw)', 'onPreviewReady(text, preview)',
    ]),
    "一键导入有防重复点击与数量上限，不拉取云端全库": 'batchProgress' in cloud and 'collected.size >= target' in cloud and 'first.total > items.size' in cloud,
    "书源请求支持临时故障退避重试并写入日志": all(x in repo for x in [
        'private fun fetch(', 'return fetchOnce(', 'MAX_FETCH_RETRIES = 2', 'isRetryableFetchFailure', '请求失败将重试', 'LockSupport.parkNanos',
    ]),
    "书源链路段落带耗时与兜底标记日志": all(x in repo for x in [
        '搜索页面已下载', '搜索完成：', '书籍详情完成：', '书籍链路完成：', '通用目录兜底', '正文链路完成：', '通用正文兜底', '正文命中缓存',
    ]),
    "在线诊断输出各阶段耗时": '耗时 ${System.currentTimeMillis() - stageStartedAt}ms' in repo and '详情+目录耗时' in repo,
    "视频源导入按音乐设计提供在线/本地/粘贴三路入口": all(x in video_sheet for x in [
        'fun VideoSourceImportSheet(', '在线导入（URL / GitHub）', '本地文件', '粘贴内容', '解析粘贴内容',
        'fun looksLikePythonVideoSource(', 'fun fetchVideoSourceFromUrl(', 'videoSourceUrlCandidates',
    ]),
    "在线视频源支持 GitHub blob 转 raw 与 jsDelivr 回退": all(x in video_sheet for x in [
        'raw.githubusercontent.com', 'cdn.jsdelivr.net/gh/', '(?:blob|raw)', '4 * 1024 * 1024',
    ]),
    "统一导入面板已接入视频首页与接口管理页": all(x in video_center for x in [
        'var showSourceImporter', 'VideoSourceImportSheet(', 'onPickLocalFile', 'bulkInitialText', 'importKind = "python"',
        'onBulkImport = { showSourceImporter = true }', 'onClick = { showSourceImporter = true }', 'launch(arrayOf("*/*"))',
    ]),
    "批量导入弹窗支持预填在线/粘贴文本并区分导入预览文案": 'initialRaw: String = ""' in video_bulk and 'remember(initialRaw)' in video_bulk and '导入视频接口预览' in video_bulk,
    "视频导入预览区分 Python / 接口清单 / OVP 配置包": all(x in video_center for x in [
        'importKind = "list"', 'else "ovp"', '导入视频源预览', '不会执行配置内的脚本或请求头',
    ]),
    "视频首页导入按钮文案改为统一视频源导入": '导入视频源' in video_home and '本地文件导入（.py / .json / .zip）' in video_home and 'onBulkImport' in video_home,
}

for label, ok in checks.items():
    print(("PASS" if ok else "FAIL") + "  " + label)
passed = sum(checks.values())
print(f"{passed}/{len(checks)} Round v38s reader log / cloud batch / video import assertions passed.")
raise SystemExit(0 if passed == len(checks) else 1)
