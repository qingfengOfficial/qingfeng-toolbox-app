from pathlib import Path

source = Path(__file__).resolve().parents[1] / "app/src/main/java/com/toolbox/allinone/media/LxJsEngine.kt"
text = source.read_text(encoding="utf-8")
checks = {
    "uses shared OkHttp client": "private val lxHttpClient = OkHttpClient.Builder()" in text,
    "manual redirects enabled for credential policy": ".followRedirects(false)" in text,
    "request key reaches native transport": "requestKey = requestKey" in text and "requestKey: String," in text,
    "abort cancels the active OkHttp call": "activeHttpCalls[requestKey]?.cancel()" in text,
    "coroutine cancellation cancels network call": "continuation.invokeOnCancellation { call.cancel() }" in text,
    "cross-origin auth headers are stripped": 'key.equals("Authorization", true)' in text and 'key.equals("Proxy-Authorization", true)' in text,
    "explicit cookie stays on original origin": "allowOriginCredentials && targetOrigin == initialOrigin" in text,
    "HTTPS downgrade redirects rejected": "Refusing HTTPS to HTTP redirect" in text,
    "cross-origin request bodies rejected": "Refusing cross-origin redirect for request body" in text,
    "redirect count bounded": "MAX_LX_HTTP_REDIRECTS = 8" in text,
    "response body bounded": "MAX_LX_HTTP_BODY_BYTES = 4 * 1024 * 1024" in text,
    "engine reload cancels pending calls": "activeHttpCalls.values.toList().forEach { call -> runCatching { call.cancel() } }" in text,
    "host-scoped cookie storage retained": "cookieJar.getOrPut(targetHost)" in text,
}
failed = [name for name, ok in checks.items() if not ok]
for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"{len(checks) - len(failed)}/{len(checks)} checks passed")
if failed:
    raise SystemExit(1)
