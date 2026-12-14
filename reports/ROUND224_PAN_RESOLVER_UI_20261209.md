# Round 224 — 网盘解析 UI 重写与云析残留清理

日期：2026-12-09
版本：`2.3 (93)`（按要求不升版本号）

## 这次改了什么

### 1. 内嵌网盘解析外壳重写

`feature-yunx/src/main/kotlin/com/yunx/app/ui/QfPanResolverChrome.kt` 新增清风专用外壳：

- 顶部改为 64dp 紧凑品牌栏：返回、云下载图标、标题「网盘解析」、动态副标题。
- 去掉 YunX 独立 App 的中号柔性顶栏和「清风网盘解析引擎」小字。
- 公告 / 收藏 / 排序入口保留，但换成 42dp 紧凑图标，公告带未读数角标。
- 底部导航从 Material `ShortNavigationBar` 改为悬浮胶囊栏：`surfaceContainerHigh` 底、选中项 `primaryContainer` 药丸、圆角 26dp，带导航栏安全区。
- 横屏侧栏换成清风主题的 `QfPanNavigationRail`，不再直接使用 YunX 的 `NavigationRail` 外壳。

### 2. 解析首页重做

`ResolveScreen.kt` 的内嵌模式入口卡改为 `QfResolveHero()`：

- 渐变主卡：primaryContainer → tertiaryContainer → surfaceContainerHigh。
- 46dp 云下载图标、标题「粘贴链接，直接解析」、能力说明。
- 横向平台标签：夸克 / 百度 / 迅雷 / UC / 115 / 123 / 139 / 光鸭 / 蓝奏 / 优享。
- 输入框空态时提供「粘贴剪贴板」按钮；解析按钮改为 52dp、18dp 圆角并带图标。
- 保留原有提取码、常用收藏、解析结果和错误提示。

### 3. 内嵌设置页收口

`SettingsScreen.kt` 增加 `embeddedInToolbox`：

- 内嵌时只保留：下载引擎、下载线程、下载目录、下载设置、缩略图、剪贴板识别、认证备份/恢复。
- 隐藏独立 App 的主题外观、语言、检查更新、网络与更新、日志导出、链接唤起、关于、支持开发、QQ 群、上游 GitHub 入口。
- 这样「网盘解析」里看到的是解析/下载设置，而不是另一个 App 的设置中心。
- 另外按本轮追加要求，设置页的「支持开发」和「QQ 交流群」入口已从源码中移除；引导页的 QQ 群胶囊也一并移除。

### 4. 云析/YunX 可见文案清理

- `ToolsScreen`：工具描述改为「清风网盘解析」，标签「云析解析」改为「链接解析」。
- `FileToolsScreen`：去掉「YunX 完整…」。
- `OpenSourceScreen`：上游条目标题改为「网盘解析引擎（上游源码）」。
- `SettingsScreen` / `MainScreen` / `AboutScreen` / `DriveScreen` / `OnboardingScreen` / `SupportScreen` / `DownloadDebugScreen` 中的可见 YunX/云析字样改为「网盘解析」「内置账号模块」「清风」等。
- 中文字符串：`Pictures/YunX` → `Pictures/Qingfeng`，`yunx:// 自有协议` → `清风自有协议`，Gopeed 示例路径 `.../YunX` → `.../Qingfeng`。
- 开源许可与源码版权头仍保留上游 AGPL 归属，不做删除。

## 未做

- 按要求本轮先不编译、不产 APK。
- 现有 `MediaPlayerScreen` / `R223` 音乐改动未触碰。
- 上游 `feature-yunx` 的解析、账号、下载业务逻辑未改。

## 后续编译时重点看

1. `SettingsScreen` 新增 `embeddedInToolbox` 分支的 Compose 作用域。
2. `QfPanResolverChrome.kt` 的 `BadgedBox`、`surfaceContainerHigh` 在当前 Material3 版本下是否可用。
3. `ResolveScreen` 的剪贴板粘贴按钮与原有剪贴板自动识别是否冲突。
