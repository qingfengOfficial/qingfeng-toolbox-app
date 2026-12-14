# Round143 报告：阅读页正文显示成“代码”

版本 2.4.2 / versionCode 17。上一版（2.4.1）把云枢网页打通后，阅读页正文变成了一整段源码/样式代码。

## 根因

2.4.1 为了让章节自带的内联 CSS（如 `<p style="text-indent:2em">` 之外的类样式）在分页排版里生效，在
`ReaderBookSourceRepository.cleanContentForReader()` 末尾做了一件事：

```kotlin
val headStyles = document.select("head style").joinToString("\n") { it.data().ifBlank { it.html() } }
val rendered = if (headStyles.isBlank()) body else "<style>$headStyles</style>\n$body"
```

把整页 CSS 重新拼成一个 `<style>` 块，前置到正文最前面。

分页通道（`ReaderHtmlPagination.paginate()`）没问题：它先 `parseCssRules(document)` 取走样式表，
再 `select("style,link[rel=stylesheet]").remove()` 把节点删掉，CSS 不会进排版。

纯文本通道（`ReaderHtmlPagination.extractPlainText()`）漏了这一步——它的清理列表只有
`script,noscript,iframe,…,track`，**没有 `style`**。于是：

1. `<style>` 节点被 `parseBlocks` 当普通元素遍历；
2. 里面的 `color:#333; font-size:16px; background:#fff;` 原文变成若干段 TextNode；
3. 阅读页就把这些声明逐行排出来，看起来像“代码”。

触发条件是章节含 `<style>` 且当时走纯文本通道（字号/间距变化、分页测量未完成、或正文没触发
`looksLikeHtml` 的 HTML 分支时都会走）。本地 TXT/EPUB 不受影响，在线书源容易命中。

## 修改

| 位置 | 改动 |
| --- | --- |
| `ReaderHtmlPagination.extractPlainText()` | 清理列表补 `style, head, meta, title, link` |
| `ReaderBookSourceRepository.cleanContentForReader()` | 先 `unescapeEntityOnce()` 解一层 HTML 实体，再判定是否 HTML |
| 同上 | `<style>` 块只保留含 `{` 的真样式，空块/占位文本直接 `remove()` |
| 同上 | 截断 `MAX_CHAPTER_TEXT_CHARS` 时回退到最后一个 `>`，不再切断标签 |
| 新增 `ReaderContentSanitizerTest` | 4 个用例覆盖内联 CSS、脚本+head、二次转义标签、空样式块 |

二次转义这条是顺带修的：部分书源/站点把正文存成 `&lt;p&gt;正文&lt;/p&gt;`，以前
`looksLikeHtml` 判定为 false，走纯文本清理时 `Jsoup.parse().text()` 只解了一层实体，
于是页面上直接出现 `<p>` 字样。现在解码后再判定，能正确进入 HTML 分支并排版成段落。

## 验证

- `:app:testDebugUnitTest`：65 个用例全通过（原 61 + 新增 4）。
- `:reader-core:testDebugUnitTest`、`:localsend-core:testDebugUnitTest` 全通过。
- 产物：
  - arm64：176,083,418 字节，SHA-256 `6ee72ea488499b160950207b43c0b3ba2ddef294df7e9877c34e2c76d5b9b675`
  - universal：216,812,256 字节，SHA-256 `d0ce98b96824cbdb38d23c002f162f35af9b96c346bbac6e0e3b26409f988f16`
  - x86_64：182,846,763 字节，SHA-256 `cbce88db4268a555632c85230ea1323903282f0841906138eed0f51d1eea361c`

## 怎么确认修好了

打开之前显示成代码的那一章：

- 正文应当是中文段落，没有 `color:` `font-size:` `background:` 这类字样；
- 不再出现 `<div>` `<p>` `<br/>` 这类裸标签；
- 段落缩进、行距正常，翻页不丢字。

若某本书仍然异常，把那一章的书源名 + 章节地址发我，按具体书源规则再对一次。