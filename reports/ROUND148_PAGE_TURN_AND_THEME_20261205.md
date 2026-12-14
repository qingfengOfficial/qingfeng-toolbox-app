# Round148：翻页重影与主题明暗割裂

版本 2.5.3 / versionCode 21（**未编译，按你的要求先停在代码层**）

## 一、翻页文字重叠

原因在 `ReaderPageTurnSurface`：每一页只画字，不铺底。底色靠最外层 Box 刷一次，所以只要同一时刻有两页在屏上，后画的那页字就直接压在另一页字上。

什么时候会有两页同时在屏上：

- 手指拖动时：底层页（下一页或上一页）先铺满，当前页跟着手指平移，两页必然重叠一段；
- 松手后的 240ms 过渡：`progress` 从 0 到 1，前页一边滑一边还有整页的字。

绘制顺序是「底层页 → 当前页（带阴影）」，两层都透明，于是字叠字，看起来像重影、像加粗、像两段文字插在一起。

改法：给每一层自己刷底色，不再指望父层。

```kotlin
// 底层页 / 当前页 / 过渡页，三层都加
Modifier.fillMaxSize().background(background)
```

`PageShadow` 多一个 `background` 参数，阴影层同样先铺底再画渐变。这样覆盖翻页是「一整张纸盖着另一整张纸滑走」，滑开的地方才露出下层，不会出现两页字共存。

## 二、主题一黑一白

这是两处独立的割裂，叠在一起看着像半屏黑半屏白。

**1）MaterialTheme 没跟着纸面走**

以前只换了纸面颜色 `bg` 和正文颜色 `fg`，`MaterialTheme.colorScheme` 还是 App 那套浅色。于是夜间主题下：正文是黑底浅字，但排版面板、目录、搜索弹窗、按钮、`CircularProgressIndicator`、`OutlinedTextField` 全是浅色，一打开就是白花花一大块。

改法：新增 `ReaderThemeScope(theme)`，把 Material 配色整体换成纸面配色。

- 深纸面（NIGHT / OLED）走 `darkColorScheme`：`background` = 纸面、`onBackground` = 正文色、`surface` = 控件底色、强调色换成琥珀 `#D9A85C`；
- 浅纸面（PAPER / SEPIA / GREEN）走 `lightColorScheme`，强调色沿用原来的棕 `#80552B`。

套用范围：`ReaderScreen` 整个界面、`CustomSourceReaderOverlay`（在线章节浮层，含目录页）、在线排版面板。这三个入口进去之后，里面的东西不会再自己回到浅色。

**2）状态栏 / 导航栏是窗口色**

App 其它页面把系统栏设成透明，阅读页如果纸面是黑的、系统栏后面还是浅色窗口底，顶部就横一条白边。

改法：新增 `ReaderSystemBars(background)`，进阅读时把 `statusBarColor`、`navigationBarColor` 都刷成纸面，`isAppearanceLightStatusBars` 按纸面明暗取反（浅纸面深图标、深纸面浅图标），退出时 `onDispose` 还原成进页前的值。

## 三、顺手清掉的一份重复

`ReaderScreen` 里还留着 2.5.0 写死的 `bg/fg/chrome` 三个 `when`，和 `ReaderPalette` 里的值一模一样。两份并存，改主题漏一处就会一半新一半旧。现在统一成：

```kotlin
val palette = readerPalette(preferences.theme)
val bg = palette.background
val fg = palette.foreground
val chrome = palette.chrome
```

## 自检（出包后按这个走）

1. 夜间主题下慢慢拖一页再松手：全程只有一张纸在动，字不会变粗、不会出现两段叠字。
2. 夜间主题点「排版」：面板、色卡、滑杆、按钮全是深色，没有白底块。
3. 夜间主题下拉状态栏：状态栏区域是黑的，图标是浅色，没有白边。
4. 切回纸页主题：状态栏变浅、图标变深，面板变米色。
5. 在线书源同一条链路重复 1–4。

## 状态

- 已改：`ReaderPageTurnSurface.kt`、`ReaderPalette.kt`、`ReaderScreen.kt`、`ReaderHubScreen.kt`、版本号、CHANGELOG
- 未做：编译、单测、打包（按「先不要编译」停在这里）