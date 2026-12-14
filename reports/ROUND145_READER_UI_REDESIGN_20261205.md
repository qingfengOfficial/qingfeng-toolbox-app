# Round145 报告：阅读界面重做（对照 Legado 上游）

版本 2.5.0 / versionCode 18。目标是把「能读」变成「像一本书在读」。

## 1. GitHub 参考资料

官方 `gedoor/legado` 仓库已被清空，按既有结论使用社区 fork（本地 `upstream_refs/legado-fork`，GPL-3.0）。这次读的是它的**阅读界面实现**，不是解析逻辑：

| 文件 | 取用的设计 |
| --- | --- |
| `app/src/main/res/layout/view_read_menu.xml` | 阅读菜单只有两段：顶部一条标题栏；底部「上一章 / SeekBar / 下一章」+ 目录·朗读·界面·设置 四个入口；四个快捷圆钮浮在底栏上方 |
| `app/src/main/java/io/legado/app/help/config/ReadBookConfig.kt` | 排版参数全集：`textSize`、`textLine`、`textPara`、`textIndent`、`paddingLeft/Right/Top/Bottom`、`headerPadding*`、`footerPadding*`、`titleSize`、`pageAnim` |
| `app/src/main/java/io/legado/app/ui/book/read/page/PageView.kt` | 页眉页脚的「提示位」模型：`chapterTitle` / `page` / `pageAndTotal` / `time` / `battery` / `batteryPercentage` / `timeBattery` / `timeBatteryPercentage`，各自独立可关 |

我们采纳的是**结构**，不是像素：Legado 的界面是 XML + 自定义 View，我们的宿主是 Compose，所以照它的信息层级重排，没有搬它的皮肤。

## 2. 改了什么

### 2.1 页眉页脚（最大的一处观感变化）

以前页面是"一段文字铺满屏"，看不出是第几页、还剩多少、现在几点。

现在每页上下各留一条 26dp 的带子，画：

- 页眉左：章节名（超宽自动省略）；右：`5/17`
- 页脚左：`本章 24%`；中：`全书 8%`；右：`14:22 · 86%`
- 页眉下方、页脚上方各一条 1px 发丝线，透明度 13%

字色取正文色 54% 透明度，字号是正文的 0.66 倍（9–15px 夹取），和正文同一套字体，所以不像外来控件。

实现要点：

- 这两条带子画在 `contentTop..contentBottom` **裁切区之外**，正文永远不会被压住。
- 开启页眉页脚时，分页的 `verticalPaddingPx` 自动从 10dp 变成 36dp，正文区跟着变窄，重新分页。
- 关掉后带子收回归零，分页恢复原样；`LaunchedEffect` 的 key 里带了 `showPageFurniture`，切换会重算。

数据不是画布里算的：`ReaderScreen` 用 `rememberReaderStatus()` 拿时间（30 秒一跳）和电量（`ACTION_BATTERY_CHANGED`，经 `ContextCompat.registerReceiver(..., RECEIVER_NOT_EXPORTED)`），再按页算出页码与进度，组成 `ReaderPageFurniture` 传下去。四种翻页载体（单页、覆盖/平移、iOS 仿真、上下滚动）都接了。

### 2.2 顶栏

原来是五个等权圆形图标（返回、搜索、目录、朗读、设置）挤成一条，主次不分。

现在：

- `←` 返回
- 两行标题：第一行章节名（14sp 中粗），第二行 `第 4/12 章 · 5,842 字 · 约 19 分钟`（11sp，46% 透明度）
- 右侧只留两个动作：昼夜切换（月亮/太阳，一点即换）、书内搜索

目录、朗读、设置全部下沉到底部面板——那里是拇指区。

### 2.3 底部面板

原来是两条独立横带：一条进度滑杆（`-it/3` 从顶部滑入，位置很怪），一条书签/上一章/百分比/下一章/添加书签。三条带子同时出现时占了近三分之一屏。

现在合并成一块：

```
上一章 ──────●──────────── 下一章
5 / 17 屏 · 24%
  ◯目录    ◯书签    ◯朗读    ◯排版
```

