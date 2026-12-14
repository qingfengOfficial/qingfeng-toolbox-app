
## 本次续作补丁（2026-11-20）

### 已实际修改的代码
- `WeatherService.searchCity()`：当 provider=`openmeteo` 时，改用 Open-Meteo Geocoding API（`geocoding-api.open-meteo.com`），解析坐标、行政区和地点 ID；不再强制调用和风城市搜索。
- `buildCustomUrl()`：自定义天气接口必须为 HTTPS，避免通过明文 HTTP 传递 Key。
- `getJson()`：自定义认证请求头仅在 provider=`custom` 时附加，避免把自定义请求头凭据发送到和风/Open-Meteo 请求。

### 本次验证
- 静态检查：已检查修改点及调用路径。
- `:app:compileDebugKotlin`：未能启动 Kotlin 编译。Gradle Wrapper 需要下载 Gradle 8.11.1，但当前环境无法解析既定镜像 `mirrors.cloud.tencent.com`（UnknownHostException）。未修改项目镜像配置。
- 真机与在线 API 实测：未执行，不能宣称已验证可用。

### 已知未完成
- MET Norway 与 WeatherAPI.com 尚未实现为完整 `WeatherService` provider；此前讨论的设计建议不能视为代码已接入。
- 当前自定义 API Key 与和风 Key 在 UI/持久化层仍存在复用问题，本补丁只阻止自定义 Header 被跨 Provider 发送，尚未完成凭据分槽迁移。
- Open-Meteo 免费公共 API 的非商业许可边界仍需在产品发布策略中遵守。
