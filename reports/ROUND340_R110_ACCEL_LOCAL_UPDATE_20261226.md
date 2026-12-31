# ROUND340 · R110 GitHub 加速下载独立成功能 + 本地更新包

- 日期：2026-12-26
- 版本：v2.6 / versionCode 26（不变）
- 工程：`/home/user/Doubao/chats/38458298403296514/src`
- 约束：未运行 Gradle；未用平台浏览器；未复制参考 APK 代码或资源；未新增依赖/权限/Service/工具
- 结论：代码级全部落地 + 静态核对 PASS + 探活逻辑实测（非真机）；真机验收待编译

## 1. 需求拆解与判定

| # | 用户要求 | 落地 | 判定 |
| --- | --- | --- | --- |
| A | 把 GitHub 加速下载做成一个功能 | 新增 `update/GithubAccel.kt`，更新与音源都改为调用它 | 完成（代码级） |
| B | 多个地址先探活最快渠道，再下载 | `rank()` 并发 Range 探活 → 按首包耗时排序 → 缓存 10 分钟；下载器用排序结果 | 完成（探针实测排序生效） |
| C | 软件更新也这样设计下载 | `download()` 先探测再下载、UI 显示线路与耗时；`fetchLatest()` 只复用已缓存排序（不为 API 主动探活，避免烧掉 60 次/小时限额） | 完成 |
| D | 增加本地软件更新版本，网站更新作为附属 | `LocalUpdate.kt` + `LocalUpdateDialog.kt`，设置页本地入口，「检查更新」标注附属渠道 | 完成 |

## 2. 代码面

### 新增

- `app/src/main/java/com/toolbox/allinone/update/GithubAccel.kt`
  - `AccelRoute(label, url, accelerated, latencyMs, probed, failure)`
  - `candidates()` / `isAccelerable()` / `rank(force)` / `orderedUrls()` / `orderedDownloadSources()` / `legacySources()` / `invalidate()`
  - 探活：`Range: bytes=0-1023`，建连 2s / 读 4s，200/206 且读到字节才算可用；429/403/404/空响应排末尾但保留
  - 缓存：`ConcurrentHashMap<url, (at, routes)>`，TTL 10 分钟
- `app/src/main/java/com/toolbox/allinone/update/LocalUpdate.kt`
  - `LocalUpdateOrigin`（更新缓存 / 外部目录 / 手选）、`LocalUpdateRelation`（NEWER/SAME/OLDER/FOREIGN）、`LocalUpdatePackage`
  - `folders()` / `scan()` / `inspectFile()` / `importUri()` / `classify()` / `currentVersionCode()` / `statusLabel()` / `install()` / `needsInstallPermission()` / `openInstallPermissionSettings()`
  - 扫描目录：`files/updates`、`files/local_updates`、`getExternalFilesDir()/qingfeng-updates`、`Download/qingfeng-updates`（读不到静默跳过）
  - 只放行同包名同签名；安装走 FileProvider + ACTION_VIEW
- `app/src/main/java/com/toolbox/allinone/update/LocalUpdateDialog.kt`
  - 列表（名称/版本/大小/来源/状态）、刷新、`OpenDocument` 选包、安装、权限引导、识别目录说明、边界提示

### 修改

- `update/Updater.kt`：`downloadSources` → `GithubAccel.legacySources`；新增 `orderedDownloadSources`；`fetchLatest` 用 `GithubAccel.cachedOrder(API_LATEST)`（无缓存则原顺序）——API 限额敏感，不在这一步探活
- `update/UpdateDownloader.kt`：`download()` 先发 PREPARING（"正在探测加速线路，选最快的一条…"）再用排序线路；controller 文案同步
- `update/AutoUpdateDialog.kt`：加速卡文案改为「并发探活 + 最快优先 + 失败换线」，并提示本地包优先
- `media/MusicCloudSources.kt`：`candidateUrls` → `GithubAccel.candidates`；新增 `orderedUrls`；`install()` 用探活顺序；文档注释改写
- `media/MusicEcosystemSheet.kt`：云端音源说明文案改为「先探活加速线路选最快的」
- `ui/screens/SettingsScreen.kt`：新增「本地更新包」入口与弹窗挂载；「检查更新」改为「检查更新（网站 · 附属渠道）」；关于页新增「加速下载」说明、更新通道改写；about 区新增「本地更新包（优先）」按钮
- `core/AppVersion.kt`：新增 R110 公告（id `v2_6_github_accel_local_update_r110_2026_12_26`），置于 R109 之上
- `ui/screens/OpenSourceScreen.kt`：新增「R110 GitHub 加速下载独立功能」分组（gh-proxy 前缀复用 / 探活排序 / 本地更新包三条）
- `README.md`：顶部新增 R110 段落，版本标题改 R110

