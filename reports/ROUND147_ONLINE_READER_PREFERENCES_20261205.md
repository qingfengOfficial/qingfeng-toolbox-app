# Round147：在线章节 pager 接入全局阅读设置

版本 2.5.2 / versionCode 20。

## 起因

2.5.1 把在线章节从 `LazyColumn<Text>` 换成了 Legado 分页 + 跟手翻页，但排版参数写死在 pager 内部：
行距 1.7、段距 0.55、边距 22dp、字号跟顶栏 `A−/A+`。结果是同一本书，本地阅读器和在线阅读器长得不一样，
换个主题只有正式阅读器变色。

## 改动

### 1. `ReaderPalette`：主题配色的唯一映射

新增 `reader/ReaderPalette.kt`：

```kotlin
data class ReaderPalette(val background: Color, val foreground: Color, val chrome: Color)

@Composable fun readerPalette(theme: ReaderTheme): ReaderPalette
```

六种主题各一份「纸面 / 正文 / 控件」。之前 `ReaderScreen` 里写了一份 `when`，`FilePreviewScreen` 又写两份，
`ReaderHubScreen` 的主题按钮再写一份；每加一个主题都要改四处。现在集中一处，两个阅读界面共用。

### 2. `OnlineChapterPager` 接收 `ReaderPreferences`

原来参数是 `fontSizeSp: Float`，现在整份偏好传进来，分页与绘制都用它：

| 参数 | 作用 |
| --- | --- |
| `theme` | 纸面与正文色（走 `readerPalette`） |
| `fontSizeSp` | 字号 |
| `lineSpacing` | 行距倍数 |
| `paragraphSpacing` | 段距（行高倍数） |
| `letterSpacing` | 字距（em） |
| `horizontalMarginDp` | 左右边距 |
| `firstLineIndent` | 段首缩进两字 |
| `textAlignment` | 两端对齐 / 左对齐 |
| `showPageFurniture` | 页眉页脚开关（关掉时上下内边距收回） |
| `pageTurnMode` | COVER / SLIDE / TAP_ZONES / VERTICAL_SCROLL |

`LaunchedEffect` 的 key 里带了这一整套参数，任何一项改完立刻重排，不用退章节。

顺带支持了 `VERTICAL_SCROLL`：按页排进 `LazyColumn`，每页固定视口高度，页眉页脚照常。

### 3. 在线阅读浮层配色统一

`CustomSourceReaderOverlay` 的顶栏、底部章节条原来用 `MaterialTheme.colorScheme.surface`，
在纸页/羊皮主题下会出现"米色纸面配深灰控件"。现在两处都用 `palette.chrome`，
标题、副标题、上一章/下一章按钮的前景色也一起换成 `palette.foreground`。

### 4. 排版入口

顶栏保留 `A− / A+`（快速调字号），右侧新增「排版」图标，打开的就是正式阅读器那份
`ReaderSettingsSheet`：六主题色卡、字号、行距、段距、字距、页边距、对齐与缩进、
页眉页脚开关、翻页方式、亮度与朗读速度、恢复默认。为此把该函数从 `private` 改成 `internal`。

### 5. 偏好按书记忆

在线阅读偏好以 `bookUrl` 为 key 存进 `reader_preferences`（与正式阅读器同一套 SharedPreferences）：

- 打开一本书时 `load(bookUrl)`；
- 面板里每次改动 `save(bookUrl, prefs)`；
- 换书各自独立，不会把 A 书的字号带到 B 书。

## 验证

- `:app:compileDebugKotlin` 通过，`:app:assembleDebug` 通过
- 单测 65 个全过（app 42 + reader-core 8 + localsend-core 15）
- 产物：
  - arm64：176,132,570 字节，SHA-256 `4b3b54ba56f6528c5401fe301108b70df0121853b233aeeadd9b6a788355849e`
  - universal：216,861,408 字节，SHA-256 `b9412bde43ae35a1ebd90369095c9df9c97c01dda8ed33916bce9a08683829a3`
  - x86_64：182,895,915 字节，SHA-256 `432f26ff25327865696c12a1cef11fcd2de78cb21687018016d599193da68fd3`

## 自检

1. 打开书源小说某章 → 点顶栏「排版」→ 切「羊皮」→ 正文与顶栏底栏同时变成羊皮色。
2. 把行距从 1.6 拖到 2.0 → 当前章立即重排，页数变多，页码 `1/N` 同步。
3. 关掉「页眉页脚」→ 上下留白收回，正文区变高，重新分页。
4. 翻页方式切「滚动」→ 该章变成上下滚动，切回「仿真/覆盖」→ 左右翻页。
5. 退出换另一本书 → 排版回到那本书自己的设置。

## 遗留

- 在线浮层仍无划词复制、书签、朗读（这三项在正式阅读器 `ReaderScreen` 里完整）。
- `IOS_CURL` 在在线浮层被降级为覆盖翻页（仿真翻页的快照层尚未接这套 pager）。
