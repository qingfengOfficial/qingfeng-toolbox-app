# ROUND339 · R109 音源云端获取（清单在云端 / GitHub 加速复用 / 进音乐提醒）

- 日期：2026-12-26
- 版本：v2.6 / versionCode 26（不变）
- 工程：`/home/user/Doubao/chats/38458298403296514/src`
- 约束：未运行 Gradle 编译/打包；未用平台浏览器；未复制参考 APK 代码或资源；不接入参考在线接口
- 结论：静态核对 PASS，线路实测 PASS（5/6 加速可用 + 官方直连可用），清单发布待确认

## 1. 需求与判定

用户原话：「这样设计在 github 云端获取 js 音乐，在进入音乐功能时候弹出音源导入提醒，不要本地化，这样可以实时获取最新的」+「然后可以将我们 github 加速下载功能可以适配进去」。

拆成三条可验证要求：

| # | 要求 | 本轮落地 | 判定 |
| --- | --- | --- | --- |
| A | 脚本不随包，运行时从 GitHub 取最新 | 删 `assets/lx_sources/*`，新增 `MusicCloudSources.install()` 实时下载 | 代码级落地；真机未验 |
| B | 进入音乐功能时弹音源导入提醒 | 新增 `MusicSourcePromptDialog`，`MusicHomeScreen` 在无启用源时弹，3 天冷却 | 代码级落地；真机未验 |
| C | 复用已有 GitHub 加速 | `candidateUrls()` 直接读 `Updater.ACCEL_MIRRORS`，6 条前缀 + 官方直连 | 网络实测 PASS |

## 2. 代码面

### 新增

- `app/src/main/java/com/toolbox/allinone/media/MusicCloudSources.kt`
  - `data class MusicCloudSource(id, displayName, version, author, license, platforms, note, urls, recommended)`
  - `enum class MusicCloudState { NOT_INSTALLED, INSTALLED, OUTDATED }`
  - `data class MusicCloudCatalog(sources, fromRemote, message)`
  - `object MusicCloudSources`：`CATALOG_URLS`（raw + jsDelivr）、`FALLBACK`（3 条，只存 URL）、`loadCatalog`、`parseCatalog`、`candidateUrls`、`install`、`installRecommended`、`installedOf`、`stateOf`、`statusLabel`、`summary`、`compareVersion`
  - `object MusicSourcePromptPrefs`：`snooze`（3 天）、`isSnoozed`、`muteForever`
- `app/src/main/java/com/toolbox/allinone/media/MusicSourcePrompt.kt`：进音乐页提醒弹窗（说明 + 推荐项 + 一键获取 + 稍后）
- `deploy/music-sources.json`：待发布的云端清单（3 条，字段与 `parseCatalog` 对齐）
- `tools/test_round339_cloud_sources.py`：本轮静态核对

### 修改

- `MusicSourceStore.kt`：删 `installBundledScript` / `installBundledMolan`，加 `installRemoteScript(...)`（2 MB 上限、`parseLxJs` 校验、固定 id upsert、设为主源、`LxRuntime.closeEngine`）
- `MusicEcosystemSheet.kt`：「内置音源」→「云端音源」，打开即读清单 + 手动刷新，`CloudSourceCard` 显示平台/许可/作者/状态，支持获取与设为主源
- `MusicHomeScreen.kt`：`showSourcePrompt` + 在 warmup 的 `LaunchedEffect` 里判空触发
- `core/AppVersion.kt`：公告换为 `v2_6_music_cloud_sources_r109_2026_12_26`
- `ui/screens/OpenSourceScreen.kt`：新增「R109 音源云端获取」分组（星澜/墨澜/GitHub 加速三条），并改写原有三条音源条目口径
- `README.md`：R108 段落替换为 R109
- `THIRD_PARTY_NOTICES.md`：音源段落改为云端获取与分发边界
- `assets/licenses/STELLARWAVE_NOTICE.txt`、`MOLAN_2.4.0_NOTICE.txt`：改为「运行时拉取 + 许可/来源」说明

### 删除

- `app/src/main/assets/lx_sources/{stellarwave_4.0.2,molan_2.4.0,molan_2.3.0}.js`（约 290 KB）及目录
- `media/MusicBundledSource.kt`
- `CHANGELOG_v2.6_R108.md`、`reports/ROUND338_R108_BUILTIN_SOURCES_20261226.md`、`tools/test_round338_builtin_sources.py`（R108 内置方案已被用户否决，保留会与公告/README 冲突）

## 3. 实测记录

### 3.1 加速线路（真实网络，2026-12-26，探针 `/home/user/.cache/qingfeng-r109/probe/probe_cloud.py`）

