# 清风工具箱 v2.6 · R75 变更日志（2026-12-23）

版本基线：**versionName 2.6 / versionCode 26 保持不变**。本轮落地 Voyage 开源候选清单 **#20、#21、#26、#27、#28、#29、#30、#31、#32**。

## 新增工具（工具中心 89 → 93）

### 1. 离线词典（#20，ECDICT / chinese-xinhua / chinese-dictionary，MIT）
- 数据资产：`app/src/main/assets/dict/offline_dict.db.gz`（26.7MB gz / 54.1MB raw），SQLite 表：
  - `en` 38,243 条（word / phonetic / translation / definition / tag / exchange）
  - `hanzi` 14,810 条（pinyin / radicals / strokes / explanation / more）
  - `ci` 304,228 条词语（word 主键 / pinyin / explanation，来源 chinese-dictionary word.json）
  - `idiom` 30,895 条（pinyin / explanation / example / derivation）
  - `xiehouyu` 14,031 条（riddle / answer，原始 14,032 去重）
- `texttools/DictionaryRepository.kt`：首次使用把 gzip 解压到 `filesDir/dict/offline_dict.db`（带 `r75-2` 版本标记，升级自动重解压），`SQLiteDatabase` 只读查询；提供 `stats()`、`search(query, mode)`、`findHanzi(char)`。
- `texttools/DictionaryScreen.kt`：搜索框 + 全部/英汉/汉字/词语/成语/歇后语分类筛选 + 示例词条 + 分节结果卡片；长释义可展开/收起；底部标注数据来源与许可。
- 说明：用户输入按前缀/包含匹配；英文忽略大小写优先精确，歇后语按谜面与答案双向匹配。

### 2. 汉字笔顺（#21，hanzi-writer-data，Arphic Public License）
- 数据资产：`app/src/main/assets/hanzi/strokes_3500.zip`（4.6MB，3500 个常用字 JSON，格式 `strokes` + `medians`）。
- `texttools/HanziStrokeRepository.kt`：从 assets 复制 zip 后按字读取；非常用字从 `raw.githubusercontent.com/chanind/hanzi-writer-data/master/data/{字}.json` 按需拉取并缓存到 `filesDir/hanzi/extra`。
- `texttools/HanziStrokeScreen.kt`：Canvas 米字格 + 按 median 中线用 PathMeasure 生长当前笔画（红色笔迹）+ 已完成笔画墨色 + 未写笔画淡墨；支持上一笔 / 下一笔 / 重播与 0.5× / 1× / 1.5× 速度；联动离线词典显示拼音、部首、笔画数与释义。

### 3. 编码配方（#26，参考 gchq/CyberChef Apache-2.0）
- `texttools/CyberRecipeEngine.kt`：Kotlin 原生实现 28 个算子，分四类：
  - 编码：Base64 编/解、Base64URL 编/解、Base32 编/解、URL 编/解、Hex 编/解、摩斯电码编/解
  - 经典密码：ROT13、凯撒位移（参数）、异或 Hex 输出（参数为文本密钥）
  - 哈希：MD5、SHA-1、SHA-256、SHA-512、HMAC-SHA256（参数为密钥）
  - 文本：转大写、转小写、反转、去空白、行去重、行排序、JSON 格式化/压缩、JWT 解码（Header/Payload 美化，不验签）
- `texttools/CyberRecipeScreen.kt`：8 套快速配方、算子分类添加、配方步骤上移/下移/删除/参数编辑、自动实时运行、分步结果预览、最终结果等宽可选文本、复制到剪贴板、结果填回输入；出错时定位到失败步骤并保留失败前结果。
- 说明：不内嵌 CyberChef 的 JS 运行时/WebView；算法为 Kotlin 重写实现。

### 4. 局域网发现（#30，JmDNS 3.6.3，Apache-2.0）
- `network/NetworkDiscoveryScreen.kt`：获取 `WifiManager.MulticastLock`，选择本机站点本地 IPv4 地址创建 `JmDNS`；注册本机 `_qingfeng._tcp.local.` 快传服务（TCP 端口取 `DirectProtocol.TCP_PORT`）；浏览 `_services._dns-sd._udp` 与 HTTP / HTTPS / SMB / AirPlay / Google Cast / 打印机 / 清风快传类型。
- 列表卡片显示服务名、中文类型说明、类型标识、IPv4 地址、端口、主机与 TXT 属性；支持开始/停止/重新扫描，显示本机 IP 与广播名称；离开页面自动注销、关闭 JmDNS 并释放组播锁。

## UI / 系统 / 权限增强

### #27 backdrop 1.0.6（io.github.kyant0:backdrop，Apache-2.0）
- `ui/MainScreen.kt`：`rememberLayerBackdrop()` 创建内容层；玻璃胶囊导航显示期间 NavHost 同时登记 `hazeSource`（兼容回退）与 `layerBackdrop(qfGlassBackdrop)`，并传给 `LiquidCapsuleNav(backdrop=...)`。
- `ui/LiquidCapsuleNav.kt`：新增可选参数 `backdrop: LayerBackdrop?`；`glassChrome` 且支持模糊时走 `Modifier.drawBackdrop(shape={shape}, effects={blur(dp→px)}, highlight={Highlight.Default}, onDrawSurface={薄半透明玻璃渐变})`，移除该情况下不透明底色；保留 Haze 作为无 backdrop/无 RenderEffect 设备回退；原液态高光/选中胶囊镜面层继续叠加。
- 兼容性：2.0.x 需要 compileSdk 37 + AGP 9.1，本工程 compileSdk 36 / AGP 8.13.2，因此选 **1.0.6**（minCompileSdk=36，依赖 Compose 1.10.3，工程 BOM 2026.06.01 提供 1.11.4 向上兼容）。

