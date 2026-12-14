# Round158：第一批工具移植（待办 / 倒数日 / 番茄钟 / 白噪音）

日期：2026-12-06
版本：2.6.4 / versionCode 32
状态：源码完成，**未编译**（按既有约定，未收到「编译」指令不跑 Gradle）

## 一、这批做了什么

从 Voyage 1.0.17 的功能清单里挑了 4 个「纯本地、无外部依赖、对高中生日常真有用」的工具，按清风工具箱现有设计语言重写，不搬它的代码、素材、广告 SDK、书源。

| 工具 | 路由 | 核心能力 | 数据 |
| --- | --- | --- | --- |
| 待办清单 | `tool_todo` | 添加、完成、星标重要、今天/明天截止、全部/未完成/已完成筛选、逾期标签、清除已完成 | `toolbox_todo` JSON |
| 倒数日 | `tool_countdown` | 日期选择器、最近日子大卡、按月日徽标列表、今天/还有 N 天/已过 N 天 | `toolbox_countdown` JSON |
| 番茄钟 | `tool_pomodoro` | 专注 25 / 短休 5 / 长休 15、Canvas 圆环、开始暂停重置跳过、今日番茄计数 | `toolbox_pomodoro` |
| 白噪音 | `tool_noise` | 白/粉红/棕/风扇实时合成、音量、15/30/60 分钟定时关闭 | 无文件，AudioTrack 流式 |

四个入口已接入：

- `QfRoutes.kt`：四个常量。
- `ToolsScreen.kt`：四条 `ToolItem`，待办/倒数日/番茄钟归「生活」，白噪音归「媒体」，badge「新」。
- `MainScreen.kt`：四个 `composable`，`tool_` 前缀自动走全屏路由。
- `ToolIndexScreen.kt`：补四个 A-Z 索引键（todo / countdown / pomodoro / noise）。

## 二、设计

统一沿用现有组件：`QfTopAppBarBack`、`NativeSurfaceCard`、`QfSectionHeader`、`QfEmptyPanel`、`ToolAccentColor` 的分类色，不引新的 UI 库。

- 待办：顶部一条进度汇总（今天要做几件 / 已完成 / 百分比 / 进度条），下面才是输入卡；输入框右侧一个实心加号，减少一次点按。
- 倒数日：先给「最近的日子」一张大卡（日期 + 剩余天数超大号），再列全部；列表左侧是「月」徽标，右侧是「还有 N 天 / 已过 N 天」。
- 番茄钟：三档用 FilterChip 横排；中间 232dp 圆环，环内只放时间和状态；按钮顺序「重置 / 开始暂停 / 跳过」，主按钮占宽。
- 白噪音：当前声音一张卡（图标 + 名称 + 描述 + 播放状态 + 大按钮），音量单独卡，四种声音 2×2，最后是定时 chips。

设计对照图：`reports/reference/tools_round158_mock.png`（4 联，390×844 @2x）。

## 三、实现要点

### 待办
- `TodoItem(id,title,done,important,dueAt,createdAt)`，`dueAt` 存当天 23:59 的毫秒，展示时再算「今天/明天/逾期 N 天」。
- 排序：未完成优先 → 重要优先 → 截止日近的优先 → 新建的优先。
- 删除、清除已完成都用 `indexOfFirst + removeAt`，避免 `SnapshotStateList.removeAll(predicate)` 的迭代器兼容问题。

### 倒数日
- 用 Material3 `DatePickerDialog` + `rememberDatePickerState`，选中毫秒按系统时区转 `LocalDate`，存 ISO 字符串。
- 天数用 `ChronoUnit.DAYS.between(today, date)`，跨年、闰年按日历天数走。
- 最近的未来日子用 `filter { days >= 0 }.minByOrNull { days }`；没有未来日子时大卡显示空状态。

### 番茄钟
- 计时不靠递减计数，而是记 `endAt = elapsedRealtime + 剩余秒`，每 200ms 用 `endAt - now` 反算，退到后台再回来不会漂。
- 完成专注才给今日计数 +1，并自动切到短休；短休/长休结束自动切回专注。
- 计数按日期存，跨天自动归零。

### 白噪音
- `NoisePlayer` 用 `AudioTrack` MODE_STREAM 写 16bit 单声道 44.1kHz PCM；白噪音直接随机，粉红噪音用 Paul Kellet 滤波，棕噪音用积分泄漏，风扇声在棕噪音上叠一个 0.00045 相位的慢正弦。
- 停止顺序：`running=false` → `join(300)` → `pause/flush/release`，避免 `write` 阻塞时直接 release 导致崩溃或 ANR。
- 定时关闭用 `endAt` 反算剩余分钟，到点调用同一个 `stopPlayback()`。

## 四、已知边界

- 番茄钟、白噪音都是「页面内运行」，离开页面停止；后台常驻、通知栏控制、锁屏控制留到后续 Round（需要前台 Service + POST_NOTIFICATIONS）。
- 待办、倒数日没有提醒通知；需要的话下一轮加 `AlarmManager` 精确提醒 + 通知权限。
- 四个工具都没有云同步，数据只在本机 SharedPreferences；卸载即清空。
- 未编译；`MainScreen` 已引用四个新页面，源码层面是闭合的，但需要在 ≥8 GB 内存的机器上才能过 Kotlin 编译（本机 4 GB cgroup 已 6 次 OOM）。

## 五、下一批候选

图片压缩/裁剪、拼图/长图、OCR、JSON/正则/时间戳、二维码生成/识别、单位换算、随机决定。优先做「无权限、无网络、单页可完成」的，继续保持一批 3–4 个的节奏。
