#!/usr/bin/env python3
"""Static checks for Round278: API debugger cURL/Postman/OpenAPI/HAR import/export."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
checks: list[tuple[str, bool, str]] = []


def check(name: str, condition: bool, detail: str = "") -> None:
    checks.append((name, bool(condition), detail))


def read(rel: str) -> str:
    path = ROOT / rel
    return path.read_text(encoding="utf-8") if path.exists() else ""


engine = read("app/src/main/java/com/toolbox/allinone/devtools/ApiDebugger.kt")
screen = read("app/src/main/java/com/toolbox/allinone/devtools/ApiDebuggerScreen.kt")
test = read("app/src/test/java/com/toolbox/allinone/devtools/ApiImportExportTest.kt")
build = read("app/build.gradle.kts")

check("四种导入格式", all(x in engine for x in ['CURL("cURL")', 'POSTMAN("Postman")', 'OPENAPI("OpenAPI")', 'HAR("HAR")']))
check("统一解析入口", "fun parse(format: ApiImportFormat, raw: String): ApiImportResult" in engine)
check("cURL 解析", "private fun parseCurl(raw: String): ApiImportResult" in engine)
check("cURL 执行参数", all(x in engine for x in ['"-X"', '"--request"', '"-H"', '"--header"', '"-d"', '"--data-raw"']))
check("cURL Basic/Cookie/UA", all(x in engine for x in ['basicAuth', 'ApiHeader("Cookie"', 'ApiHeader("User-Agent"']))
check("cURL 忽略参数提示", 'warnings += "已忽略' in engine)
check("cURL 反斜杠换行", 'replace("\\\\\\n", " ")' in engine)

check("Postman 解析", "private fun parsePostman(raw: String): ApiImportResult" in engine)
check("Postman 递归 item", 'walk(root.getAsJsonArray("item"))' in engine and 'getAsJsonArray("item")' in engine)
check("Postman raw URL", 'obj.stringOrNull("raw")' in engine)
check("Postman disabled 跳过", 'get("disabled")' in engine and 'asBoolean == true' in engine)
check("Postman body", 'private fun postmanBody' in engine and '"urlencoded", "formdata"' in engine)
check("Postman auth", 'private fun applyPostmanAuth' in engine and '"bearer"' in engine)

check("OpenAPI 解析", "private fun parseOpenApi(raw: String): ApiImportResult" in engine)
check("OpenAPI 仅 JSON", "不支持 YAML" in engine and "parseObject(raw, \"OpenAPI/Swagger JSON\")" in engine)
check("OpenAPI base", 'servers' in engine and 'basePath' in engine and 'schemes' in engine)
check("OpenAPI operation", 'paths.entrySet()' in engine and 'METHOD_NAMES.split' in engine)
check("OpenAPI query/header/path", all(x in engine for x in ['"path"', '"query"', '"header"']))
check("OpenAPI body", 'requestBody' in engine and 'requestBody' in engine and 'exampleToString' in engine)

check("HAR 解析", "private fun parseHar(raw: String): ApiImportResult" in engine)
check("HAR entries[0]", 'getAsJsonObject("log")' in engine and 'getAsJsonArray("entries")' in engine)
check("HAR 伪头跳过", '!name.startsWith(":")' in engine)
check("HAR postData", 'getAsJsonObject("postData")' in engine and 'stringOrNull("text")' in engine)

check("cURL 导出", "fun toCurl(spec: ApiRequestSpec): String" in engine)
check("cURL 安全转义", 'private fun shellQuote' in engine and "value.replace(\"'\", \"'\\\\''\")" in engine)
check("HAR 导出", "fun toHar(spec: ApiRequestSpec): String" in engine)
check("HAR 合法顶层", 'add("log"' in engine and '"version", "1.2"' in engine and 'add("entries"' in engine)
check("HAR 不伪造响应", 'addProperty("status", 0)' in engine and 'addProperty("text", "")' in engine)

check("导入弹窗", "private fun ApiImportDialog" in screen and '"导入请求"' in screen)
check("四种格式芯片", 'ApiImportFormat.values().forEach' in screen)
check("解析并加入集合", 'Text("解析并加入集合")' in screen)
check("清空当前结果", 'result = null' in screen and 'showImport = false' in screen)
check("复制 cURL", 'Text("复制 cURL")' in screen and "ApiImportExport.toCurl" in screen)
check("复制 HAR", 'Text("复制 HAR")' in screen and "ApiImportExport.toHar" in screen)
check("导入不自动发送", "不会自动发送" in screen)
check("不新增依赖", "postman" not in build.lower() and "swagger" not in build.lower())

check("单元测试存在", test.count("@Test") == 9)
check("cURL 测试", "curlImportReadsMethodHeadersAndBody" in test)
check("Postman 测试", "postmanImportSkipsDisabledHeaders" in test)
check("OpenAPI 测试", "openApiImportBuildsPathQueryHeaderAndUrl" in test)
check("HAR 测试", "harImportReadsFirstRequestAndSkipsPseudoHeaders" in test)
check("往返测试", "curlAndHarExportsRoundTrip" in test)
check("错误测试", "curlWithoutUrlFails" in test)

failed = [name for name, ok, _ in checks if not ok]
for name, ok, detail in checks:
    print(f"{'PASS' if ok else 'FAIL'}  {name}{(' · ' + detail) if detail else ''}")
print(f"\n{len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    print("FAILED: " + ", ".join(failed))
    sys.exit(1)
