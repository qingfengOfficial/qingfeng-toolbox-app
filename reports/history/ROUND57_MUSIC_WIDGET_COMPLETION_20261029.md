# 清风工具箱 v2.2｜音乐与桌面小组件收尾整改

日期：2026-10-29  
基线源码：`清风工具箱_v2.2_音乐榜单歌单_桌面扫码登录_小组件升级_20261028_src.tar.gz`

## 本轮完成的代码改动

### 1. 音乐平台登录与二维码体验

- 登录页改为近全屏对话窗口，降低手机内嵌页面空间不足的问题。
- 不再硬编码常规 Chrome 主版本作为首选；优先从本机 WebView 默认 UA 获取实际 Chromium 版本，再替换 Android/mobile 标识为桌面 Windows 标识。
- 开启桌面宽视口、缩放与双指放大；关闭自动缩小整张桌面网页的 overview 模式，避免二维码过小。
- 保存登录状态前检查平台 Cookie 是否实际存在；未检测到时显示明确提示，不保存空会话。
- 保留 Cookie 加密保存流程。各平台是否允许内嵌登录、二维码有效性及扫码流程仍由平台当下页面决定，未做真机扫码验证。

### 2. 排行榜、分类歌单与推荐 UI

- 推荐歌单改为封面双列卡片布局，名称、曲目数与播放量分层显示，分类选择及刷新控件保留。
- 修正一个可能的错位问题：切换平台或榜单分类时先清除旧歌曲列表，并立即让旧请求失效，避免上一分类结果短暂或异步覆盖新分类。
- 推荐分类切换也立即清空旧歌单并令旧请求失效，避免把上一类别的歌单显示在新类别标题之下。
- 官方榜单目录独立于所选曲目平台/分类；已有榜单目录会复用，减少每次切换分类都重复请求。
- 直连分类歌单改用标准热门分类列表接口（`/api/playlist/list`，携带分类、排序、数量与偏移参数），而不是只读取精品歌单接口。
- 代理分类查询失败时回退直连；直连模式不把每日推荐冒充成用户选择的摇滚、学习等分类。没有真实数据时显示空状态、错误说明与重试入口。
- 不为没有稳定统一公开榜单接口的平台伪造“官方排行榜”；界面保持限制说明和可用搜索回退。

### 3. 桌面小组件尺寸与点击行为

- 窄尺寸小组件优先隐藏次级元数据与尾部信息，保留主要内容，降低文字截断和内容溢出的概率。
- 音乐小组件在窄宽度时将上一首、播放/暂停、下一首按钮压缩为短符号，保留三个独立点击事件。
- 统一实际组件尺寸规则和应用内原生预览的规则，并修正 Provider 到渲染层的 `isMusic` 参数传递。
- 原有 RemoteViews 小组件保持为生产默认实现，没有被试验组件替换。

### 4. Glance 响应式试点

- 新增独立 `QfGlancePilotWidget`，按小、中、宽三组 `DpSize` 采用 `SizeMode.Responsive`，根据宽高显示不同信息量。
- 在桌面小组件中心加入独立的“响应式试点”条目与对应预览。
- 在 Manifest 注册独立 Receiver 和 Provider XML；试点点击打开应用，不影响原有小组件提供器。
- 这只是隔离式试点，不等于 17 个原生小组件已全面迁移至 Glance；全面迁移仍需编译、不同 Launcher 尺寸验证及真机生命周期测试。

## 静态验证结果

- Round 56 音乐与小组件专项：23/23 通过。
- Round 57 本轮新增收尾检查：17/17 通过。
- 全部 `tools/test_*.py`：21/21 脚本通过。
- 静态质量门禁：376 个 Kotlin 源文件扫描；76 个导航声明；重复导航目标 0；135 项资源引用检查；未解析资源引用 0。
- 质量门禁 XML 解析：144/144；另一个全 `app/src/main` XML 解析检查：145/145。
- 静态质量门禁错误：0；警告：1，位置为 `app/src/main/java/com/toolbox/allinone/reader/ReaderJsEngine.kt` 的阻塞式 `Thread.sleep()`，属于既有阅读器 JS 调度性能问题，不是本轮新增。

## 本轮未执行/不能据静态检查保证的项目

- 按用户要求，本轮没有运行 Gradle/Kotlin 编译，也没有生成 APK。
- 未在真机或桌面 Launcher 上逐项验证组件渲染、尺寸变化、固定到桌面及小组件点击行为。
- 未逐个平台完成扫码登录实测，也未在线逐个核实实时榜单、分类歌单和推荐接口的实际返回质量。
- 因此，以上“完成”指代码与静态回归收尾完成，不代表已获得编译成功或真机验证结论。

## 本轮主要变更文件

- `app/build.gradle.kts`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/toolbox/allinone/media/MusicAccountCenterSheet.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicApiClient.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicCatalogScreens.kt`
- `app/src/main/java/com/toolbox/allinone/media/NcmDirectClient.kt`
- `app/src/main/java/com/toolbox/allinone/widget/NativeWidgetPreview.kt`
- `app/src/main/java/com/toolbox/allinone/widget/QfGlancePilotWidget.kt`（新增）
- `app/src/main/java/com/toolbox/allinone/widget/WidgetCenterScreen.kt`
- `app/src/main/java/com/toolbox/allinone/widget/WidgetProviderBase.kt`
- `app/src/main/java/com/toolbox/allinone/widget/WidgetRenderEngine.kt`
- `app/src/main/res/xml/qingfeng_widget_glance_pilot_info.xml`（新增）
- `tools/test_round56_music_widget_upgrade.py`
- `tools/test_round57_music_widget_completion.py`（新增）
