from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/toolbox/allinone"
reader = SRC / "reader"
media = SRC / "media"

cloud = (reader / "ReaderCloudBookSource.kt").read_text(encoding="utf-8")
hub = (reader / "ReaderHubScreen.kt").read_text(encoding="utf-8")
repo = (reader / "ReaderBookSourceRepository.kt").read_text(encoding="utf-8")
accel_helper = (reader / "ReaderBookSourceAccelImport.kt").read_text(encoding="utf-8")
video = (media / "VideoSourceImportSheet.kt").read_text(encoding="utf-8")
music_eco = (media / "MusicEcosystemSheet.kt").read_text(encoding="utf-8")
music_store = (media / "MusicSourceStore.kt").read_text(encoding="utf-8")

text_slot = cloud[cloud.index("        text = {"):cloud.index("        confirmButton = {")]

checks = {
    "云端书源弹窗内容可滚动且不再裁掉底部": (
        "verticalScroll(rememberScrollState())" in text_slot
        and "heightIn(max = 480.dp)" in text_slot
        and "LazyColumn" not in cloud
        and "height(240.dp)" not in cloud
    ),
    "云端书源列表改为完整卡片列，不再固定 240dp 视口": all(x in cloud for x in [
        "data.items.forEach { item ->",
        "key(item.id) {",
        "ReaderCloudBookSourceRow(",
    ]) and "Box(Modifier.fillMaxWidth().height(240.dp))" not in cloud,
    "加载/空态/错误态不再用 fillMaxSize 撑无限滚动容器": (
        "fillMaxSize" not in cloud
        and "Modifier.fillMaxWidth().padding(vertical = 28.dp)" in cloud
        and "Modifier.fillMaxWidth().padding(vertical = 20.dp)" in cloud
    ),
    "云端单条导入与一键导入都会先弹线路探活弹窗": (
        cloud.count("probeCloudBookSourceRoute(") >= 3
        and cloud.count("GithubAccelProbeHub.probeWithDialog(") == 1
        and "title = \"云端书源加速线路\"" in cloud
        and "holdMs = 900L" in cloud
    ),
    "云端导入取消探活会提示取消且不继续请求": (
        cloud.count("catch (cancelled: GithubAccelProbeCancelledException)") == 2
        and "\"已取消读取云端书源\"" in cloud
        and "\"已取消一键导入\"" in cloud
    ),
    "云端导出取消协程会继续向上抛出": (
        cloud.count("catch (cancelled: kotlinx.coroutines.CancellationException)") + cloud.count("catch (cancelled: CancellationException)") >= 3
        and cloud.count("throw cancelled") >= 3
    ),
    "书源 URL 导入会对 GitHub 链接弹加速探活弹窗": all(x in accel_helper for x in [
        "GithubAccel.isAccelerable(target)",
        "GithubAccelProbeHub.probeWithDialog(",
        "title = title,",
        "subtitle = subtitle,",
        "actionHint = \"即将开始导入书源；如需中止请点右侧「取消」。\"",
        "GithubAccelProbeCancelledException",
        "ReaderBookSourceImportCancelledException",
        "repository.fetchImportTextFromUrl(target, preferredUrls = preferred)",
    ]),
    "书源 GitHub 文件页会转 raw 后再探测与拉取": all(x in accel_helper for x in [
        "raw.githubusercontent.com",
        "(?:blob|raw)",
        "normalizeReaderBookSourceGithubUrl",
    ]) and "val target = normalizeReaderBookSourceGithubUrl(address)" in repo,
    "书源 URL 导入弹窗接线加速读取并区分取消提示": (
        "fetchBookSourceTextFromUrlWithAccel(bookSourceRepository, sourceImportUrl)" in hub
        and "catch (cancelled: ReaderBookSourceImportCancelledException)" in hub
        and "\"已取消导入书源\"" in hub
    ),
    "书源仓库按加速排序线路优先拉取再回退原地址与镜像": (
        "suspend fun fetchImportTextFromUrl(address: String, preferredUrls: List<String> = emptyList())" in repo
        and "(preferred.asSequence() + sequenceOf(target) + mirrorCandidates(target)).distinct().toList()" in repo
    ),
    "视频在线导入 GitHub 链接会弹加速探活弹窗": all(x in video for x in [
        "GithubAccel.isAccelerable(it)",
        "GithubAccelProbeHub.probeWithDialog(",
        "title = \"视频源加速线路\"",
        "fetchVideoSourceFromUrl(rawUrl, preferred)",
        "preferredUrls: List<String> = emptyList()",
    ]),
    "音乐从链接导入 GitHub 链接会弹加速探活弹窗并优先使用排序线路": all(x in music_eco for x in [
        "GithubAccel.isAccelerable(probeUrl)",
        "GithubAccelProbeHub.probeWithDialog(",
        "title = \"音乐源加速线路\"",
        "MusicSourceStore.fetchUrlText(rawUrl, preferred)",
    ]) and "suspend fun fetchUrlText(url: String, preferredUrls: List<String> = emptyList())" in music_store,
    "音乐 URL 拉取按优先线路逐个尝试并保留失败信息": (
        "for (candidate in candidates)" in music_store
        and "val result = fetchUrlTextOnce(candidate)" in music_store
        and "java.net.URL(encodeUrlForRequest(url))" in music_store
    ),
}

for label, ok in checks.items():
    print(("PASS" if ok else "FAIL") + "  " + label)
passed = sum(checks.values())
print(f"{passed}/{len(checks)} Round v51 cloud book source layout / GitHub accel assertions passed.")
raise SystemExit(0 if passed == len(checks) else 1)
