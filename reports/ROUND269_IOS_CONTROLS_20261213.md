# Round269：iOS 2.0 系统控件与深色首页

日期：2026-12-13
任务卡：`.tasks/round269-ios-controls/`

## 目标

上一轮 iOS 已经把首页、卡片、导航、按钮从“换蓝色”推进到分组背景、白卡、发丝线、大标题和分段控件，但设置页、阅读器、播放器、文件工具里仍是 Material3 的 Switch / Slider / DatePicker。Round269 把这些高频控件也切到 iOS 外观，并补 iOS 深色首页与控件画廊截图。

## 做了什么

### 1. 新增 iOS 控件层

新增 `app/src/main/java/com/toolbox/allinone/ui/theme/QfIosControls.kt`：

- `QfSwitch`
  - iOS 分支自绘 51×31dp 胶囊轨道、27dp 白色圆钮、2dp 内边距、44dp 触控高度。
  - 开启色 `#34C759`（深色 `#30D158`），关闭色 `#E9E9EA`（深色 `#39393D`）。
  - 0.5dp 发丝边框；圆钮 1.5dp 轻阴影。
  - 使用 `Role.Switch` 语义与 `toggleable`，支持 `enabled=false`、`onCheckedChange=null`。
  - 带 `thumbContent` 的开关回退 Material3，避免吞掉调用方图标。
  - 非 iOS 主题原样调用 Material3 `Switch`。
- `QfSlider`
  - iOS 分支自绘 4dp 轨道 + 28dp 白色圆钮；激活段 iOS 蓝 `#007AFF`（深色 `#0A84FF`）。
  - 拖动时圆钮放大到 1.12 倍，使用弹簧参数；关闭动效时直接切换。
  - 默认使用 iOS 蓝/白；`useCallerColors=true` 时保留调用方颜色，音乐播放器封面色进度条不被覆盖。
  - 非 iOS 主题原样调用 Material3 `Slider`。
- `QfDatePickerDialog` / `QfIosDatePickerCard`
  - iOS 分支：14dp 圆角白卡、0.5dp 发丝边框、0dp 阴影、三列年月日 `VerticalPager` 滚轮、44dp 行高、选中灰带、底部取消/确定发丝分隔。
  - 年月变化时自动把 31 日回收到当月合法日期；无效日期在滚轮里显示为灰色。
  - 非 iOS 分支回退 Material3 `DatePickerDialog` + `DatePicker`。

### 2. app 模块控件统一

用 `tools/migrate_ios_controls.py` 做一次性导入迁移：

- `Switch` 调用文件改为 `import com.toolbox.allinone.ui.theme.QfSwitch as Switch`。
- `Slider` 调用文件改为 `import com.toolbox.allinone.ui.theme.QfSlider as Slider`。
- 全限定 `androidx.compose.material3.Slider(...)` 调用改为 `QfSlider(...)`。
- 共 33 个 app 模块文件完成迁移；`feature-yunx` 是独立主题模块，未迁移。

### 3. 日期弹窗迁移

- `BaziScreen`：出生日期改用 `QfDatePickerDialog`，移除 Material DatePicker 与 UTC 毫秒转换；出生时间仍用 Material TimePicker。
- `CountdownScreen`：倒计时日期改用 `QfDatePickerDialog`。
- `LifeToolsScreen`：
  - 愿望胶囊日期改用 `QfDatePickerDialog`。
  - 人生大事时间轴日期改用 `QfDatePickerDialog`。
  - 把原来的 UTC 毫秒辅助函数换成 `LocalDate -> 本地解锁时间`，保留“同一天已过则 23:59”的旧语义。

### 4. 预览与截图

- `HomeScreen.kt` 新增 `IosHomeDarkPreview`。
- `DesignSystemPreviewScreen.kt` 新增 `IosControlsPreview`：开关、滑杆、日期滚轮卡片。
- `GoogleThemeScreenshotTest.kt` 新增：
  - `IosHomeDarkScreenshot`
  - `IosControlsScreenshot`
