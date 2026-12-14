# Round132 — 天气数据源诊断与缓存状态优化

日期：2026-12-02  
基线：清风工具箱 v2.3 Round131  
应用版本：2.3 / versionCode 5

## 本轮目标

补齐天气数据源配置测试、实际来源标识、分项接口降级诊断和缓存状态提示。保持现有 Provider、凭据槽位、许可策略和定位权限链路，不接入尚未完成的 MET Norway。

## 实际源码修改

### 1. 配置页只读连通性测试

- `WeatherSettingsSheet` 增加“测试当前配置连通性”操作。
- 使用用户正在编辑的候选 Provider 配置及当前城市坐标创建临时 `WeatherService`，仅请求实时天气接口，不调用完整天气聚合流程。
- 显示测试成败、实际来源、耗时、HTTP 状态及是否使用 Open-Meteo 备用源。
- 测试不会保存配置或覆盖 API Key；无可用城市坐标时禁用按钮。
- 诊断错误摘要隐藏当前 API Key、凭据类查询参数和完整 URL，并限制摘要长度。

### 2. 按实际来源展示天气

- `WeatherData` 增加 `WeatherDiagnostics`，记录实际 Provider 标签、备用源标记、降级分项、数据源不提供的分项、检查时间和脱敏后的错误摘要。
- 主数据源失败、由 Open-Meteo 成功取得天气时，页面明确显示备用源；Open-Meteo 归属提示按实际来源而不是用户原先选择项决定。
- 小时、逐日、空气质量、官方预警和生活指数分别记录失败状态。请求失败与 Provider 能力不支持分开显示。
- 成功请求得到空预警列表与预警接口不可用区分，避免把接口异常显示为“没有天气预警”。

### 3. 缓存兼容

- `WeatherCache` 保存和恢复诊断元数据。
- 旧版缓存没有 `diagnostics` 字段时，使用默认诊断对象继续读取。
- 天气主页明确显示“当前显示上次成功天气”及缓存时间。

## 涉及文件

- `app/src/main/java/com/toolbox/allinone/weather/WeatherModels.kt`
- `app/src/main/java/com/toolbox/allinone/weather/WeatherService.kt`
- `app/src/main/java/com/toolbox/allinone/weather/WeatherCache.kt`
- `app/src/main/java/com/toolbox/allinone/ui/screens/WeatherScreen.kt`
- `app/src/main/java/com/toolbox/allinone/ui/screens/WeatherScreenV3.kt`
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
- `tools/test_round132_weather_diagnostics.py`
- `README.md`、`CHANGELOG_v2.3.md`、`docs/release/RELEASE_NOTES_v2.3.md`

## 边界与兼容性

- 没有新增 Provider 或擅自接入 MET Norway。
- 没有改变 QWeather、Open-Meteo、Visual Crossing、WeatherAPI.com、自定义接口的既有配置槽位及许可约束。
- 没有改变天气定位权限与城市选择流程。
- 应用版本保持 2.3 / versionCode 5；更新公告 ID 已更新至 Round132。
- 本轮不运行 Gradle、Android APK 构建、安装或真机测试；由用户本地编译及验收。

## 验收摘要

Round132 天气诊断专项 24/24；天气定位回归 13/13；播放/天气/闹钟回归 31/31；Round58 首页天气/小组件/文件回归 16/16；Round131 文件管理安全回归 13/13；Round118 关于页/更新公告回归 31/31。全项目静态质量门禁：XML 151/151、Kotlin 文件扫描 463、Composable 路由 80、重复路由 0、资源引用错误 0、错误 0、警告 0。

`WeatherModels.kt`、`WeatherService.kt`、`WeatherCache.kt` 已用 Kotlin 1.9 编译器配合轻量 Android Context / JSON stub 独立编译通过。该检查只验证这三个服务层 Kotlin 源文件的语法/类型连通，不等于 Android SDK、Compose 或完整应用编译。

另执行 `test_round70_reader_tracks_weather.py`，22/23 通过；唯一失败是既有 Reader 终端滚动锚点断言。该相同失败在 Round130 基线也已存在，与本轮天气文件无关，不能计作 Round132 引入的问题。
