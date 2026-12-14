# Round 239 · 视觉与过渡动效增强

日期：2026-12-11  
范围：首页、全局导航过渡、动效开关一致性  
版本：`com.toolbox.allinone` / versionName `2.3` / versionCode `93`（debug）

## 设计依据

- `doubao-ui-design` 的 motion-quality 约束：一个可解释的 signature motion、反馈层、过渡层，避免无意义循环动效；动效必须服务层级、状态或反馈。
- 现有 Voyage 视觉基线：`reports/ROUND227_GLOBAL_VOYAGE_UI_20261210.md`，保持青绿主色、玻璃卡片、轻量阴影与圆角体系。
- Compose Lazy 布局 `animateItem` 的官方用法：为带稳定 key 的列表项提供添加/移除/重排补间；本项目用它处理首页筛选后的工具网格重排。

## 改动

### 1. 首页视觉节奏

- 顶部 Hero 的三个统计值（全部工具 / 我的收藏 / 最近使用）改为 `AnimatedContent`：数值变化时淡入+轻微上滑，旧值淡出，不再生硬跳字。
- 分类筛选 Chip 的背景色、边框色、文字色改为 `animateColorAsState`；选中项有 1.015 倍轻微放大，取消选中回弹，提供明确的选中反馈。
- 工具网格使用 `Modifier.animateItem()`：筛选、收藏或排序导致行位置变化时，列表项做淡入/淡出与弹性位置补间。
- 所有新增动效读取 `LocalMotionEnabled`；关闭“页面转场动画”后，统计值和分类 Chip 不再动画，列表重排也不影响可用性。

### 2. 全局页面过渡

- Tab 平级切换：入场淡入 + 0.968 缩放，退场淡出 + 1.018 缩放，切换更像“换层”而不是硬切。
- 普通工具页入栈：横向位移由 `width/28` 提高到 `width/20`，叠加 0.992 缩放与更快的淡入，保留“进入工作区”的方向感。
- 全屏功能页保持更克制的位移 `width/34`，避免大型模块像卡片一样被推走。
- 返回栈：使用相反方向的位移 + 缩放，退出时长约为入场的 75%，符合“退出略快于入场”的动效节奏。

### 3. 反馈与性能边界

- 不使用无限循环的背景动画；首页和导航的动效均由状态变化触发，不持续占用帧。
- 列表重排动画只在带稳定 key 的网格行上启用，避免无 key 导致的错位。
- 沿用现有 `LocalMotionScale` 与资源时长，不新增硬编码长动画。

## 验证

- Kotlin 编译：`build_r239_compile2.log`，`BUILD SUCCESSFUL`
- 单元测试：`:app:testDebugUnitTest`，`build_r239_test1.log`，`BUILD SUCCESSFUL`
  - 11 个测试套件，56 个测试，0 failures / 0 errors
- Debug APK：`:app:assembleDebug`，`build_r239_assemble1.log`，`BUILD SUCCESSFUL`
- arm64 APK：`zipalign -c -v 4` 通过；`apksigner verify` 通过（v2 scheme，debug 证书）
- universal APK：`zipalign -c -v 4` 通过；`apksigner verify` 通过（v2 scheme，debug 证书）

## 产物

| 文件 | 大小 | SHA256 |
|---|---:|---|
| `清风工具箱_v2.3_R239_视觉动效_20261211_arm64-v8a-debug.apk` | 189,734,335 B | `e3d3546c8b684c738c3570cc32312e020d548c7992fa22abb8b655665d2c0265` |
| `清风工具箱_v2.3_R239_视觉动效_20261211_universal-debug.apk` | 230,463,173 B | `82eb173df1527f6ae90e50c8e427eb062f020460da42a6990c944de25265fa70` |

## 边界

- 未在真机/模拟器上录制动效验收；视觉与手感需要安装后确认。
- 仅 debug 构建，未做 release 签名；未改 versionCode/versionName。
- x86_64 单 ABI 包留在 `app/build/outputs/apk/debug/`，未复制到项目根。
