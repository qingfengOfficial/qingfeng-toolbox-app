# CHANGELOG v2.6 R109 · 音源改为云端获取（不进安装包）

日期：2026-12-26
版本：v2.6 / versionCode 26（不变）
范围：音乐模块「音源生态」中的内置音源，从「随包 assets」改为「云端清单 + 运行时下载」，并在进入音乐模块时弹一次音源提醒；下载复用应用已有的 GitHub 加速线路。

## 为什么改

R108 把星澜 4.0.2 / 墨澜 2.4.0 / 墨澜 2.3.0 三份脚本放进了 `assets/lx_sources`（约 290 KB），随 APK 分发。问题有三：

1. 上游脚本一周可能改几版，随包脚本天生是旧的，想更新只能发新版；
2. 音源后端经常整条失效（本次实测当天酷狗、网易云全挂），内置一份等于把过期配置固化进安装包；
3. 三份脚本加起来把包体抬高，还要长期维护许可与来源说明。

按「在 GitHub 云端获取 js 音乐，进入音乐功能时弹音源导入提醒，不要本地化，实时拿最新」的要求，R109 全部改为云取。

## 做了什么

### 1. 云端清单（`media/MusicCloudSources.kt`，新增）

- `MusicCloudSource`：`id / displayName / version / author / license / platforms / note / urls / recommended`，只存元信息与 URL，**不含脚本字节**。
- `MusicCloudSources.CATALOG_URLS`：清单元数据放在 `qingfengOfficial/qingfeng-music-sources` 仓库的 `music-sources.json`（清单仓库与安装包仓库分开），GitHub raw 与 jsDelivr 两条地址。改 JSON 就能增删音源，不用发版。
- `MusicCloudSources.FALLBACK`：三条兜底（星澜 4.0.2、墨澜 2.4.0、墨澜 2.3.0），只写 URL。清单取不到时用它，保证离线/被墙仍可安装。
- `parseCatalog()`：`{"sources":[...]}` 解析，`id` 缺前缀自动补 `lx_cloud_`，URL 必须 http(s)，坏条目跳过而不是整份失败。
- `candidateUrls()`：对 GitHub 地址先拼 `Updater.ACCEL_MIRRORS` 的 6 条加速前缀，再拼官方直连；jsDelivr 等非 GitHub 地址原样保留。
- `install()`：逐条线路 `fetchUrlText` → `parseLxJs` 校验 → `MusicSourceStore.installRemoteScript()`；全失败时把前 3 条线路的错误拼进提示。
- `installRecommended()`：提醒弹窗的「一键获取推荐」用它，按传入清单装推荐项。
- `MusicSourcePromptPrefs`：`lx_prompt_snooze_until` 时间戳（now < until 才抑制），「稍后」= 3 天，`muteForever()` 留作永久静音。

### 2. 安装入口（`media/MusicSourceStore.kt`）

- 删除 `installBundledScript()` / `installBundledMolan()`（读 assets 的两个入口）。
- 新增 `installRemoteScript(context, text, sourceId, displayName, version, author, originUrl)`：空内容与 2 MB 上限校验 → `parseLxJs` → `copy(id=..., tag="云端", enabled=true)` → `upsertLxSource` → `setActiveLxSource` → `LxRuntime.closeEngine(source.id)`。
- 元信息以云端清单为准，不用脚本注释里的版本（上游注释常带后缀或滞后，会让「可更新」判断失真）。
- 固定 id 的好处：重复点「获取/更新」只是覆盖同一份脚本，不会在源列表里堆出多份。

### 3. 面板（`media/MusicEcosystemSheet.kt`）

- 「内置音源」分区整体改为「云端音源」：打开面板即 `loadCatalog` 读一次清单（失败退回兜底并显示原因），右上角按钮可手动「刷新清单」。
- 每条显示平台覆盖、许可、作者、清单来源（云端/兜底）与状态：「未获取 · 点击从云端获取」/「已获取 vX」/「云端有新版 vX，点击更新」，装好后可「设为主源」。
- 获取中按 id 单独转圈，不会锁死其他条目；成功后 `refreshLx()` 并回写提示。

### 4. 进音乐提醒（`media/MusicSourcePrompt.kt` 新增 + `MusicHomeScreen.kt` 接线）

- 触发条件：`MusicSourceStore.activeSources(context).isEmpty()` 且未在「稍后」冷却期内；判断挂在原有的 `LxRuntime.warmup(context)` 同一个 `LaunchedEffect` 里，避免二次进入重复弹。
- 弹窗讲清三件事：脚本是联网实时取的、不是安装包自带；不装也能用平台原生搜索；推荐项是哪两条（含许可）。
- 按钮：「一键获取推荐」（装完提示「可在音源生态里切换主音源」）与「稍后」（写 3 天冷却）。

