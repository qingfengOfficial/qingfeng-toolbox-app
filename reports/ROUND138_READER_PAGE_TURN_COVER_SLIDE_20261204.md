# Round138：阅读器翻页动画补齐（覆盖 / 平移）

日期：2026-12-05　基线：Round137（versionCode 8 / versionName 2.3.3）　本轮产出：versionCode 9 / versionName 2.3.4

## 一、先纠正一处口径

上一轮说“排版、分页、翻页、进度仍是本项目自有实现”，这句话不准确。实际情况：

| 层 | 现状 | 证据 |
| --- | --- | --- |
| 排版/分页 | 已是 Legado measured-page 的移植与对齐实现 | `io/legado/app/feature/reader/core/layout/ReaderPaginator.kt`（1145 行）、`ChineseLineBreaker.kt`（318 行），Round112–114 接入 HTML/EPUB |
| 翻页（仿真） | 已移植 Legado 的 iOS curl 页栈 | `components/ioscurl/IosCurlPageStack.kt`（407 行）+ `IosCurlTurn.kt`（201 行） |
| 进度 | 已有“屏 x / y + 百分比”，按 measured page 计算 | `ReaderScreen` 底栏；`ReaderPageMap` |
| 绘制宿主 | Compose Canvas 重写（上游是 Android View `PageView`/`ContentTextView`） | `ReaderPaginatedSurface.kt`（1172 行） |

所以真正缺的不是“整层没移植”，而是 Legado 的五种翻页动画里只做了仿真，**覆盖、平移、无动画**没做。上游默认动画恰恰是覆盖。

## 二、本轮做了什么

新增 `ReaderPageTurnSurface`，按 `CoverPageDelegate` / `SlidePageDelegate` 的位移关系实现两种动画：

- **覆盖（COVER）**：新页在下先铺满，旧页整体移出，移出边缘叠加 30dp `0x66111111 → 透明` 渐变阴影（对照上游 `GradientDrawable`）。
- **平移（SLIDE）**：新页从一侧进入、旧页从另一侧移出，两页同步位移。
- 时长 240ms，`FastOutSlowInEasing`；页码变化触发，动画结束清除旧页图层。

接入点：

- `ReaderPageTurnMode` 增加 `COVER`、`SLIDE`（枚举顺序决定设置页顺序，放在仿真之后、纯滚动之前）。
- 阅读设置 → 翻页方式自动多出“覆盖翻页”“平移翻页”两项。
- 点击左右热区、左右滑动手势对这两种模式同样生效（复用原有 `turnReaderPage`）。
- 进度、章节切换、选中、批注逻辑不变；默认模式仍是“点击翻页”。

## 三、为什么绘制层不逐行移植

上游 `ReadView`/`PageView`/`ContentTextView` 是 Android `View` + `Canvas` + `StaticLayout` 体系，且与 `ReadBook`（Room）、`AppConfig`、`ImageProvider`、`ReadAloud` 强耦合。本项目阅读界面是 Compose，逐行移植等于把整个阅读 UI 换回 View 体系，现有批注、TTS、跨页选区、主题、手势都会重写。保留 Compose 宿主、移植算法与动画参数，是收益/风险最优的边界。

## 四、改动文件

- 新增 `app/.../reader/ReaderPageTurnSurface.kt`
- `app/.../reader/ReaderModels.kt`：`ReaderPageTurnMode` 增两项
- `app/.../reader/ReaderScreen.kt`：渲染分支、点击/滑动路由、设置项文案
- 版本提升到 9 / 2.3.4

## 五、验证

- `:app:assembleDebug` 通过；单测 42/42（app 19、reader-core 8、localsend-core 15）。
- APK 220,572,057 字节，`com.toolbox.allinone` 9 / 2.3.4。
- 动画未真机目测（无设备）；逻辑为纯位移映射，编译期无新 API 依赖。

## 六、未做

- 覆盖/平移目前是“提交后过渡”，不是手指跟手的拖拽位移；上游是拖拽驱动。要做跟手需要把拖动位移接进 `ReaderPageTurnSurface`，并处理与选区长按手势的冲突。
- 仿真翻页仍走原 curl 页栈，未改为 `SimulationPageDelegate` 的 Canvas 版本。
