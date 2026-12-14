# Round256 主界面四主题视觉落地（未打包）

日期：2026-12-12

## 背景

用户指出“软件主界面的主题你没做吗”。

事实是：Round255 做的是四主题动效令牌与动画接入，主界面首屏仍然主要依赖 Material 色板和同一张品牌渐变卡，四套主题之间缺少明显的版式/质感差异。本轮补主界面视觉层。

## 本轮方案

不重写首页数据和工具网格，只把首页最容易形成“第一眼主题”的区域做成主题化视觉：

- `HomeOverviewCard`：按 `LocalThemeStyle` 切换背景、边框、阴影、文字/图标颜色和装饰。
- `HomeDailyPulse`：按主题切换圆角；液态玻璃主题使用半透明表面。
- 首页搜索框：按主题切换圆角。
- `HeroStat` / `HeroDivider`：接收前景色，避免在浅色玻璃/iOS/暖纸卡上仍使用 `onPrimary` 导致对比度错误。

## 四套主题表现

| 主题 | 首页概览卡 |
| --- | --- |
| 原生 | 保留品牌渐变（primary → tertiary），白色高光，白字，圆角 26dp |
| 液态玻璃 | 半透明白/主色渐变表面，白色描边，18dp 阴影，斜向棱镜高光，深色/浅色分别使用 `onSurface` |
| iOS | 浅色分组卡：主色淡染 + surface，6dp 阴影、细描边，圆角 24dp，内容使用 `onSurface` |
| 暖纸 | 米纸/纸卡渐变，陶土色描边，2dp 阴影，右上极淡陶土光，标题与统计使用墨色/陶土色 |

## 具体实现

- 新增首页主题判断：`glass = ThemeStyle.GLASS`、`ios = ThemeStyle.IOS`、`voyage = ThemeStyle.VOYAGE`。
- `heroShape`、`heroBrush`、`heroContent`、`heroMuted`、`heroKickerColor`、`heroChipBackground`、`heroChipContent`、`heroBorder`、`heroElevation` 全部按主题计算。
- 玻璃卡增加两层光：顶部白色高光 + 斜向棱镜渐变。
- 暖纸卡增加右上陶土径向光，并把眉题（“清风工具箱 · 本地优先”）改为陶土色。
- iOS 卡使用浅色分组卡逻辑，不再强制使用品牌渐变上的白字。
- 状态条 `HomeDailyPulse` 圆角按主题变化；玻璃主题表面透明 0.78。
- 首页搜索框圆角按主题变化。
- 未改工具数据、收藏/最近使用、快捷入口、路由或业务逻辑。

## 改动文件

- `app/src/main/java/com/toolbox/allinone/ui/HomeScreen.kt`
- `src/reports/ROUND256_HOME_THEME_20261212.md`
- `src/CHANGELOG_v2.3.md`

## 验收结果

- 编译命令：
  ```bash
  cd /home/user/Doubao/chats/38458298403296514/src
  export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
  export PATH=$JAVA_HOME/bin:$PATH
  ./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
    -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=640m -XX:ReservedCodeCacheSize=256m -XX:+UseSerialGC"
  ```
- 结果：`BUILD SUCCESSFUL in 3m 9s`。
- 未执行 `assembleDebug`，未生成 APK，未真机验收。
- 没有新增第三方依赖，没有改 Gradle 配置。

## 边界与风险

- 本轮只做首页概览卡、状态条和搜索框；工具网格与二级功能页仍主要依赖全局 Material 色板/形状，没有逐页重做。
- iOS 主题的首页概览卡是“浅色分组卡”方向，不是完整 iOS 大标题导航重构；如需要，可下一轮把首页标题、分组和列表间距一起 iOS 化。
- 暖纸主题的纸纹来自渐变和径向光，不是位图纸纹；若真机上觉得太平，可再加极低透明度纸纹。
- 玻璃主题的半透明表面没有额外接 Haze 模糊，避免在低端机上增加渲染成本；现有 `LiquidGlassBackdrop` 仍负责全局玻璃背景。
- 主题切换依赖 `ToolboxTheme` 的 CompositionLocal 更新；本轮没有改主题设置存储逻辑。

## 下一步

1. 真机分别切四套主题，检查首页概览卡文字对比度、玻璃卡是否过亮、暖纸卡是否过灰。
2. 若用户要“整页主题”，下一轮继续把首页标题、分类 chips、工具网格和底部导航做成四套独立版式。
3. 可把 `HomeOverviewCard` 的主题分支抽成 `HomeHeroStyle`，减少后续新增主题时的重复判断。

## 许可说明

本轮没有复制第三方代码或素材，只使用现有 Compose API 与项目内主题色板；既有开源许可、NOTICE 与第三方许可页未改动。
