# Round262 · UI 弹窗方框统一审计

日期：2026-12-12
范围：`AlertDialog`、`ModalBottomSheet`、自定义全宽 `Dialog`、日期/时间选择弹窗
结论：**外层方框圆角已统一到主题 token；Kotlin 编译与静态审计均通过。**

## 1. 规范基线

本轮把弹窗方框定义为“用户可见浮层的最外层容器”，统一使用：

- `QfPopupDefaults.dialogShape`：完整圆角，供 `AlertDialog`、日期/时间弹窗、自定义 Dialog 使用。
- `QfPopupDefaults.sheetShape`：仅上方两角圆角，供 `ModalBottomSheet` 使用。
- `LocalQfPopupCorner`：由 `ToolboxTheme` 提供，和 `MaterialTheme.shapes.extraLarge` 同源：
  - 用户选 `rounded`：34dp
  - 用户选 `square`：14dp
  - iOS 主题：30dp
  - Voyage 主题：24dp
  - 默认：28dp

普通 `AlertDialog` 不写 `shape` 时继承 `MaterialTheme.shapes.extraLarge`，与上述 token 一致；显式书写时只允许 `QfPopupDefaults.dialogShape`。

## 2. 审计结果

| 类型 | 数量 | 处理 |
|---|---:|---|
| `AlertDialog` | 102 | 101 个继承 `extraLarge`；`MusicThemeSheet` 1 个显式 22dp 改为共享 token |
| `ModalBottomSheet` | 18 | 全部显式 `shape = QfPopupDefaults.sheetShape` |
| `DatePickerDialog`（Material3） | 4 | 全部显式 `shape = QfPopupDefaults.dialogShape` |
| `TimePickerDialog`（Material3） | 1 | 显式 `shape = QfPopupDefaults.dialogShape` |
| 自定义全宽 `Dialog` | 3 | 2 个外层 Surface 使用共享 dialog shape；`PhoneLabScreen` 为全屏检测遮罩，不是方框弹窗 |

合计 128 个用户可见浮层入口。静态审计脚本输出：

```text
扫描：AlertDialog 102 个，ModalBottomSheet 18 个，DatePickerDialog 4 个，TimePickerDialog 1 个，Dialog 3 个
通过：弹窗外层圆角均符合 QfPopupDefaults 规范。
```

## 3. 代码改动

### 3.1 设计 token

- `ui/theme/QfDesignSystem.kt`
  - 新增 `LocalQfPopupCorner`，默认 24dp。
  - 新增 `QfPopupDefaults.dialogShape` / `sheetShape`。
- `ui/theme/Theme.kt`
  - 新增 `popupCorner`，按用户形状偏好与主题样式计算。
  - 通过 `CompositionLocalProvider` 注入 `LocalQfPopupCorner`。

### 3.2 弹窗容器

- `media/MusicThemeSheet.kt`：删除硬编码 `RoundedCornerShape(22.dp)`，改用共享 dialog shape；同时修复重复 `shape` 参数。
- `media/MusicAccountCenterSheet.kt`：网页登录浮层外层 24dp 改为共享 dialog shape。
- `media/VideoCmsDetail.kt`：剧集详情浮层外层 26dp 改为共享 dialog shape。
- 18 个 `ModalBottomSheet`：`FilePreviewScreen` 2、`DlnaCast` 1、`MediaPlayerScreen` 4、`MusicAccountCenterSheet` 1、`MusicApiSettingsSheet` 1、`MusicEcosystemSheet` 1、`MusicEqualizerSheet` 1、`PlaylistScreen` 1、`VideoShortDramaScreen` 1、`ReaderScreen` 3、`AnnouncementSheet` 1、`ToolsScreen` 1。
- `ReaderScreen` 原有 24dp/26dp 的两个面板也改为共享 sheet shape。

### 3.3 日期 / 时间弹窗

- `ui/screens/BaziScreen.kt`
  - 移除 `android.app.DatePickerDialog` 与 `android.app.TimePickerDialog`。
  - 改为 Material3 `DatePickerDialog` / `TimePickerDialog`，显式 `shape = QfPopupDefaults.dialogShape`。
  - 日期选择限制 1900–2100，`selectedDateMillis` 按 UTC 转换回 `LocalDate`。
  - 新增 `showDatePicker` / `showTimePicker` 状态。
- `ui/screens/CountdownScreen.kt`：日期弹窗补共享 shape。
- `ui/screens/LifeToolsScreen.kt`：愿望胶囊、人生时间轴两个日期弹窗补共享 shape。

### 3.4 静态审计脚本

- 新增 `tools/audit_popup_shapes.py`。
- 能识别 Kotlin 字符串里的 `*/*`、URL 等，不会把 MIME 里的 `/*` 当注释，避免漏扫。
- 检查 `AlertDialog` 显式 shape、`ModalBottomSheet` sheet shape、日期/时间弹窗 dialog shape、自定义全宽 Dialog 外层 Surface。

## 4. 验证

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/audit_popup_shapes.py
```

结果：退出码 0，102/18/4/1/3 全部通过。

```bash
cd /home/user/Doubao/chats/38458298403296514/src
export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=640m -XX:ReservedCodeCacheSize=256m -XX:+UseSerialGC"
```

结果：`BUILD SUCCESSFUL in 3m 29s`，60 个 task，2 executed / 58 up-to-date。

补充检查：

```bash
grep -R -n "android.app.DatePickerDialog\|android.app.TimePickerDialog" app/src/main/java
```

结果：无匹配。

## 5. 未做与风险

- 只统一了弹窗“外层方框”的圆角；`AlertDialog` 的 `containerColor`、边框、阴影仍沿用 Material3 默认。若下一轮要求“方框颜色/描边也完全统一”，需要再定义 `dialogContainerColor` / `dialogBorder` 并批量接入。
- 弹窗内部业务卡片、按钮、输入框的局部圆角没有强制 token 化；这些属于内容层级，不是外层方框，强行统一会破坏音乐、视频、阅读器已有的视觉语言。
- `PhoneLabScreen` 全屏检测遮罩按全屏层处理，没有加圆角。
- 本轮只做编译与静态审计，未在真机逐页点开 128 个浮层做截图回归；日期/时间弹窗从平台控件换成 Material3 后，视觉和滚动行为属于运行时变化，建议下一轮真机抽查八字、倒计时、愿望胶囊、人生时间轴四处。