### #28 Miuix squircle 0.9.3（top.yukonga.miuix.kmp，Apache-2.0）
- 0.9.5-beta04/rc06 需要 Kotlin 2.4.21+/Compose 1.13 + compileSdk 37；选 **0.9.3**（Kotlin 2.4.0、Compose 1.11.1），下载上游 AAR 后仅把 `aar-metadata.properties` 的 `minCompileSdk` 由 37 改为 29 放入 `app/libs/miuix-shader-0.9.3-qf.aar`、`app/libs/miuix-squircle-0.9.3-qf.aar`（沿用 R74 androidwm 做法，类代码未修改）。
- `ui/screens/ToolsScreen.kt` 的 `ToolCard`：`NativeSurfaceCard` 改为 `Box + qfClickable + squircleSurface(色=surface, 圆角=24dp) + squircleBorder(1dp, outlineVariant 35%, 24dp)`；无 RuntimeShader 的 Android 12 以下由库自动回退 `RoundedCornerShape`。

### #29 XXPermissions 28.3（com.github.getActivity:XXPermissions，Apache-2.0）
- `core/permission/PermissionGate.kt`：移除 `RequestMultiplePermissions` launcher，改为 `XXPermissions.with(activity/context).permissions(mapped).request(OnPermissionCallback)`；`xxPermissionFor()` 把 `PermissionCenter` 的 8 个 Manifest 权限字符串映射到 `PermissionLists` 的 `IPermission`（相机、录音、读媒体音频、读外部存储、通知、活动识别、精确/粗略定位）。
- 回调中使用 `XXPermissions.isDoNotAskAgainPermissions(activity, deniedList)` 与既有 `PermissionCenter.isPermanentlyDenied` 联合判断永久拒绝；首次进入自动请求、拒绝后弹说明、永久拒绝跳系统设置的流程保持不变；精确闹钟/全屏提醒/全量文件/安装未知应用等特殊设置步骤继续串联。
- 对话框说明文案统一为 XXPermissions 请求路径。

### #31 Flinger 2.1.0（com.github.iamjosephmj:flinger，MIT）
- Gradle 排除 `androidx.appcompat:appcompat`、`com.google.android.material:material` 传递依赖。
- `ToolsScreen` 工具列表与 `MemoScreen` 备忘列表的 `LazyColumn` 设置 `flingBehavior = FlingPresets.smooth()`。

### #32 multiplatform-markdown-renderer 0.40.2（com.mikepenz，Apache-2.0）
- 0.43+/0.46 需要 compileSdk 37，选 **0.40.2**（minCompileSdk=36，Kotlin 2.3.20 元数据可被 2.4.21 读取）。
- `ui/screens/MemoScreen.kt` 的 `MarkdownPreview`：由 commonmark + `AndroidView(TextView)` + `HtmlCompat` 替换为 `com.mikepenz.markdown.m3.Markdown(content, modifier)` 原生 Compose 渲染；跟随 M3 配色/字体，支持标题、列表、表格、代码块、引用、复选框等；移除 `LocalMemoImageGetter` HTML 图片中转。

## 路由与入口
- `ui/QfRoutes.kt` 新增：`TOOL_DICTIONARY`、`TOOL_HANZI_STROKES`、`TOOL_CYBER_RECIPE`、`TOOL_NETWORK_DISCOVERY`。
- `ui/MainScreen.kt` 注册 4 个 `composable`；`MainActivity.sanitizeRoute()` 白名单加入 4 个路由。
- `ui/screens/ToolsScreen.kt` 新增 4 个 `ToolItem`（3 个「文本」+ 1 个「网络」新分类）；工具数 89 → 93。
- `core/AppVersion.kt` 新增置顶公告 `v2_6_upstream_port_r75_dictionary_hanzi_cyberchef_glass_2026_12_23`；版本号仍 2.6 / 26。

## 新增资产与许可
- `app/src/main/assets/dict/offline_dict.db.gz`、`README.txt`
- `app/src/main/assets/hanzi/strokes_3500.zip`
- `licenses/` 与 `app/src/main/assets/licenses/`：`ECDICT_MIT.txt`、`CHINESE_XINHUA_MIT.txt`、`CHINESE_DICTIONARY_MIT.txt`、`ARPHIC_PUBLIC_LICENSE.txt`、`CYBERCHEF_APACHE-2.0.txt`、`BACKDROP_APACHE-2.0.txt`、`MIUIX_APACHE-2.0.txt`、`XXPERMISSIONS_APACHE-2.0.txt`、`JMDNS_APACHE-2.0.txt`、`FLINGER_MIT.txt`、`MARKDOWN_RENDERER_APACHE-2.0.txt`。

## 构建兼容性与已知边界
- compileSdk 36 / targetSdk 35 / minSdk 29、AGP 8.13.2、Kotlin 2.4.21、Compose BOM 2026.06.01 均未升级。
- 首次打开离线词典会解压约 27MB 到应用私有目录（预期 1–3 秒，取决于存储速度），APK 体积增加约 18MB（压缩资产）。
- 汉字笔顺内置 3500 常用字；非常用字需要网络从 GitHub 拉取，离线时仅支持内置字。
- 局域网发现受 Wi-Fi 组播、路由器 AP 隔离影响；未连接 Wi-Fi 时可能只能看到本机广播。
- backdrop 真模糊依赖 GPU RenderEffect；低端机/无 RenderEffect 时自动走 Haze 或纯色玻璃回退。
- Miuix 超椭圆在 Android 12 以下自动回退圆角矩形。
- 未做真机运行验证；全部结论来自串行编译与 APK 静态校验。
