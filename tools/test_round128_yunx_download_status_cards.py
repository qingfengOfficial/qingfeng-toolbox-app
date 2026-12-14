#!/usr/bin/env python3
from pathlib import Path

root = Path(__file__).resolve().parents[1]
download = (root / "feature-yunx/src/main/kotlin/com/yunx/app/ui/screens/DownloadScreen.kt").read_text(encoding="utf-8")
entity = (root / "feature-yunx/src/main/kotlin/com/yunx/app/data/db/DownloadTaskEntity.kt").read_text(encoding="utf-8")
app_version = (root / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt").read_text(encoding="utf-8")
checks = {
    "root task cards receive embedded mode": "DownloadTaskCard(" in download and "embeddedInToolbox = embeddedInToolbox" in download,
    "folder groups receive embedded mode": "FolderDownloadGroup(" in download and "onOpenDebug = { debugTaskId = it },\n                                embeddedInToolbox = embeddedInToolbox" in download,
    "folder subtask rows inherit embedded styling": "onOpenDebug = onOpenDebug,\n                                embeddedInToolbox = embeddedInToolbox" in download and "private fun DownloadSubTaskRow" in download,
    "status badge distinguishes pending": "status == DownloadTaskEntity.STATUS_PENDING" in download,
    "status badge distinguishes downloading": "status == DownloadTaskEntity.STATUS_DOWNLOADING" in download,
    "status badge distinguishes paused": "status == DownloadTaskEntity.STATUS_PAUSED" in download,
    "status badge distinguishes completed": "status == DownloadTaskEntity.STATUS_COMPLETED" in download,
    "status badge distinguishes failure": "MaterialTheme.colorScheme.errorContainer" in download,
    "merge state gets explicit label": "stringResource(R.string.dl_status_merging)" in download,
    "computed progress is bounded": "(fraction * 100).toInt().coerceIn(0, 100)" in download,
    "pause resume retry and delete callbacks remain": all(x in download for x in ["onPause = { viewModel.pause(task.id) }", "onResume = { viewModel.resume(task.id) }", "onRedownload = { viewModel.redownload(task) }", "onRemove = { pendingDelete = task }"]),
    "download entity has no Round128 field changes": all(x in entity for x in ["val url: String", "val fileName: String", "val status: Int", "const val STATUS_COMPLETED = 3"]),
    "announcement updated to Round128": "v2_3_round128_yunx_download_status_cards_2026_12_02" in app_version and "YunX 下载任务状态与进度卡片优化" in app_version,
}
for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + " " + name)
assert all(checks.values()), "Round128 download UI contract failed"
print(f"Round128 contract: {sum(checks.values())}/{len(checks)}")
