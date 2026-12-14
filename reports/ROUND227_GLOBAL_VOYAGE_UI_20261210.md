# ROUND227 · 全局暖纸主题、品牌文案清理与重打包

日期：2026-12-10  
版本：v2.3（versionCode 93，未升版本）  
状态：**已完成编译、打包、签名与 zipalign 校验**

## 1. 本轮需求

> 继续强化我们所有功能，按照 voyages，修复 bug，增强 UI 设计。  
> 全面查找去除其他品牌的文字。  
> 保留开源协议的东西。

本轮做三件事：

1. 修复 R226 遗留的 Compose 编译错误，恢复可构建基线。
2. 把音乐模块的米纸 + 陶土红纸感提升为全局可选主题，并同步导航、工具分类色、字体与卡片圆角。
3. 清理界面中竞品/工具品牌露出；开源许可证、版权头、NOTICE 与上游来源信息全部保留。

## 2. 编译错误修复

R226 源码此前只做 parser 语法检查，完整 Kotlin 编译暴露两处类型错误：

| 文件 | 错误 | 修复 |
|---|---|---|
| `MediaPlayerScreen.kt` | `Unresolved reference 'LocalThemeDark'` | 补 `com.toolbox.allinone.ui.theme.LocalThemeDark` 导入 |
| `MusicDiscoverScreen.kt` | `MusicVoyagePlaylistShelf` 尾随 lambda 被绑定到 `modifier`，报 `No value passed for parameter 'onOpen'` | 改为显式命名参数 `playlists =`、`onOpen = { ... }` |

修复后连续多次 `:app:compileDebugKotlin` 通过，无 `e: file` 错误。

## 3. 全局暖纸主题

### 3.1 统一色板

新增 `app/src/main/java/com/toolbox/allinone/ui/theme/QfVoyageTheme.kt`：

- `QfVoyagePalette`：陶土红 `#C0543A`、焦糖 `#D99A55`、米纸 `#F4EDE1`、纸卡 `#FFFAF2`、深墨 `#2B211A`、深咖啡 `#14100D` 等 12 个令牌。
- 浅色/深色两套完整 ColorScheme，覆盖 primary/secondary/tertiary、surface 容器层级、outline 与 error。
- `VoyageAppBackdrop()`：米纸/深咖啡纵向渐层 + 两团低透明度陶土、焦糖光斑，避免整屏纯色发闷。

音乐模块的 `MusicVoyage` 改为引用同一份 `QfVoyagePalette`，全局主题与音乐主题共用一套色值。

### 3.2 接入 `ToolboxTheme`

- `ThemeStyle` 增加 `VOYAGE`，`ThemeKeys.STYLE` 识别 `"voyage"`。
- 暖纸主题固定使用暖色方案，不跟随动态取色与自定义 HEX，避免米纸底被青紫染脏。
- 纸卡圆角 6/10/14/18/24dp；标题与展示层切衬线，正文、标签保持无衬线。
- 背景切 `VoyageAppBackdrop`；玻璃、iOS、原生三条旧路径保持不变。

### 3.3 组件联动

- `ToolAccentColor()` 在暖纸下把 11 个工具分类收进陶土、焦糖、橄榄、灰蓝、玫瑰灰等暖色谱系。
- `LiquidCapsuleNav` 改为纸面胶囊 + 暖色描边 + 陶土红选中块 + 米白图标。
- `QfSurface`、`QfTopAppBar` 读取 MaterialTheme surface/outline，自动变成纸卡与暖色描边。
- 设置页、主题工作室由三套扩为 2×2 四套；设置摘要同步显示“暖纸主题”。

## 4. 品牌文案清理

### 4.1 界面文案

| 原露出 | 处理后的界面文案 |
|---|---|
| `Voyage 纸感` / `Voyage` 主题卡 | `暖纸主题` / `暖纸` |
| `Voyage 视频接口` / 内置模板 | `内置视频接口模板` |
| `云析` / `YunX` / `雲析` | `清风` / `清风网盘解析` / `Qingfeng` |
| `Legado` 书源、阅读说明 | `通用书源` / `书源解析器` |
| `LX 音源` / `LX` 标签 | `脚本音源` / `脚本` |
| `LocalSend` 快传说明 | `局域网快传` / `快传协议` |
| `Gopeed` 下载引擎 | `增强下载引擎` / `增强下载内核` |
| `MeloX` 普通界面露出 | 改为“开源歌词组件”，许可证页仍保留 MeloX 署名 |
| `MT管理器` / `MT 式` | `双窗口文件管理器` |
| `Material You` / `原生 Material` / `标准 Material` | `系统动态取色` / `原生风格` / `标准圆角` |
| `苹果CMS` | `CMS` / `CMS V10`（解析器仍识别旧输入关键字） |

