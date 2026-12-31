# R126 按 mochi 弹簧规范增强 UI 与动效（2026-12-26）

## 一、先回答：有没有看 UI 设计的 GitHub 仓库

- 本轮已在线核对 GitHub（此前 R125 只读了本地镜像的规范文档与源码片段，没有线上看仓库状态）：
  - `feice11/mochi-compose`：Apache-2.0，**359 star / 34 fork**，最新 release **v0.7.0**（2026-12-24），最新 main `7f70c868`（2026-12-26），项目描述为 "Jetpack Compose components with iOS-style motion, G2 continuous corners and an AGSL liquid glass"。
  - 相比本地原镜像 `a4a192a` 落后 2 个提交，已 `git fetch` 快进本地镜像到 `7f70c868`：新增 M3 滑块/范围滑块（`M3Slider.kt`、`M3RangeSlider.kt`）、M3 开关越界软弹拉伸与高光修正、Windows 原生版多窗口。
  - 同步更新 `/home/user/refs/refs-config.json` 与 `/home/user/refs/UI设计前端设计参考索引.md`（版本 `0.7.0` / commit `7f70c868`，补 `spring-system.md`、`effects.md` 入口），重新生成离线导航页并跑 `校验索引.py` 通过。
  - 另一参考库 `guanmo-ai/ui-moments`：MIT，801 star，最近推送 2026-12-11；本轮未新增取用其内容。
- 本轮照 mochi 规范落地的依据：`docs/zh_CN/guide/spring-system.md`（9 档弹簧与 `(2π/response)²` 刚度、打断继承速度、系统关动画直接落位）、`effects.md`（按压形变、橡皮筋、越界软弹、单次反馈）、`design-principles.md`（列表行最小 52dp、上下 15dp、文本起点 16dp；正文卡片无描边无阴影）。

## 二、改动清单

### 1. 新建 `ui/theme/QfMochiMotion.kt`（自写实现，不引依赖）

- `QfSpringToken`：9 档弹簧，参数逐项来自参考表 —— Page 0.42/1.00、Present 0.42/0.86、Pop 0.36/0.78、Control 0.34/0.86、Settle 0.28/1.00、QuickSettle 0.16/1.00、Bounce 0.34/0.55、PressDown 0.22/0.62、PressRelease 0.38/0.62。
- `QfMochiMotion.stiffness(response)` 按 `质量 1：刚度 = (2π / 周期)²` 计算；`QfMochiMotion.spec<T>(token, motionScale)` 把 `LocalMotionScale`（0.5x–2x）乘进周期后生成 `SpringSpec<T>`。
- `qfMochiSpec<T>(token)`：组合内入口，读 `LocalMotionEnabled` / `LocalMotionScale`，关闭动效直接返回 `snap()`，不创建逐帧动画。

### 2. 全局按压反馈（所有主题共享）

| 文件 | 改动 |
|---|---|
| `ui/theme/ThemeComponents.kt` | `qfClickable` 的缩放/抬升由固定 45ms tween 改为 **PressDown / PressRelease 弹簧**（`pressed` 切换时换档，同一 `animateFloatAsState` 保留当前进度与速度；关闭动效仍 snap）。新增 `Modifier.qfPressScale(interactionSource, enabled)`：只读按压状态、不强占点击，缩放 0.97，供保留 Material 涟漪的按钮复用。 |
| `ui/theme/QfDesignSystem.kt` | `QfSurface` 的 scale / lift 改同一套 PressDown / PressRelease 弹簧，0.96 仍由 `FeelSpec.pressScale()` 统一。 |
| `ui/theme/QfButtons.kt` | `QfButton`、`QfFilledTonalButton`、`QfOutlinedButton`、`QfTextButton`、`QfFilterChip` 五个封装接入 `qfPressScale(source, enabled)`，保留原有 Material 涟漪与语义。 |

### 3. iOS 开关：跟手拖动 + 越界橡皮筋 + 轨道随行程混色（`ui/theme/QfIosControls.kt`）

- 仍只在 `ThemeStyle.IOS` 且无 `thumbContent` 时接管外观；其它分支继续 MaterialSwitch。
- 进度 0..1 改由 `Animatable<Float>` 统一持有：点按、拖动松手、途中打断都从当前位置/速度续上；`LaunchedEffect(checked, dragging, motionEnabled, motionScale)` 负责落位，拖动中不抢动画。
- 新增 `Modifier.draggable(Orientation.Horizontal)`：拖动时圆钮跟手（轨道 51dp、圆钮 27dp、行程 20dp）；越界按 0.28 系数做橡皮筋（最多 ±0.14），松手按是否跨过 0.5 决定目标并对齐位置后弹簧落位；仅状态真正改变时调用 `onCheckedChange` 并给一次触觉反馈。
- 越界时整块 `scaleX` 软弹拉伸、`scaleY` 略收；拖动中圆钮横向拉伸 10%；按下保留 5% 撑开 / 6% 压扁的指肚形变。
- 轨道颜色用 `lerp(off, on, progress)` 随行程连续混色，不再跨过中点瞬切。

### 4. iOS 滑块与通用圆钮（同文件）

