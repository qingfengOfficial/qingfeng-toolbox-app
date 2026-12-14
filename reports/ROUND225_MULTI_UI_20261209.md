# ROUND225 · 多模块 UI 与适配增强

日期：2026-12-09  
版本：v2.3（versionCode 93，不改变用户已收口的版本号）  
状态：**按用户要求未编译、未打包 APK**

## 本轮用户需求

1. 关于页图标改为清风。
2. 合并“在线影视”和“视频播放器”。
3. 加上 APK Voyage 的视频接口。
4. 优化文件管理器显示。
5. 补足音乐 API / 接口音乐列表的信息展示（对照 Voyage）。
6. 加强阅读器书源适配。
7. 恢复 2.3 之前的公告。

## 实际修改

### 1. 关于页清风图标

- 新增 `feature-yunx/src/main/res/drawable/qf_about_icon.png`，取自 `app/src/main/res/mipmap-xxxhdpi/ic_launcher.png`（192×192，清风 launcher 图标）。
- `AboutScreen.kt` 的 `painterResource(R.drawable.icon)` 改为 `R.drawable.qf_about_icon`。
- `vm_about_icon` 的中/繁/英/法/日文案改为清风工具箱图标；关于页应用名/版本行去掉 YunX 品牌。
- AGPL 上游版权头保留，没有替换开源声明。

### 2. 在线影视并入视频播放器

- `ToolsScreen.kt` 删除独立“在线影视”`ToolItem`，视频播放器描述改为包含在线影视、IPTV、目录搜索和接口管理。
- `VideoCenterScreen.kt`：
  - `VideoTab` 新增 `CINEMA("影视")`；
  - 底部胶囊导航增加“影视”tab；
  - 首页增加“在线影视与直播”功能卡；
  - 顶栏标题、副标题、图标和动作补齐 CINEMA 分支；
  - 内容区在 CINEMA 时嵌入 `OnlineCinemaScreen(embedded = true)`。
- `OnlineCinemaScreen.kt` 新增 `embedded: Boolean = false` 参数；内嵌时隐藏独立 `QfTopAppBar`，保留原有片库/IPTV/收藏三个子 tab。
- `QfRoutes.ONLINE_CINEMA` 路由保留，旧入口和深链仍可打开独立页面；工具页不再重复列出。

### 3. Voyage 视频接口

- 新增 `VoyageVideoApiPresets.kt`，从用户提供的 `voyage-release-1.0.17-alpha.01-arm64-v8a.apk` 的 dex 字符串中提取 16 个 HTTPS 苹果CMS V10 接口地址，名称按来源归类。
- `VideoApiImport.kt` 的批量导入弹窗增加“填入 Voyage 接口（16）”按钮；点击后只填充输入框，仍由用户核对并确认导入，不自动启用、不自动请求。
- `VideoApiHome.kt` 空状态增加说明：“批量导入中可一键填入 Voyage 1.0.17 的接口清单，确认授权后再导入”。
- 仅收录 HTTPS；接口合法性仍走既有 `isHttpUrl`、长度、类型与数量校验（最多 30 个）。

### 4. 文件管理器显示

- `FileBrowserScreen.kt`：
  - 列表行补充修改时间，格式 `yyyy-MM-dd HH:mm`；文件行同时显示大小、MIME 类型、修改时间；
  - 网格卡片高度由 112dp 调整为 126dp，补充文件夹/文件时间；
  - 新增 `fileTimeText()`，未知时间显示“时间未知”。
- 进一步压缩纵向占用：
  - 顶栏去掉“固定双栏 · 左右独立目录”副标题，改为单行“双窗口文件浏览”；
  - 移除页面顶部“双栏文件工作区”摘要卡；
  - 每个窗口原先的标题行、当前目录行、面包屑统计行合并为一行：左右标识 + 目录路径 + 项数 + 已选数量 + 上一级 + 更多菜单；左右窗格始终并排显示。
  - “新建文件夹 / 新建文件 / 排序 / 全选”收进窗口“更多”菜单；
  - 九个类型筛选 chip 改为“筛选：全部”下拉菜单 + “隐藏项”开关 chip，只保留一行；
  - 根目录快捷导航只在存储根目录显示，保留存储/下载/图片/音乐四项。
- 原有分页渲染、双栏、类型筛选、隐藏项、排序和批量操作逻辑保留。

### 5. 音乐 API / 列表信息

