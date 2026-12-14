# Round266.1 · Google 主题视觉修复与完整首页预览

日期：2026-12-13
范围：首页精选角标、液态玻璃样式卡、主题工作室截图高度、Google 底部导航选中指示器、Compose 全屏首页 Preview
结论：**首轮截图暴露的 3 个视觉问题已修掉，Google 底部导航改成 M3“只托图标”的 56×32 胶囊，并新增一张含真实 LiquidCapsuleNav 的完整首页截图。**
状态：`:app:updateDebugScreenshotTest` BUILD SUCCESSFUL；4 张 PNG 已生成并人工查看；未打包 APK，未真机测试。

## 1. 修了什么

| 问题 | 根因 | 处理 |
|---|---|---|
| 精选角标像被裁一半 | 角标用 `accent.copy(alpha=0.14f)` 半透明底，叠在 116dp 计算器大图标的白色按键上，白色线条透出 | 改成 `surfaceContainerHigh` 实底 + 3dp 表面色外圈隔离；文字 `lineHeight=11sp`，变成真正的胶囊 |
| 液态玻璃卡内部发灰 | 外层 9dp 阴影透过半透明卡片；内层样片又叠 9dp 阴影，形成灰黑重影 | 玻璃样式 token 阴影 9dp→0；内层样片阴影统一 0；表面 alpha .74→.84，白边 .58→.72 |
| 工作室第 5 张 Google 卡被截断 | Preview 高度只有 844dp，5 张卡放不下 | 工作室 Preview 与 `@PreviewTest` 高度一起改到 1120dp |
| Google 导航选中块像大圆饼 | 选中指示器 `52×48dp` 包住图标和文字 | Google 分支改为 `56×32dp`、16dp 圆角、只托图标；选中文字回到 `onSurface`，非 Google 主题保持原样 |

## 2. 源码改动

`ui/HomeScreen.kt`

- 精选角标：`surfaceContainerHigh` 实底、无边框、3dp `surface` 外圈、`lineHeight = 11.sp`。
- 新增 `GoogleHomeFullPreview()`：复用 `HomeOverviewCard`、`HomeDailyPulse`、`QualityToolCard`、`CategoryChip`、`RecentCard`、`LiquidCapsuleNav`，组成 390×844 的完整首页静态预览。

`ui/LiquidCapsuleNav.kt`

- Google 选中指示器：`width=56.dp`、`height=32.dp`、`offset(y=4.dp)`、`RoundedCornerShape(16.dp)`。
- Google 选中文字颜色：`onSecondaryContainer` → `onSurface`（文字不再泡在浅紫容器里）。
- 非 Google 分支保持 `fillMaxHeight + vertical padding` 的整格胶囊。

`ui/theme/QfDesignSystem.kt`

- `qfStylePreview("glass")`：`shadow 9.dp → 0.dp`，`surface alpha .74 → .84`，`border alpha .58 → .72`，`backdrop alpha .18 → .16`。

`ui/screens/SettingsScreen.kt`

- `ThemeStyleCard` 内层材质样片 `shadowElevation = 0.dp`，不再叠第二层阴影。

`ui/screens/ThemeStudioScreen.kt`

- `StudioChoice` 内层样片 `shadowElevation = 0.dp`。
- `GoogleThemeStudioCardsPreview` 高度 844dp → 1120dp。

`app/src/screenshotTest/.../GoogleThemeScreenshotTest.kt`

- 新增 `GoogleHomeFullScreenshot`（390×844）。
- 工作室截图高度同步 1120dp。

## 3. 验证

```text
BUILD SUCCESSFUL in 4m 6s
79 actionable tasks: 5 executed, 74 up-to-date
```

- `python3 任务检查器.py run google-visual-fixes` 退出码 0。
- `app/src/screenshotTestDebug/reference` 下 4 张 PNG：
  - `GoogleHomeFullScreenshot_Google 完整首页_ed23103e_0.png` 1024×2216
  - `GoogleHomeScreenshot_Google 首页_df596384_0.png` 1024×2216
  - `GoogleThemeCardsScreenshot_Google 主题卡_d5266419_0.png` 1024×2048
  - `GoogleThemeStudioScreenshot_Google 主题工作室_4f1ae769_0.png` 1024×2940
- 交付副本在 `预览截图/`：完整首页、首页组件、主题卡选择、主题工作室。

## 4. 限制

- 截图是 layoutlib 渲染的组件/静态 Shell，不是真机；模糊、阴影、字体度量与真机存在差异，最终以真机为准。
- 完整首页 Preview 复用真实组件与真实 `LiquidCapsuleNav`，但没有接 `HomeViewModel`、实时天气、公告弹窗和滚动后的全部区块。
- 本轮没有打包 APK，没有跑真机/模拟器。
- 液态玻璃的 0dp 阴影只作用于样式预览卡；玻璃主题的实际首页卡片仍用 10dp 阴影，是否在真机也发灰需要单独验证。
