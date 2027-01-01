from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
cloud = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderCloudBookSource.kt").read_text(encoding="utf-8")

all_start = cloud.index("fun cancelBatchImport()")
all_end = cloud.index("LaunchedEffect(Unit)", all_start)
batch_block = cloud[all_start:all_end]

checks = {
    "批量导入保存独立 Job 并提供取消函数": all(x in cloud for x in [
        "var batchJob by remember { mutableStateOf<Job?>(null) }",
        "fun cancelBatchImport() {",
        "val job = batchJob ?: return",
        "job.cancel()",
    ]),
    "取消后立即清空批次状态并提示已取消": all(x in batch_block for x in [
        "batchJob = null",
        "batchProgress = null",
        'actionError = "已取消一键导入"',
    ]),
    "批量协程懒启动，先登记 Job 再执行避免身份竞争": all(x in batch_block for x in [
        "scope.launch(start = CoroutineStart.LAZY)",
        "val myJob = currentCoroutineContext()[Job]",
        "batchJob = job",
        "job.start()",
    ]),
    "取消信号不会被逐条失败 catch 吞掉并继续跑完": (
        "catch (cancelled: CancellationException)" in batch_block
        and "throw cancelled" in batch_block
        and batch_block.index("catch (cancelled: CancellationException)") < batch_block.index("failed++")
    ),
    "批量循环与关键请求之间持续检查协程活跃": batch_block.count("ensureActive()") >= 6,
    "旧批次取消后不能再覆盖进度或触发预览": (
        batch_block.count("batchJob === myJob") >= 8
        and "if (batchJob === myJob) batchProgress = index + 1 to items.size" in batch_block
        and "if (batchJob === myJob) onPreviewReady(text, preview)" in batch_block
        and "if (batchJob === myJob) {\n                    batchJob = null\n                    batchProgress = null\n                }" in batch_block
    ),
    "批量中显示可点的取消一键导入按钮": all(x in cloud for x in [
        "if (currentBatch != null) {",
        "onClick = { cancelBatchImport() },",
        "enabled = batchJob != null,",
        'Text("取消一键导入", maxLines = 1)',
    ]),
    "批量中关闭按钮改为取消并关闭": all(x in cloud for x in [
        "val batchRunning = batchProgress != null",
        "enabled = importingId == null,",
        "if (batchRunning) cancelBatchImport()",
        "onDismiss()",
        'Text(if (batchRunning) "取消并关闭" else "关闭")',
    ]),
    "探活阶段取消仍走探活取消异常并结束批次": (
        'catch (cancelled: GithubAccelProbeCancelledException)' in batch_block
        and "if (batchJob === myJob) actionError = \"已取消一键导入\"" in batch_block
    ),
}

for label, ok in checks.items():
    print(("PASS" if ok else "FAIL") + "  " + label)
passed = sum(checks.values())
print(f"{passed}/{len(checks)} Round v53 cloud book source batch cancel assertions passed.")
raise SystemExit(0 if passed == len(checks) else 1)