```
star4.0.2  gh-proxy.org            200  74386  d186346cec8f813d  1.37s
star4.0.2  gh-proxy.com            200  74386  d186346cec8f813d  0.95s
star4.0.2  gh.monlor.com           200  74386  d186346cec8f813d  1.10s
star4.0.2  ghfile.geekertao.top    429      0                  0.91s
star4.0.2  tvv.tw                  200  74386  d186346cec8f813d  2.85s
star4.0.2  ghproxy.net             200  74386  d186346cec8f813d  1.98s
star4.0.2  direct                  200  74386  d186346cec8f813d  0.33s
molan2.4.0 gh-proxy.org            200 126684  0caf26e8d20b6546  1.23s
molan2.4.0 gh-proxy.com            200 126684  0caf26e8d20b6546  1.97s
molan2.4.0 gh.monlor.com           200 126684  0caf26e8d20b6546  1.01s
molan2.4.0 ghfile.geekertao.top    429      0                  1.10s
molan2.4.0 tvv.tw                  200 126684  0caf26e8d20b6546  3.13s
molan2.4.0 ghproxy.net             200 126684  0caf26e8d20b6546  2.94s
molan2.4.0 direct                  200 126684  0caf26e8d20b6546  0.42s
catalog    direct                  404      0                  0.50s
```

判据：字节数与 SHA-256 前 16 位与仓库一致才算「可用」；429 说明单线路硬编码会翻车，必须逐条回退。

### 3.2 清单

- 清单专用仓库已建并发布：`qingfengOfficial/qingfeng-music-sources`（public，main，含 `music-sources.json` + `README.md`；安装包仍在 `qingfeng-kit`）。
- 实取：raw **200 / 579 ms**、jsDelivr **200 / 1205 ms**，均 2123 B，SHA-256 前 16 位 `8f9c4daf7f349788`，与 `deploy/music-sources.json` 字节一致。
- `CATALOG_URLS` = 新仓库 raw → 新仓库 jsDelivr → 旧 `qingfeng-kit` 路径；主地址先走 `GithubAccel` 探活排序，全失败才落 `FALLBACK`。

### 3.3 脚本可用性（沿用 R108，脚本未变）

- 星澜 4.0.2：握手 OK，QQ「晴天」128k 约 1.10 s。
- 墨澜 2.3.0：握手 OK，QQ 约 5.4 s（vkeys 旧版后端）。
- 墨澜 2.4.0：QQ 返回 QMCv2 **对象**，`__lx_call_async__` 只认字符串 → 判失败。
- 酷狗 11 条、网易云 9 条后端当日全失败。

## 4. 静态核对

`python3 tools/test_round339_cloud_sources.py` 覆盖：

1. 云端模型 token（含 `ACCEL_MIRRORS.forEach`、`out.add(url)`、`closeEngine`）
2. Store 入口替换（`installRemoteScript` 在、`installBundled*` 不在、`tag = "云端"`）
3. 面板分区（`云端音源`、`loadCatalog`、`CloudSourceCard`、无 `MusicBundledSources`）
4. 提醒弹窗与首页触发（含「判空逻辑必须贴着 warmup」的位置断言）
5. 资产与旧文件清理（`assets/lx_sources` 目录、`MusicBundledSource.kt`、R108 文档）
6. `deploy/music-sources.json` 字段与 3 条/2 推荐
7. 线路顺序镜像：2 条 GitHub URL → 14 个候选，第 1 条是 gh-proxy.org，第 6 条是 ghproxy.net，第 7 条是 raw，末条是 jsDelivr；非 GitHub 地址不加前缀
8. `compareVersion` 行为镜像（`v` 前缀、`-beta` 后缀、缺段按 0）
9. `check_common`：公告顺序/README 顺序/125 项/2.6-26/权限白名单/文档与经验存在性

## 5. 未做与风险

1. **未编译**：用户未授权 Gradle，本轮无编译证据。风险点：`MusicSourcePrompt.kt` 的 `QfTextButton` 别名导入顺序、`CloudSourceCard` 的 `(() -> Unit)?` 推断，需编译时确认。
2. 清单未发布（需确认），发布前「改 JSON 增删音源」能力不生效。
3. 墨澜 2.4.0 QMCv2 对象返回未兼容，QQ 仍要走星澜或旧版。
4. 无脚本签名校验：云端清单被篡改即等于任意 JS 执行，后续若要防投毒需要给清单/脚本加 hash 白名单。
5. 未做后台自动更新：只在用户点「获取/更新」时拉取。
