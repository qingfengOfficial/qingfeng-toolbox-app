# Round305 · 清风工具箱 R75 开源移植与 UI/权限增强报告（2026-12-23）

- 工程：`/home/user/Doubao/chats/38458298403296514/src`
- 版本：**2.6 / versionCode 26（未变）**
- 范围：Voyage 开源候选清单 #20、#21、#26、#27、#28、#29、#30、#31、#32
- 构建环境：JDK 17、AGP 8.13.2、Kotlin 2.4.21、compileSdk 36 / targetSdk 35 / minSdk 29、Compose BOM 2026.06.01（ui 1.11.4），4GB 内存串行 Gradle。

## 一、完成项

| 编号 | 项目 | 实现 | 关键文件 |
|---:|---|---|---|
| #20 | ECDICT / chinese-xinhua / chinese-dictionary（MIT） | 内置 gzip SQLite（26.7MB）38,243 英汉 / 14,810 汉字 / 304,228 词语 / 30,895 成语 / 14,031 歇后语；首次解压私有目录，分类搜索 + 展开释义 | `assets/dict/offline_dict.db.gz`、`texttools/DictionaryRepository.kt`、`texttools/DictionaryScreen.kt` |
| #21 | hanzi-writer-data（Arphic Public License） | 内置 3500 常用字笔顺 zip（4.6MB）；Canvas 按中线 PathMeasure 生长动画；上一笔/下一笔/重播/0.5×–1.5×；非常用字在线补字缓存；联动词典字义 | `assets/hanzi/strokes_3500.zip`、`texttools/HanziStrokeRepository.kt`、`texttools/HanziStrokeScreen.kt` |
| #26 | CyberChef 配方思路（Apache-2.0） | Kotlin 原生 28 算子：Base64/Base64URL/Base32/URL/Hex/摩斯、ROT13/凯撒/XOR、MD5/SHA-1/SHA-256/SHA-512/HMAC-SHA256、大小写/反转/去空白/行去重/行排序/JSON 格式化压缩/JWT；增删排序、参数、分步预览、复制、回填 | `texttools/CyberRecipeEngine.kt`、`texttools/CyberRecipeScreen.kt` |
| #27 | backdrop 1.0.6（Apache-2.0） | NavHost 用 `layerBackdrop` 登记内容层；`LiquidCapsuleNav` 在 glassChrome 走 `drawBackdrop` + `blur` + `Highlight.Default` + 薄玻璃表面，Haze 保留回退 | `ui/MainScreen.kt`、`ui/LiquidCapsuleNav.kt` |
| #28 | Miuix squircle 0.9.3（Apache-2.0） | 本地 AAR（仅 `minCompileSdk` 37→29 元数据调整）+ `miuix-shader`；工具卡片 `squircleSurface`/`squircleBorder` 24dp 超椭圆 | `app/libs/miuix-*.aar`、`ui/screens/ToolsScreen.kt` |
| #29 | XXPermissions 28.3（Apache-2.0） | `ModulePermissionGate` 改用 `XXPermissions.with().permissions().request()`；8 个 Manifest 权限映射 `PermissionLists`；回调结合 `isDoNotAskAgainPermissions` 与既有永久拒绝判断；特殊设置流程不变 | `core/permission/PermissionGate.kt` |
| #30 | JmDNS 3.6.3（Apache-2.0） | MulticastLock + 站点本地 IPv4 创建 JmDNS；注册 `_qingfeng._tcp.local.`；浏览服务类型目录 + HTTP/HTTPS/SMB/AirPlay/Cast/打印机/清风快传；服务卡片、开始/停止/重新扫描、自动清理 | `network/NetworkDiscoveryScreen.kt` |
| #31 | Flinger 2.1.0（MIT） | `FlingPresets.smooth()` 接入工具中心与备忘列表 `LazyColumn` | `ui/screens/ToolsScreen.kt`、`ui/screens/MemoScreen.kt` |
| #32 | multiplatform-markdown-renderer-m3 0.40.2（Apache-2.0） | 备忘 `MarkdownPreview` 改原生 Compose `Markdown()`，移除 AndroidView TextView + HtmlCompat + LocalMemoImageGetter | `ui/screens/MemoScreen.kt` |

## 二、接线
- `QfRoutes` 新增 `TOOL_DICTIONARY`、`TOOL_HANZI_STROKES`、`TOOL_CYBER_RECIPE`、`TOOL_NETWORK_DISCOVERY`。
- `MainScreen` 注册 4 个 composable；`MainActivity.sanitizeRoute()` 加入白名单。
- `ToolsScreen` 新增 4 条 `ToolItem`，新增「网络」分类；工具数 89 → 93。
- `AppVersion.kt` 新增置顶 R75 公告；版本仍 2.6 / 26。

## 三、版本选型与兼容性决策
首次直接使用最新版时，`checkDebugAarMetadata` 失败：backdrop 2.0.1、miuix-squircle 0.9.5-beta04、markdown-renderer 0.46.0 均要求 compileSdk 37 / AGP 9.1，并传递 Compose 1.13.0-rc01 与 core-ktx 1.19.0。为不升级 AGP/compileSdk（4GB 构建机与既有基线），改用兼容版本：
- backdrop **1.0.6**：minCompileSdk=36，依赖 Compose 1.10.3 → 工程 BOM 1.11.4 向上兼容。
- Miuix **0.9.3**：Kotlin 2.4.0、Compose 1.11.1；仅本地修改 AAR `minCompileSdk` 元数据，类代码与上游一致。
- markdown-renderer **0.40.2**：minCompileSdk=36，Kotlin 2.3.20 元数据，org.jetbrains markdown 0.7.3。
- XXPermissions 28.3、JmDNS 3.6.3、Flinger 2.1.0 首次解析即通过（Flinger 排除 appcompat/material，JmDNS 排除 slf4j-api）。

## 四、许可证与资产
- 新增 11 份许可副本（`licenses/` 与 `assets/licenses/`）：ECDICT、CHINESE_XINHUA、CHINESE_DICTIONARY、ARPHIC、CYBERCHEF、BACKDROP、MIUIX、XXPERMISSIONS、JMDNS、FLINGER、MARKDOWN_RENDERER。
- `assets/dict/README.txt` 记录数据来源与裁剪规则。

## 五、验证记录
（待编译与 APK 静态校验完成后补充实际结果）

## 六、未做 / 边界
- 未进行真机 UI 与交互运行验证（例如 backdrop 模糊在真机 GPU 的观感、JmDNS 在真实路由组播环境下的发现结果、超椭圆在 Android 12+ 的 RuntimeShader 表现）。
- 汉字笔顺非常用字需要联网；离线词典首次解压耗时取决于存储。
- 未引入 CyberChef JS 运行时/WebView，算子为 Kotlin 原生实现（28 个，覆盖常用编码/哈希/文本处理）。
