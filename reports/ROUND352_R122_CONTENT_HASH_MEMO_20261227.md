# ROUND352 · R122 · 内容哈希记忆化（LruCache 按脚本文本为键）

- 轮次：R122
- 日期：2026-12-27
- 版本：v2.6 / versionCode 26（不变）
- 状态：**源码 + 静态核对完成；未运行 Gradle 编译、未真机**（工具中心 125 项）

## 1. 起因

R120 改成「内容哈希优先」后，`stateOf` 每次都会调 `contentSha(installed)` → `sha256Hex(content)`；
而 `stateOf` 在列表里被调用两次（卡片状态 + 「更新全部」筛选），`statusLabel` 又单独调一次 `contentSha`。
一条脚本 74–127KB，十几条源时**每次重组就是几 MB 的 SHA-256**——R120 留下的掉帧隐患，R121 未解决，本轮补掉。

## 2. 方案取舍

| 方案 | 结论 | 理由 |
| --- | --- | --- |
| `(id, length) → sha` 的 LruCache | **否** | 作者原地改一两个字而长度不变时命中旧哈希 → 判「已一致」→ 吃掉 R120 要发现的那类变更。**不能拿正确性换性能** |
| **以脚本文本为键的 LruCache（采用）** | 采用 | 内容变则键变，不可能命中旧值；`String` 不可变，`equals` 同实例先比引用、`hashCode` 首次算出后缓存在 String 对象里 → 命中 O(1)；键是原字符串引用，不复制内容 |
| 在 `sha256Hex` 内做缓存 | 否 | 清单文本/下载文本只算一两次，缓存只白占内存；且会把「所有哈希」一起记，风险面更大 |
| 把状态缓存到 `remember` / ViewModel | 否 | 状态依赖 `lxSources` 与 `cloud` 两个列表，自己维护失效条件更容易错；纯函数 + 小 LRU 更稳 |

## 3. 改动（`media/MusicCloudSources.kt`）

- `import android.util.LruCache`
- `private const val CONTENT_SHA_MEMO_ENTRIES = 16`
- `private val contentShaMemo = LruCache<String, String>(CONTENT_SHA_MEMO_ENTRIES)`
- `contentSha(installed)`：空内容 → null；`contentShaMemo.get(content)?.let { return it }`；未命中 → `sha256Hex(content)` → `put` → 返回。

调用方零改动（`stateOf` / `contentVerified` / 面板 `take(8)` / `install` 短路）。

## 4. 静态核对（`tools/test_round352_content_hash_memo.py`）

结构断言 + **反弱键断言**（读写实参必须是 `content`，不得出现 `installed.id` / `.length` 键）+ `sha256Hex` 不得做缓存。

**行为复刻**（Python 跑等价 LRU，真跑）：

| 用例 | 期望 | 结果 |
| --- | --- | --- |
| 同内容调用两次 | 第二次命中，不重算（miss=1, hit=1） | ✓ |
| 等长不同内容 | 哈希不同、重新计算（miss→2） | ✓（`(id,length)` 键会在这条上出错） |
| 空/空白内容 | 返回 None，不进缓存不计数 | ✓ |
| 塞满 16 条（不淘汰）→ 插第 17 条 | 最旧被挤掉（miss=17）、缓存仍 16 条；未被淘汰的命中、被淘汰的重算（miss=18） | ✓ |

**历史断言修正**：`test_round350`（R120）里写死旧 `contentSha` 单行表达式，已按新结构改为三条断言（取 content / 空内容判空 / 先查缓存再算），非删除。

## 5. 回归

- `tools/test_round339`…`test_round351` 全 PASS
- 顺带清掉 8 个历史噪声测试（`test_round317`…`test_round324`，R87–R94）：README 版本头正则写死到 R99、`loop-state.task_id` 写死 `task-20261225-r9x`，轮次到 R122 必挂。只放宽正则 + 同步它们的互查元断言，断言语义未放宽；`tools/test_round3*.py` 38 个全 PASS
- `lh validate` 177 节点 / 293 边；门禁 6/6 `can_stop=YES`；`校验索引.py` 通过
- 提交只含 `.long-horizon/`

## 6. 未做

- 未编译、未真机：能否真解掉掉帧要看真机。
- 容量 16 条为经验值；源数到几十条时可改按字节计（`sizeOf`），本轮未做（需真机先确认有压力）。
- 并发首次遇到同一内容可能各算一次、put 两次（结果相同，无害）；未做 single-flight。