### 5. 清理（不再本地化）

- 删除 `app/src/main/assets/lx_sources/{stellarwave_4.0.2,molan_2.4.0,molan_2.3.0}.js` 与空目录（约 290 KB）。
- 删除 `media/MusicBundledSource.kt`（R108 内置清单模型）。
- 公告、`README.md`、`THIRD_PARTY_NOTICES.md`、`OpenSourceScreen` 三条音源条目、两份 NOTICE 全部改写为「云端获取」口径；保留 `STELLARWAVE_MIT.txt` / `MOLAN_MIT.txt` 等许可文件（只讲许可与来源，不含脚本字节）。
- 删除 R108 的 `CHANGELOG_v2.6_R108.md`、`reports/ROUND338_*.md`、`tools/test_round338_*.py`（R108 方案已被本轮推翻，同时保留会造成文档自相矛盾）。

## 实测（非真机）

### 线路可用性（真实网络，复刻 `candidateUrls` 顺序）

| 目标 | gh-proxy.org | gh-proxy.com | gh.monlor.com | ghfile.geekertao.top | tvv.tw | ghproxy.net | 官方直连 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 星澜 4.0.2（74,386 B） | ✅ 1.37s | ✅ 0.95s | ✅ 1.10s | ❌ 429 | ✅ 2.85s | ✅ 1.98s | ✅ 0.33s |
| 墨澜 2.4.0（126,684 B） | ✅ 1.23s | ✅ 1.97s | ✅ 1.01s | ❌ 429 | ✅ 3.13s | ✅ 2.94s | ✅ 0.42s |

- 两条脚本经任一成功线路取回的字节与仓库一致（星澜 SHA-256 前 16 位 `d186346cec8f813d`，墨澜 `0caf26e8d20b6546`）。
- `ghfile.geekertao.top` 当日对未认证请求返回 429 —— 这正是要「逐条线路回退」而不是单线路硬编码的原因。
- 复现：`python3 /home/user/.cache/qingfeng-r109/probe/probe_cloud.py`。

### 云端清单

- 清单仓库已建：`github.com/qingfengOfficial/qingfeng-music-sources`（public，默认分支 main，只放一份清单 + 说明，不托管任何脚本）。
- 实测两条地址都取到 **2123 B、SHA-256 前 16 位 `8f9c4daf7f349788`、与本地 `deploy/music-sources.json` 字节一致**：raw 579 ms / jsDelivr 1205 ms。
- `CATALOG_URLS` 顺序：新仓库 raw → 新仓库 jsDelivr → 旧 `qingfeng-kit` 路径（仓库搬迁时的兜底），全部失败才用 `FALLBACK`。
- 主地址在读取前会先过 `GithubAccel.orderedUrls`：raw 在部分网络直连不通时自动换镜线路，探活结果复用 10 分钟缓存。

### 音源本身可用性（沿用 R108 结论，脚本未变）

Node 22 + 模拟 LX 沙箱 + 真实网络：星澜 QQ「晴天」128k 约 1.10 s 可取链；墨澜 2.3.0 QQ 约 5.4 s；墨澜 2.4.0 QQ 走 QMCv2 返回**对象** `{url, ekey, qmc2_ekey, format…}`，而 `LxJsEngine.__lx_call_async__` 只接受字符串，当前判失败；酷狗与网易云三个脚本当日全部失败。**不承诺酷狗/网易云可用**。

## 验证

- `python3 tools/test_round339_cloud_sources.py`：云端模型/Store/面板/提醒/资产清理/清单 JSON/线路顺序/版本比较全部断言（含 6 条加速前缀顺序与 `compareVersion` 行为镜像）。
- 全量静态回归：`tools/test_round325`–`test_round337` 保持 PASS；`test_round320`–`test_round324` 的 loop-state 断言属历史过时（R90–R94 写死 task_id），非本轮引入。
- `lh validate`：节点/边完整。

## 边界与未做

- **未运行 Gradle**（未获「允许编译」），因此没有编译、没有装机、没有真机截图；上述结论均为静态核对 + Node/网络实测，不能替代编译与真机验收。
- 清单 JSON 未发布；墨澜 2.4.1 上游未发布（仓库与 Release 最新为 2.4.0），只能用本地导入。
- 墨澜 2.4.0 的 QMCv2 对象返回与 `__lx_call_async__` 只认字符串的冲突未修，属运行时桥接问题，留单独一轮处理。
- 未新增依赖 / 权限 / Service / 工具（仍 125 项），`versionCode 26` / `versionName "2.6"` 不变。
- 云取脚本仍是「用户点一下才装」：没有做后台自动静默更新（避免用户不知情下换掉能用的源），也没有给脚本做签名校验（上游无签名体系）。
