# 清风工具箱 v2.1 — 小组件预览一致性整改记录

日期：2026-10-10

## 本轮目标

把小组件中心/配置页展示的预览，与 Android 桌面实际使用的原生 `RemoteViews` 布局尽可能统一；同时修复系统添加小组件时不同类型预览相同或动态字段空白的问题。

## 已落实的修改

1. **应用内预览复用真实原生布局**
   - 新增 `NativeWidgetPreview.kt`，通过 `RemoteViews.apply(...)` 加载实际小组件 XML；不再用独立绘制的 Compose 卡片模拟组件外观。
   - 天气/温度、总览、音乐和通用工具组件按各自真实布局渲染。
   - `WidgetRenderEngine.weatherLayoutForDimensions(...)`、`unifiedLayoutForDimensions(...)` 成为真实 Provider 与预览共用的尺寸映射规则。
   - `applySizeConstraints(...)` 供真实桌面更新和应用内预览共同使用，减少短组件内容溢出。

2. **配置预览遵循实例设置**
   - 配置页恢复实例已保存的主题与密度。
   - 已有组件进入配置页时，优先采用系统返回的实例宽高；首次添加时用组件最小尺寸作回退。
   - 预览显式说明内容可能来自示例或本地缓存，避免误认为示例值一定是当前实时数据。

3. **系统桌面添加页使用独立类型预览**
   - 为总览、天气、温度、闹钟、备忘录、计步、运动、健康、计算器、工具中心、文件、文档、格式转换、文件快传、电池、红外、音乐分别创建 17 个 `widget_preview_layout_*`。
   - 这些布局复制相应真实 XML 结构，只在预览副本里添加代表性文字、图标、进度等静态样例；运行时实际布局不会被样例文本污染。
   - 所有注册的 Provider 元数据都指向对应的系统预览布局与预览图；“清风总览”原来指向通用组件预览的错误已修正。
   - 为旧版桌面选择器替换原先带错误占位英文的预览图；补齐运动组件静态环形进度预览。

4. **渲染一致性与限制**
   - 组件背景沿用项目内原生渐变、半透明高光和边框资源。Android `RemoteViews` 不支持对桌面壁纸做任意实时模糊，因此液态玻璃表现是渐变/透明层/高光模拟，并非真正的壁纸背景模糊。
   - 应用内预览使用真实布局和当前渲染规则，结构/排版一致性最高；系统选择器的 `previewLayout` 使用同结构的静态示例值。Android 10/11 等使用 `previewImage` 的桌面显示静态示意图，无法随真实数据动态变化，因此不能承诺每一像素完全一致。

## 静态检查结果

- XML 文件：141 个，全部可解析，解析错误 0。
- 小组件相关元数据：18 个 XML 文件（包含一份历史遗留、目前未在 Manifest 注册的 metadata 文件）。
- 独立系统预览布局：17 个。
- 预览资源：17 张组件预览图 + 1 张运动进度环图。
- 资源引用与 `previewImage` / `previewLayout` / `initialLayout` 检查：未发现缺失引用。
- 修改过的 Kotlin 文件用本地 `kotlinc` 做无 classpath 的解析扫描：没有发现 `expecting` / `unexpected tokens` 等语法解析诊断；但由于缺少 Android/AndroidX/Compose 类路径，这**不能替代项目编译**。

## 尚未完成的验证

本环境无法解析配置的 Gradle 分发地址 `mirrors.cloud.tencent.com`（`UnknownHostException`），且项目配置的 Android SDK 路径 `/opt/android-sdk` 不可用。因此本轮没有完成：

- `./gradlew --no-daemon :app:compileDebugKotlin`
- `./gradlew --no-daemon :app:assembleDebug`
- Android 10/11 与 Android 12+ 桌面实际添加、改尺寸、改主题、刷新和点击交互测试。

取得可用的 Gradle 分发包与 Android SDK 后，建议先执行上述两条构建命令，再在至少一种 Android 10/11 桌面和一种 Android 12+ 桌面验证预览与实物差异。未实测前，不将本轮标记为编译通过或真机验收通过。
