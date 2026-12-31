# Round 129：源码适配 main 分支新增组件并加入图册

- 日期：2026-12-27
- 任务卡：`.tasks/r129-mochi-main-components/brief.md`
- 版本：v2.6 / versionCode 26（未改动）
- 结论：**完成**。把上游 main 分支 `7f70c868` 相比官方 0.7.0 新增的组件的 10 个源文件接入工程，落地 7 个新组件并加入「设计组件图册」；离线 `:app:compileDebugKotlin` 最终 **BUILD SUCCESSFUL in 4m 8s（0 error）**，4 项静态审计全部通过。

## 一、差异核对

上游仓库 `https://github.com/feice11/mochi-compose`（Apache-2.0）本地镜像 commit `7f70c868` 与 Maven 0.7.0 sources jar 对比：

- `commonMain` 新增 12 个文件：8 个公开组件/默认值 + `gesture/SecondaryClick.kt`、`picker/DateRangeText.kt` 两个辅助。
- 另有 224/331 个公共文件内容有变化，但官方 0.7.0 AAR 仍是旧版本签名；新增组件引用了大量在 0.7.0 里是 `internal` 的符号。

## 二、纳入与跳过

纳入 10 个文件（保留原包名 `ui.feice.mochi.*` 与 Apache-2.0 SPDX 文件头，路径 `app/src/main/java/ui/feice/mochi/`）：

| 文件 | 说明 |
| --- | --- |
| `basic/MochiLoadingButton.kt` | 加载按钮（点击弹簧回弹 + 延迟） |
| `basic/MochiStat.kt` | 读数卡片 + `MochiStatRow`/`MochiStatItem` |
| `basic/MochiMessageBubble.kt` | 消息气泡（含失败重发、时间） |
| `basic/MochiMessageBubbleDefaults.kt` | 气泡默认样式与分组容器 |
| `effect/content/ExpandableTextLayout.kt` | 可展开文字布局（测量/淡出遮罩） |
| `effect/content/MochiExpandableText.kt` | 可展开文字组件 |
| `list/MochiListInputRow.kt` | 列表内输入行（取消/完成/校验） |
| `list/MochiLoadMore.kt` | 加载更多（空闲/加载/失败/结束） |
| `picker/DateRangeText.kt` | 日期范围文本辅助 |
| `picker/MochiDateRangeField.kt` | 日期范围选择器 |

未纳入 2 个文件（未复制进工程）：

1. `basic/MochiLabeledIconButton.kt`：强依赖上游重构后的内部按钮内核（`ButtonCore`、`ButtonSlideHandle`、`bodyGlassSpec`、`LocalMochiButtonGroup` 等），仅复制单文件无法编译，除非整套按钮系统源码替换；留在后续版本评估。
2. `gesture/SecondaryClick.kt`：含 `expect/actual` 多平台声明，单平台 Android 工程不适用。

## 三、internal 兼容改写

官方 0.7.0 的 AAR 无法直接暴露 main 重构后的内部符号，新增最小兼容层 `app/src/main/java/com/toolbox/allinone/ui/theme/QfMochiMainCompat.kt`（Apache-2.0 衍生）：

- `opaqueButtonColor` → `qfOpaqueButtonColor`
- `ListCardClip` / `LocalListCardClip` → `QfListCardClip` / `QfLocalListCardClip`
- `smoothAlphaMaskGradient` → `qfSmoothAlphaMaskGradient`
- `mochiPointerInput`（107 行 `MochiTouchTarget` 逻辑） → `qfMochiPointerInput` + `QfMochiTouchTarget`

调用点最小改写：

- `MochiLoadingButton`：改用 `qfMochiPointerInput`。
- `MochiMessageBubbleDefaults`：用公开 `MochiDefaults.groupedContainer()` + `compositeOver(surface)` 替代内部 `solidGroupedContainer()`。
- `MochiMessageBubble`：用公开 `BasicText` 合成文字样式/颜色替代内部 `MochiMeasuredText`，保留 `onTextLayout`。
- `MochiStat`：用 `rememberTextMeasurer()` 测量 `"0"` 的 `size.height`/`firstBaseline` 替代内部 `rememberDigitGlyphs`，并去掉内部预览开关判断。
- `MochiExpandableText`：去掉内部预览开关判断，仍走兼容裁剪/渐隐遮罩。
- `MochiListInputRow` / `MochiDateRangeField`：用中文「取消」「完成」「清除」替代内部字符串资源；`MochiDateRangeField` 用 `Locale.getDefault()` 替代内部 `currentLocale()`，并修正 0.7.0 下对 `MochiDateSelection.Range` 的空安全判断顺序。

所有新增文件保持中文界面文案，不出现参考品牌名（静态审计扫描）。

## 四、图册演示

`MochiGalleryScreen.kt` 新增 `GalleryMainAdditions(toast)`（放在「点阵外观」之后、「Markdown 渲染」之前），概览行新增「新增组件 7 个」，介绍文案改为“main 分支 7 个新增组件以源码方式适配”。分区与真实交互：

1. 「加载按钮与读数」：`MochiLoadingButton`（点击延迟 1.2s 后回弹并弹提示）、`MochiStatRow`/`MochiStat`（点击计数变化）。
2. 「消息气泡与可展开文字」：`MochiMessageRow`/`MochiMessageBubble`（含失败态）、`MochiExpandableText`（折叠/展开）。
3. 「加载更多」：`MochiLoadMore` 四种状态切换 + 「模拟失败」「重置」芯片。
4. 「列表输入行」：`MochiListInputRow`，端口校验 1–65535，支持取消/完成。
5. 「日期范围」：`MochiDateRangeField`，可选日期区间与清除。

## 五、验证

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 离线 `:app:compileDebugKotlin` 第 1 轮 | 64 个 `Cannot access ... internal` 错误（3m44s） | `build_r129_try1.log` |
| 第 2 轮 | 仅剩 `MochiDateRangeField.kt` 4 个错误（`next.start` 类型判断顺序） | `build_r129_try2.log` |
| 第 3 轮 | **BUILD SUCCESSFUL in 4m 8s，0 error**（仅既有 `ArrowBack` 弃用告警） | `build_r129_try3.log` |
| 4 项静态审计 | 全部通过 | `.tasks/r129-mochi-main-components/verify.log` |

审计命令（`src/` 下）：`python3 tools/audit_theme_language.py && python3 tools/audit_ios_controls.py && python3 tools/audit_home_ios.py && python3 tools/audit_mochi_integration.py`。

`audit_mochi_integration.py` 升级为 R127/R128/R129：新增 10 文件存在 + SPDX 头 + 原包名断言；`MochiLabeledIconButton.kt`/`SecondaryClick.kt` 不得存在；兼容层 5 个符号存在；图册 9 个新增组件调用与 `GalleryMainAdditions(`；`THIRD_PARTY_NOTICES.md` 含「R129 main 分支新增组件源码适配」；versionCode 26 / versionName 2.6 不变。

## 六、未做与边界

- 未打包 APK（用户未要求）、未在真机/模拟器运行、未跑 screenshotTest。
- 未改造设置页、首页、导航类型路由（用户此前未选择这些方向）；现有业务页面未迁移。
- `MochiLabeledIconButton` 与 `SecondaryClick` 未纳入（原因见上）。
- 兼容层为 0.7.0 与 main 分支之间的过渡方案；后续官方发布包含 main 改动的新版本后，可换回 Maven 依赖并删除兼容层与源码副本。