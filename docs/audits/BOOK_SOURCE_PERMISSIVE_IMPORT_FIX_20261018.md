# 清风工具箱 v2.2｜书源取消校验与宽松导入整改

日期：2026-10-18

## 本轮实现

- 移除书源导入前的 `validate()` 必填字段/规则可用性校验，不再因缺少名称、URL、搜索规则、详情/目录/正文规则而拒绝可解析的书源对象。
- 书源编辑保存不再执行规则有效性校验；编辑内容只要求是可解析的单个 JSON 对象。
- 支持单个 JSON 对象、数组，以及常见 `bookSources`、`sources`、`bookSourceList`、`data`、`list`、`result`、`items` 容器和其他嵌套对象。
- 导入时保留规则字段和未知字段，原始规则对象保存为 `rawJson`，不尝试将 XPath、CSS、JSONPath、JavaScript 规则改写成其他类型。
- 缺少名称时使用展示名称兜底；缺少站点 URL 时生成仅用于保存/标识的 `qf-imported://` 本地标识，不伪造为可访问的网站。
- 新增重复项策略：更新已有、跳过重复、全部保留。持久化独立 ID，允许同 URL 的多份规则并存。
- URL 导入统一使用原地址与已配置的 CDN 镜像候选读取流程。
- 搜索时才检查具体执行条件；不支持的规则由搜索引擎在运行阶段报错，不影响导入。
- 保留必要的 JSON 语法解析和网络读取错误提示。这不是书源有效性校验；无法解析的文本不能转换成可用的 JSON 规则对象。

## 验证

- 书源宽松导入专项静态断言：11/11 通过。
- XML 资源解析：144/144 通过。
- 已尝试 `./gradlew :app:compileDebugKotlin --no-daemon --stacktrace`，构建在 Wrapper 下载阶段被 `UnknownHostException: mirrors.cloud.tencent.com` 阻断。没有修改 Gradle 镜像配置。
- 当前环境无法完成 Android/Kotlin 类型编译、APK 生成和真机导入测试，因此不能宣称完整编译通过。