资源侧共处理五套语言（简体、繁体、英文、法文、日文）：`YunX`/`雲析`/`云析` 92 条 `<string>`，`Gopeed` 125 条 `<string>`。Kotlin 侧覆盖公告、崩溃报告、文件分享、文件工具、PDF、音乐生态/诊断/源库/关于、视频接口、阅读器、开源页、设置/主题工作室等。

### 4.2 开源合规保留

按用户要求，以下内容**未删除**：

- `OpenSourceScreen` 中的 `Legado 阅读`、`LocalSend（Kotlin 客户端）`、`MeloX` 名称、GPL/AGPL/Apache 许可证标识、上游源码 URL 与移植说明。
- `reader-core/NOTICE/`、`localsend-core/NOTICE/`、`licenses/` 的许可全文与声明。
- `licenses/MeloX-GPL-3.0.txt` 许可全文与音乐关于页的 MeloX 署名。
- 源码版权头、`com.yunx` / `io.legado` / `LocalSendProtocol` 等内部命名空间与协议常量。
- `:feature-yunx` 的 AGPL 来源与 `https://github.com/CYQawa/YunX` 上游地址。

内部类名、日志 TAG、持久化 key、协议常量不改，避免破坏包结构、会话兼容与已存用户数据。

## 5. 构建与 APK 校验

构建命令：

```bash
JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2 \
PATH=/home/user/android-build/jdk-17.0.21.1+2/bin:$PATH \
./gradlew :app:assembleDebug --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=640m -XX:ReservedCodeCacheSize=256m -XX:+UseSerialGC"
```

结果：**BUILD SUCCESSFUL in 6m 18s**，123 个任务（10 executed / 113 up-to-date），无 Kotlin 错误。

校验（arm64-v8a 包）：

- 包名/版本：`com.toolbox.allinone`，`versionCode=93`，`versionName=2.3`，`targetSdk=35`，`native-code=arm64-v8a`。
- 签名：debug 签名，`apksigner verify -v` → `Verifies`，仅 v2 scheme 生效。
- 对齐：`zipalign -c -v 4` 通过。

交付物：

| 文件 | 字节 | SHA256 |
|---|---:|---|
| `清风工具箱_v2.3_R227_全局暖纸_文案清理_20261210_arm64-v8a-debug.apk` | 185,832,801 | `9a22d20930504f59525436e5488fcd48e61e3f22b3450ac4d42b01fc40d47519` |
| `清风工具箱_v2.3_R227_全局暖纸_文案清理_20261210_universal-debug.apk` | 226,561,639 | `9857b23ddb3840fd77be9166974ad08192823f21ebcc4f613192a334c3de3e00` |

两个包均附 `.sha256`，`sha256sum -c` 已验证 OK。

## 6. 边界与待验收

- 本轮只做 debug 构建；没有 release 签名包（缺 `release.keystore` 与口令）。
- 未安装到真机，未做真机功能验收；暖纸主题的文字对比度、底部导航选中态、浅色/深色切换仍需上机确认。
- 硬编码颜色较多的上游页面（部分视频、网盘解析页）不会完全跟随暖纸主题，需要后续逐页替换。
- 365 条既有编译 warning 未清理。
- 界面文案已清理；源码注释、日志 TAG、内部包名、历史报告与 CHANGELOG 中的旧代号仍保留，避免与版权头和来源追溯冲突。

## 7. 证据

- `build_r227_compile_brand.log`、`build_r227_compile_brand2.log`：品牌清理后的 Kotlin 编译，`BUILD SUCCESSFUL`。
- `build_r227_assemble3.log`：最终 `assembleDebug`，`BUILD SUCCESSFUL in 6m 18s`。
- `app/build/outputs/apk/debug/app-arm64-v8a-debug.apk`、`app-universal-debug.apk`：本轮产物。
