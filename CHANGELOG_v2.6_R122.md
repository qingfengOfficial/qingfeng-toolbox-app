# CHANGELOG v2.6 · R122 · 内容哈希记忆化（LruCache 按脚本文本为键）

> 版本号仍为 **2.6 / versionCode 26**，工具中心仍 **125 项**，未新增依赖 / 权限 / Service。
> 按约束**未运行 Gradle 编译与打包、未真机**；以下为源码 + 静态核对。

## 一句话

R120 让 `stateOf` 每次都算内容哈希，而 `stateOf` 与 `statusLabel` 会在列表每次重组时对同一条脚本各算一遍
（一条 74–127KB）——十几条源时每次重绘就是几 MB 的 SHA-256。本轮把它**缓存起来**：同一段脚本文本只算一次。
**判定逻辑一行没改**，只省重复计算。

## 1. 改了什么（`media/MusicCloudSources.kt`）

```kotlin
import android.util.LruCache

private const val CONTENT_SHA_MEMO_ENTRIES = 16
private val contentShaMemo = LruCache<String, String>(CONTENT_SHA_MEMO_ENTRIES)

fun contentSha(installed: LxJsSource): String? {
    val content = installed.content
    if (content.isBlank()) return null          // fileUri 模式无文本缓存 → 退回版本号比较
    contentShaMemo.get(content)?.let { return it }
    val sha = sha256Hex(content)
    contentShaMemo.put(content, sha)
    return sha
}
```

调用方一行没动：`stateOf` 的 `val localSha = contentSha(installed)`、`contentVerified`、
面板的 `MusicCloudSources.contentSha(it)?.take(8)`、`install()` 的短路比对，全部自动受益。

## 2. 键为什么用「脚本文本」，不用 `(id, length)`

上一轮（R120 之后）的设想是 `(id, length) → sha` 的 LruCache。**本轮否掉了这个键**：

- 作者**原地改一两个字、长度不变**时，`(id, length)` 会命中旧哈希 → `stateOf` 判「已一致」→
  正好把 R120 要发现的那类「同版本号被换内容」吃掉；
- 用内容本身做键：内容变了键就变了，**不可能命中旧值**；
- 成本可接受：Kotlin/JVM 的 `String` 不可变，`equals` 同实例先比引用（O(1)），`hashCode` 首次算出后缓存在 String 对象里，
  所以命中是一次哈希表查找；键存的就是原字符串引用，**不复制脚本文本**；
- 容量 16 条：脚本对象本来就在 `lxSources` 内存里，被挤出去的重新算一次即可；最坏多占 ~16 × 127KB ≈ 2MB（且与原对象共享）。

反过来，`sha256Hex` 本身**不做缓存**：清单文本、下载文本只算一两次，缓存它们只白占内存，还可能记错。

## 3. 测试

`tools/test_round352_content_hash_memo.py`：

1. 结构断言：`LruCache` 导入、容量常量 16、`contentShaMemo` 实例、`get → sha256Hex → put` 的顺序、空内容判空；
2. **反弱键断言**：缓存读写实参必须是 `content`，不得出现 `installed.id`、`.length` 之类键；不得暴露 `remove/evictAll` 手工失效入口；
3. `sha256Hex` 内不得出现缓存；
4. **行为复刻（Python 真跑一份等价 LRU）**：同内容第二次命中不重算；**等长不同内容得到不同哈希**；
   空内容返回 null 且不计数；容量 16 塞满后再插第 17 条时最旧一条被挤掉（重建）、未被淘汰的仍命中；
5. `check_common` 17 参口径（公告 / OpenSource / README / CHANGELOG / 报告 / 经验）。

**历史断言**：`test_round350`（R120）此前写死 `installed.content.takeIf { it.isNotBlank() }?.let { sha256Hex(it) }`，
本轮 `contentSha` 改写后该断言过时 → 按新结构改为「取 content → 空内容判空 → 先查缓存再算」三条，非删断言。

## 4. 验证

- `python3 tools/test_round352_content_hash_memo.py` → PASS
- R109–R121 回归全 PASS（`test_round339`…`test_round351`）
- **顺带清掉 8 个历史噪声测试**（R87–R94：`test_round317`…`test_round324`）——它们把 README 版本头正则写死到 R99、把 `loop-state.task_id` 写死成 `task-20261225-r9x`，轮次进到 R122 后必挂。只放宽了正则（加 `1\d{2,}` 分支、`task-\d{8}-r\d{2,}` 分支）并同步它们的互查元断言，**断言语义没放宽**；`tools/test_round3*.py` 38 个现在 **全 PASS**。
- `lh validate`：177 节点 / 293 边；门禁 `can_stop=YES`；`校验索引.py` 通过

## 5. 未做 / 边界

- **未编译、未真机**：「掉帧是否真的没了」只能靠真机看，本轮只保证不再重复计算。
- 16 条容量是拍的经验值：清单超过 16 条且同时装载 16 个以上已获取源时，最旧的会被挤掉重算（每条仍只算一次，只是可能多算）。
  若以后源数到几十条，可改成按字节计（`sizeOf` 覆盖率）——本轮没做，因为需要真机先确认有压力。
- 无并发压测：`LruCache` 自身线程安全；`contentSha` 若在多个线程同时首次遇到同一内容，可能各算一次、put 两次（结果相同，无害）。