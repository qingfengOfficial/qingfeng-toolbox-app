# R220 iOS 小组件玻璃质感与 4×4 预渲染（对外版本 v2.3，versionCode 保持 91）

日期：2026-12-09
承接 R219 强调色。按用户要求只改源码，不编译。

## 一、为什么不是升级依赖
桌面小组件由 Launcher 通过 `RemoteViews` 承载，不能使用自定义 View、Canvas、`RenderEffect` 或任意动画；`Glance` 1.2 最终也生成 `RemoteViews`，升依赖不会解锁实时模糊。R220 因此采用两条平台内可行路径。

## 二、全尺寸静态质感层
更新 `widget_bg_ios_light/dark`、`widget_bg_qf_surface/dark`：
- 纵向三段渐变（顶白/中灰/底冷灰），不再是单色块；
- 顶部 1dp 横向白色高光，18dp 内缩，模拟玻璃边缘反光；
- 0.5dp 外描边，深色模式换成低透明白边；
- 所有 iOS/默认主题的小组件自动受益，不增加运行时代价。

## 三、4×4 large 预渲染底图
新增 `WidgetBackdropRenderer.kt`：
- 仅在 >=220dp 的 unified large 生成，最大边 1280px，`LruCache` 4 张；
- Canvas 绘制软阴影、纵向渐变、强调色径向柔光、顶部高光、72px 噪点平铺、双层描边；
- 通过 `setImageViewBitmap(R.id.widget_backdrop)` 交给桌面，文字仍由原生 TextView 渲染；
- 配置页 300×300 预览与真实桌面实例共用同一渲染函数；
- `widget_unified_large.xml` 增加全屏 `widget_backdrop` ImageView，root padding 移到 `widget_content`，避免底图被 20dp 裁切。

## 四、接入点
- `WidgetRenderEngine.theme` 对 unified 路由且实例 >=220dp 时调用 `WidgetBackdropRenderer.apply`；appWidgetId 为空（预览）不读实例配置。
- `NativeWidgetPreview.renderUnified` 按预览宽高直接调用同一渲染器。
- 原有 17 个 RemoteViews provider 的稳定基线不变；只有 large 走 Bitmap，宽/高不足自动跳过。

## 五、验证与风险
- 4 个 drawable + large XML 均通过 XML 解析；Kotlin 括号配平通过。
- 未编译；需真机验收：RemoteViews 对 `setImageViewBitmap` 的 parcel 大小、Launcher 对透明圆角裁切、深色模式对比度、连续 resize 时缓存命中。
- 若某些 Launcher 不接受大 Bitmap，可把 `MAX_EDGE_PX` 降到 960 或回退静态渐变。

## 六、下一步
- 给 wide/compact 增加轻量静态渐变变体；
- 把预渲染结果导出到配置页做“当前效果缩略图”；
- 统一检查小组件裸点击与剩余空态。
