# ROUND292 R63 — 12 套主题套装、30 天阅读热力图与快捷入口排序（2026-12-21）

> 状态：**已完成代码、Release 编译打包与三包校验；未做真机/单测/Debug 截图。**

## 做了什么

1. **主题套装 8 → 12**（`ui/theme/ThemePacks.kt`、`ThemePacksTest.kt`）：
   - 新增 `sakura_glass` 樱雾玻璃（glass/pink/浅色）、`ocean_ios` 海盐圆角（ios/teal/浅色）、`amber_google` 琥珀晴日（google/amber/浅色）、`violet_native` 紫夜原生（native/purple/深色）。
   - 复用既有白名单与 `ThemePackCard` 亮度选色逻辑，无新持久化字段；测试更新为 12 套并断言新 id。
2. **阅读中心 30 天热力图**（`reader/ReaderHubScreen.kt`）：
   - `ReadingPulseStrip` 新增「30 天热力图」文字按钮 + 本地统计说明。
   - `ReadingHeatmapDialog`：30 天按周一至周日对齐（前置空格），今天主色描边 +「今」，颜色按当天秒数 / max(目标, 区间最大, 60) 分 4 档；图例、有阅读天数、30 天累计 / 有记录日均 / 单日最高；只读本地 120 天历史。
3. **首页快捷入口排序**（`ui/screens/ToolLayoutStore.kt`、`QuickToolPickerScreen.kt`）：
   - `moveQuick(context, route, delta)` 在 `quickRoutes` 内移动并写回；默认 8 项未保存时也可作为基线。
   - 快捷工具页顶部新增「调整顺序 / 完成排序」；排序模式为纵向编号列表（序号、分类色图标、名称、44dp ↑/↓，首尾禁用对应按钮）；普通四列网格与其它行为不变。
4. **版本与公告**：`AppVersion` 3.3 / 33，公告 `v3_3_theme_reader_heatmap_quick_sort_2026_12_21` 置顶；`app/build.gradle.kts` 33 / 3.3；`README.md` 顶部与当前版本段更新，v3.2 顺延；新增 `CHANGELOG_v3.3.md`。

## 怎么验证的

- `:app:compileReleaseKotlin`（`-Xmx2300m`，复用 R62 健康的 Release 增量缓存）：BUILD SUCCESSFUL 5m17s，日志 `/home/user/qf_r63_compile1.log`。
- `:app:mergeDexRelease`（2300m）：BUILD SUCCESSFUL 4m27s，日志 `/home/user/qf_r63_release1.log`。
- `:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease`（1536m）：BUILD SUCCESSFUL 3m29s，日志 `/home/user/qf_r63_release2.log`，Gradle 内置 apksigner 校验 OK。
- 三包（`清风工具箱-v3.3-R63-正式包/`）：
  - `aapt2 dump badging`：`com.toolbox.allinone` versionCode 33 / versionName 3.3，minSdk 29 / targetSdk 35；ABI 分别 arm64-v8a、四架构、x86_64。
  - `apksigner verify --print-certs`：三包证书 SHA-256 均为 `8252166e663f787f09aaa61a6319d19b42a533f4dd841b7e96d37dc0e1a6362d`。
  - `sha256sum -c SHA256SUMS.txt`：全部 OK。
  - arm64 DEX 命中 `v3_3_theme_reader_heatmap_quick_sort_2026_12_21`、四个新套装 id、`moveQuick`、`ReadingHeatmapDialog`。

### 包信息

| 文件 | 大小 | SHA-256 |
|---|---:|---|
| qingfeng-kit-v3.3-r63-arm64-v8a.apk | 182833156 | 77e5556f178b31537af7f4c8aa0e482aa4e01bfab8585a9cf01c0988fc057959 |
| qingfeng-kit-v3.3-r63-universal.apk | 244996812 | 7c96ab259a2f8b4472a5b15a3256d8f41d6ba7c0d0aa338790aac74d396eafe8 |
| qingfeng-kit-v3.3-r63-x86_64.apk | 190042334 | 0325f5666912650418fca94bf304dbdf267cb446290703d80d5dafa86570c53a |

## 没做什么 / 边界

- 未运行 `:app:testDebugUnitTest` / Debug 编译 / layoutlib 截图：4GB 机 Debug 缓存损坏后全量编译 OOM，R62 已验证仅 Release 增量通道可行；`ThemePacksTest` 更新为 12 套但本轮未重跑。
- 未真机验收：热力图弹窗高度、4 套新主题观感、排序列表手感与持久化需按 `真机验收清单-v3.3-R63.md` 确认。
- 未做 git commit/push。