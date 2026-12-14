#!/usr/bin/env python3
"""Static checks for Round279: API debugger request collection and environment variables."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
checks: list[tuple[str, bool, str]] = []


def check(name: str, condition: bool, detail: str = "") -> None:
    checks.append((name, bool(condition), detail))


def read(rel: str) -> str:
    path = ROOT / rel
    return path.read_text(encoding="utf-8") if path.exists() else ""


env = read("app/src/main/java/com/toolbox/allinone/devtools/ApiEnvironments.kt")
engine = read("app/src/main/java/com/toolbox/allinone/devtools/ApiDebugger.kt")
screen = read("app/src/main/java/com/toolbox/allinone/devtools/ApiDebuggerScreen.kt")
env_test = read("app/src/test/java/com/toolbox/allinone/devtools/ApiEnvResolverTest.kt")
import_test = read("app/src/test/java/com/toolbox/allinone/devtools/ApiImportExportTest.kt")
build = read("app/build.gradle.kts")

check("变量模型", "data class ApiVariable" in env and "val enabled: Boolean = true" in env)
check("环境模型", "data class ApiEnvironment" in env and "val variables: List<ApiVariable>" in env)
check("解析结果模型", "data class ApiResolvedSpec" in env and "val unresolved: List<String>" in env)
check("解析器对象", "object ApiEnvResolver" in env)
check("占位符正则", "PLACEHOLDER = Regex" in env and "[A-Za-z0-9_.-]" in env)
check("启用变量过滤", "it.enabled && it.key.isNotBlank()" in env)
check("变量映射", "associate { it.key.trim() to it.value }" in env)
check("单层替换", "PLACEHOLDER.replace(text)" in env and "match.value" in env)
check("未定义收集", "unresolved += key" in env and "linkedSetOf<String>()" in env)
check("URL 替换", "url = apply(spec.url)" in env)
check("请求头值替换", "headers = spec.headers.map { it.copy(value = apply(it.value)) }" in env)
check("请求体替换", "body = apply(spec.body)" in env)
check("环境存储", "object ApiEnvironmentStore" in env and "fun load(context: Context)" in env)
check("环境默认值", "fun defaultEnvironment()" in env and 'ApiVariable("baseUrl", "https://httpbin.org")' in env)
check("环境保存", "fun save(context: Context, environment: ApiEnvironment)" in env)
check("集合模型", "data class ApiSavedRequest" in env and "val spec: ApiRequestSpec" in env)
check("集合存储", "object ApiRequestCollectionStore" in env)
check("集合上限", "MAX_REQUESTS = 100" in env)
check("集合新增", "fun addAll(" in env and "val baseId = existing.maxOfOrNull" in env)
check("集合截断", "combined.take(MAX_REQUESTS)" in env)
check("集合删除", "fun remove(context: Context, id: Long)" in env)
check("集合清空", "fun clear(context: Context)" in env)
check("坏数据回退", "runCatching" in env and "getOrDefault(emptyList())" in env and "getOrDefault(defaultEnvironment())" in env)

check("导入结果带名称", "val names: List<String> = emptyList()" in engine)
check("cURL 名称", 'names = listOf("cURL 请求")' in engine)
check("Postman 名称", 'names += item.stringOrNull("name")' in engine)
check("OpenAPI summary", 'operation.stringOrNull("summary")' in engine)
check("OpenAPI operationId", 'operation.stringOrNull("operationId")' in engine)
check("HAR 名称", 'names = listOf("HAR 请求")' in engine)
check("多请求名称返回", engine.count("ApiImportResult(requests, names = names)") == 2)

check("屏幕读环境", "ApiEnvironmentStore.load(context)" in screen)
check("屏幕读集合", "ApiRequestCollectionStore.load(context)" in screen)
check("解析函数", "fun resolvedSpecOrNull(): ApiRequestSpec?" in screen)
check("未定义变量阻止", '"未定义变量："' in screen)
check("发送前解析", "val spec = resolvedSpecOrNull() ?: return" in screen and "ApiDebugger.execute(spec)" in screen)
check("复制前解析", "fun currentSpecOrNull(): ApiRequestSpec? = resolvedSpecOrNull()" in screen)
check("URL host 校验", "uri.host.isNullOrBlank()" in screen)
check("顶部集合入口", 'Icons.Default.FolderOpen, "请求集合"' in screen)
check("变量入口", 'Icons.Default.Tune' in screen and 'Text("变量")' in screen)
check("变量摘要", "environment.variables.count" in screen)
check("环境弹窗", "private fun ApiEnvironmentDialog" in screen)
check("集合弹窗", "private fun ApiCollectionDialog" in screen)
check("多请求入集合", "ApiRequestCollectionStore.addAll(context, parsed.requests, parsed.names)" in screen)
check("载入第一个", "loadSpec(firstSaved?.spec ?: first)" in screen)
check("集合载入", "onPick = { saved ->" in screen and "loadSpec(saved.spec)" in screen)
check("单条删除", "ApiRequestCollectionStore.remove(context, saved.id)" in screen)
check("集合清空", "ApiRequestCollectionStore.clear(context)" in screen)
check("清空确认", "var confirmClear" in screen and "AlertDialog(" in screen)
check("环境保存", "ApiEnvironmentStore.save(context, updated)" in screen)
check("变量空名校验", '变量名不能为空' in screen)
check("变量重复校验", '变量名不能重复' in screen)
check("导入按钮新文案", 'Text("解析并加入集合")' in screen)
check("导入提示多请求", "多请求全部加入集合" in screen)
check("集合列表 key/type", "contentType = { \"collection_row\" }" in screen and "key = { it.id }" in screen)
check("变量列表 key/type", 'contentType = { _, _ -> "env_var" }' in screen and 'key = { index, _ -> "env_var_$index" }' in screen)

check("变量测试文件", "class ApiEnvResolverTest" in env_test)
check("变量基础测试", "fun resolvesUrlHeaderValuesAndBody" in env_test)
check("未定义测试", "fun unknownVariableIsPreservedAndReported" in env_test)
check("禁用测试", "fun disabledVariableIsNotUsed" in env_test)
check("重复测试", "fun lastDuplicateKeyWins" in env_test)
check("空格占位测试", "fun whitespaceInsidePlaceholderIsAccepted" in env_test)
check("变量测试数量", env_test.count("@Test") == 6)
check("导入多请求测试", "fun postmanImportKeepsAllRequestsAndNames" in import_test and "fun openApiImportKeepsAllOperationsAndNames" in import_test)
check("导入测试数量", import_test.count("@Test") == 9)
check("不新增依赖", "postman" not in build.lower() and "swagger" not in build.lower())

failed = [name for name, ok, _ in checks if not ok]
for name, ok, detail in checks:
    print(f"{'PASS' if ok else 'FAIL'}  {name}{(' · ' + detail) if detail else ''}")
print(f"\n{len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    print("FAILED: " + ", ".join(failed))
    sys.exit(1)
