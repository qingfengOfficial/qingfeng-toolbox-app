# Round265.2 · Compose Preview 编译实测

日期：2026-12-13
范围：`:app:compileDebugKotlin`、Preview 入口编译、`ui-tooling` 依赖解析
结论：**编译通过。首次完整编译 `BUILD SUCCESSFUL in 6m 39s`；修复 3 处旧别名调用后，任务检查器复跑 `BUILD SUCCESSFUL in 2m 09s`（`compileDebugKotlin UP-TO-DATE`）。**
状态：编译与静态审计通过；未打包 APK、未生成 Preview PNG。

## 1. 依赖问题

第一次 `--offline` 编译停在依赖检查：

```text
Could not resolve androidx.compose.ui:ui-tooling:1.11.4
No cached version ... available for offline mode
```

这不是代码问题，是新增的 debug 预览依赖不在离线缓存。Maven 地址本身可访问，但 Gradle 默认 JDK 信任库缺系统 CA；用 `/etc/ssl/certs/java/cacerts` 联网解析一次后，依赖进入缓存，后续 `--offline` 正常。

## 2. 编译暴露并修复的问题

首次编译出现 3 处 `Unresolved reference 'QfFilledTonalButton'`：

- `ui/theme/FeatureUi.kt` 第 303 行；
- `ui/theme/QfProductUi.kt` 第 142、204 行。

两个文件已经写了：

```kotlin
import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton
```

但调用仍使用原始名 `QfFilledTonalButton`。已统一改成 `FilledTonalButton`，与 Round264 其他调用点一致。这是 Round264 组件层迁移后未编译留下的遗漏，与 Preview 无关。

## 3. 验证

```bash
cd /home/user/Doubao/chats/38458298403296514/src
export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=640m -XX:ReservedCodeCacheSize=256m -XX:+UseSerialGC"
```

首次修复后完整结果：

```text
BUILD SUCCESSFUL in 6m 39s
60 actionable tasks: 2 executed, 58 up-to-date
```

任务检查器 `run preview-compile` 复跑：

```text
> Task :app:compileDebugKotlin UP-TO-DATE
BUILD SUCCESSFUL in 2m 09s
退出码：0
```

四条静态审计复跑：

```text
Google 主题静态审计：通过
  ThemeStyle.GOOGLE 引用：34；@Preview：3
通过：Qf 按钮/筛选片包装已定义，五套主题形状分支齐全（含 Google）。
统计：Button 64/64，OutlinedButton 57/57，TextButton 76/76，FilterChip 49/49，FilledTonalButton 9/9
通过：主题形状、材质、排版、顶栏、章节标题与主题预览均已接入主题语言。
通过：弹窗外层圆角均符合 QfPopupDefaults 规范。
```

## 4. 未做

- 未运行 `assembleDebug`，没有产出 APK。
- 未在 Android Studio Preview 面板实际渲染，也没有生成 PNG；当前环境没有 Android Studio GUI。编译成功只证明源码与 Preview 注解可编译，不等于布局渲染已验收。
- 完整首页的滚动、导航栏、Haze 背景、点击态和系统栏仍需真机/模拟器验收。
- 未引入 Paparazzi / screenshot test；如要在云主机批量出图，需要先验证插件与 AGP 8.13.2、Kotlin 2.4.21 的兼容性。
