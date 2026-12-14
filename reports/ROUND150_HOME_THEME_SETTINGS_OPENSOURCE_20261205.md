# Round150 · 首页重做 / 主题配色 / 设置信息补全 / 源码参考页

日期：2026-12-05
版本：2.5.4 / versionCode 22
状态：**只改代码，未编译、未出包**（按用户要求，编译前需另行确认）

## 1. 首页（HomeScreen.kt 全量重写）

### 原实现的问题
- 同一屏里叠了四层同质装饰：`HomeStatusHeader`（时间/天气卡）、`FeatureHero`（品牌横幅）、
  `QfMetricGrid`（四格数字）、`QfQuickActionRail` + 三颗 `QfActionPill` + 一整行「个人工作台」。
- 工具列表是单列大卡（图标 + 名称 + 说明 + 离线行 + 星标 + 箭头），一屏只能看 3 个，42 项要滑很久。
- 数字指标里放「本地优先 ON」这种非数字，读起来是噪音。

### 新结构（从上到下）
1. **品牌概览卡**：渐变底（`primary → qfMix(primary, tertiary, 0.42)`）+ 顶部高光；
   左上「清风工具箱 · 本地优先」+ 问候语（按小时切换）+ 日期；右上天气胶囊（温度/城市）+ 公告 + 设置；
   底部三项统计：全部工具 / 我的收藏 / 最近使用。
2. **搜索框**：圆角 18、无边框线、白底投影，空态时右侧是「搜索全部内容」入口。
3. **最近使用**：横向胶囊（图标 + 名称），仅在无搜索词且有条目时出现。
4. **快捷入口**：4×2 图标阵列，计算 / 文件 / 阅读 / 音乐 / 日历 / 备忘 / 闹钟 / 生活。
5. **全部工具**：分类筛选条（全部、收藏 + `toolItems` 里出现过的全部分类），下面两列网格。
6. **网格卡**：分类色图标（13% 底 + 同色图标）、右上星标可直接收藏、名称、一行说明、可选状态标签（成熟/核心/升级/联网…）。

### 行为保持
- `openTool()` 仍写最近使用；音乐/阅读/视频仍走各自路由。
- 收藏仍写 `favorite_tools` 并刷新桌面小组件。
- 公告仍按「版本或公告 ID 未读」弹一次。
- 文件外部打开（`initialFileRequest`）与全局搜索入口不变。

## 2. 主题配色（Theme.kt / QfDesignSystem.kt）

| 令牌 | 旧（浅） | 新（浅） | 旧（深） | 新（深） |
|---|---|---|---|---|
| background | `#F9FAFC` | `#F3F5F9` | `#0F1216` | `#0B0E12` |
| surface | `#F9FAFC` | `#FFFFFF` | `#171A1F` | `#15191E` |
| surfaceVariant | `#E1E5E9` | `#E8EDF3` | `#424951` | `#222932` |
| onSurfaceVariant | `#303840` | `#4B5560` | `#F0F4F8` | `#AEB8C3` |
| outlineVariant | `#C8CCD1` | `#D5DCE4` | `#66717C` | `#333C46` |

- 旧方案背景与卡片同为近白色，全靠 1dp 灰描边分层，观感「一片灰白」；新方案底、卡分离，靠投影与明度差分层。
- 深色旧方案 `onSurfaceVariant` 为近白 + `surfaceVariant` 中灰，二级文字过亮、卡片过灰；新方案整体压暗、卡片抬亮。
- `QfSurface`：描边透明度原生 0.52 → 0.42，`tonalElevation` 归零，保留投影（glass 5dp / 原生 2dp）。
- 新增 `qfMix(a, b, t)` 公开混色，页面可直接做品牌渐变而不复制色板逻辑。

## 3. 设置信息补全（SettingsScreen.kt）

- **修错**：关于页原来显示 `AppVersion.NAME` / `AppVersion.CODE`（硬编码 v2.3 / versionCode 5），
  与实际包 2.5.4 / 22 不一致。改为读已安装包的 `versionName` 与 `longVersionCode`。
- 关于 → 应用信息新增/更新：版本号（含 debug / release）、设备架构（`Build.SUPPORTED_ABIS`）、
  数据原则（本地优先、不接统计 SDK）、开源参考（可点）。
- 「版本公告」副标题由硬编码版本改为真实版本。
- 关于卡片底部新增整宽「源码参考与使用」按钮，与「版本公告 / 检查更新」并列但独立一行，避免三键挤在一排。

## 4. 新增「源码参考与使用」页（OpenSourceScreen.kt）

- 路由：`QfRoutes.OPEN_SOURCE = "open_source"`，注册在 `MainScreen`，并加入 `isFullScreenFeatureRoute`
  （全屏、不显示底栏）。
- 内容分组：
  - 本项目许可：AGPL-3.0，说明上游版权与分发义务。
  - 源码级集成：Legado（GPL-3.0，TXT 分章 / EPUB / 编码探测 / 书源规则引擎）、
    LocalSend Kotlin（Apache-2.0，协议与状态机）、YunX 云析（AGPL-3.0，网盘媒体解析）、MeloX（GPL-3.0，音乐交互参考）。
  - 基础框架：Compose/M3、Navigation、Room/WorkManager、Media3、Glance、CameraX、Coroutines、Accompanist。
  - 界面与媒体：Haze、Coil、FFmpegKit（LGPL-3.0）、Jaudiotagger（LGPL-2.1）。
  - 解析与网络：OkHttp/Okio、Gson、Jsoup(MIT)、JsoupXpath、json-path/json-smart、Rhino(MPL-2.0)、
    QuickJS wrapper（待核验）、PDFBox、Commons Compress、commonmark(BSD-2)、ZXing。
- 每条标注：许可证胶囊、是否「已移植」、用途一句话、仓库可点（浏览器打开）。
- 末尾使用说明：保留署名、修改披露、按需联网、免责。
- 数据与仓库 `THIRD_PARTY_NOTICES.md` 对齐；QuickJS 二进制来源仍标注「待核验」，不写成合规完成。

## 5. 待用户确认

- 首页是否接受「品牌卡 + 两列网格」这一版（对照图 `reference/home_redesign_mock.png`）。
- 主题底色加深是否可接受（浅色偏冷灰、深色更黑）。
- 源码页条目粒度是否够；是否需要补「查看完整 NOTICE」入口。
- 是否编译出包（当前未运行 Gradle）。
