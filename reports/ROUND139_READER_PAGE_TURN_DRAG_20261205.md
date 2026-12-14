# Round139：覆盖 / 平移翻页改为跟手拖拽（对照 Legado CoverPageDelegate / SlidePageDelegate）

版本：2.3.5（versionCode 10）　日期：2026-12-05

## 一、上一轮遗留问题

Round138 的覆盖 / 平移是「翻页提交后 240ms 过渡」，手指拖动不跟手；上游 Legado 的
`CoverPageDelegate` / `SlidePageDelegate` 都是 `touchX - startX` 实时驱动页面位移。本轮补齐。

## 二、实现

新增 `app/src/main/java/com/toolbox/allinone/reader/ReaderPageTurnGeometry.kt`（纯函数，可单测）：

- `baseOffset(mode, dragPx, widthPx, forward)`：覆盖恒为 0（新页铺底）；平移前进为 `width + dragPx`、
  后退为 `-width + dragPx`，即新页从对侧边缘同步进入。
- `overlayOffset(dragPx) = dragPx`：当前页始终跟手。
- `shouldCommit(dragPx, widthPx, 0.22f)`：松手位移 ≥ 屏宽 22% 提交翻页，否则回弹。
- `commitTarget`：提交动画终点（±width，保留方向）。

重写 `ReaderPageTurnSurface.kt`：

1. 页面根节点挂 `detectHorizontalDragGestures`，`onHorizontalDrag` 直接 `snapTo` 累加位移
   （钳制在 ±width），拖动中实时渲染：base = 相邻页（无相邻页时回退当前页），overlay = 当前页。
2. 松手：未达阈值 → 160ms 回弹到 0；达阈值 → 160ms 平滑推到 ±width，然后 `onTurn(forward)`
   提交页码，`snapTo(0)` 复位，并置 `skipNextAnimation` 让 `LaunchedEffect(pageIndex)` 跳过二次过渡。
3. 点击翻页仍走原有 240ms 提交过渡（`progress` + 上一页 overlay），与拖拽共用同一渲染结构。
4. 阴影：`PageShadow` 用 `drawWithContent` 在旧页移出边缘画 30dp `0x66111111 → 透明` 渐变，方向随拖动方向翻转。
5. 手势冲突：新增 `dragEnabled` 参数，`ReaderScreen` 传入 `!selectionDragActive`，长按选区拖动时不抢事件；
   同时把父级 `pointerInput` 的滑动分支收窄为只处理 `HORIZONTAL_SWIPE`，避免和子层拖拽重复翻页。

## 三、验证

- `:app:assembleDebug` 成功，APK 220,604,825 字节，`com.toolbox.allinone` 10 / 2.3.5，
  SHA-256 `4a4b758b601447258f4be6414129f93e643579ed52d72636c9ef1cc4190e2dd2`。
- 单测：app 25（新增 6 个几何用例）、reader-core 8、localsend-core 15，合计 48，0 失败。
- 新增用例覆盖：覆盖基准页恒 0、平移两侧进入方向、overlay 跟手、22% 阈值边界、提交方向、零宽度不提交。

## 四、仍未做

- 未真机目测跟手手感与阈值（无设备）。
- 仿真正文翻页仍走既有 `IosCurlPageStack`，未替换为上游 `SimulationPageDelegate`。
- 纵向滚动模式无翻页动画（与上游一致）。
