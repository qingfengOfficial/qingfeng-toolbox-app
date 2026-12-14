# ROUND231 桌面小组件预览图修复（2026-12-10）

## 问题
系统小组件选择器/添加面板中的预览图异常。

## 根因（已在资源层确认）
- 除 `widget_preview_ring_exercise.webp`（组件内部的圆环小图）外，18 张 `res/drawable-nodpi/widget_preview_*.webp` 全部是 **960×600、RGB 无透明通道**的合成图；但绝大多数 provider 是 `targetCellWidth=2 / targetCellHeight=2`，仅「清风总览」「天气」是 4×2。启动器按 2×2 方框缩放 1.6:1 的图，必然裁切/变形。
- 旧图带灰蓝色画布、白色浮卡和右下角“预览”水印，不是透明底的组件图；部分强调色按钮/尾部文字没有渲染，只剩空色块（电池、计算器、音乐等最明显）。
- 「清风响应式试点」是 2×2，却复用了 4×2 的「清风总览」预览图和预览布局，尺寸与内容都不匹配。

## 修复
- 重新生成 **18 张**透明底 WebP 预览图：
  - 2×2 组件：`440×440`（1:1）；
  - 「清风总览」「天气」：`880×440`（2:1）；
  - 去掉灰色画布和“预览”水印，补齐标题、数值、说明、按钮文字，不再出现空色块。
- 新增 `res/drawable-nodpi/widget_preview_glance_pilot.webp`（2×2）与 `res/layout/widget_preview_layout_glance_pilot.xml`，并把 `qingfeng_widget_glance_pilot_info.xml` 的 `previewLayout`/`previewImage` 改为专用资源。
- 18 个 `previewLayout` 改为承载同一张透明 WebP 的轻量 `ImageView` 容器：Android 12+ 与旧版启动器看到的预览一致，也不会在 110dp 高的 2×2 框里裁掉底部按钮。

## 验证
- 18 个 `widget_preview_layout_*.xml` + 18 个 `qingfeng_widget_*_info.xml` XML 解析通过；
- 所有 `previewImage` 引用的 drawable 均存在；
- `aapt2 compile --dir app/src/main/res` 通过（exit 0）。

## 未做
- 未跑 Gradle、未打 APK、未上真机。启动器会缓存旧预览图，安装新包后建议清除启动器缓存或重新添加组件验证。
