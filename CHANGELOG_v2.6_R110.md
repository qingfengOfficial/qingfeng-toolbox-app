# CHANGELOG v2.6 R110 · GitHub 加速下载独立成功能 + 本地更新包

日期：2026-12-26
版本：v2.6 / versionCode 26（不变）
本轮三件事：① 把 GitHub 加速下载抽成可复用功能层；② 软件更新改成「先探活最快线路再下载」；③ 新增本地更新包，网站更新降为附属渠道。

## 1. GitHub 加速下载独立成功能（`update/GithubAccel.kt`，新增）

原来「前缀 + 原址」这套逻辑散在两处：`Updater.downloadSources()` 管更新包，`MusicCloudSources.candidateUrls()` 又抄了一遍。本轮合成一层：

```kotlin
data class AccelRoute(label, url, accelerated, latencyMs, probed, failure)
object GithubAccel {
    fun isAccelerable(url): Boolean          // raw.githubusercontent / github.com / release-assets / api.github.com …
    fun candidates(rawUrl): List<AccelRoute> // 6 条前缀 + 官方直连；非 GitHub 地址原样
    suspend fun rank(rawUrl, force): List<AccelRoute>   // 并发探活 → 最快优先，缓存 10 分钟
    suspend fun orderedUrls(rawUrl, force)
    suspend fun orderedDownloadSources(rawUrl, force)   // 给 UpdateDownloader 用
    fun cachedOrder(rawUrl): List<String>?              // 只读缓存，给限额敏感的 API 用
    fun legacySources(rawUrl)                // 不探活的固定顺序（展示/兜底）
    fun invalidate(rawUrl?)
}
```

探活细节：

- 每条线路发 `Range: bytes=0-1023` 的 GET，读到首包即计时（建连 2s / 读 4s 上限）；
- 200/206 且真读到字节才算可用 —— 只判 200 不够，有的代理会先 200 再返登录页/错误页；
- 429 / 403 / 404 / 空响应标记 `failure` 并排到末尾（**不剔除**，弱网下仍有机会）；
- 排序：可用按 `latencyMs` 升序 → 不可用（加速优先于直连）；
- 缓存 key 是原始 URL，10 分钟内复用；`invalidate()` 可手动清。

## 2. 软件更新改成「先探活再下载」

| 位置 | 改动 |
| --- | --- |
| `Updater.downloadSources()` | 改为 `GithubAccel.legacySources()`，保持旧签名 |
| `Updater.orderedDownloadSources(info, force)` | 新增，探活排序后的线路 |
| `Updater.fetchLatest()` | 优先用 `GithubAccel.cachedOrder(API_LATEST)`（已缓存则按最快线路请求 API），无缓存按原顺序。**有意不主动探活 API**：未认证限额 60 次/小时，探活一轮就是 7 个请求 |
| `UpdateDownloader.download()` | 下载前先发一条 `PREPARING`（"正在探测加速线路，选最快的一条…"），随后用 `orderedDownloadSources` 的线路顺序下载 |
| `UpdateDownloadController.start()` | 状态文案改为「正在探测加速线路…」/「发现断点，正在探测最快线路后续传…」 |
| `AutoUpdateDialog` | 加速卡文案改为「并发探活 6 条 + 官方直连，按最快下载，失败换下一条」，并提示本地包可优先 |

断点续传、Range 校验、签名校验（`UpdateApkVerifier`）、429/403 中文报错全部保持原样，只换线路选择策略。

## 3. 云端音源复用同一层（`media/MusicCloudSources.kt`）

- `candidateUrls()` → `GithubAccel.candidates()` 平铺去重（固定顺序）；
- 新增 `orderedUrls()` → `GithubAccel.orderedUrls()`（探活最快优先）；
- `install()` 改用 `orderedUrls()`，失败时把前 3 条线路的错误拼进提示；
- 面板文案改为「先探活加速线路选最快的，失败再换下一条、最后官方直连」。

