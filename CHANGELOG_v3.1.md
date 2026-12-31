# 清风工具箱 v3.1 更新公告记录

> 记录时间：2026-12-21（UTC+8）  
> 版本基线：versionName 3.1 / versionCode 31（R61）  
> 主题：MT 管理器风格双窗口文件浏览器 + 本地存储与文件夹面板 + MT 风格 APK 分析器

## 一、设计依据（解包核对）

- 样本：官方 MT 管理器 v2.26.12 APK（只读研究，不分发）。`
/home/user/mt-manager-work/` 保存 apktool 反编译结果、`aapt2 dump resources` 输出、559 个 layout 的结构导出（`layouts_xml/`、`layouts_meta.json`）、`resources_values.txt`、`streams` 及官方手册样张。
- 官方样张：`mt-design/assets/mt-main-dual-pane.png`、`mt-main-file-types.png`、`mt-sidebar-dark.jpg`、`mt-settings.jpg`、`mt-theme-picker.jpg`；拆解文档 `mt-design/MT管理器设计拆解.md`。
- 像素/资源核对结论：
  - 顶栏与状态栏 `#303030`；内容纸面 `#FAFAFA`；主文字约 `#1F1F1F`；次级文字 `#757575`；强调色资源值 `#1E88E5`。
  - 左右窗口之间为 `#9D9D9D` 起、向右渐隐到 `#EAEAEA` 的细分隔带。
  - 文件夹图标方块 `#252525`、白色文件夹；普通文件按类型使用整块彩色方块（官方样张文本蓝约 `#3F5FB0`、压缩包棕 `#7B5448`）。
  - 主界面 = 暗色路径顶栏（菜单 + 路径 + 文件夹/文件/储存摘要 + 溢出）+ 左右双栏列表 + 底部 5 个等距无文字图标（后退/前进/新建/交换/上一级）。
- 边界：仅借鉴布局、色彩与交互模式，不复制 MT 的源码、专有图标、Logo 或品牌素材；APK 分析器为自研能力，不提供回编译、DEX 反编译或改包签名。

## 二、MT 风格双窗口文件浏览器

- 新增 `filetools/MtFileBrowserUi.kt`：与真实页面共用的 MT 风格组件与纯函数：
  - `MtBrowserTopBar`：暗色顶栏，左侧菜单按钮打开本地存储面板，中间 20sp 白色路径 + 12.5sp 灰摘要（`文件夹: N 文件: M 储存: x.xxG/y.yyG`），右侧溢出菜单。
  - `MtBrowserSearchBar`：暗色搜索顶栏，替代原先在 Scaffold 外、容易被遮挡的搜索条。
  - `MtBrowserDivider`：5dp 水平渐变分隔带（`#9D9D9D → #EAEAEA`）。
  - `MtBrowserFileList`：平铺列表/网格；文件夹 `#252525` 底托 + 白色文件夹；文件按扩展名整块着色（文本 `#3F5FB0`、压缩包 `#7B5448`、APK `#2E7D32`、图片 `#7B3FA0`、视频 `#C62828`、音频 `#00838F`、代码 `#00695C`、字体 `#6A1B9A`、其他 `#616161`）；16sp 文件名 + 12sp `yy-MM-dd HH:mm 大小`；选中行浅蓝底 + 蓝色对勾。
  - `MtBrowserBottomBar`：常态 5 个等距无文字图标（后退 / 前进 / 新建菜单 / 交换左右窗口 / 上一级），支持底栏上滑打开本地存储；选中文件后切换为 5 个操作（复制到另一窗口 / 移动到另一窗口 / 删除 / 分享 / 更多：重命名、压缩为 ZIP、属性、取消选择）。
- 重写 `FileBrowserScreen` 主界面：
  - 双窗口默认开启，左右各占 50% 权重，中间渐变分隔；当前窗口顶部 2dp 蓝色焦点线，顶栏路径随当前窗口变化。
  - `PaneState` 新增 `forward` 前进历史；`goUp` 后退时把当前目录压入前进栈，`goForward` 前进并回压后退栈；进入子目录、书签、本地文件夹时清空前进栈；交换窗口同步交换前进/后退栈。
  - 排序弹窗（名称 A-Z/Z-A、大小升/降、按类型）、筛选弹窗（全部/图片/视频/音频/文档/压缩包/安装包/代码/字体 + 显示隐藏项），均作用于当前窗口；搜索仅作用于当前窗口。
  - 权限引导卡片与空目录页改为 MT 扁平纸面 + 深色方块图标 + `MtButton`，移除旧版圆角卡片与胶囊芯片栏。
  - 移除已不再使用的旧单栏 `FilePane` / `FileOperationBar` / `OperationItem` / `QuickNavChip` 死代码。
- 预览：新增 `MtFileBrowserScreenshotTest.kt` 与 `MtFileBrowserShowcase`，真实 Compose 组件渲染 `file-browser-mt-dual.png`（390×780dp）。

## 三、MT 风格「本地存储与文件夹」面板

- 新增 `filetools/MtLocalStorageSheet.kt`：
  - 暗色标题区（主题蓝小字「本地」、白色「本地存储」、灰字容量摘要、关闭按钮）+ 3dp 容量进度条（白 14% 轨道 + 主题蓝填充）。
  - 「本地」分组：根目录 `/`、内部存储、Download、Documents、DCIM、Pictures、Music、Movies；每行 42dp 深色方块 + 彩色角标 + 名称 + 路径 +「打开」标签；点击后打开到当前焦点窗口。
  - 「已添加的文件夹」分组：空态说明或已添加文件夹列表（支持删除）；底部「添加当前目录」（描边）与「添加文件夹」（实心）按钮。
  - 权限说明：Android 11+ 浏览内部存储与根目录需要「所有文件访问」；未授权时可通过 SAF 添加单个文件夹。
