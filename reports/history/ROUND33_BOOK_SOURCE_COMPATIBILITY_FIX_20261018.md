# 清风工具箱 v2.2｜书源导入与搜索兼容修复

日期：2026-10-18

## 本轮目标

针对用户反馈的“书源导入、搜索功能没有用”，围绕现有 `ReaderBookSourceRepository` 与 `ReaderBookSourceEngine` 修复常见 Legado/阅读书源格式的兼容问题。未更改 Gradle 镜像源，也未执行导入书源中的 JavaScript。

## 修改内容

1. **补上实际书源校验**：此前 `validate()` 恒返回空列表，任何 JSON 对象都可能被当作有效书源保存。本轮检查名称、HTTP/HTTPS 站点地址、搜索地址以及基本搜索规则，预览阶段会更早说明错误。
2. **支持传统 Legado 选择器语法**：增加 `class.foo.0@tag.a.0@href`、`class.item.0@tag.a.0@text` 等常见规则的解析，支持 `class` / `tag` / `id`、层级选择、正向索引和负向索引、text/html/href/src 等取值方式。
3. **兼容常见 GET/POST 搜索地址**：解析 `/search,{'method':'post','body':'key={{key}}'}` 形式的简单请求选项，支持 `{{key}}`、`{{page}}` 替换。
4. **处理编码声明**：识别请求选项中的 `charset`，用于搜索关键字编码、POST 表单编码和响应解码，改善部分 GBK 旧站点的乱码问题。
5. **补足书籍链接回退**：书源没有配置 `bookUrl` 时，依次尝试节点的 `href`、`url`、`bookUrl` 字段。
6. **明确脚本限制**：搜索地址或提取规则依赖 `<js>` / `@js:` 时，显示明确的安全模式提示，而不是笼统地报告“没有结果”。脚本保留为数据但不自动执行，避免导入未知代码后获得任意执行能力。
7. **增强特性标签**：传统 `class/tag/id` 规则会标记为 HTML/CSS 兼容规则。
8. **增加离线静态回归脚本**：`tools/test_book_source_compatibility.py`。

## 对用户给出的书源地址的兼容边界

`https://bitbucket.org/xiu2/yuedu/raw/master/shuyuan` 是一个书源集合，不是保证全部可用的在线书库。集合中的规则混合了 JSONPath、传统 CSS/HTML 选择器、XPath、POST 请求以及 JavaScript、Cookie、验证码和反爬处理。当前版本可以处理其中的非脚本规则子集；依赖脚本、人机验证、登录态、动态接口或网站已失效的书源仍可能不可用。导入成功不等于每个源都能搜索成功。

远程导入继续使用原地址优先、失败后尝试 CDN 镜像的逻辑；实际在线可达性取决于设备网络与目标站点状态。

## 检查结果

- 项目离线质量门禁：通过（143/143 XML、266 个 Kotlin 文件、0 重复路由、0 未解析资源引用）。
- 安全回归静态断言：16/16 通过。
- 本轮书源专项静态断言：9/9 通过。
- Kotlin 语法诊断扫描：未发现 `expecting`、`unexpected tokens`、`unclosed` 或 `syntax error` 类诊断。
- Android 项目类型编译：未能完成。执行 `./gradlew :app:compileDebugKotlin --no-daemon --stacktrace` 时，Gradle Wrapper 下载因 `UnknownHostException: mirrors.cloud.tencent.com` 失败；当前执行环境未配置可用 Android SDK。没有声称编译成功，也未生成 APK 或完成真机网络搜索验收。

## 后续需要在可构建环境完成

1. 执行 `./gradlew :app:compileDebugKotlin` 与 `assembleDebug`。
2. 用可公开访问、规则非脚本的测试书源验证导入预览、保存、启停、搜索结果、详情和章节正文。
3. 对 JS / 登录 / 验证码来源明确显示兼容性状态，不应把它们误报为导入失败。
