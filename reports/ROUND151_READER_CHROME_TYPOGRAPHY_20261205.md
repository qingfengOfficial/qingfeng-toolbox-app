# Round151 · 阅读器纸面条状 chrome 与内置字体族

- 版本：2.5.5 / versionCode 23（未编译）
- 日期：2026-12-05
- 范围：仅改动阅读器 UI / 偏好模型 / 偏好存储 / 页眉页脚绘制；未执行 Gradle 构建。

## 1. 本轮依据

技能：`html`（单文件 HTML 设计稿规范）。参考站点：

- 微信读书官方帮助《如何设置阅读界面的背景和字体》——点屏幕中部呼出工具栏，底部固定四格「目录 / 进度 / 阅读背景 / 字体」，顶部只放社交与搜索类操作。
  <https://weread.qq.com/wrpage/app/help/detail/qReadingBgAndFront>
- 人人都是产品经理《让阅读不再孤独：微信读书产品体验报告》——阅读态隐藏状态栏、极简沉浸，章节与进度归一类、显示与字体归一类。
  <https://www.woshipm.com/evaluating/4637235.html>
- Legado 帮助文档——自定义字体走字体文件（ttf/otf），排版项集中在阅读界面设置上划区。
  <https://gitee.com/gslmx/legado/blob/master/app/src/main/assets/help/appHelp.md>
- 第三方评测汇总（脚本之家 / 乐游网）——阅读定制维度标准组合：字体、背景、行距、段距、翻页动画、夜间/墨水屏。
  <https://www.jb51.net/softs/943536.html>

结论：底栏四格（目录 / 书签 / 朗读 / 排版）+ 顶部只留返回、标题、昼夜、搜索，是当前主流阅读器的稳定结构；阅读器的「进度」应当是一条可拖的细线，而不是常驻的大滑块。

## 2. 代码改动

### 2.1 顶部 / 底部 chrome 由浮岛改为纸面条

`app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt`

- 顶栏：删除 `clip(23dp)` + 描边 + 外边距的三层包裹，改为 `fillMaxWidth().background(chrome)` 的整宽条，
  底部补 1px `fg@8%` 分隔线；章节标题 14sp/Medium → 15sp/SemiBold，字距 +0.2sp。
- 底栏：同样改为整宽纸面条 + 顶部 1px 分隔线，内容重排为
  1. `‹ 上一章 ｜ 第 x/y 屏 · n% ｜ 下一章 ›` 单行；
  2. `ReaderSeekBar`（3dp 轨道 + 4.5dp 圆点，Canvas 手绘，`pointerInput` 支持点按与拖动跳页）；
  3. 四格动作：目录 / 书签 / 朗读 / 排版。
- 删除：常驻 `Slider`、第二行重复的进度小字、`chromeShape` 常量。
- 新增私有组件 `ReaderSeekBar`（文件末尾），新增 `ReaderFontFamily.displayLabel()`。

### 2.2 内置字体族

- `reader/ReaderModels.kt`：新增 `enum class ReaderFontFamily { SYSTEM, SERIF, SANS, MONO }`
  与 `ReaderFontFamily.toTypeface()`；`ReaderPreferences` 新增 `fontFamily` 字段（默认 SYSTEM）。
- `reader/ReaderDefaultPreferencesStore.kt` 与 `data/reader/ReaderPreferencesRepository.kt`：
  读写 `font_family` / `<hash>_fontFamily`，缺省回退 SYSTEM。
- `ReaderScreen.kt` 字体加载 `LaunchedEffect(preferences.fontUri, preferences.fontFamily)`：
  无字体文件时用内置字族（SYSTEM → null 即默认），有文件时仍以文件优先。
  字族进入 `customTypeface`，而 `customTypeface` 已在重分页 key 列表，切换即重排。
- 排版面板新增「字体族」四档胶囊，胶囊文字用各自字族渲染作预览；已有「自定义字体 / 导入字体」逻辑保持不变。

### 2.3 页眉页脚排版

`reader/ReaderPaginatedSurface.kt` `drawPageFurniture()`

- 页码 `3/12` → `03 / 12`（定宽、字距 1 级别）。
- 页眉/页脚文字增加 `letterSpacing = 0.04f`。
- 页眉分隔线由通栏改为标题下方 2.6 字宽短刻度；页脚分隔线右对齐同长度，避免整屏横线割裂纸面。

## 3. 验证

- 仅做静态检查：括号配平脚本对 5 个改动文件均返回 0/0/0；未运行 Gradle、未打包 APK。
- 设计对照图：`reports/reference/reader_round151_mock.png`（3 屏 @2x，含纸面页 / 排版面板 / 纯黑夜间页），
  源文件 `reports/reference/reader_round151_mock.html`。

## 4. 风险与后续

- 阅读区高度随顶/底栏隐藏而变化，分页依赖 `onSizeChanged` 的视口尺寸，理论自动重排；实机需确认 chrome 显隐一次后页码是否稳定。
- `ReaderSeekBar` 使用 `awaitEachGesture + drag`，在滚动模式下拖动与页面滚动可能争抢手势；目前进度条位于底栏内，滚动模式下同样可拖。
- 在线阅读（`OnlineChapterPager`）暂未接入 `fontFamily`，如需一致需把 typeface 传入其分页调用。
- 目标为 2.5.5 / vc23，等待用户指令后再编译与打包。
