# R114：音源管理闭环（清单强制刷新 / 防降级 / 回滚 / 删除 / 批量更新）

> 版本号仍 **2.6 / versionCode 26**，工具中心仍 125 项，无新增依赖 / 权限 / Service / 资产。

## 一、动机：这条线有个真实缺陷

R109–R113 把「云端清单 + 实时下载 + 校验 + 自检」做通了，但管理面是缺的，而且缺的正好是这套设计的立身之本：

1. **「改清单不用发版」在改完后的十几分钟里是假的。** R111 实测：改完 `music-sources.json` 后 raw 直连十余分钟仍返回旧版（CDN 边缘缓存），而 `loadCatalog` 恰好把 raw 排在首位。用户改了清单，打开应用看到的还是旧的，且界面没有任何线索说明「这是缓存」。
2. **卡片只有「获取/设主源」两个动作。** 清单滞后、被手动装了清单外新版时，点卡片会**把可用脚本降级**；想退回内置版本没有入口；想删掉本地脚本只能去下面「我的音源」列表里找。
3. **有新版时只能一条一条点。** 「全部自检」有了，「全部更新」没有。

## 二、实现

### 1. 强制刷新（唯一能「立刻」拿到新清单的手段）

`MusicCloudSources.readCatalog(context, force)`：`loadCatalog` 走 `force=false`，新增 `refreshCatalog` 走 `force=true`。强制刷新做三件事：

- `GithubAccel.invalidate(primary)`：清掉 10 分钟探活缓存（否则线路顺序还是旧的）；
- `purgeJsdelivr()`：GET 一次 `https://purge.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/music-sources.json`，然后把 jsDelivr 线路提到最前；
- raw 地址追加 `?nocache=<秒级时间戳>`。

**为什么不是 GitHub Contents API**（先写出来，避免下一轮又走一遍）：实测两次否决——
1. 本项目 `fetchUrlText` 固定发 `Accept: text/javascript, application/javascript, text/plain, */*`，API 直接回 **415 Unsupported Media Type**（带 token 也一样）；
2. 未认证限额 **60 次/小时按出口 IP 计**，本机一次探测就把 `x-ratelimit-remaining` 打到 0 并持续 403。

两条合计，它在真机上不是「慢一点」，而是「基本不可用」。jsDelivr purge 反而实测可用：200、`status=finished`、约 1.6s，随后取到 2436 B / SHA-256 `496e8ddf…`（与仓库一致）。

### 2. 线路与时间可观测

`MusicCloudCatalog` 新增 `origin / updated / fetchedAt / forced`；`catalogLine(catalog)` 生成一行：

```
清单：GitHub raw 直连 · 更新于 2026-12-26 · 读取于 12-26 19:52
```

「有没有变」按**清单全文 SHA-256** 判，而不是按 `updated` 日期——同一天改两次日期不变，按日期判会误报「与上次一致」。内容确实没变时追加提示：「清单内容与上次完全一致（updated=…，命中 …）；已请求 jsDelivr 清缓存 / jsDelivr 清缓存请求未成功。刚改过清单仓库时，raw 侧通常还要 5–10 分钟」。**只提示，不假装成功**。

### 3. 卡片动作闭环

`CloudSourceCard` 由「右侧竖排两个 TextButton」改为「底部横排动作行」，动作表由状态决定：

| 状态 | 主按钮 | 其他 |
|---|---|---|
| NOT_INSTALLED | 获取 | — |
| OUTDATED | 更新到 vX | 自检 / 设为主源 / 回滚到兜底 / 删除 |
| INSTALLED | 重新获取 | 自检 / 设为主源 / 回滚到兜底 / 删除 |
| LOCAL_NEWER | （无） | 自检 / 设为主源 / 回滚到兜底 / 删除 |

竖排改横排的原因很直接：三个按钮竖排会把卡片撑到近三行高，再加「回滚/删除」就必然把状态文字挤成省略号。

### 4. 防降级（本轮最重要的一条语义修正）

`stateOf` 新增 `LOCAL_NEWER`（本机版本 > 清单版本）。`install()` 前置比较：命中即返回失败「本机已装 vX，高于清单 vY；已阻止降级（清单可能滞后）」。要旧版必须显式走 `rollbackToFallback()`——它取 **代码内置 `FALLBACK` 的同 id 条目**下载（不是拿云端清单里那条重下，那等于没回滚），仍照常做 sha256 校验。

`removeInstalled()` 只删本机脚本、不动云端清单，确认文案明确写「不会改动云端清单」。

### 5. 更新全部

`outdatedClouds` 非空时出现「更新全部 N」，**串行**逐个 `install`，结束给「已更新 N 个音源到清单版本」或「成功 X，失败 Y（前两条原因）」。不并发：并发会互抢上游限流，失败原因也会串味（与 R113 全部自检同一取舍）。

## 三、验证

- `tools/test_round344_cloud_manage.py`：PASS。
- 回归：`test_round339 / 340 / 341 / 342 / 343` 与 `325–337` 全 PASS。
- 网络实测（2026-12-26）：

| 探测 | 结果 |
|---|---|
| `purge.jsdelivr.net` 本清单 | 200，`status=finished`，1563 ms |
| purge 后 jsDelivr 取清单 | 200，2436 B，SHA-256 `496e8ddfde0b10a5…`，`updated=2026-12-26` |
| raw 原样 / `+nocache` | 均 200、2436 B、同 sha（今日无旧缓存可复现，**未证明** nocache 生效） |
| GitHub API `Accept: application/javascript` | 未认证 403（`remaining=0`）；带 token 415 |

## 四、边界与已知噪声

- **未运行 Gradle、未装机、未真机点按**：底部动作行在 360dp 宽度下四个按钮是否换行、`更新全部` 串行时的耗时体感、强制刷新的 1.6s + 探活等待，都需真机看。
- raw 的 `nocache` 与 jsDelivr purge 是缓解手段，不是保证；本应用不持有仓库凭据，无法强制刷新 raw 缓存。
- 清单仍未签名：`sha256` 只保证「清单↔脚本」一致，清单仓库自身被改仍可指向任意脚本（是否加签名待定）。
- 测试断言口径修正：`strip_kotlin` 会抹掉字符串字面量内容（含中文），因此「文案存在」类断言必须查**原文**——`test_round342` 与 `test_round344` 已改为查 raw，旧写法等于永远通过。

## 五、改动文件

- `media/MusicCloudSources.kt`：`MusicCloudCatalog` 四字段、`LOCAL_NEWER`、`refreshCatalog/readCatalog(force)`、`purgeJsdelivr`、`withCacheBuster`、`originLabel`、`catalogLine`、`parseCatalogDocument`、`fallbackOf`、`install` 防降级 + `download` 拆分、`rollbackToFallback`、`removeInstalled`
- `media/MusicEcosystemSheet.kt`：强制刷新按钮、清单行、更新全部、卡片动作行、云端删除确认
- `ui/screens/OpenSourceScreen.kt`：新增 R114 分组（jsDelivr purge 公开服务 / raw 缓存穿透 / 防降级与回滚）
- `core/AppVersion.kt`：R114 公告
- `README.md`：R114 条目
- `tools/test_round344_cloud_manage.py`（新增）、`test_round339/341/342`（断言同步到 R114 实现）
