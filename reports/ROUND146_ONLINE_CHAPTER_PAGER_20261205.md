# Round146 修复：在线章节正文显示 HTML 标签、只能上下滑

版本 2.5.1 / versionCode 19。

## 现象（用户截图）

在线书源读到第 5 章（共 3000 章），正文里从第一行起就是：

```
来。"</p>
<p>苏战，曾经的东荒第一强者，威慑各族和宗门，如今却只能躺在冰棺内，成为活死人。</p>
<p>苏家试过无数种方法，都没有办法能够让苏战醒来。</p>
...
</div>
<div class="con">
```

而且整个页面只能上下滑，没有翻页感。

## 根因

上一版重做的是 `ReaderScreen`（本地书 / 可下载正文的阅读器），在线书源走的是另一条界面：
`ReaderHubScreen.kt` 里的 `CustomSourceReaderOverlay`。

它的正文区是这样写的：

```kotlin
val paragraphs = remember(chapterText) {
    chapterText.split(Regex("""\n\s*\n+""")).map { it.trim() }.filter { it.isNotBlank() }
}
LazyColumn(...) { items(paragraphs.size) { index -> Text(paragraphs[index]) } }
```

两个问题叠在一起：

1. `ReaderBookSourceRepository.readChapter()` 返回的是**保留语义的 HTML 片段**（为了分页时能还原段落、样式、图片），
   这里却按空行切段直接当纯文本渲染，`<p>`、`</div>`、`<div class="con">` 就成了可见字符。
2. 容器是 `LazyColumn`，结构上只可能是上下滚动，跟"翻页"无关。

所以这不是排版引擎的问题，是这个浮层从来没接过排版引擎。

## 修改

新增 `reader/OnlineChapterPager.kt`：

- 用 `ReaderLegadoPagination.paginateContent()` 分页，内部按 `htmlLike` 自动分派 HTML / 纯文本；
  HTML 走 `ReaderHtmlPagination`，`<p>`、`<div>` 解析成段落，`<style>`、`<script>` 在解析前摘掉。
- 用 `ReaderPageTurnSurface`（COVER 模式）承载跟手翻页，左右拖动、松手过 22% 提交。
- 点按分区：左 30% 上一页，右 30% 下一页，中间呼出目录。
- 页眉页脚复用上一版的 `ReaderPageFurniture`：章节名 / 页码 / 本章进度 / 全书进度 / 时间 / 电量。
- 排版参数：水平边距 22dp、行距 1.7、段距 0.55 行、字距 0.02em、两端对齐；字号跟随顶部 `A− / A+`。
- 章末继续后翻 → `onReachEnd` 自动进下一章；章首继续前翻 → 回上一章。
- 正文为空或分页中显示"正在排版…"，不闪白。

`ReaderHubScreen` 的浮层正文区改为一行调用：

```kotlin
OnlineChapterPager(
    content = chapterText,
    chapterTitle = chapters.getOrNull(selectedChapterIndex)?.title ?: book.title,
    chapterIndex = selectedChapterIndex,
    chapterCount = chapters.size,
    fontSizeSp = fontSizeSp,
    onReachEnd = onNextChapter,
    onReachStart = onPreviousChapter,
    onToggleChrome = onShowContents,
)
```

原来的 `paragraphs` 切分与 `SelectionContainer` 从该浮层删除；划词复制在正式阅读器 `ReaderScreen` 里仍然保留。

## 验证

- `:app:compileDebugKotlin` 通过，`:app:assembleDebug` 通过
- 单测 65 个全过（app 42 + reader-core 8 + localsend-core 15）
- 产物：
  - arm64：176,116,186 字节，SHA-256 `5b1210bfae0e7bd769b719995529e0f0b0a380100cdb3f1b87e735e4306fd6ac`
  - universal：216,845,024 字节，SHA-256 `1e580139698ae47d1833967356baa0433a5f32bde4fa740512e1c4b7bc10b884`
  - x86_64：182,879,531 字节，SHA-256 `cb3604376ea7fe1ef0cf7a96f817d5e44ed3368e52c9e8f7284a3f8b007b36f7`

## 自检

打开同一本书的第 5 章：

- 不应再出现 `<p>`、`</div>`、`class="con"` 这些字样；
- 每段独立成段，段首不缩进（在线书源多为对话体，缩进会吃掉行宽）；
- 左右翻页，页眉有 `第 5 章 …` 与 `3/12`，页脚有 `本章 25% · 全书 0% · 时间 · 电量`；
- 最后一页继续后翻进入第 6 章。

## 遗留

- 该浮层暂无划词复制与书签（这两项在 `ReaderScreen` 中完整）。
- 在线章节的分页参数（行距/边距）目前写死在 pager 内，尚未接全局阅读设置；下一步可以让它读同一份 `ReaderPreferences`。