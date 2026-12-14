# 天气模块续作 Round3（2026-11-20）

## 本轮实现范围

本轮沿用 v2.3 天气模块现有结构，补全 Provider 配置、凭据隔离和两个数据源适配。当前可选项为：自动、和风天气、Open-Meteo、Visual Crossing、WeatherAPI.com、自定义 HTTPS 接口。这里的“可选”只代表代码有对应请求/解析路径，不代表本轮已完成在线服务可用性或真机验收。

## 已实际修改

### Provider 与凭据
- 新增 `WeatherProviderSettings` / `WeatherProviderSettingsStore` 作为 Provider 配置单一来源。
- 和风天气、自定义服务、WeatherAPI.com 分别使用独立 `SecureVaultStore` 槽位；普通 SharedPreferences 仅保留 Provider、Host 和 URL 等非密钥设置。
- `activeKey` 根据当前 Provider 选择相应密钥；Open-Meteo 和 Visual Crossing 不读取或发送其他 Provider 的 Key。
- 迁移旧版共用 `weather_api_key` / `api_key` 配置：按照原 Provider 归入和风或自定义 Key，并在加密目标写入成功后删除旧明文副本。
- `WeatherRefreshWorker`、天气主页面和城市搜索读取同一份 Provider 配置。

### Open-Meteo
- 独立调用 Geocoding API 搜索城市；不再强制使用和风城市搜索。
- 当前适配实时、逐小时和逐日天气。
- 空气质量、官方预警、生活指数未通过 Open-Meteo 伪造或借用其他 Provider 数据。

### Visual Crossing
- 接入免 Key Timeline 请求：`weather.visualcrossing.com/VisualCrossingWebServices/rest/services/timeline`。
- 当前适配实时、逐小时和逐日预报；坐标精度限制为 4 位小数。
- 同一服务实例按坐标缓存 15 分钟，供并发的实况/小时/逐日加载共享结果，降低重复请求。
- 页面底部展示并链接 Visual Crossing 数据来源。
- 不宣称固定免费调用额度；此免 Key 入口按来源 IP 及公平使用策略限流，遇到 HTTP 429 时应降低请求频率。

### WeatherAPI.com
- 接入 `forecast.json` 和 `search.json`。
- 实时、逐小时和未来 3 日预报共用同一份 15 分钟内存缓存响应；城市搜索走独立的 Search API。
- WeatherAPI Key 使用独立加密槽位，避免与和风、自定义接口共用。
- 本轮请求明确使用 `aqi=no&alerts=no`；空气质量、官方预警和生活指数不显示为已支持功能。

### UI 与授权提示
- 天气 API 管理页改成 Provider 卡片选择；卡片显示数据源地址、密钥要求和已适配能力。
- 各 Provider 的密钥输入独立显示；密钥默认隐藏，支持临时查看。
- Visual Crossing 明确说明免 Key 仅属 IP 公平使用入口、没有固定的永久免费请求数。
- WeatherAPI.com 显示官方免费层当前公布的 100,000 次/月及 3 日预报边界。
- 定位权限与系统定位服务关闭时使用显式 AlertDialog，提供系统授权/打开定位与手动选择城市两个路径；页面不再只把授权提醒放在底部。
- AQI 和预警区按 Provider 显示“当前数据源未提供”，避免把接口不支持误显示成网络错误或“无预警”；生活指数缺少有效来源时不再填充默认“适宜”。

## 仍未接入 / 不应标记为完成

- MET Norway：尚未接入。其服务条款要求请求带有可识别应用名并提供可联系的邮箱或网站；项目尚未配置公开联系地址，因此本轮没有伪造 User-Agent 联系方式。
- OpenWeather、Meteosource、Tomorrow.io、NOAA/NWS：本轮没有完成对应请求与解析，不在当前 Provider 可选列表中。
- WeatherAPI.com 的 AQI、预警等免费层受限能力没有接入；本轮显式关闭相关请求。
- Visual Crossing 的 no-key 公平使用额度不是固定数值，也不是无限量。

## 静态检查与验证结果

- `WeatherProviderSettings.kt`：使用轻量 Android / SecureVault 存储桩执行独立 Kotlin 编译，语法编译通过。
- `WeatherService.kt` + `WeatherModels.kt`：使用轻量 JSON 接口桩和本地 kotlinx-coroutines 依赖执行独立 Kotlin 编译，语法编译通过。此检查只验证 Kotlin 语法及调用签名，不验证真实 Android JSON 实现和网络响应。
- Compose 页面：未完成独立编译；本环境缺少 Gradle 工程依赖，尝试的无依赖解析超时。不能将其记为 Compose 编译通过。
- `./gradlew :app:compileDebugKotlin --no-daemon`：未进入 Kotlin 编译。Gradle Wrapper 下载既有 Gradle 8.11.1 发行包时，DNS 无法解析 `mirrors.cloud.tencent.com`（`UnknownHostException`）。未更改项目 Gradle 镜像源。
- 没有 API Key，因此未执行 WeatherAPI.com 真实在线请求；Visual Crossing 也未做在线端到端测试。没有真机测试、APK 构建或运行验收。

## 服务商政策参考（核对日期：2026-11-20）

- Open-Meteo Free API：免 Key；非商业用途；低于 10,000 次/日的免费使用范围；数据按 CC BY 4.0 署名。https://open-meteo.com/en/terms
- Visual Crossing no-key：按请求来源 IP 管理，公平使用控制；没有固定且保证的免费请求数；建议缓存并处理 HTTP 429。https://www.visualcrossing.com/resources/documentation/weather-api/free-weather-api-no-key/
- WeatherAPI.com Free：官方标注每月 100,000 次调用及 3 日预报；套餐能力可能调整。https://www.weatherapi.com/pricing

