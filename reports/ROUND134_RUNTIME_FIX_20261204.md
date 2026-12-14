# Round134 运行期修复记录（2026-12-04）

本轮不新增功能，只修复首次安装后暴露的四个问题。

## 1. 设置页“关于”卡片崩溃

- 现象：进入 `settings` 后崩溃，堆栈指向 `SettingsScreen.kt:368` 的 `painterResource`。
- 根因：`R.mipmap.ic_launcher_round` 在 API 26+ 解析为 `mipmap-anydpi-v26/ic_launcher_round.xml`（adaptive-icon），Compose 的 `painterResource` 只接受 VectorDrawable 或 PNG/JPG/WEBP，不能加载 adaptive-icon XML。
- 修复：新增 `drawable/ic_app_mark.xml` 作为应用内展示用矢量标识，设置页改用 `R.drawable.ic_app_mark`。启动器图标继续使用 `@mipmap/ic_launcher`，不受影响。

## 2. 启动器图标显示缺失

- 保留 adaptive icon 的 PNG/Vector 双套资源。
- 新增 `drawable/ic_launcher_monochrome.xml` 与 `mipmap-anydpi-v33/ic_launcher.xml`、`ic_launcher_round.xml`，补齐 Android 13+ 主题图标所需的 monochrome 层。
- `aapt2 dump badging` 已确认 `application icon='res/mipmap-anydpi-v33/ic_launcher.xml'`。

## 3. 阅读器一直停在“正在打开书籍…”

- 根因：`ReaderScreen` 在 `loading=true`、加载遮罩替换正文列表时调用 `scrollState.scrollTo(0)` / `readerLazyListState.scrollToItem(0)`。`LazyListState.scrollToItem` 会等待列表完成布局，而列表此时不在组合中，协程永久挂起，`finally { loading=false }` 永远不执行。本地书和在线书走同一入口，因此都会卡住。
- 修复：
  - 初始加载、章节切换、章节内复位三处滚动调用全部加 `withTimeoutOrNull(1_000)`，只做尽力复位，绝不阻塞正文加载。
  - 把书架读取、阅读偏好读取一并移入 `try/finally`，避免这些前置步骤异常时 `loading` 永远为 true。
  - 增加 30 秒加载看门狗：即使具体文件解析器长时间不返回，也会退出加载遮罩并显示“打开超时”，不再无限转圈。
- 验证：`:app:assembleDebug` 与 `:app:testDebugUnitTest` 均通过；未做真机阅读验收。

## 4. 网盘解析仍是云析品牌

- 顶栏副标题从 `YunX 解析引擎` 改为 `清风网盘解析引擎`。
- 默认中文资源中的 `yunx_app_name`、`settings_about_app`、`rs_app_name`、`vm_about_title`、`vm_about_app_name`、`vm_about_intro_desc`、`vm_about_version_name`、`vm_about_version_footer`、`process_text_action` 等可见文案改为“清风网盘解析”。
- 解析、账号、下载业务仍复用 `feature-yunx` 内核，不改包名、DB、下载 URL 与旧数据。

## 实测结果

- `:app:assembleDebug`：成功，APK 约 约 220 MB。
- `:app:testDebugUnitTest`：19/19，0 失败。
- 静态门禁：Errors 0 / warnings 0。
- 未安装 APK，未做真机、双设备、真实账号和阅读器长文本书籍验收。

## 下一步

1. 安装本轮 APK，复测 `settings` 关于卡片、启动器图标、TXT/EPUB 本地书打开。
2. 若阅读器仍卡住，抓 `ReaderScreen` 的 `adb logcat` 与书籍 URI，确认是否卡在具体解析器而非首屏滚动。
3. 网盘页继续清理 `AboutScreen` 内残留的上游仓库、捐赠二维码等云析专属信息。
