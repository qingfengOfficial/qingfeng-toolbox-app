# Round278：API 调试器 cURL/Postman/OpenAPI/HAR 导入与导出

日期：2026-12-13
状态：源码完成，静态审计、定向单元测试与 Kotlin 编译通过；未真机验收、未打包 APK。

## 做了什么

API 调试器此前只能手填 method/URL/headers/body，外部接口描述无法直接带进来。本轮把“请求描述层”补齐，仍然不自动发送任何请求。

### 1. 解析与序列化引擎

新增 `ApiImportFormat`、`ApiImportResult`、`ApiImportExport`：

- **cURL**：shell 分词，支持 `-X/--request`、`-H/--header`、`-d/--data/--data-raw/--data-binary/--data-urlencode`、`-u/--user`、`-A/--user-agent`、`-b/--cookie`、`--url`、反斜杠换行；`--proxy/--cert/--key` 等不支持的参数会进入 warning，不假装完整导入。
- **Postman**：递归 `item[].request`，读取 method、url（对象取 `raw`）、headers（跳过 `disabled`）、raw/urlencoded/formdata body、bearer/basic auth；最多 50 个请求。
- **OpenAPI / Swagger JSON**：读取 `servers[0].url` 或 `schemes + host + basePath`；取第一个可用 operation，替换 path 参数、拼接 query、读取 header 参数与 `requestBody`/body 参数示例；仅支持 JSON，YAML 明确报错。
- **HAR**：读取 `log.entries[0].request`，跳过 `:authority` 等伪头，读取 `postData.text`。
- **导出 cURL**：method、URL、headers、body，单引号按 shell 规则转义。
- **导出 HAR**：生成 `log.version=1.2`、`creator`、`entries[0].request`，response 明确为空，不伪造状态码/响应体。

### 2. 界面接入

- 顶部新增“导入请求”图标；主卡片增加“导入 / 复制 cURL / 复制 HAR”按钮。
- 导入弹窗支持 cURL/Postman/OpenAPI/HAR 四种格式芯片、多行粘贴、格式提示、错误提示与“解析并填入”。
- 解析成功后填入 method/URL/headers/body，清空旧响应；多请求只填第一个，并 Toast 总数与 warning。
- 解析失败只显示错误，不清空用户当前正在编辑的请求。
- 导入后仍需手动点“发送请求”，不会自动执行。

### 3. 测试

新增 `app/src/test/java/com/toolbox/allinone/devtools/ApiImportExportTest.kt`，7 个测试：

- cURL method/header/body；
- cURL Basic Auth + 忽略 `--proxy` warning；
- Postman disabled header 跳过；
- OpenAPI path/query/header/URL 拼接；
- HAR 首条 request + 伪头过滤；
- cURL/HAR 导出后再解析的往返；
- 无 URL cURL 抛错。

## 怎么验的

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/audit_api_import.py
# 43/43 passed

./gradlew :app:testDebugUnitTest --tests com.toolbox.allinone.devtools.ApiImportExportTest \
  --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx1792m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"
# BUILD SUCCESSFUL；测试报告 tests=7 failures=0 errors=0

./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx1792m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"
# BUILD SUCCESSFUL
```

任务检查器 `run round278-api-debugger-import` 两条验收命令通过，日志在 `.tasks/round278-api-debugger-import/verify.log`。

## 没做什么 / 风险

- **未真机验收**：导入弹窗、格式切换、复制按钮只做了编译与引擎单测，没有在真机点过。
- **OpenAPI 只支持 JSON**：YAML 需要引入解析库，本轮明确提示不支持；复杂 `$ref`、allOf/oneOf、安全方案没有展开。
- **Postman 只取 request**：不执行 pre-request script/tests，不处理环境变量替换；多请求只填第一个。
- **HAR 只取第一条 entry**，不导入 response；导出为请求归档，response status 0，不代表真实响应。
- **cURL 不执行命令**：`--data @file` 不读本地文件，代理/证书参数只提示忽略；鉴权头会进入表单，复制时注意不要外泄。
- 未改版本号、未打包 APK、未做全量 QA。
