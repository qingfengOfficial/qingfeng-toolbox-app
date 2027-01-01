from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/toolbox/allinone/media"

music = (SRC / "MusicSourcePrompt.kt").read_text(encoding="utf-8")
video = (SRC / "VideoCloudSourcesUi.kt").read_text(encoding="utf-8")
video_prompt = video[video.index("fun VideoSourcePromptDialog("):video.index("private fun VideoCloudPickRow(")]

checks = {
    "音乐源检测弹窗保存批量 Job 并可取消": all(x in music for x in [
        "var busyJob by remember { mutableStateOf<Job?>(null) }",
        "fun cancelFetch() {",
        "busyJob = null",
        "busy = false",
        'result = "已取消获取"',
        "job.cancel()",
    ]),
    "音乐源弹窗懒启动协程并做批次身份守卫": all(x in music for x in [
        "scope.launch(start = CoroutineStart.LAZY)",
        "val myJob = currentCoroutineContext()[Job]",
        "busyJob = job",
        "job.start()",
        "if (busyJob === myJob)",
    ]),
    "音乐源弹窗逐条获取检查协程活跃且透传取消": (
        music.count("ensureActive()") >= 4
        and music.index("catch (cancelled: CancellationException)") < music.index("catch (error: Exception)")
        and "throw cancelled" in music
    ),
    "音乐源弹窗获取中按钮变为取消获取": all(x in music for x in [
        "正在从云端获取，可随时取消…",
        "if (busy) {\n                        cancelFetch()",
        'Text(if (busy) "取消获取" else "稍后")',
    ]),
    "音乐源/影视源检测弹窗点外部空白不关闭且返回在获取中等同取消": (
        "onDismissRequest = { if (busy) cancelFetch() else onDismiss() }" in music
        and "onDismissRequest = { if (busy) cancelFetch() else onDismiss() }" in video_prompt
        and "properties = DialogProperties(dismissOnClickOutside = false)" in music
        and "properties = DialogProperties(dismissOnClickOutside = false)" in video_prompt
    ),
    "音乐源弹窗取消后旧批次不能写回结果或触发 onImported": all(x in music for x in [
        "if (busyJob === myJob) {\n                                    result = when {",
        "if (ok > 0) onImported()",
        "if (busyJob === myJob) {\n                                    busyJob = null\n                                    busy = false\n                                }",
    ]),
    "影视源检测弹窗保存批量 Job 并可取消": all(x in video_prompt for x in [
        "var busyJob by remember { mutableStateOf<Job?>(null) }",
        "fun cancelFetch() {",
        "busyJob = null",
        "busy = false",
        'result = "已取消获取"',
        "job.cancel()",
    ]),
    "影视源弹窗懒启动协程并做批次身份守卫": all(x in video_prompt for x in [
        "scope.launch(start = CoroutineStart.LAZY)",
        "val myJob = currentCoroutineContext()[Job]",
        "busyJob = job",
        "job.start()",
        "if (busyJob === myJob)",
    ]),
    "影视源弹窗逐条获取检查协程活跃且透传取消": (
        video_prompt.count("ensureActive()") >= 4
        and video_prompt.index("catch (cancelled: CancellationException)") < video_prompt.index("catch (error: Exception)")
        and "throw cancelled" in video_prompt
    ),
    "影视源弹窗获取中按钮变为取消获取": all(x in video_prompt for x in [
        "正在从云端获取，可随时取消…",
        "if (busy) {\n                        cancelFetch()",
        'if (busy) "取消获取" else "稍后"',
    ]),
    "影视源弹窗取消后旧批次不能写回结果或触发 onImported": all(x in video_prompt for x in [
        "if (busyJob === myJob) {\n                                    result = when {",
        "if (ok > 0) onImported()",
        "if (busyJob === myJob) {\n                                    busyJob = null\n                                    busy = false\n                                }",
    ]),
}

for label, ok in checks.items():
    print(("PASS" if ok else "FAIL") + "  " + label)
passed = sum(checks.values())
print(f"{passed}/{len(checks)} Round v54 source prompt cancel assertions passed.")
raise SystemExit(0 if passed == len(checks) else 1)
