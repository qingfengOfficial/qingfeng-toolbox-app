# R241 · 阅读正文页阅读统计与进度动效

日期：2026-12-12
版本：2.3（versionCode 93，debug）

## 本轮目标

继续补阅读器正文页的信息层级：让阅读时长成为可见、可累计的数据；同时把阅读进度反馈从“跳变”改为连续过渡。

## 改动

### 今日阅读时长

- 新增 `reader/ReaderReadingStatsStore.kt`，按自然日累计阅读秒数，跨天自动归零。
- `ReaderScreen` 在页面处于 `RESUMED` 时每分钟累计 60 秒；退到后台或离开页面立即暂停，避免后台虚增。
- 正文底部面板显示“本章约 X 分钟 · 今日 Y 分钟”。
- 阅读统计只保存在本机，不联网、不上传。

### 阅读进度动效

- 阅读页底部 2dp 全书进度条使用 `animateFloatAsState`，章节/全书切换时平滑推进，不再瞬移。
- 底部面板的细进度条也使用同一套动效参数；全局关闭动效时使用 `snap()`，不做无意义动画。

## 验证

- `:app:compileDebugKotlin`：BUILD SUCCESSFUL（`build_r241_compile1.log`）
- `:app:testDebugUnitTest`：56 tests / 0 failures / 0 errors（`build_r241_assemble1.log`）
- `:app:assembleDebug`：BUILD SUCCESSFUL，8m 58s
- arm64-v8a 与 universal APK 均通过 `zipalign -c -v 4`
- 两包均通过 `apksigner verify`，仅 v2 scheme，debug 证书

## 产物

| 文件 | 大小 | SHA256 |
|---|---:|---|
| 清风工具箱_v2.3_R241_阅读统计_20261212_arm64-v8a-debug.apk | 189,734,335 B | dbcf1bb1f1b283582cb18f2d0822d973722cb2b44831c5503a2dec4d13ca38c9 |
| 清风工具箱_v2.3_R241_阅读统计_20261212_universal-debug.apk | 230,463,173 B | a057e64d2fc2635189dbd3c8b076cbb5a8a2cf8e1916b0e0a910f26c1f757dd7 |

## 边界

- 仅 debug 构建，无 release 签名。
- 未安装真机；阅读计时按 1 分钟粒度，短于 1 分钟的阅读不会计入。
- 本轮没有改动书源取链、聚合搜索和翻页手势。
