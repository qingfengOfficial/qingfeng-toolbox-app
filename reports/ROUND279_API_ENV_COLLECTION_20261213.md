# Round279：API 调试器请求集合与环境变量

日期：2026-12-13
状态：源码完成，静态审计、定向单元测试与 Kotlin 编译通过；未真机验收、未打包 APK。

## 做了什么

Row278 已经能把 cURL/Postman/OpenAPI/HAR 解析成 `ApiRequestSpec`，但导入多个请求时只填第一个，且 URL/Token 无法复用。本轮补上“请求管理”层。

### 1. 请求集合

新增 `ApiSavedRequest` 与 `ApiRequestCollectionStore`：

- 用 SharedPreferences + Gson 保存导入的请求，上限 100 条，重启后仍在。
- Postman 的多个 `item[].request`、OpenAPI 的多个 operation 全部入库，不再只取第一个。
- cURL/HAR 各保存 1 条。
- 每条带可读名称：Postman 用 `item.name`，OpenAPI 用 `summary`/`operationId`/`方法 + path`，缺失时用 `方法 + 路径` 生成。
- 集合弹窗可载入任一条、删除单条、清空全部；清空有确认框。
- 载入只填表单，不会自动发送。

### 2. 环境变量

新增 `ApiVariable`、`ApiEnvironment`、`ApiEnvironmentStore`、`ApiEnvResolver`：

- 单环境，默认变量 `baseUrl=https://httpbin.org`。
- 支持在 URL、请求头值、请求体中使用 `{{key}}`；单层替换，不支持嵌套/默认值/`${key}`。
- 禁用变量不参与；重复 key 以最后一个启用变量为准。
- 未定义变量保留原文，并汇总到 `unresolved`；发送和复制前检查，存在未定义变量时阻止操作并提示变量名。
- 变量弹窗可新增、编辑、删除、保存；变量名为空或重复时拒绝保存。
- 变量值明文保存在本机 SharedPreferences；UI 明确提示不要存长期高权限密钥。

### 3. 界面接入

- 顶部新增“请求集合”图标；集合为空时 Toast 提示先导入。
- 主卡片新增“变量”入口和环境变量数量摘要。
- 导入弹窗按钮改为“解析并加入集合”，提示“多请求全部加入集合”；成功后 Toast 报“已加入集合 N 个，当前载入第一个”。
- 发送/复制 cURL/复制 HAR 统一走 `resolvedSpecOrNull()`；URL 校验从“长度 > 8”加强为 `URI` + scheme + host 非空。
- 集合/变量弹窗里的列表使用 `key`/`contentType`，避免滚动时无谓重组。

## 怎么验的

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/audit_api_env_collection.py
# 65/65 passed

export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:testDebugUnitTest \
  --tests com.toolbox.allinone.devtools.ApiEnvResolverTest \
  --tests com.toolbox.allinone.devtools.ApiImportExportTest \
  --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx1792m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"
# BUILD SUCCESSFUL
# ApiEnvResolverTest tests=6 failures=0
# ApiImportExportTest tests=9 failures=0

./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx1792m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"
# BUILD SUCCESSFUL
```

## 没做什么 / 风险

- **未真机验收**：集合弹窗、变量弹窗、键盘遮挡、长列表滚动未在设备上点过；当前无 ADB 设备/模拟器。
- **单环境**：没有多环境切换、环境导入导出、Postman environment 文件导入。
- **变量明文**：SharedPreferences 未加密；只说“本机保存”，不承诺保险箱级安全。
- **不支持嵌套变量**：`baseUrl={{host}}` 不会二次展开；不支持默认值语法。
- **集合不批量执行**：没有“依次发送全部”、断言、脚本、Cookie 管理；只做保存/载入/删除/清空。
- **OpenAPI 仍只支持 JSON**，不支持 YAML；Postman 不执行 pre-request script/tests。
- **历史记录仍只存方法/URL/状态/耗时**，不存变量值、请求头、请求体、响应正文。
- 未改版本号、未打包 APK、未做全量 QA。

## 下一步

- API 方向：多环境切换、集合批量顺序执行、OpenAPI YAML、响应保存为文件。
- 或转其他单模块：图片抠图/HDR、阅读器漫画/替换规则、云备份/多设备同步。
