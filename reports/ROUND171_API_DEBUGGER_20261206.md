# Round171：API 调试器

日期：2026-12-06  
版本：2.7.4 / versionCode 42（源码，未编译 APK）  
状态：源码已写入；引擎与页面完成本地 Kotlin/Compose 编译检查，引擎完成 JVM HTTP smoke；未运行 Gradle 全工程编译、未出 APK、未真机验收

## 1. 这轮做了什么

新增独立「API 调试器」，用于在本机直接调试自己有权访问的 HTTP 接口：

- 方法：GET、POST、PUT、PATCH、DELETE、HEAD。
- URL：支持完整 `http://` / `https://`；未写协议时自动补 `https://`。
- 请求头：可增删改名称和值；空名称自动跳过。
- 请求体：POST / PUT / PATCH / DELETE 可编辑原始文本，Content-Type 由请求头决定。
- 超时：5 / 10 / 15 / 30 秒可选，连接、读取、写入超时同时生效。
- 响应：状态码、状态文本、协议、耗时、Content-Type、Content-Length、响应头列表、正文。
- 正文上限 512 KB，超出截断并标注；非文本响应只显示类型和字节数，不强行解码二进制。
- JSON 响应可一键格式化 / 还原，正文可选文本复制。
- 请求历史：保留最近 30 条方法、URL、状态、耗时；不保存请求体、响应正文、请求头或 Cookie。
- 请求可取消；页面离开时协程随 Compose scope 取消。

## 2. 文件

新增：

- `app/src/main/java/com/toolbox/allinone/devtools/ApiDebugger.kt`
  - `ApiDebugger.execute()`：OkHttp 请求、超时、状态/协议/响应头/正文采集、512 KB 限制。
  - `ApiDebugger.prettyJson()`：Gson `JsonParser` + pretty printing，非 JSON 返回 `null`。
  - `ApiHistoryStore`：SharedPreferences + Gson，最多 30 条。
- `app/src/main/java/com/toolbox/allinone/devtools/ApiDebuggerScreen.kt`
  - 方法选择、URL、请求头编辑、请求体、超时、响应正文/响应头、历史、复制、JSON 格式化。
- `reports/ROUND171_API_DEBUGGER_20261206.md`

修改：

- `ui/QfRoutes.kt`：新增 `API_DEBUGGER = "tool_api_debug"`。
- `ui/MainScreen.kt`：注册 `ApiDebuggerScreen`。
- `ui/screens/ToolsScreen.kt`：工具中心新增「API 调试器」，分类「开发」。
- `app/build.gradle.kts`：`versionCode 41 → 42`，`versionName 2.7.3 → 2.7.4`。
- `core/AppVersion.kt`：同步 `2.7.4 / 42`。

## 3. 验证

已做：

- `ApiDebugger.kt`：Kotlin 2.4.21 + Android 36 `android.jar` + OkHttp 4.12.0 + Okio 3.9.1 + Gson 2.9.0 独立编译通过。
- `ApiDebuggerScreen.kt`：Compose 编译器插件 2.4.21 + 现有工程 classpath 编译通过；只有 `ArrowBack`、`Send`、`TabRow` 的弃用警告。
- 引擎 JVM smoke：
  - 本机 Python HTTP 服务返回 200，采集到 `Server`、`Date`、`Content-Type`、`Content-Length` 和 HTML 正文。
  - JSON pretty 输出格式化正确。
- 工具入口编译检查：`ToolsScreen.kt` + `QfRoutes.kt` + `ToolLayoutStore.kt` 编译通过，`Icons.Default.Api` 可用。

未做：

- 未运行 Android Gradle 全工程编译，未生成 APK。
- 未真机验收输入法、长按选择、复制、滚动、历史持久化、HTTPS 证书错误和 30 秒超时表现。
- 不支持 Cookie 持久化、Multipart 表单 UI、文件上传、WebSocket、gRPC、证书固定/忽略证书错误、响应保存到文件。
- 请求历史是本地明文 SharedPreferences；URL 可能包含查询参数，本轮不保存正文，但用户仍应避免在 URL 中放长期密钥。

## 4. 下一步

P1 还剩：

1. TOTP 验证器：Base32 密钥、SHA1/SHA256/SHA512、6/8 位、30/60 秒、二维码导入、本地加密保存。
2. 阅读换源与更新提醒。
3. 设备信息继续补 Wi-Fi 信号、屏幕亮度、物理镜头分组（需要额外权限/兼容处理）。
