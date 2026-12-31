# 清风工具箱 v2.7 更新公告记录

> 记录时间：2026-12-20（UTC+8）  
> 版本基线：versionName 2.7 / versionCode 27（R57）

## 一、液态玻璃主题

- 修复首页液态玻璃卡片（概览 Hero、今日状态、高质量工具、最近使用、快捷入口）内部出现生硬亮块/白块：GLASS 主题取消 `Surface.shadowElevation` 与 `Modifier.shadow`（原先 10dp/18dp/4dp），改为半透明渐变 + 白色描边 + 棱镜高光表达层次。根因定位为 Compose 1.11 半透明 `Surface` + elevation 阴影会把内容区域重复叠绘一层底色；layoutlib 截图可稳定复现。
- Haze 依赖由 `0.4.0` 升级到 `1.6.10`（依赖 androidx.compose.ui 1.8.0，与项目 1.11.4 兼容；1.7.3 依赖 Compose 1.12.0 不采用）。0.4.0 反编译确认没有 RenderEffect/BlurEffect，所谓模糊只是 tint 覆盖层。
- 迁移到新 API：`Theme.kt` 的壁纸与液态玻璃背景、`MainScreen.kt` 的 NavHost 改用 `Modifier.hazeSource(state, zIndex, key)`（NavHost zIndex=1，背景 zIndex=0）；`LiquidCapsuleNav`、`FeatureLiquidGlassCapsuleNav`、`QfHazeGlassSurface` 改用 `clip(shape)` + `Modifier.hazeEffect(state, HazeStyle(...))`。底部胶囊底色不透明度 0.56 → 0.42（可用真实模糊时），特性页导航 0.88/0.78/0.70 → 0.52/0.40/0.34，深色同步降低。
- 说明：Android 12+ 走 RenderEffect 真实模糊，Android 8.1–11 由 Haze 自动回退半透明遮罩；未在真机验证前不宣称真机通过。

## 二、音乐

- 排行榜入口不再只属于网易云：发现页榜单区在无官方榜目录（QQ/酷狗/酷我/咪咕/B站/汽水等）时，保留「查看完整排行榜 · 切换平台 →」按钮，进入 `MusicRankingsScreen` 切换平台查看分类榜；网易云路径保持原官方榜横滑 + 全部榜单。
- 逐字歌词平滑时钟 `LyricPlaybackClock` 改为 Double 锚点；速率校正上限 ±6% → ±3%，每次 500ms tick 只走目标速率的 35%，不再让擦除速度突变；硬同步阈值 450 → 520ms。帧循环使用 `withFrameNanos` 内 `elapsedRealtimeNanos` 采样，进度相同不写状态，减少无效重绘。

## 三、天气地图

- 天气页地图卡整张可点开全屏地图，按钮由「全屏地图」改为「打开地图 ↗」；无全屏回调时仍保留点按省内切换。
- 全屏地图新增「在地图中打开 ↗」：通过 `geo:` Intent 唤起系统地图 App（无地图 App 时回退 OpenStreetMap 网页）。
- 全国天气地图数据源扩展：Open-Meteo 请求增加 `rain/showers/snowfall/surface_pressure/is_day` 与 `hourly=visibility`，按当前小时对齐取能见度（米→km）；`WeatherMapPoint`、缓存 encode/decode、详情面板新增能见度、昼夜、降雨、阵雨、降雪、本站气压、昼长。

## 四、清风影厅引擎适配（参考 4k聚合.py）

- `parseAppleCmsPlayLines` 线路上限 6 → 12；新增 `videoLineQualityRank` 按真 4K/2160/UHD > 1080/蓝光/超清/FHD > 720/高清 > 其他稳定排序；新增 `mergeVideoLines` 按「线路名 + 首尾集 URL + 集数」去重、同名不同源加序号、真 4K 优先，最多 16 条。
- `mergeVideoSearchEntries(entries, keyword)` 同名同年条目跨源合并线路（详情跨源补线），保留来源标签与 sourceCount；新增相关性分层排序：原名/归一化完全一致 4 > 去季数/标点后一致 3 > 前缀 2 > 包含 1；同步更新 VideoCenterScreen 两处与 OnlineCinemaScreen 一处调用。
- 仅适配聚合/排序层；未搬运 Python 源站爬虫与外部 Spider 协议，未做真机播放验证。

## 五、验证

- `:app:compileDebugKotlin` 离线增量构建通过（`/home/user/qf_r57_compile3.log`，BUILD SUCCESSFUL in 5m 35s）。
- 新增单测 7 项：`LyricPlaybackClockTest`（3）、`VideoEngineAdaptationTest`（3）、`WeatherMapServiceTest`（1）；首轮时钟测试期望值写错（未计锚点 500ms），修正后重跑通过（`/home/user/qf_r57_test1.log`、`/home/user/qf_r57_test2.log`）。
- 液态玻璃首页 layoutlib 截图复现与修复后对比见 `GlassThemeScreenshotTestKt` 参考图（本轮已重新渲染，见 `/home/user/qf_r57_shot3.log`）。
- 未真机安装点按：Haze 真模糊观感、地图 App 唤起、逐字歌词实听流畅度、影视线路排序/换源需真机复测。