- `IosSliderThumb`：拖动放大 1.14 + 阴影 2dp→6dp，均走 Control 弹簧（原 1.12 / 无阴影变化）。
- `IosSliderTrack`：拖动时轨道 4dp→6dp（Control 弹簧），松手回到 4dp。
- `QfSliderThumb`（其它主题 Material Slider 自定义圆钮）放大改走 Bounce 档（0.34/0.55）。

### 5. 底部胶囊导航（`ui/LiquidCapsuleNav.kt`）

- 选中指示块偏移由 `animateDpAsState + spring(0.78, 320)` 改为 `Animatable` + **Pop 弹簧（0.36/0.78）**，连续切换 Tab 自动继承速度。
- 指示块位移移到 `graphicsLayer` 的 `translationX`，并按 `abs(indicatorOffset.velocity) / 900f` 做 0–14% 的沿运动轴拉伸（垂直轴略收 12%），形成“液体被推着走”的体积感；静止时回到原尺寸。
- 选中图标缩放改走 Bounce 弹簧；标签透明度过渡 180ms → 150ms（对齐参考的 150/120ms 淡化）。

### 6. 主屏根 Tab 转场（`ui/MainScreen.kt`）

- 根 Tab 平级切换的淡入/缩放与淡出/缩放，由固定时长 tween 改为共享的 `tabSwitchSpec`（**Page 弹簧 0.42/1.00**，关闭动效时 `snap<Float>()`）；完整工具页仍保留原横向 tween 过渡。

### 7. 设置页分组列表（`ui/screens/SettingsScreen.kt`）

- `SettingsCard`：iOS / 液态玻璃下改为 `QfShapes26.section`（26dp 连续圆角）、实色 `surface`、无描边无阴影、垂直间距 4dp；其它主题保持原 18dp + `surfaceContainerLow` + 细描边。
- `SettingsItem`：iOS / 玻璃下行高 ≥52dp、水平 16dp / 垂直 12dp、图标座 `QfShapes26.small`、行点击改 `qfClickable`（按压缩放 + 动效开关约束 + 触觉）；其它主题保持原 `clickable`。
- `SettingsSwitch`：iOS / 玻璃下行高 ≥52dp、水平 16dp / 垂直 12dp、图标座 `QfShapes26.small`。
- `SettingsDivider`：iOS / 玻璃下起点 64dp（= 16 + 图标 36 + 间距 12）、终点 16dp；其它主题保持 62/14dp。
- `AboutInfoLine` 的可点链接改 `qfClickable`。

### 8. 参考索引与审计

- `/home/user/refs/mochi-compose` 快进到 `7f70c868`；`refs-config.json`、`UI设计前端设计参考索引.md` 版本/commit 更新；`python3 /home/user/refs/生成UI参考导航.py` 与 `校验索引.py` 通过。
- `tools/audit_ios_controls.py`：新增 R126 断言（9 档弹簧与刚度公式、qfMochiSpec、QfSwitch 拖动/橡皮筋/Control 弹簧、滑块轨道加粗与抬升、PressDown/PressRelease 在 qfClickable/QfSurface、qfPressScale 与五个按钮接入、导航 Animatable/Pop/velocity、MainScreen Page/tabSwitchSpec、SettingsCard/SettingsItem 分组规则）。
- `tools/audit_theme_language.py`：括号平衡检查加入 `QfMochiMotion.kt`。

## 三、验证

- 静态审计（全部通过）：
  - `python3 tools/audit_theme_language.py` → 通过
  - `python3 tools/audit_ios_controls.py` → 通过（含 R126 新断言）
  - `python3 tools/audit_home_ios.py` → 53 项通过
- 编译：`:app:compileDebugKotlin --offline --max-workers=1 --no-daemon --no-parallel`（JDK 17，`-Xmx2400m`）→ **BUILD SUCCESSFUL in 10m 13s**，退出码 0，日志 `build_r126.log`。本轮文件无新增编译错误；仅剩两条历史告警（`LiquidCapsuleNav.kt` 的 `!!`、`SettingsScreen.kt` 的 `ArrowBack` 弃用）。
- 参考索引：`校验索引.py` 通过（技能 160 / 效果 15 / 参数 61 / 链接 26），离线导航页 `--check` 通过。

## 四、未做与边界

- 按 R125 的口径本轮**只编译校验，未打 APK、未新增公告**；`versionCode 26 / versionName 2.6` 未动，未新增 Gradle 依赖。
- 无模拟器/真机：拖动跟手、橡皮筋回弹、导航速度拉伸、Tab 弹簧转场的实际观感未做真机验证，结论仅来自代码路径 + 编译 + 静态契约。
- 未重跑 `screenshotTest`：静止态下开关/滑块/导航的几何与颜色与原渲染一致（轨道混色在 0/1 端点与旧色相同），设置页预览可能因主题不同需后续图册更新时再核对。
- 参考库仍为浅克隆，只读未改源码；`ui-moments` 本轮未取用。

## 五、后续可选

1. 把 `QfMochiMotion` 的 Present / Settle / QuickSettle 档接到全局面板与折叠卡片（当前 9 档中 Page/Pop/Control/Bounce/PressDown/PressRelease 已实际使用）。
2. 重出 APK（release，需用户确认）与更新图册，在真机核对拖动手感。
3. 将设置页剩余的 `ElevatedCard` 调试卡、其它历史 `Modifier.clickable` 行逐步接入 `qfClickable`。