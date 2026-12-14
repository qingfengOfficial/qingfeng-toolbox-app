# Round155 · 顶栏收口 + 通知/权限二级页加强（2.6.1，未编译）

日期：2026-12-05
范围：`ui/theme/FeatureUi.kt`、`ui/screens/GlobalSearchScreen.kt`、`NotificationCenterScreen.kt`、`PermissionCenterScreen.kt`、`BackupRestoreScreen.kt`

## 1. 公共层：`QfTopAppBarBack`

```kotlin
QfTopAppBarBack(onBack, title, subtitle = null, backEnabled = true, actions = {})
```

- 规格沿用 `QfTopAppBar`：外边距 8dp / 上 4dp、圆角 18dp、1dp 描边、内容高 56dp、浅色 `surface` 深色自动跟随。
- 标题 1 行 Bold、副标题 1 行 10–11sp `onSurfaceVariant`，都做了 `Ellipsis`，长书名不会把动作挤出屏幕。
- `backEnabled` 用于「正在生成备份 / 正在恢复」这类不可退场景。
- 这一层对应 M3 Expressive 给 small app bar 增加的 subtitle 能力：标题 + 一行说明，不引入 medium/large 那种大色块。

## 2. 四个页面切到统一顶栏

| 页面 | 之前 | 现在 |
|---|---|---|
| 全局搜索 | 全宽 `TopAppBar` + 自写两行标题 | `QfTopAppBarBack`，副标题「工具、备忘、音乐、视频与书架」 |
| 通知聚合中心 | 全宽 `TopAppBar`，未读数写在标题下 | 同上，未读数进副标题；右侧「全部已读 / 清空历史」保留 |
| 全局权限管理 | 全宽 `TopAppBar`，单行标题 | 同上，副标题「只申请功能真正需要的那几项」 |
| 备份与恢复 | 全宽 `TopAppBar` + `FeatureHero` 双层头 | 同上，副标题「离线 JSON · 合并恢复」；生成/恢复时返回键禁用 |

结果：`ui/screens` 里直接 `TopAppBar(` 的调用为 0（只剩 `QfTopAppBar` 内部那一处）。

## 3. 通知中心：从「一列卡片」补成「有汇总、可筛选」

- 汇总卡：`还有 n 条没看` / `今天 x 条 · 累计 y 条` + 「只看未读」FilterChip。
- 过滤后三个分组（今天/昨天/更早）重新计算，分组标题追加条数：`今天 · 2`。
- 空态拆成两种：只筛未读却为空 → 「没有未读通知。」；完全没有历史 → 保留原空态卡。
- 关闭历史记录时只显示一次说明，不再与空态叠两条。

## 4. 权限中心：从「三张卡」补成「先看总账，再看单项」

- 汇总卡：「权限就绪 2 / 3」+ 6dp 进度条 + 待处理数量（全就绪转主题色，否则红色）。
- 每张权限卡：左侧状态图标 + 标题（weight 吃掉剩余宽度）+ 右侧「已就绪 / 待处理」胶囊；说明与授权按钮顺序不变。
- 权限本来就只有 3 项，不做折叠，避免为了层级而多一次点击。

## 5. 设计参照

- M3 · Top app bars：small app bar 支持 subtitle、页面级动作控制在 1–2 个 —— <https://m3.material.io/components/app-bars/guidelines>
- M3 · App bars specs：small 的高度与内边距 —— <https://m3.material.io/components/app-bars/specs>
- Jetpack Compose · 应用栏：`TopAppBar` 的 title / navigationIcon / actions 参数边界 —— <https://developer.android.com/develop/ui/compose/components/app-bars?hl=zh-cn>

## 6. 验证与遗留

- 括号配平：5 个改动文件 `{}` 0 / `()` 0。
- **未执行 Gradle 编译、未出 APK**。
- 遗留：日历、指南针、天气 V3 是沉浸式页面，刻意不套悬浮条；OpenSource / Settings / Tools 已有 `FeatureHero`，下一轮统一的是「模块头」而不是顶栏。
- 图标仍为 Material Icons，无新增资源。
