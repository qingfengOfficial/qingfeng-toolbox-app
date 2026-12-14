# 清风工具箱 v2.2 · Round67 整改报告

**日期：** 2026-11-01  
**基线：** `清风工具箱_v2.2_Round66_阅读器视频与小组件体验升级_20261101.tar.gz`  
**范围：** 阅读器屏幕步进翻页、视频全屏手势与字幕外观、小组件显示字段自定义、静态回归。  
**本轮不包含：** Gradle 编译、APK 构建、Android 真机测试及性能基准。

## 1. 本轮变更

### 1.1 阅读器

- 正文视口增加宽高测量，用实际可视高度作为翻页步长基准。
- 左右边缘约 22% 区域点按上一屏/下一屏；中间区域点按显示/隐藏工具栏。
- 横向滑动超过阈值后进行屏幕步进；每次移动视口高度约 84%，保留约 16% 重叠，降低丢失上下文的感觉。
- 到在线章节边界时进入相邻章节；本地流式文本到达末尾时复用既有增量加载。
- 翻页动画遵循全局动效开关与速度系数。

**限制：** 当前是纵向滚动容器上的屏幕步进，不是类似 EPUB 的真实分页引擎。它尚未把文字按屏幕高度重新排成离散页，也不改变现有字符锚点/阅读进度模型。真实分页需另行设计文本测量、字体/屏幕变化重排、书签锚点迁移和分页缓存。

### 1.2 视频播放器

- 全屏控制层隐藏时，手势覆盖层支持横向拖动预览目标时间并在结束时 seek。
- 左半屏纵向拖动调整当前窗口亮度，右半屏纵向拖动调整媒体音量；OSD 显示实时反馈。
- 手势使用累计位移与主轴判定，避免轻微斜向拖动同时改变两个参数。
- 离开全屏时恢复原始 `WindowManager.LayoutParams.screenBrightness`，不写系统全局亮度设置。
- 新增字幕字号 14–32sp、背景透明度 15–92% 设置；通过 Media3 `SubtitleView` 的文本尺寸/CaptionStyle API 应用于全屏与竖屏 PlayerView。
- 修正字幕偏好实际为全局键的问题：按视频 URL 的 SHA-256 摘要建立独立偏好键，避免将可能含 token 的原始 URL 放进 SharedPreferences key。读取新键不存在时沿用旧全局设置作为兼容默认值。

### 1.3 小组件

- `WidgetConfigStore` 增加天气、音乐及通用组件的可见字段白名单与每个 AppWidgetId 独立存储。
- 配置页新增显示字段 FilterChip；变更后预览立即更新。
- NativeWidgetPreview 与真实 RemoteViews 更新共用 `WidgetRenderEngine.applyVisibleFields`，并在尺寸规则后应用字段可见性。
- 删除组件实例时同步清理 `visible_fields` 偏好。
- Overview 总览组件保留专属信息层级，不开放通用字段隐藏开关。

## 2. 修改文件

相对于 Round66 基线，修改：

- `app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt`
- `app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt`
- `app/src/main/java/com/toolbox/allinone/widget/NativeWidgetPreview.kt`
- `app/src/main/java/com/toolbox/allinone/widget/WidgetConfigActivity.kt`
- `app/src/main/java/com/toolbox/allinone/widget/WidgetConfigStore.kt`
- `app/src/main/java/com/toolbox/allinone/widget/WidgetRenderEngine.kt`
- `VERSION_2_2_CHANGELOG.md`

新增：

- `tools/test_round67_interaction_customization.py`

没有删除文件；没有更改 AndroidManifest、Gradle 版本/仓库配置或依赖版本。

## 3. 静态验证

- `tools/test_*.py`：31 个脚本，全部退出码 0；累计 483 条显式 PASS 行，0 FAIL。
- Round67 新增交互/配置专项：29/29。
- 阅读/视频 UI 回归：11/11。
- 安全源码回归：17/17。
- `qf_quality_gate.py`：XML 151/151；Kotlin 378 个；导航目标 76 个、重复 0；资源引用 157 个、未解析 0；错误 0、警告 0。

上述测试均为静态源码断言与 XML 解析，不代表 Kotlin 编译成功、真实播放/触控功能可用或设备性能达标。

## 4. 尚需设备验收

1. 阅读器：不同屏幕比例/字体尺寸/系统字体缩放下的步进高度、手势与系统返回手势冲突、在线章节切换、文本选择与加载更多。
2. 视频：横屏/挖孔屏/手势导航下的拖动区域、拖动灵敏度、音量档位、亮度恢复；字幕轨道在不同编码格式下的样式效果。
3. 小组件：Android 启动器不同尺寸网格、桌面缩放、组件 resize 与重建、字段显隐后布局是否留白；多个同类型实例设置互不影响。
4. 性能：60/90/120Hz FrameTiming/Macrobenchmark；本轮没有进行帧时间测量。

## 5. 依赖 API 核验

视频字幕外观依赖项目现有 Media3 `1.5.1`。实现调用 `SubtitleView.setApplyEmbeddedStyles`、`setApplyEmbeddedFontSizes`、`setFixedTextSize`、`setStyle`，未新增依赖。官方 API 文档列有这些方法及 `CaptionStyleCompat` 类。实际编译仍需用户在本地 Android Studio/Gradle 环境执行。

## 6. 结论

Round67 完成了阅读器屏幕步进翻页、视频全屏手势/字幕样式和小组件显示字段自定义的源码改动与静态回归。它并未完成真正的排版分页引擎，也未完成真机触控/桌面适配和性能验收；这些边界在交付时保留为待验证项。
