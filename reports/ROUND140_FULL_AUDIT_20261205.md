# Round140：全量缺陷检查、性能与 UI 加固

版本：2.3.6（versionCode 11）　日期：2026-12-05

## 一、检查方式

1. `:app:lintDebug` 全量静态扫描（修复前 76 errors / 954 warnings / 38 hints）。
2. 关键链路人工复核：阅读器分页与翻页、LocalSend 收发、文件浏览/压缩、音乐初始化、启动流程。
3. 模式化搜索：`GlobalScope`、`runBlocking`、裸 `Thread`、`registerReceiver`、`!!`、空 catch、
   `collectAsState()`、共享 `SimpleDateFormat`、`remember` 返回 Unit。
4. 对照 Android 官方 Compose 性能建议：把高频状态读取延迟到 layout/draw 阶段
   （lambda modifier / `graphicsLayer`），避免逐帧重组。

## 二、真实缺陷（已修）

| # | 问题 | 位置 | 影响 |
|---|------|------|------|
| 1 | 跟手翻页每帧在组合阶段读 `Animatable.value`，拖动时整页重组 | `ReaderPageTurnSurface.kt` | 大字号/图文页掉帧 |
| 2 | 章首/章末拖拽没有相邻页，仍跟手滑动，松手后闪空白 | `ReaderPageTurnSurface.kt` | 阅读边界体验断裂 |
| 3 | 跨章提交后 `skipNextAnimation` 可能残留，下一次点击翻页无动画 | `ReaderPageTurnSurface.kt` | 偶发动画丢失 |
| 4 | 启动页 `animateFloatAsState(targetValue = 1f)` 初值即目标值，缩放动画从未播放 | `MainActivity.kt` | 冷启动 Logo 无落定动画 |
| 5 | `remember { MusicThemeState.init(context) }` 返回 Unit，且在被读状态上写入 | `MusicHomeScreen.kt` | 组合期写状态、潜在重复重组 |
| 6 | `Locale.getDefault()` 在组合中读取（16 处），语言/区域变化不重组 | 多个页面 | 多语言切换时日期格式不刷新 |
| 7 | Media3 `UnstableApi` 未声明 opt-in（54 处 error） | 4 个媒体文件 | lint 门禁失败 |
| 8 | `dispatchKeyEvent` 覆写触发 RestrictedApi | `MainActivity.kt` | lint 门禁失败 |
| 9 | 桌面小组件 `LinearLayout` 未声明 orientation | `widget_weather_small.xml` | 默认横向，子 View 排列异常 |
| 10 | 预览组件直接读 `context.resources.configuration` | `NativeWidgetPreview.kt` | 深色/字体变化不刷新 |
| 11 | `AppConst.dateFormat` 共享 `SimpleDateFormat` 被 JS 线程并发调用 | `JsExtensions.kt` | 日期格式化串值/异常 |

## 三、功能加强

- **音量键翻页**：阅读页可用音量上/下键上一页/下一页，220ms 防连击；
  `ReaderHardwareKeys` 进程级路由，离开阅读页即注销，不影响系统音量。
  默认关闭（避免抢占系统音量），阅读设置与阅读中心默认设置均可开启，偏好持久化到 `volume_key_turn`。
- **跨章跟手翻页**：翻到本章最后一页仍可继续拖动，提交后由 `turnReaderPage`
  载入下一章；本章无下一页且无下一章时不跟手，避免空白闪动。
- **预测性返回**：manifest 开启 `enableOnBackInvokedCallback`，Android 14+ 返回手势
  可预览上一级页面（工程内无 `onBackPressed` 旧实现，8 处均使用 `BackHandler`）。

## 四、性能与体积

- 翻页逐帧位移改为 `graphicsLayer {}` / `drawWithContent {}` lambda 求值，拖动期间只失效图层。
- ABI 拆分：`arm64-v8a` 单架构包 **178,420,739 字节**；universal 兜底包 219,149,577 字节
  （拆分前 220,604,825 字节）。x86_64 包 185,184,084 字节供模拟器。
- 排除 BouncyCastle PQC 参数表资源（App 未使用后量子算法）。
- 音乐主题初始化从组合期移到 `Application.onCreate`，消除组合期写状态。

## 五、UI 加固

- Android 12+ 系统启动画面：`values-v31` / `values-night-v31` 指定品牌背景与图标，
  深色模式冷启动不再白闪。
- 浅色主题状态栏/导航栏改为透明，与沉浸式运行时一致，去掉启动瞬间的青色条。
- 桌面小组件布局方向修正。

## 六、lint 结论与遗留

- 修复后 `:app:lintDebug` **0 errors**（954 warnings / 38 hints），结果见 `ROUND140_VALIDATION_20261205.txt`。
- 保留的 warning 主要为：`UseKtx`（255，纯风格）、`SmallSp`（172，小组件密集排版）、
  `HardcodedText`（156，单中文 App）、`ContentDescription`（50，装饰图标）、
  `Recycle`（25，均已 `use {}`，lint 误报）、`TrustAllX509TrustManager`（5，Legado
  书源兼容逻辑，仅作用于用户自建源）。
- 未做：无真机，跟手手感/音量键/启动画面仍需设备目测；release 未开 R8（用户历史要求）。

## 七、验证

- `:app:assembleDebug`、`:app:testDebugUnitTest`、`:reader-core:testDebugUnitTest`、
  `:localsend-core:testDebugUnitTest` 全部通过，单测 48/48。
- 详细哈希与命令见 `ROUND140_VALIDATION_20261205.txt`。
