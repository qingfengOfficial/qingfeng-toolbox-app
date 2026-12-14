# 清风工具箱 v2.2 · Round64 UI、动效与小组件样式增强报告

日期：2026-10-31  
基线：`清风工具箱_v2.2_Round63_审议整改源码_20261031.tar.gz`  
范围：Widget Center、RemoteViews 小组件配置/预览/渲染、音乐模块 Tab 过渡动效。  
本轮目标：增加小组件布局样式多样性，让预览选项真实应用到新添加的桌面实例；加强页面切换与选择反馈，同时保留音乐、阅读、视频三套独立 UI 方向。

## 1. 本轮实际修改

### 1.1 小组件增加五种布局样式

原有 `info / compact / quick` 三种布局扩展为五种：

- `info`：标准信息，保留标题、核心数据、辅助说明与操作入口。
- `compact`：隐藏部分元信息，收紧信息密度。
- `quick`：隐藏辅助说明，优先突出快捷入口/媒体控制。
- `minimal`：隐藏次级标签、元信息和底部入口，突出核心数值。
- `dashboard`：尽量恢复状态、进度、辅助信息，适合较大的桌面区域。

总览小组件使用独立的 overview 视图 ID 处理密度，不再把通用 widget_primary 等 ID 误用于总览布局。

### 1.2 五种视觉主题继续独立于布局样式

保留 `glass / frosted / gradient / aurora / crystal` 五种背景主题，并与五种布局样式独立保存。每个原生小组件实例按 AppWidgetId 单独保存外观；未知配置回退到安全默认值，旧 `white` 主题别名映射到 `glass`。

### 1.3 修复 Widget Center “预览选了但添加后不生效”的链路

此前 Widget Center 允许选择主题和布局，但请求固定到桌面时没有 success callback，无法在 AppWidgetId 产生后把预览选择保存到实例配置。本轮新增内部 `WidgetPinResultReceiver`：

1. 发起 pin 请求时，将选定布局、主题和期望 Provider 放入显式 PendingIntent。
2. Launcher 确认创建实例后，读取系统回传的 `EXTRA_APPWIDGET_ID`。
3. 校验实例确实属于本应用，且实际 Provider 与预期 Provider 完全一致。
4. 原子保存该实例的外观配置，再触发该实例更新。
5. Receiver 在 Manifest 中设为 `exported=false`。

Android 官方 API 文档说明，固定请求被接受后 success callback 会收到 `EXTRA_APPWIDGET_ID`；并且传入 callback 时 Launcher 不会自动打开 Provider 的配置 Activity，因此应用需在 callback 中处理实例配置。参考：<https://developer.android.com/reference/android/appwidget/AppWidgetManager#requestPinAppWidget(android.content.ComponentName,android.os.Bundle,android.app.PendingIntent)>。

### 1.4 预览与真实 RemoteViews 共用密度渲染逻辑

`NativeWidgetPreview` 与真实 Provider 更新现在调用同一个 `WidgetRenderEngine.applyDensity()`，并显式区分总览布局。这样五种布局选择会反映在原生 XML 预览中，也会应用到新固定的真实小组件实例。

Glance 响应式试点不是 RemoteViews 渲染器，未实现上述主题/密度持久化；Widget Center 对该试点禁用这些不支持的选项并显示说明，避免用户误以为可生效。

### 1.5 Widget Center 选择反馈与预览切换动效

- 组件类型切换时，预览卡片使用淡入、轻微缩放过渡。
- 组件选择卡片增加轻量弹性缩放、边框和背景颜色过渡。
- 五种布局样式和五种视觉主题可横向浏览，不挤压窄屏布局。
- 尺寸仍提供小型、中型、大型预览；实际尺寸由 Launcher 决定，添加后可调整。

### 1.6 音乐模块 Tab 转场

音乐模块此前 Tab 内容直接 `when` 切换，没有与阅读/视频模块相同等级的页面过渡。本轮为音乐 Tab 增加独立方向感滑入、淡入和轻微缩放转场，并跟随 `LocalMotionEnabled`、`LocalMotionScale` 设置；关闭动效时直接切换。音乐独立主题和导航样式未更改。

阅读器与视频中心原有各自的方向性 Tab 过渡保留，本轮没有合并它们的布局、主题或导航设计。

## 2. 变更文件

- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/toolbox/allinone/media/MusicHomeScreen.kt`
- `app/src/main/java/com/toolbox/allinone/widget/NativeWidgetPreview.kt`
- `app/src/main/java/com/toolbox/allinone/widget/WidgetCenterScreen.kt`
- `app/src/main/java/com/toolbox/allinone/widget/WidgetConfigActivity.kt`
- `app/src/main/java/com/toolbox/allinone/widget/WidgetConfigStore.kt`
- `app/src/main/java/com/toolbox/allinone/widget/WidgetRenderEngine.kt`
- `app/src/main/java/com/toolbox/allinone/widget/WidgetPinResultReceiver.kt`（新增）
- `tools/test_round64_widget_ui_motion.py`（新增）
- `VERSION_2_2_CHANGELOG.md`

未修改 `settings.gradle.kts`、`build.gradle.kts`、Gradle Wrapper 或任何依赖版本；未调整 Gradle 镜像源。

## 3. 验证结果

- 离线测试脚本：28/28 通过。
- 汇总 PASS 行：405；FAIL：0。
- `tools/qf_quality_gate.py`：XML 150/150；Kotlin 源文件扫描 378；Composable destination 76，重复路由 0；资源引用 155，无未解析引用；0 errors / 0 warnings。
- 新增 Round64 专项检查覆盖：五种布局保存、未知外观值回退、旧主题别名、预览/真实渲染一致、pin callback 的实例 ID/Provider 校验、内部 Receiver 非导出、Glance 试点不显示不支持的选项、音乐 Tab 动效和选择反馈。

**验证边界：** 本轮没有运行 `compileDebugKotlin`、`assemble`、APK 安装或 Android 真机/桌面 Launcher 测试。静态回归不能证明所有 Compose/API 调用已经编译，也不能代替不同 Launcher 对 pin callback、尺寸和 RemoteViews 的实机兼容性测试。请按项目现有流程自行执行编译与桌面添加验证。

## 4. 需要真机重点检查

1. Pixel Launcher、OriginOS/vivo Launcher、MIUI/HyperOS 等不同桌面是否都能收到 pin callback，并正确应用所选外观。
2. 在小/中/大尺寸之间调整时，minimal/dashboard 的信息显隐是否有裁切或空白。
3. 深色/浅色系统主题与五种背景主题组合的文字对比度。
4. 音乐 Tab 连续快速切换、切 Tab 后返回详情页、关闭系统动效时是否仍能正确保留各 Tab 的滚动状态。
5. 低端机和 60Hz 设备上预览动画是否保持轻量；桌面 RemoteViews 不使用持续帧动画，避免无意义耗电。

## 5. 后续建议

- 为小组件增加更多真正不同的信息架构：天气小时趋势、音乐封面主视觉、计步环形目标、快传设备状态，而不是只换背景。
- 为用户提供自定义强调色/圆角和每个实例独立的“信息项显示”配置，但需要与 RemoteViews 尺寸限制一起设计。
- 阅读器继续以低干扰、正文优先为原则加强翻页/章节切换；视频继续以播放器稳定和影院控制层为先，不照搬音乐页动画。
- 使用 Macrobenchmark / FrameTimingMetric 在 60/90/120Hz 设备上评估动画与列表滚动，不能仅凭动画 API 宣称 120fps。
