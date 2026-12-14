#!/usr/bin/env python3
"""Static regression checks for Legado searchUrl request-option compatibility."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
repo = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderBookSourceRepository.kt").read_text(encoding="utf-8")
checks = {
    "structured Legado options object is parsed": "JSONTokener(optionsText).nextValue() as? JSONObject" in repo,
    "conservative parser fallback remains available": "fallbackHeaders" in repo and "return ParsedSearchOptions(method, body, charset, fallbackHeaders, webViewRequested)" in repo,
    "POST and GET are explicitly restricted": 'it == "GET" || it == "POST"' in repo,
    "request body supports key and page placeholders": 'options.body?.replace("{{key}}", encoded, true)?.replace("{{page}}", "1", true)' in repo,
    "nested request headers are supported": 'fieldValue(parsed, "headers")' in repo and "headerObject?.keys()" in repo,
    "common direct headers and x- custom headers are supported": "directHeaderNames" in repo and 'normalized.startsWith("x-")' in repo,
    "global and per-request headers merge safely": "options.headers.forEach" in repo and "putSafeHeader(requestHeaders" in repo,
    "header injection and hop-by-hop headers are rejected": all(x in repo for x in ['name.equals("host", true)', 'name.equals("content-length", true)', "value.any { it == '\\r' || it == '\\n' }"]),
    "custom content type is not overwritten for POST": 'headers.keys.none { it.equals("Content-Type", true) }' in repo,
    "diagnostics report the Reader Rhino runtime correctly": "独立 Rhino 引擎执行书源 JavaScript" in repo and "安全模式不会执行书源 JavaScript" not in repo,
    "request options are not executed as source JavaScript": "Unknown options are ignored (never evaluated as JavaScript)" in repo,
}
for name, passed in checks.items():
    print(f"{'PASS' if passed else 'FAIL'}  {name}")
print(f"{sum(checks.values())}/{len(checks)} Round100 search request assertions passed")
raise SystemExit(0 if all(checks.values()) else 1)
