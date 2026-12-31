# ROUND344 · R114 音源管理闭环（2026-12-26）

> 未运行 Gradle、未装机、未真机点按。本报告只记录「代码改了什么、静态断言验证了什么、网络实测证明/否证了什么」。

## 1. 本轮目标（用户选定 A 项）

上一轮末尾给出的四个互斥选项，用户选 **A：音源管理闭环 + 强制刷新**，并明确「暂不编译，只做静态核对」。

## 2. 做了什么

| # | 改动 | 关键实现 |
|---|---|---|
| 1 | 清单强制刷新 | `refreshCatalog()` → `readCatalog(force=true)`：`GithubAccel.invalidate` + `purgeJsdelivr()` + jsDelivr 提前 + raw `nocache` |
| 2 | 线路/时间可观测 | `MusicCloudCatalog.origin/updated/fetchedAt/forced`、`catalogLine()`；「是否变化」按清单全文 SHA-256 比对（`KEY_CATALOG_SHA`），不用 `updated` 日期 |
| 3 | 卡片动作闭环 | 底部横排动作行：获取/更新到 vX/重新获取/自检/设为主源/回滚到兜底/删除 |
| 4 | 防降级 | `MusicCloudState.LOCAL_NEWER` + `install()` 前置比较 + 「已阻止降级」文案 |
| 5 | 回滚 | `rollbackToFallback()` 取 `FALLBACK` 同 id 条目，`download()` 仍校验 sha256 |
| 6 | 删除本地脚本 | `removeInstalled()` + 二次确认（文案写明不改云端清单） |
| 7 | 批量更新 | 「更新全部 N」串行，逐条报成败 |

## 3. 网络实测（2026-12-26，本机出口 101.47.179.157）

```
purge.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/music-sources.json
  → 200  {"status":"finished"}  1563 ms
cdn.jsdelivr.net/gh/...@main/music-sources.json（purge 后）
  → 200  2436 B  SHA-256 496e8ddfde0b10a5…  updated=2026-12-26
raw.githubusercontent.com/.../music-sources.json（原样 / ?nocache=<ts> / 另一 ts）
  → 200 / 200 / 200，均 2436 B、同 sha、updated 相同（今日无旧缓存，无法证明 nocache 生效）
api.github.com/.../contents/music-sources.json
  → 未认证：403 {"message":"API rate limit exceeded"}，x-ratelimit-remaining=0
  → 带 token + Accept: application/javascript：415 Unsupported Media Type
```

**结论**：jsDelivr purge 是「改完清单立刻可见」唯一实测可行的手段；GitHub Contents API 在本项目请求头与限额条件下不可用，已从设计中移除（测试里加了「不得回退到 api.github.com」的守卫）。

## 4. 静态断言验证了什么

`tools/test_round344_cloud_manage.py`（新增，PASS）：

- 清单读取：4 个可观测字段、`refreshCatalog`、`readCatalog(force)`、`purgeJsdelivr`、`withCacheBuster`、`originLabel`、`catalogLine`、`parseCatalogDocument`；
- 强制刷新必须 purge + 把 jsDelivr 提前；raw 必须带 `nocache`；**不得**出现 `api.github.com`；
- 防降级：`LOCAL_NEWER` 枚举、`compareVersion > 0` 分支、「已阻止降级」原文；
- 回滚必须取 `FALLBACK.firstOrNull { it.id == cloud.id }` 并走 `download`（仍是校验过的下载）；
- 面板：`cloudCatalog` 状态、`refreshCatalog` 接线、`更新全部` 串行块内无 `async`、卡片动作行三处 `add(...)`、删除确认文案；
- `check_common()`：公告顺序 / OpenSource 分组顺序 / README 轮次顺序 / 125 项工具 / 2.6·26 / 禁用四类权限 / 文档与经验文件存在。

回归：`test_round339/340/341/342/343`、`test_round325–337` 全 PASS。

## 5. 断言口径修正（重要）

`qf_static_common.strip_kotlin` 会抹掉字符串字面量内容（中文、URL 一并抹掉），所以 `'"某中文文案"' in stripped_src` 实际退化成 `'""' in src`——**永远通过**。本轮把 `test_round342` 的自检按钮断言与 `test_round344` 的全部文案断言改为查**原文**；URL 类断言同样用原文（`://` 里的 `//` 会被当行注释吃掉）。历史轮次里同类写法属于弱断言，未逐条回改，此处记录口径。

## 6. 未做 / 待真机

- 底部动作行在 360dp 下 4–5 个按钮是否换行、是否需要折叠进「更多」；
- 「更新全部」串行整体耗时、逐个转圈是否互相干扰；
- 强制刷新的 purge（约 1.6s）+ 探活等待叠加后的体感；
- 未编译、未装机；`versionCode 26` 与签名不变，仍按用户授权缺失处理。
