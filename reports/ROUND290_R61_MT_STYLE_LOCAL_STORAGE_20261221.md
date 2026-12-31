# ROUND290 / R61 报告：MT 风格双窗口文件浏览器、本地存储面板与 APK 分析器

- 日期：2026-12-21（UTC+8）
- 版本：v3.1 / versionCode 31
- 源码根：`/home/user/Doubao/chats/38458298403296514/src`
- 修改前备份：`/home/user/qf_r61_backup/`（含 R61 最初版本三文件、AppVersion、build.gradle.kts、README、CHANGELOG_v3.0）

## 一、背景与纠偏

- 用户先要求「模仿 MT 管理器样式 UI 设计」「新增本地存储文件夹」，首版仅将 MT 配色套到单栏 APK 分析器与本地存储面板；用户指出颜色不对且未体现双窗口，并质疑是否解包查看。
- 复核 `/home/user/mt-manager-work/`（v2.26.12 APK apktool 反编译、aapt2 `resources_values.txt`、559 个 layout、官方手册样张）与 `/home/user/Doubao/chats/38458298403296514/mt-design/MT管理器设计拆解.md`：
  - 颜色：顶栏 `#303030`，纸面 `#FAFAFA`，分隔 `#9D9D9D` 向右渐隐，文件夹底托 `#252525`，文件类型整块着色（文本 `#3F5FB0`、压缩包 `#7B5448`），强调蓝 `#1E88E5` 仅做焦点/选中。
  - 主界面：左右双窗口、路径+文件夹/文件/储存摘要顶栏、底部 5 个等距无文字图标。
- 据此重写文件浏览器主界面与列表，并保留此前完成的本地存储面板、APK 分析器与单测。

## 二、关键实现

- `filetools/MtStyleUi.kt`：MT token 与组件；浅色 `surface/paper/bottomBar` 统一 `#FAFAFA`、`tile` 改 `#252525`。
- `filetools/MtFileBrowserUi.kt`（新）：
  - 纯函数 `mtFileVisual`（按扩展名返回图标与类型色块）、`mtTimeText`（`yy-MM-dd HH:mm`）、`mtStorageShort`、`mtPaneTitle`、`mtPaneSummary`。
  - 组件 `MtBrowserTopBar`、`MtBrowserSearchBar`、`MtBrowserDivider`、`MtBrowserFileList`（列表/网格，选中浅蓝+对勾，空态）、`MtBrowserBottomBar`（常态 5 键 + 选中态 5 键，底栏上滑打开本地存储）、`MtFileBrowserShowcase`（设计预览）。
- `filetools/FileBrowserScreen.kt`：
  - `PaneId`/`BrowserEntry`/`PaneState` 改 internal；`PaneState` 增 `forward` 前进栈；`goUp` 压入前进栈，新增 `goForward`；`openEntry` 进入子目录、`openBookmark`、`openLocalFolder` 清空前进栈；`swapPaneDirectories` 同步交换前进栈。
  - 主界面 `Scaffold` 改为 `MtBrowserTopBar`（搜索时切换 `MtBrowserSearchBar`）+ 双窗口 `MtBrowserFileList` + `MtBrowserDivider` + `MtBrowserBottomBar`；顶栏菜单含搜索、排序、筛选、全选、清除选择、收藏当前目录、本地存储与文件夹、单/双栏、列表/网格、交换、底栏留白、刷新、重选根目录。
  - 新增排序/筛选 AlertDialog（使用 `applyActiveSort`、`typeFilter`、`showHidden`）；状态条改主题蓝浅底；权限卡片与根目录选择卡片改 MT 扁平样式；删除旧单栏 `FilePane`/`FileOperationBar`/`OperationItem`/`QuickNavChip`。
  - 保留既有复制/移动/删除/重命名/分享/压缩/解压/属性/新建文件夹/新建文件/书签/本地存储 launcher（`saveBookmarks` 前移修复前向引用编译错误）。
- `filetools/MtLocalStorageSheet.kt`、`FileBrowserVisuals.kt`：本地存储面板与 8 个快捷入口、容量进度条、SAF 添加文件夹、添加当前目录、删除书签。
- `filetools/ApkAnalyzerScreen.kt`：MT 风格无状态内容 + 暗色顶栏 + 底栏 5 键 + 分组信息/ZIP 列表/提取。
- 测试：`app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/{MtFileBrowserScreenshotTest.kt,MtApkAnalyzerScreenshotTest.kt}`；JVM 单测 `MtStyleAssetsTest.kt`（4）、`MtFileBrowserUiTest.kt`（4）。
- 版本：`AppVersion.NAME=3.1/CODE=31` + R61 公告；`app/build.gradle.kts` 31/3.1；`README.md`、`CHANGELOG_v3.1.md`。

## 三、验证

- `:app:compileDebugKotlin`：修正 `FileBrowserScreen.kt:292 Unresolved reference 'saveBookmarks'`（将 `saveBookmarks` 移至 launcher 前）后 BUILD SUCCESSFUL；后续搜索栏/权限卡片/死代码清理后再次编译通过（`qf_r61_compile5.log`）。
- 单测：`:app:testDebugUnitTest` 174/174 通过，38 套件（`qf_r61_test1.log`）；新增 `MtFileBrowserUiTest` 4、`MtStyleAssetsTest` 4。
- 截图：`:app:updateDebugScreenshotTest`（`qf_r61_shot5.log`）刷新全部 4 张 MT 风格参考图（双窗口、APK 分析器加载/空态、本地存储面板）。
- Release：`:app:mergeDexRelease`（`-Xmx2300m`）BUILD SUCCESSFUL 7m50s（`qf_r61_release1.log`）→ `:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease`（`-Xmx1536m -XX:MaxMetaspaceSize=448m -XX:ReservedCodeCacheSize=128m`）BUILD SUCCESSFUL 3m37s（`qf_r61_release2.log`）。
- APK 校验：三包 `com.toolbox.allinone` versionCode 31/versionName 3.1、minSdk 29/targetSdk 35；ABI arm64-v8a、四架构、x86_64；签名 SHA-256 `8252166e663f787f09aaa61a6319d19b42a533f4dd841b7e96d37dc0e1a6362d`；dex 命中 `v3_1_mt_style_file_browser_local_storage_2026_12_21`、`MtFileBrowserUiKt`、`MtLocalStorageSheetKt`。
- 正式包：`清风工具箱-v3.1-R61-正式包/` 含三 APK、`SHA256SUMS.txt`、发布说明与真机验收清单；设计预览：`清风工具箱-v3.1-R61-设计预览/` 4 张。

## 四、未验证边界与风险

- 无 ADB/真机/模拟器：双窗口交互、SAF 文件夹授权、所有文件访问跳转、搜索输入法、上滑手势、长按多选未真机实测；layoutlib 截图不能替代真机验收。
- 根目录 `/` 与部分厂商 ROM 的存储目录可读性未实测；不可读时已提供内部存储/SAF 备用入口与提示。
- MT 管理器仅借鉴布局/视觉语言，无源码、专有图标或 Logo；APK 分析器不提供回编译、DEX 反编译或改包签名。
