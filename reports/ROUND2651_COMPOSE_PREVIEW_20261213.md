# Round265.1 · Compose Preview 不打包预览入口

日期：2026-12-13
范围：Android Studio Compose Preview 入口、Google 主题组件画廊、`ToolboxTheme` 预览覆盖
结论：**已加入 3 个真实 Compose 渲染的 `@Preview` 画廊，不打包 APK、不跑 Gradle 即可在 Android Studio Preview 面板查看 Google 主题的首页核心组件、设置页主题卡和主题工作室风格卡。**
状态：静态审计通过；`:app:compileDebugKotlin` 实测通过；未打包 APK、未生成 PNG。

## 1. 为什么用组件画廊

完整 `HomeScreen` 需要 `NavController` 和真实生命周期；`SettingsScreen` / `ThemeStudioScreen` 在组合阶段会创建 `rememberLauncherForActivityResult`，在 Preview 中可能没有 `ActivityResultRegistryOwner`。因此本轮不强行预览整页，而是预览**同一份私有 Composable**：

- `HomeOverviewCard`、`QualityToolCard`、`CategoryChip`：首页 Hero、工具卡、分类 chip；
- `ThemePreviewCard`、`ThemeStyleCard`：设置页主题预览与五套风格卡；
- `StudioChoice`：主题工作室风格卡。

这些不是另写一套 HTML 或假组件，Preview 调用的是页面实际使用的 Composable，所以能看到真实的 Material3/Qf 组件、字体、圆角、阴影和主题色。

## 2. 改动

### 2.1 预览依赖

`app/build.gradle.kts`：

```kotlin
implementation("androidx.compose.ui:ui-tooling-preview")
debugImplementation("androidx.compose.ui:ui-tooling")
```

`ui-tooling-preview` 原本已有；新增 `debugImplementation` 只进 debug 变体，不影响 release 包体。

### 2.2 主题覆盖

`ui/theme/Theme.kt` 的 `ToolboxTheme` 新增：

```kotlin
styleOverride: ThemeStyle? = null
```

主题解析改为：

```kotlin
val style = styleOverride ?: when (prefs.getString(ThemeKeys.STYLE, "native")) { ... }
```

Preview 用 `styleOverride = ThemeStyle.GOOGLE` 固定 Google 主题，不写 SharedPreferences，也不影响真实用户主题。

### 2.3 三个 Preview

| 文件 | Preview 名称 | 内容 |
|---|---|---|
| `ui/HomeScreen.kt` | `首页 Google · Hero/工具卡` | HomeOverviewCard、QualityToolCard、CategoryChip |
| `ui/screens/SettingsScreen.kt` | `主题风格卡 · Google` | ThemePreviewCard、五套 ThemeStyleCard |
| `ui/screens/ThemeStudioScreen.kt` | `主题工作室 · Google 风格卡` | 五个 StudioChoice |

统一参数：`widthDp = 390, heightDp = 844/780, showBackground = true`，固定浅色 Google 主题。

## 3. 静态验证

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/audit_google_theme.py
```

```text
Google 主题静态审计：通过
  ThemeStyle.GOOGLE 引用：34；@Preview：3
  检查：枚举/动态色/基线色/形状阶/排版/卡片/按钮/首页/导航/设置/工作室/动效/预览入口/穷举 when/括号
```

```bash
grep -R "@Preview(" app/src/main/java/com/toolbox/allinone --include=*.kt | wc -l
grep -q 'debugImplementation("androidx.compose.ui:ui-tooling")' app/build.gradle.kts
grep -q 'styleOverride: ThemeStyle? = null' app/src/main/java/com/toolbox/allinone/ui/theme/Theme.kt
```

结果：`@Preview` 3 个，两条 grep 均退出码 0。

任务检查器 `run compose-preview`：4 条命令全部退出码 0。

### 3.1 编译实测

```bash
cd /home/user/Doubao/chats/38458298403296514/src
export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=640m -XX:ReservedCodeCacheSize=256m -XX:+UseSerialGC"
```

结果：`BUILD SUCCESSFUL`，首次完整编译 6m39s；修复后任务检查器复跑 2m09s（`compileDebugKotlin UP-TO-DATE`）。

首次编译暴露 3 处旧代码错误：

- `FeatureUi.kt` 已 `import QfFilledTonalButton as FilledTonalButton`，但调用仍写 `QfFilledTonalButton`；
- `QfProductUi.kt` 同样有 2 处。

已统一改为 `FilledTonalButton` 别名调用，和 Round264 其他调用点一致。这三处与 Preview 无关，是 Round264 组件层迁移后未编译留下的遗漏。

依赖说明：`ui-tooling:1.11.4` 不在离线缓存，且 Gradle 默认 JDK 信任库缺少系统 CA；使用 `/etc/ssl/certs/java/cacerts` 联网解析一次后，后续 `--offline` 编译正常。

## 4. 怎么用

1. 用 Android Studio 打开 `/home/user/Doubao/chats/38458298403296514/src`；
2. 首次需要 Gradle Sync / 模块编译一次（**不打包 APK、不需要模拟器**）；
3. 打开 `HomeScreen.kt`、`SettingsScreen.kt` 或 `ThemeStudioScreen.kt`；
4. 右侧 Preview 面板选择对应 Preview 名称；
5. 改颜色/圆角/间距后，Preview 增量刷新即可，不需要 `assembleDebug`。

## 5. 未做与风险

- **已跑 `:app:compileDebugKotlin`，但未打包 APK、未生成 PNG**；编译成功不等于 Android Studio Preview 面板已实际渲染，当前环境没有 Android Studio GUI。
- 只预览组件画廊，不是完整页面；完整 `HomeScreen` 的滚动、导航栏、系统栏、Haze 背景和点击态仍需真机/模拟器。
- `SettingsScreen` / `ThemeStudioScreen` 的完整页面依赖 `rememberLauncherForActivityResult`，本轮避开，避免 Preview 因缺少 `ActivityResultRegistryOwner` 失败。
- 未引入 Paparazzi / Compose screenshot test：当前 AGP 8.13.2 + Kotlin 2.4.21 + Compose BOM 2026.06.01 的插件兼容性未验证，且需要 Gradle 解析新依赖；如果用户需要云主机批量出 PNG，再单独做 Round。
- `@Preview` 函数放在 main 源集，release 编译也会包含这些未调用的函数；只增加极小的注解/函数体积，不改变业务逻辑。