这样「软件更新」和「云端音源」共用一张线路表，以后加/删前缀只改 `Updater.ACCEL_MIRRORS` 一处。

## 4. 本地更新包（`update/LocalUpdate.kt` + `update/LocalUpdateDialog.kt`，新增）

定位：**本地优先，网站更新作为附属渠道**。

- 扫描三处：应用更新缓存 `files/updates`、导入目录 `files/local_updates`、外部私有目录 `Android/data/<包名>/files/qingfeng-updates`；老权限下额外尝试 `Download/qingfeng-updates`，读不到就静默跳过。
- 解析：`PackageManager.getPackageArchiveInfo(path, GET_SIGNING_CERTIFICATES)` 读包内 `versionCode/versionName/签名`，再与已安装版本比较，得到 `NEWER / SAME / OLDER / FOREIGN`。
- 只放行「同包名 + 同签名」；`FOREIGN` 直接不显示安装按钮，避免被引导装错包。签名取不到时按放行处理，最终由系统安装器判定。
- 手选文件走 `ActivityResultContracts.OpenDocument()`，内容复制进 `files/local_updates` 后再解析（`content://` 不能直接给 `PackageManager` 读）。
- 安装：`FileProvider` + `ACTION_VIEW` + `application/vnd.android.package-archive`，与既有更新安装流程同一套；未授权时跳系统「安装未知应用」设置页。
- 不申请静默安装、不加新权限、不做后台自动替换。

UI 入口：

- 设置 → **本地更新包**（新条目）：列表显示包名文件、版本、大小、来源、状态（可更新 / 同版本可重装 / 旧于当前 / 不是本应用安装包），支持刷新、选择文件、安装。
- 设置 → **检查更新（网站 · 附属渠道）**：原检查更新逻辑保留，文案标明附属。
- 关于页「更新通道」改为「本地更新包优先；网站 GitHub Releases 为附属渠道」，并新增「加速下载」说明行。

## 5. 实测（非真机）

用与 `GithubAccel.rank()` 同规则的 Python 探针（`/home/user/.cache/qingfeng-r110/probe_accel.py`）并发探测同一条脚本地址：

```
OK   官方直连                  640 ms
OK   gh-proxy.com             867 ms
OK   ghproxy.net             1456 ms
OK   gh-proxy.org            1703 ms
OK   tvv.tw                  1811 ms
OK   gh.monlor.com           2395 ms
DEAD ghfile.geekertao.top     429
下载尝试顺序：官方直连 -> gh-proxy.com -> ghproxy.net -> gh-proxy.org -> tvv.tw -> gh.monlor.com -> ghfile.geekertao.top
```

结论：固定「前缀优先」在本机会多绕 200ms–1.7s；探活后顺序会变，也确实跳过了 429 的那条。反过来在直连被封的网络里，探活会把可用前缀排到最前 —— 这正是本轮要的行为。

## 6. 验证

- `python3 tools/test_round340_accel_local_update.py`：加速层/更新接线/本地更新/设置页/文档一致性断言，含线路排序与版本比较的 Python 镜像。
- `python3 tools/test_round339_cloud_sources.py`：R109 断言按新实现更新（`GithubAccel` 委托、8 条候选顺序）。
- `tools/test_round325`–`test_round337` 全 PASS。

## 7. 边界与未做

- **未运行 Gradle**（未获「允许编译」）：没有编译、装机与真机截图；探活排序、APK 安装、FileProvider 授权都需真机确认。
- 未做「下载中自动换更快线路」（会打断断点续传）；只做「开始前选一次最快」。
- 未做本地包的签名指纹持久化白名单；当前用系统签名比对。
- 未做本地目录自动监听（需用户点刷新/重开面板）。
- 未新增依赖 / 权限 / Service / 工具（仍 125 项），`versionCode 26` / `versionName "2.6"` 不变。
