# 清风工具箱 v2.3 天气模块专项整改记录（2026-11-19）

## 本轮核查范围
- `app/src/main/java/com/toolbox/allinone/weather/WeatherService.kt`
- `app/src/main/java/com/toolbox/allinone/ui/screens/WeatherScreenV3.kt`
- `app/src/main/java/com/toolbox/allinone/ui/screens/WeatherScreen.kt`
- `app/src/main/java/com/toolbox/allinone/ui/screens/SettingsScreen.kt`
- `app/src/main/AndroidManifest.xml` 与定位解析/权限入口

## 已确认问题
1. 天气源设置页提供 `openmeteo`，但服务层实时、逐小时、逐日请求仍默认走和风天气；用户选中的数据源与真实请求不一致。
2. 和风天气请求仍使用旧公共域名；2026 年起官方逐步停用旧共享域名，推荐使用账号专属 API Host。
3. 和风天气 API Key 在通用设置页与天气数据源页有重复配置入口。
4. 天气页的定位权限采用“先展示状态/说明，再由用户点击申请”的入口；拒绝后仍可搜索城市。定位权限与系统定位开关是两个不同状态，不应混为一个授权弹窗。
5. Open-Meteo 只能作为基础天气数据源；当前服务没有从它提供空气质量、天气预警和生活指数，因此这些项目必须显示为不可用/未提供，不能伪造为空气优或无预警。

## 本轮代码修改
- `WeatherService`：用户显式选择 `openmeteo` 时，实时天气、逐小时预报、逐日预报直接走 Open-Meteo，不再先请求和风天气。
- `WeatherService`：新增和风天气专属 Host 配置入口，校验 Host 字符格式和 `.qweatherapi.com` 后缀；实时、逐小时、逐日、空气质量、预警、生活指数、城市搜索请求统一使用该 Host。未填写时保留旧域名兼容路径，并在设置页提示迁移。
- 天气数据源设置页：区分自动、和风天气、Open-Meteo、自定义接口；仅在相关数据源下展示密钥/自定义参数；增加和风专属 Host 配置及 Open-Meteo 免费使用与归属说明。
- 天气主页：Open-Meteo 模式显示 `Weather data by Open-Meteo.com` 数据来源标注。
- 两个天气页面的服务初始化与保存逻辑均读写 `qweather_host`。

## 免费 API 调研结论（以官方页面为准）
- Open-Meteo：免费公开 API 仅限非商业用途；官方条款写明低于 10,000 次/日、5,000 次/小时、600 次/分钟，并要求 CC BY 归属说明。若应用有广告、订阅或商业分发，应先购买/取得商业许可。
- MET Norway：全球 Locationforecast 可用，数据允许商业使用；必须遵守服务条款、使用真实且可识别的 User-Agent、避免不必要请求，并提供来源归属。尚未在本轮接入客户端。
- WeatherAPI.com：免费计划标示每月 100,000 次请求、实时天气与 3 日预报；具体商业使用资格需以账号适用条款/控制台为准。本轮未接入。
- 和风天气：需迁移到开发者控制台分配的专属 API Host，不能继续依赖旧共享域名。

## 验证情况
- 静态检查：确认 Open-Meteo 三类天气请求已增加显式 provider 分支；确认两个天气页面均传入和保存 Host。
- 构建：尝试 `./gradlew :app:compileDebugKotlin --no-daemon`，失败于 Gradle Wrapper 下载阶段：`UnknownHostException: mirrors.cloud.tencent.com`。未能进入 Kotlin 编译阶段，因此不能宣称编译通过。
- 在线 API 实测：本轮依据官方文档核对服务政策与端点能力，未从 Android 运行环境执行真实定位和 API 请求；不能宣称真机链路验证通过。

## 未完成 / 后续风险
1. 需要增加 MET Norway 适配器（含 User-Agent、CC BY 署名和请求节流），作为可商业使用的免 Key 备用源。
2. 需要将天气 API Key 配置入口统一到天气数据源页面，清理通用设置页的重复入口。
3. 需要完善 Open-Meteo 的地理编码/城市搜索，避免选用该源时城市搜索仍依赖和风天气 Key。
4. 需要把实际数据源和每个数据分项的可用性写入 UI 状态，区分“无预警”和“预警接口不可用”。
5. 需要补充 API 连通性测试按钮、最后检测时间、HTTP 状态码/错误原因（脱敏），以及缓存回退提示。
6. 定位权限应按 Android 版本处理精确/大致位置；拒绝权限时保留手动城市搜索，不反复弹窗；定位开关关闭时引导系统设置而非重复请求权限。
