# Round263 · 主题语言 2.0：形状、材质、排版

日期：2026-12-12
范围：全局主题 token、共享卡片/顶栏/章节标题、主题选择预览、iOS/原生背景
结论：**主题不再只换颜色；四套主题现在同时改变圆角、卡片表面、描边/阴影、标题字距与背景底纹。**

## 1. 为什么之前“只像换了颜色”

排查后确认不是主题没生效，而是主题差异只落在 ColorScheme 上，结构层没有跟上：

1. `MaterialTheme.shapes` 只在 iOS / Voyage 有独立圆角，`QfShape` 仍是固定 12/16/20/24dp；而 185 处卡片走 `QfSurface` → `QfShape.large`，所以原生、玻璃、iOS 的卡片圆角几乎一样。
2. `QfSurface` 只区分“玻璃 / 非玻璃”：iOS 和暖纸仍共用同一条 `outlineVariant` 描边、同一档阴影、同一表面透明度。
3. `Typography` 只有 Voyage 把标题切到衬线；原生、玻璃、iOS 的标题字距/字重完全相同。
4. `QfTopAppBar` 使用固定 `qf_top_bar_radius`，只有玻璃改透明度。
5. 设置页和主题工作室的“主题卡”只换当前颜色，不展示目标风格的圆角与材质，选择时自然看不出差别。
6. 原生和 iOS 共用同一个 `WallpaperBackdrop`，底色与纹理一致。

## 2. 新主题语言

### 2.1 圆角 scale

新增 `QfShapeScale` / `LocalQfShapeScale`，`MaterialTheme.shapes`、`QfShape`、`QfPopupDefaults` 全部从同一组数值生成：

| 主题 | extraSmall | small | medium | large | extraLarge |
|---|---:|---:|---:|---:|---:|
| 原生 | 8 | 12 | 16 | 20 | 28 |
| 液态玻璃 | 10 | 14 | 20 | 26 | 32 |
| iOS | 12 | 14 | 18 | 22 | 30 |
| 暖纸 | 6 | 10 | 14 | 18 | 24 |
| 用户大圆角 | 10 | 14 | 20 | 28 | 34 |
| 用户小圆角 | 2 | 4 | 7 | 10 | 14 |

弹窗圆角直接取 `shapeScale.extraLarge`，不再单独维护第二套数值。

### 2.2 卡片材质

`QfCardDefaults` 统一定义：

- 原生：实色表面、`outlineVariant` 30% 细描边、2dp 阴影、3.5% 品牌渐变。
- 玻璃：92%/94% 半透明表面、白色 56% 高光描边、10dp 阴影、8.5% 品牌渐变。
- iOS：实色分组表面、`outlineVariant` 34% 发丝线、2dp 阴影、1.8% 极淡渐变。
- 暖纸：98.5% 纸卡表面、陶土纸线 92% 描边、0dp 阴影、2.8% 纸面渐变。

`QfSurface`、`NativeSurfaceCard`（185 处调用）、`QfTopAppBar` 都改为读这套 token，所以不是只改设置页，而是主界面、工具页、详情页、设置页一起变。

### 2.3 排版

- 原生：系统无衬线，标题字距 0，保持中性。
- 玻璃：标题字距 -0.15sp、Medium 字重，配合大圆角更轻。
- iOS：标题字距 -0.35sp、SemiBold，接近分组列表的紧凑标题。
- 暖纸：展示/标题使用衬线，字距 +0.15sp，正文仍无衬线保证长文可读。

### 2.4 结构与背景

- `QfTopAppBar` 使用主题卡片形状、描边、阴影；玻璃保留 74% 半透明顶栏。
- `FeatureHero` / `QfMetricHero` / `QfStatTile` 的图标容器改用主题形状 token。
- `QfSectionHeader` 在 iOS / 暖纸下增加左侧竖条：iOS 2dp 主色细条，暖纸 3dp 陶土粗条；原生/玻璃保持无标记。
- iOS 背景改为 `#F2F2F7` / 纯黑分组底 + 极淡主色纵向渐变；原生保留原蓝灰底 + 品牌径向光。
- `QfCardDefaults` 和 `LocalQfShapeScale` 在 `ToolboxTheme` 中注入，切换主题并重建 Activity 后全局生效。

### 2.5 主题选择预览

- 设置页 `ThemeStyleCard` 和主题工作室 `StudioChoice` 改用 `qfStylePreview()`。
- 每张卡显示目标风格的真实圆角、表面透明度、描边、阴影、强调色和字体：
  - 原生：实色卡片 · 20dp 圆角
  - 玻璃：半透明 · 26dp 大圆角
  - iOS：分组实色 · 22dp 中圆角
  - 暖纸：米纸衬线 · 14dp 小圆角
- 选择前就能看出结构差异，不再只是四个色块。

## 3. 主要文件

- `app/src/main/java/com/toolbox/allinone/ui/theme/QfDesignSystem.kt`
- `app/src/main/java/com/toolbox/allinone/ui/theme/Theme.kt`
- `app/src/main/java/com/toolbox/allinone/ui/theme/FeatureUi.kt`
- `app/src/main/java/com/toolbox/allinone/ui/screens/SettingsScreen.kt`
- `app/src/main/java/com/toolbox/allinone/ui/screens/ThemeStudioScreen.kt`
- `tools/audit_theme_language.py`

## 4. 验证

本轮按用户要求不跑 Gradle 全量编译，改用静态验证：

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/audit_theme_language.py
```

结果：退出码 0，确认形状 scale、卡片材质、排版、顶栏、章节标题、主题预览、iOS 背景分支全部接入。

```bash
python3 tools/audit_popup_shapes.py
```

结果：退出码 0，102 个 `AlertDialog`、18 个 `ModalBottomSheet`、4 个 `DatePickerDialog`、1 个 `TimePickerDialog`、3 个 `Dialog` 仍符合 Round262 弹窗规范。

```bash
grep -n "QfShapeScale\|QfCardDefaults\|qfStylePreview" \
  app/src/main/java/com/toolbox/allinone/ui/theme/QfDesignSystem.kt \
  app/src/main/java/com/toolbox/allinone/ui/theme/Theme.kt
```

结果：token 定义、注入和引用均存在。

补充：主题核心 token / `QfSurface` / `Theme.kt` 改动在更早一次 `:app:compileDebugKotlin` 中已 `BUILD SUCCESSFUL`（3m15s）；之后新增的主题预览卡、顶栏透明度和 iOS 背景分支未再全量编译，静态括号/引用检查通过。若需要出 APK，再补一次增量编译。

## 5. 未做与风险

- 没有把 141 个 `Button` / 160 个 `OutlinedButton` 逐个换成主题形状；按钮仍是 Material3 胶囊，主要差异集中在卡片、顶栏、输入框、弹窗和标题。
- 没有给 275 处直接使用 `ElevatedCard` 的页面全部替换成 `QfSurface`；它们会跟随 `MaterialTheme.shapes` 的圆角变化，但阴影/描边仍是 Material 默认。
- 没有真机逐页截图对比四套主题；当前结论来自代码路径与静态审计。
- 没有打包 APK。
