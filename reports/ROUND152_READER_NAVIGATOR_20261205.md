# Round152 · 目录/书签纸面面板与在线字体族同步

- 版本：2.5.6 / versionCode 24（未编译）
- 日期：2026-12-05
- 范围：`ReaderScreen.kt`、`OnlineChapterPager.kt`；未执行 Gradle 构建。

## 1. 依据

技能：`html`（设计对照页规范）。

参考站点：

- Readest 文档《Reading》——TOC 中当前小节持续高亮，并在活动章节下方显示 “Current position” 行（当前页），每个条目还带自己的页码；长标题换行不截断。
  <https://www.readest.com/docs/reading>
- JustRead 功能说明——目录列出每章与页码，当前章醒目标示；书签面板列出章节名、进度百分比、页码与添加时间。
  <https://justread.app/zh-Hant/customization>
- BookFun 手册——分卷目录吸顶、全书搜索显示匹配次数等目录侧交互。
  <https://www.aicrosoft.com/apps/bookfun/manual/zh/>
- 微信读书帮助（上一轮已引用）——底部工具栏四格中「目录 / 进度」承担全书漫游。
  <https://weread.qq.com/wrpage/app/help/detail/qReadingBgAndFront>

结论：目录的第一职责是“确认我现在在哪”，第二才是跳转；因此当前章需要视觉锚点 + 当前位置副行，而不是只给一个“当前”文字标签。书签则应该以章节名为主信息。

## 2. 代码改动

### 2.1 目录/书签合并为一张面板

`app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt`

- 新增 `ReaderNavTab { TOC, BOOKMARKS }` 与 `ReaderNavigatorSheet(...)`：
  - 头部：书名（1 行省略）+ 「共 n 章 · 第 x/y 章 · 第 a/b 屏」；
  - 胶囊：`ReaderNavChip("目录", chapters.size, ...)` / `("书签", bookmarks.size, ...)`；
  - 目录：无边框搜索框（`OutlinedTextFieldDefaults.colors` 纸面填充）；
    行结构为强调条 + 等宽序号（`FontFamily.Monospace`）+ 标题 + 「阅读中」胶囊，
    当前章底色 `primary@9%`，下方一行「当前位置 · 第 a/b 屏」；标题 `maxLines = 2` 换行；
  - 书签：章名（`chapterTitleOf`）+ 备注 + 「点击跳转」，去掉字符位置。
- 入口合并：底部「目录」「书签」两键都打开同一面板，靠 `initialTab` 决定首屏；
  `onDismiss` 同时清掉 `showToc / showBookmarks`。
- 单文档 TXT 的当前章按 `navChapters.lastOrNull { it.position <= 当前字符位 }` 命中。
- 删除 `ReaderJumpSheet`、`BookmarkListSheet`、`progressLabel`；
  进度三件套上提：`readerChapterProgress` / `readerPageNumber` / `readerPageTotal`，
  底栏只用别名引用，目录面板用同一组值拼「当前屏」。

### 2.2 在线章节跟随字体族

`app/src/main/java/com/toolbox/allinone/reader/OnlineChapterPager.kt`

- 新增 `onlineTypeface = remember(preferences.fontFamily) { preferences.fontFamily.toTypeface() }`；
- 分页调用与两处 `ReaderPaginatedSurface` 的 `typeface = null` 全部改为 `onlineTypeface`；
- 重排 `LaunchedEffect` key 增加 `preferences.fontFamily`。
- 说明：导入的 ttf/otf 仍只作用于本地书（需要文件 IO 与缓存），在线章节只用内置字族。

## 3. 验证

- 静态：改动文件括号配平 0/0/0；`ReaderJumpSheet` / `BookmarkListSheet` 全仓无残留引用。
- 设计稿：`reports/reference/reader_round152_nav_mock.png`（3 屏 @2x：纸白目录 / 纯黑长标题目录 / 夜间书签），
  源文件同名 `.html`。
- 未编译、未打包 APK。

## 4. 待确认

- 目录是否要“分卷吸顶”（本工程 TXT 暂无卷结构，需先有卷解析）。
- 书签是否记录创建时间（当前 `ReaderBookmark` 无时间字段，加字段需迁移旧数据）。
- 目标版本 2.5.6 / vc24，等待指令后再构建。

## 5. 追加：与设计稿逐项对齐（2.5.7）

对照 `reader_round152_nav_mock.png` 复核代码后修正 5 处偏差：

1. 书签行补回 1px 分隔线（左右 22dp）；
2. 搜索条 56dp `OutlinedTextField` → 34dp 纸面填充条（`BasicTextField`）；
3. 头部与当前章副行拆成 `currentChapterLabel` / `currentScreenLabel`，副行不再重复「第 x/y 章」；
4. 书签副行不再重复章号，只留备注 +「点击跳转」；
5. 面板顶角 28dp（默认）→ 24dp。

仍与设计稿不同的地方：面板高度由内容决定（列表封顶 440dp），不是固定 730px；
字体依赖设备可用字族（宋体/黑体/等宽取系统 Typeface），非像素级复刻。