- 新截图：
  - `IosHomeDarkScreenshot_iOS 深色首页_6573f325_0.png`（148 KB）
  - `IosControlsScreenshot_iOS 控件画廊_a6979324_0.png`（154 KB）
  - 另复制到项目 `预览截图/iOS深色首页-2.0.png`、`预览截图/iOS控件画廊-2.0.png`、`预览截图/iOS主题-完整首页-2.0.png`。

### 5. 顺带修复

- `QfSurface` 内层背景从 `fillMaxSize()` 改为 `matchParentSize()`。原来的写法在有限高度 Column 里会让卡片吃掉剩余高度，控件画廊的日期卡被挤出屏幕。
- `FileShareScreen` 移除未使用的 Material3 `Switch` 导入。
- `audit_component_theme.py` 的形状 token 期望从 `QfShape.large` 改为当前实际使用的 `small/capsule/extraSmall`。
- `audit_theme_language.py` 的 iOS 预览标签从旧的“分组实色 · 22dp 中圆角”更新为 Round267 后的“分组白卡 · 12dp 小圆角”。
- 新增 `tools/audit_ios_controls.py`，检查控件定义、导入迁移、日期页接入、预览入口和关键尺寸。

## 验证

任务卡 `run` 六条命令全部通过：

1. `python3 tools/audit_ios_controls.py`：通过。
2. `python3 tools/audit_component_theme.py`：通过；Button 64/64、OutlinedButton 57/57、TextButton 76/76、FilterChip 49/49、FilledTonalButton 9/9。
3. `python3 tools/audit_theme_language.py`：通过。
4. `python3 tools/audit_popup_shapes.py`：通过；AlertDialog 102、ModalBottomSheet 18、DatePickerDialog 1、TimePickerDialog 1、Dialog 4。
5. `:app:compileDebugKotlin`：`BUILD SUCCESSFUL`（修正 interactionSource 后 5m8s；保留封面色修正后 4m48s；最终验收任务为 UP-TO-DATE）。
6. `:app:updateDebugScreenshotTest`：`BUILD SUCCESSFUL in 3m28s`，生成 iOS 深色首页与控件画廊 PNG。

人工查看截图：

- iOS 控件画廊：开/关开关、4dp 轨道 + 28dp 白色圆钮、日期三列滚轮、14dp 白卡、发丝分隔、蓝色取消/确定均正常。
- iOS 深色首页：`#000` 背景、`#1C1C1E` 分组卡、白色大标题、系统蓝选中态正常。
- 浅色 iOS 首页无回归。

## 没做什么 / 风险

- **未打包 APK、未真机安装、未在真实设备上拖动开关/滑杆/滚轮**。当前环境无 ADB 设备和模拟器，截图是 layoutlib。
- **feature-yunx 模块未迁移**：它是独立主题模块，不能依赖 app 的 `ui/theme` 包；网盘/主题页里的 Material 控件仍会保持原样。
- **八字页出生时间仍用 Material TimePicker**，本轮只做日期；时间滚轮留到下一轮。
- **全局 `Switch`/`Slider` alias 是外观接管**：非 iOS 主题仍走 Material3；如果某个页面依赖 Material 的 `thumbContent` 或特殊 Switch colors，开关会回退 Material。
- **日期滚轮固定 31 行**：无效日期显示灰色并在年月变化时自动回收；不是按月份动态减少行数，视觉上会保留 29/30/31 的空位。
- **iOS 日期卡未做顶部/底部渐隐遮罩**，只做了中央选中灰带；如果要求更贴近 iOS 滚轮，需要下一轮补渐变遮罩与触觉反馈。
- **未增加更新公告**，版本仍为 2.3 / 93。
- 编译输出仍有大量既有的 deprecated 警告（ArrowBack、TabRow、Divider 等），本轮未清理。