### 未改动（刻意保留）

- `UpdateApkVerifier`（签名/版本/大小校验）、断点续传与 Content-Range 校验、`REQUEST_INSTALL_PACKAGES` 等既有权限
- `versionCode 26` / `versionName "2.6"`、工具中心 125 项、版本公告历史（R107/R109 全部保留）

## 3. 实测记录（非真机）

### 3.1 探活排序（`/home/user/.cache/qingfeng-r110/probe_accel.py`，2026-12-26）

同一脚本地址并发探测 7 条线路：

```
OK   官方直连                  640 ms
OK   gh-proxy.com             867 ms
OK   ghproxy.net             1456 ms
OK   gh-proxy.org            1703 ms
OK   tvv.tw                  1811 ms
OK   gh.monlor.com           2395 ms
DEAD ghfile.geekertao.top     429
顺序：官方直连 -> gh-proxy.com -> ghproxy.net -> gh-proxy.org -> tvv.tw -> gh.monlor.com -> ghfile.geekertao.top
```

判据：固定「前缀优先」会多绕 0.2–1.7 s，且这次直连最快；探活确实跳过了 429 线路。另一批测试（R109 记录）中 ghfile 429、其余前缀 0.95–3.13 s，说明线路快慢每天在变 —— 固定顺序不可靠。

### 3.2 探活逻辑边界

- 探活只发 1 KB Range，不消耗完整流量；对 Release 资产（会 302 到 objects.githubusercontent.com）同样可用。
- 代理返回 200 但内容为 HTML 的场景，靠「读 512 字节」与下载时的 Content-Type 检查双保险；探活不判断内容类型（会多耗流量），下载阶段才拒绝 `text/html` / `application/json`。
- 探活超时 4 s；7 条并发，最坏约 4 s 后开始下载，因此下载面板先给一条 PREPARING 文案，避免看起来卡住。

### 3.3 未能实测的部分（必须真机）

- Kotlin 侧 HTTP 探活耗时与 Android 网络栈差异；
- `getPackageArchiveInfo` 读外部目录 APK、FileProvider 授权、系统安装器跳转；
- 「安装未知应用」设置页返回后续装（复用既有 `onHostResume` 逻辑，本轮未改）。

## 4. 静态核对

`python3 tools/test_round340_accel_local_update.py` 覆盖：

1. `GithubAccel` token（`Range`、429/403、TTL、`rank`/`orderedUrls`/`orderedDownloadSources`、`ConcurrentHashMap`）
2. `Updater` 委托（`legacySources`、`orderedDownloadSources`、`fetchLatest` 中 `GithubAccel.orderedUrls(API_LATEST)`）
3. `UpdateDownloader` 先探测再下载的调用顺序与文案
4. `LocalUpdate`（扫描目录、同包名同签名、`longVersionCode`、`ACTION_VIEW`、`OpenDocument`）
5. `LocalUpdateDialog` 状态文案与按钮
6. `SettingsScreen` 本地入口 + 「附属渠道」标注
7. `MusicCloudSources` 委托 `GithubAccel`（不再自己拼前缀）
8. 排序/关系判定镜像：给定线路耗时列表断言排序结果；给定 versionCode 断言 NEWER/SAME/OLDER
9. `check_common`：公告顺序、README 顺序、OpenSource 分组、125 项、2.6/26、权限白名单、文档与经验存在

## 5. 未做

- 下载中动态切换线路（会破坏断点续传语义），只做开始前选一次；
- 本地目录自动监听（需 FileObserver 或每次进面板扫描，当前为手动/进面板刷新）；
- 本地包签名指纹白名单持久化；
- 编译、装机、真机截图（未获授权）。