- `MusicApiSettingsSheet.kt`：
  - 新增“当前使用”卡，显示直连或自定义代理的当前地址和能力范围；
  - 预设节点改为带 `node` 与 `features` 的数据结构，列表显示节点类型、支持能力（搜索/榜单/歌单/播放链接/歌词）。
- `MusicSearchScreen.kt`：
  - 搜索结果增加 `detailText` 行；
  - 无音质标记的单曲显示“音质未标注”，避免信息空缺；
  - 保留平台标签、专辑、歌手与时长。
- `MusicEcosystemSheet.kt`：
  - LX 音源行补充“脚本源 / 文件源（自动更新）”模式，和版本、作者、标签一起展示。

### 6. 阅读器书源适配

- `ReaderLegadoBookSourceAdapter.kt` 新增 `normalizeLegacyFields()`：
  - 顶层别名：`sourceUrl` / `url` / `baseUrl` → `bookSourceUrl`；`name` / `title` → `bookSourceName`；`group` → `bookSourceGroup`；`ruleSearchUrl` → `searchUrl`。
  - 旧版扁平搜索字段 `ruleSearchList` / `ruleSearchName` / `ruleSearchAuthor` / `ruleSearchKind` / `ruleSearchLastChapter` / `ruleSearchIntroduce` / `ruleSearchCoverUrl` / `ruleSearchNoteUrl` / `ruleSearchBookUrl` 归入 `ruleSearch` 对应键。
  - 旧版 `ruleBookInfo*`、`ruleToc*` / `ruleChapter*`、`ruleContentText` / `ruleContentSource` 归入对应规则对象。
  - 仅在目标规则缺失时补齐，不覆盖已有新格式；未知字段仍保留在原始 JSON 中。
- `parseRaw()` 先规范化再交给 Legado `BookSource.fromJson`，导入保存的原始 JSON 不被改写。

### 7. 公告历史

`AppVersion.kt` 的 `ANNOUNCEMENTS` 由 1 条恢复为 5 条，按日期倒序：

- v2.3 修复与功能更新（2026-12-09，原公告，补充本轮更新点）
- v2.2 阅读与局域网快传（2026-11-12）
- v2.2 局域网快传与断点续传（2026-11-08）
- v2.2 音乐榜单与书源封面（2026-10-23）
- v2.1 书源导入与搜索兼容（2026-10-18）

历史条目内容取自 `reports/ROUND93/94/95/96_UPDATE_NOTICE` 与 `reports/history/ROUND33/43/44/45`，只做摘要，不改变当前 `ANNOUNCEMENT_ID` 和 `PREF_LAST_SEEN_ANNOUNCEMENT_CODE` 的自动弹出逻辑。

## 涉及文件

- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/FileBrowserScreen.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicApiSettingsSheet.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicEcosystemSheet.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicSearchScreen.kt`
- `app/src/main/java/com/toolbox/allinone/media/VideoApiHome.kt`
- `app/src/main/java/com/toolbox/allinone/media/VideoApiImport.kt`
- `app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt`
- `app/src/main/java/com/toolbox/allinone/media/VoyageVideoApiPresets.kt`（新增）
- `app/src/main/java/com/toolbox/allinone/media/onlinecinema/OnlineCinemaScreen.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderLegadoBookSourceAdapter.kt`
- `app/src/main/java/com/toolbox/allinone/ui/screens/ToolsScreen.kt`
- `feature-yunx/src/main/kotlin/com/yunx/app/ui/screens/AboutScreen.kt`
- `feature-yunx/src/main/res/drawable/qf_about_icon.png`（新增）
- `feature-yunx/src/main/res/values*/strings_vm_misc.xml`

## 验证与边界

- **未运行 Gradle 编译、未生成 APK**：遵循本轮“先不编译”的明确要求。
- 未完成真机验收；以下仍需上机确认：
  - 视频中心“影视”tab 内嵌后的滚动、返回栈和播放页跳转；
  - Voyage 接口实际可用性、授权与地区网络；
  - 文件列表时间读取（部分 SAF 提供方可能返回 0，已显示“时间未知”）；
  - 旧版扁平书源的实际搜索/目录/正文解析；
  - 音乐代理节点与 LX 音源的实际取链。
- Voyage 接口来自第三方 APK，列表仅作为可选的导入模板，应用不预置为默认源，也不代替用户确认站点授权。
- 版本号仍为 2.3 / 93；没有自行升到 2.4。
