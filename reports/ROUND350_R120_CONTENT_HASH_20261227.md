# ROUND350 · R120 音源更新按内容哈希判定

- 日期：2026-12-27
- 版本：v2.6 / versionCode 26（未递增），工具中心 125 项
- 约束：未获「允许编译」→ 未运行 Gradle 编译 / 测试 / 打包 / 真机；本轮为源码 + 静态核对 + 判定表复刻

## 1. 做了什么

| 层 | 文件 | 变更 |
| --- | --- | --- |
| 判定 | `media/MusicCloudSources.kt` | `MusicCloudState.CONTENT_CHANGED`；顶层 `needsUpdate(state)`；`stateOf` 改为内容哈希优先（哈希不同再按版本号区分 OUTDATED / CONTENT_CHANGED）；`contentSha()` / `contentVerified()`；`statusLabel` 增可选 `localSha8` 并加 CONTENT_CHANGED 文案；`install()` 下载前哈希一致即短路返回 |
| 面板 | `media/MusicEcosystemSheet.kt` | 「更新全部」筛选改 `needsUpdate`；主按钮加「按内容更新」；`statusText` 传本机摘要前 8 位；状态色 CONTENT_CHANGED 用 tertiary；meta 文案「未声明校验值（只能比版本号）」；顶部一行说明判定口径 |
| 公告 | `core/AppVersion.kt` | `ANNOUNCEMENT_BODY_2026_12_27_R120` + 列表项（置 R119 之上） |
| 致谢 | `ui/screens/OpenSourceScreen.kt` | 新分组「R120 音源更新按内容哈希判定」3 条 |
| 文档 | `README.md`、本文件、`CHANGELOG_v2.6_R120.md` | 轮次条目、设计、边界 |
| 测试 | `tools/test_round350_content_hash.py`（新） | 顺序断言、分支断言、UI 口径、判定表复刻 + `check_common` |

## 2. 怎么验的（可复现）

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/test_round350_content_hash.py
for t in 339 340 341 342 343 344 345 346 347 348 349; do python3 tools/test_round${t}_*.py; done
/home/user/.local/bin/lh validate
python3 /home/user/Doubao/chats/38443900363289858/长任务门禁.py --project .long-horizon --can-stop
```

判定表（Python 复刻，与 Kotlin 分支一一对应）：

| 本机哈希 | 清单哈希 | 版本关系 | 结果 |
| --- | --- | --- | --- |
| A | A | 相同 | INSTALLED |
| A | A | 本机更高 | INSTALLED（内容一致优先于防降级） |
| A | B | 清单更高 | OUTDATED |
| A | B | 相同 | CONTENT_CHANGED |
| A | B | 本机更高 | LOCAL_NEWER（保持防降级） |
| 算不出 | B | 相同 | INSTALLED（退回版本号） |

## 3. 关键判断

1. **为什么哈希在版本号之前**：版本号是作者手写的字符串，内容才是事实；先比版本号等于永远发现不了「原地改」。
2. **为什么要保留版本号**：内容不同时还得告诉用户「是有新版」还是「同版本被换内容」，两者按钮文案与风险不同。
3. **为什么 `LOCAL_NEWER` 不因哈希不同而失效**：防降级是 R114 的明确保护，哈希不同但清单版本更低时贸然覆盖等于静默回滚。
4. **为什么在 `install` 里做短路**：「重新获取」是高频误点，内容一致还去下载纯属浪费流量。
5. **为什么不给 `fileUri` 源算哈希**：内容每次从文件读，没有缓存文本；每帧读文件算哈希会卡 UI。

## 4. 没做 / 风险

- **未编译、未真机**：每张卡片重组都会调 `sha256Hex(content)`（74–127KB/条）。3 条可接受，
  用户导入十几个源时可能掉帧；下一步可加 `(id, length) → sha` 记忆化。
- `CONTENT_CHANGED` 不分方向：作者把内容改回旧版也会提示「需更新」，无法判断新旧，靠清单签名与用户判断。
- `fileUri` 源与「清单无 sha256」仍只能比版本号（UI 已明确标注）。
- 未新增依赖 / 权限 / Service / 资产；版本仍 2.6 / 26；工具中心 125 项。

## 5. 长程节点

`.long-horizon` 新增本轮 task / decision / lesson / milestone 节点，`lh validate` 与门禁结果见收尾。