- 上一章 / 下一章是文字按钮，不可用时降到 24% 透明度，不再用灰图标
- 滑杆按住拖动实时跳转：分页模式改当前页，滚动模式 `scrollToItem`，纯文本模式 `scrollTo`
- 页码行：`当前屏 / 总屏 · 章节百分比`
- 四个入口「图标 + 10sp 文字」，点击区 16dp 横向内边距，比纯图标好按

### 2.4 排版面板

原来是一长串滑杆堆叠，没有分组。现在按「外观 → 正文 → 版式 → 翻页 → 设备」分段：

1. **主题**：六个色卡圆点（跟随 / 纸页 / 羊皮 / 护眼 / 夜间 / 纯黑），选中描边换成主题色
2. **字号**：`A-` / 滑杆 / `A+` 三件套，步进 1sp
3. **行距** 1.0–2.4、**段距** 0–1.2 行、**字距** 0–0.16em、**左右页边距** 8–42dp
4. **对齐**（两端/左）与 **段首缩进**、**页眉页脚** 开关
5. **翻页方式** chips：点击/滑动/仿真/覆盖/平移/滚动 + 一行说明
6. **亮度与朗读** 独立卡片（亮度滑杆、恢复系统亮度、朗读速度）
7. 常亮、音量键翻页、HTML 图片目录、导入字体、**恢复默认**

### 2.5 排版参数补两项

Legado 的分页配置本来就支持 `paragraphSpacingPx` 和 `letterSpacingPx`，我们之前把段距写死成 `lineHeight * 0.25`、字距没传。

现在：

- `ReaderPreferences` 新增 `paragraphSpacing = 0.45f`、`letterSpacing = 0.02f`、`showPageFurniture = true`
- 一路透传到 `ReaderPaginationConfig`：`paragraphSpacingPx = lineHeight * paragraphSpacing`，`letterSpacingPx = fontSizePx * letterSpacing`
- 两者都进了分页 revision，改参数会重排，不会出现"改了字距但行宽没变"的错位
- 字距会参与 `ChineseLineBreaker` 的逐字宽度与断行计算，所以不会挤压最后一行

### 2.6 主题补两个

`ReaderTheme` 增加 `SEPIA`（羊皮 `#EFE3C9` / 墨 `#4A3D2E`）与 `GREEN`（护眼 `#DCE5D2` / 墨 `#33402F`）。`ReaderScreen`、`FilePreviewScreen`、`ReaderHubScreen` 三处 `when` 分支全部补齐。

## 3. 验证

- `:app:compileDebugKotlin` 通过；`:app:assembleDebug` 通过
- 单测 65 个全过：app 42 + reader-core 8 + localsend-core 15
- 产物：
  - arm64：176,083,418 字节，SHA-256 `d5a91a522568dbc1786979f2f19421d58c24828d7166d11b83ba744c92eaa8a3`
  - universal：216,812,256 字节，SHA-256 `8805c2b08f61ea1c9b0035bfa6e91d91a6ec0d29080a688f522f748ed6bfbd6e`
  - x86_64：182,846,763 字节，SHA-256 `bac3408b469e2be17c028ec6d8708fe91755975c90c7c79f6a08727c3e6d6018`

## 4. 界面预览

`reference/reader_page_paper.png`、`reference/reader_chrome_paper.png` 是按实现参数（纸页主题、18sp/1.6 倍行距/0.45 段距、22dp 边距、26dp 页眉带）用同一套字体绘制的效果图，用来看排版比例，不是 App 截图。

## 5. 还没做的

- **章首大标题**：Legado 把章节标题当正文首段排版（`titleSize`、`titleTopSpacing` 那组参数）。我们的章节标题不在正文里，硬插会打乱 `chapterPosition` 与划线/书签的字符偏移映射，这轮没动，暂时由页眉承担"这是哪一章"。
- **页眉页脚逐项开关**：Legado 有 8 种提示位可以自由组合，我们目前是"全开/全关"一档。
- **缩进/段距的可视化预览**：现在改参数要退出面板才能看到效果，下一步可以考虑面板后面直接透出正文。