- `FileBrowserDialogs`/`FileBrowserScreen` 接线：
  - 新增 `OpenDocumentTree` 添加文件夹 launcher：取持久读写权限、校验目录可读、重名/50 项上限校验；系统未保留长期授权时给出提示。
  - 新增 `openLocalFolder(path)`：存在且可读时直接切到当前窗口并清空历史；不可读且 Android 11+ 未授权时提示并尝试跳到「所有文件访问」设置页。
  - 顶栏菜单按钮与溢出菜单入口改为「本地存储与文件夹」；容量通过 `StatFs` 读取真实总容量/可用容量。
- `FileBrowserVisuals.kt` 新增纯函数：`LocalFolderShortcut`、`LocalFolderKind`、`localStorageFolderShortcuts`、`storageUsedFraction`、`storageSummaryText`。
- 预览：`MtLocalStorageSheetScreenshot` 渲染 `local-storage-mt.png`。

## 四、MT 风格 APK 分析器

- `filetools/MtStyleUi.kt`：MT 风格令牌与组件（`MtPalette`、`MtColors`、`mtPalette`、`rememberMtPalette`、`MtTopBar`、`MtIconTile`、`MtSectionLabel`、`MtDivider`、`MtInfoRow`、`MtPreferenceRow`、`MtBarAction`、`MtBottomBar`、`MtButton`）；浅色纸面/列表/底栏统一 `#FAFAFA`，图标底托 `#252525`。
- 重写 `ApkAnalyzerScreen.kt` UI（保留 `ApkInspector` 等纯解析逻辑）：
  - 无状态 `ApkAnalyzerContent` + 有状态 `ApkAnalyzerScreen`；暗色顶栏显示文件名与摘要，右上「选择 APK」「重新解析」，底栏 5 个等距图标（返回 / 选择 / 复制包名 / 复制签名 / 重新解析）。
  - 内容按扁平分组：安装包信息（54dp 图标底托 + 应用名 + DEBUG 标 + 包名/版本/SDK/大小/条目/DEX/ABI/资源表）、组件计数（四列）、签名证书 SHA-256、声明权限、ZIP 结构（按类型图标底托/角标/颜色 + 条目名 + 类型/大小/压缩后 + 单条提取）。
  - 空态、加载、错误、复制包名/签名提示完整接线。
- 预览：`MtApkAnalyzerLoadedScreenshot`、`MtApkAnalyzerEmptyScreenshot`。

## 五、测试与验证

- `:app:compileDebugKotlin`：修复 `saveBookmarks` 前向引用（移至 launcher 之前）后通过；日志 `/home/user/qf_r61_compile3.log`、`/home/user/qf_r61_compile4.log`、`/home/user/qf_r61_compile5.log`。
- 新增 JVM 单测：
  - `filetools/MtStyleAssetsTest.kt`（4 项）：本地目录快捷入口、容量计算/格式化、MT 调色板 token、APK 条目类型角标/颜色。
  - `filetools/MtFileBrowserUiTest.kt`（4 项）：容量短格式、文件类型色块、未知时间、空目录标题/摘要。
- 全量单测：`:app:testDebugUnitTest` BUILD SUCCESSFUL 5m28s（`/home/user/qf_r61_test1.log`），**174/174 通过**（38 套件，0 失败 0 错误 0 跳过）；新增套件 `MtFileBrowserUiTest` 4/4、`MtStyleAssetsTest` 4/4。
- 截图测试：`:app:updateDebugScreenshotTest --tests ...MtFileBrowserScreenshotTest* --tests ...MtApkAnalyzerScreenshotTest*` BUILD SUCCESSFUL 3m12s（`/home/user/qf_r61_shot5.log`），生成/刷新 4 张参考图（`app/src/screenshotTestDebug/reference/com/toolbox/allinone/ui/preview/`）：`MtFileBrowserDualPaneScreenshot_MT风格双窗口文件浏览器_*.png`、`MtApkAnalyzerLoadedScreenshot_APK分析器 MT风格_*.png`、`MtApkAnalyzerEmptyScreenshot_APK分析器 空态_*.png`、`MtLocalStorageSheetScreenshot_本地存储文件夹 MT风格_*.png`。
- Release 打包：先 `:app:mergeDexRelease`（`-Xmx2300m`）BUILD SUCCESSFUL 7m50s（`/home/user/qf_r61_release1.log`）；再 `:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease`（`-Xmx1536m -XX:MaxMetaspaceSize=448m -XX:ReservedCodeCacheSize=128m`）BUILD SUCCESSFUL 3m37s（`/home/user/qf_r61_release2.log`）。三包 `aapt2` 校验 versionCode 31 / versionName 3.1 / minSdk 29 / targetSdk 35 与 ABI 对应；`apksigner` 签名 SHA-256 均为 `8252166e...a6362d`；dex 命中新公告 ID 与 `MtFileBrowserUiKt`/`MtLocalStorageSheetKt`。三包及 SHA-256 见 `清风工具箱-v3.1-R61-正式包/`。

## 六、未验证边界与风险

- 无 ADB / 真机 / 模拟器：双窗口点按、长按多选、SAF 添加文件夹、所有文件访问跳转、上滑面板、搜索输入等在真机上的手势与输入法行为未实测；截图仅是 layoutlib 渲染，不能替代真机验收。
- `Mount`/外置 SD 卡与厂商 ROM 的根目录可读性差异未实测；根目录 `/` 在部分系统上可能列不出内容，可改用内部存储或 SAF 添加文件夹。
- MT 管理器为闭源商业软件，本版本只借鉴布局/视觉语言，不含其源码、专有图标与品牌素材；APK 分析器仍不支持回编译、DEX 反编译与改包签名。
