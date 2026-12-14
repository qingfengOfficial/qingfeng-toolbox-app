# Round257 首页四主题版式深化（未打包）

日期：2026-12-12

## 目标

把首页从“概览卡换色”推进到“四套主题各有可辨认的版式与材质”。分类 chips、精选工具、最近使用、快捷入口、工具网格与章节标题统一消费一套首页主题规范，而不是各自硬编码圆角与颜色。

## 设计判断

- 按 `frontend-design` 的“集中表现力”原则：首页概览卡继续作为唯一 Hero，其余卡片降低装饰密度，避免每个组件都变成同一种高光卡片。
- 按 `design-system` 的语义 token 方法：新增 `HomeThemeVisual`，集中描述形状、表面、边框、阴影和强调色角色。
- 按 `design-review` 检查层级、圆角/阴影一致性、触控尺寸与深浅色可读性。
- 按 `color-palette` 的对比度判据复核关键文字/背景组合。

## 四主题首页规范

| 语义 | 原生 | 液态玻璃 | iOS | 暖纸 |
|---|---|---|---|---|
| 大卡圆角 | 24dp | 26dp | 20dp | 16dp |
| 卡片圆角 | 20dp | 20dp | 16dp | 12dp |
| 控件圆角 | 13dp | 14dp | 12dp | 9dp |
| chip 圆角 | 99dp | 14dp | 12dp | 9dp |
| 卡片表面 | Material surface | surface 70%–74% 透明 | Material surface | 纸卡/纸面 |
| 边框 | outlineVariant | 白色 42% 描边 | outlineVariant | 纸线 |
| 阴影 | 0dp | 10dp | 2dp | 0dp |
| 强调色角色 | 品牌主色 | 折射主色 | iOS 蓝 | 陶土色 |

## 组件接入

- `CategoryChip`：四主题选中/未选中表面与边框分开；iOS 选中底色压深 14% 以保证白字对比度；暖纸选中文字用 ClayDeep/ClayLight。
- `ToolGridCard`、`RecentCard`：统一使用主题卡片形状、表面、边框和阴影；图标底座使用控件圆角。
- `QuickEntryCell`：图标 tile 使用控件圆角；玻璃主题增加分类色 18% 底、白色 34% 描边和 4dp 阴影。
- `QualityToolCard`：四主题各自渐变与边框；玻璃为分类色 20% → 半透明表面，iOS 为蓝色 10% → 表面，暖纸为分类色 10% → 纸面，原生保持品牌渐变。
- `HomeDailyPulse`：改为统一消费主题卡片规范。
- `HomeSectionLabel`：暖纸主题增加 30dp × 1dp 陶土细线，作为章节落款。
- 首页搜索框与“没有找到匹配的功能”空状态接入主题表面/边框；玻璃为半透明，暖纸为纸卡。
- `MainScreen` 的 `GlobalTaskStrip` 悬浮任务条按四主题切换圆角、表面、边框与阴影，避免主界面出现一块游离的 Material 默认卡。

## 对比度复核

用 WCAG 相对亮度公式计算：

- 暖纸 墨/纸卡：15.14:1
- 暖纸 陶土/纸卡：4.42:1（大字号可用；小字选中态改用 ClayDeep）
- 暖纸 奶油/咖啡卡：13.99:1
- iOS 墨/浅卡：16.18:1
- iOS 白/系统蓝：4.02:1（选中 chip 底色压深 14% 后提升）
- iOS 奶油/深卡：15.25:1

## 验收

- 四套主题在形状、表面、边框/阴影上可肉眼区分；每套只有一个强调色角色。
- 工具数据、分类、收藏、最近使用、快捷入口与路由不变。
- 未新增第三方依赖。

## 编译

```bash
cd /home/user/Doubao/chats/38458298403296514/src
export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=640m -XX:ReservedCodeCacheSize=256m -XX:+UseSerialGC"
```

结果：`BUILD SUCCESSFUL in 3m 7s`，退出码 0；仅剩 `Icons.Filled.MenuBook` 弃用警告。

## 边界与未做

- 本轮只改首页视觉组件与主界面悬浮任务条，未改二级页、底部导航和设置页的四主题重排。
- 未打包 APK，未真机截图验收。
- 暖纸陶土小字对比度 4.42:1 略低于 AA 4.5:1，因此选中态文字已改为更深陶土；普通说明文字仍使用墨色。
