#!/usr/bin/env python3
"""Static safeguards for Reader-only Rhino lifecycle and per-source sessions."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
engine = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderRhinoEngine.kt").read_text(encoding="utf-8")
repo = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderBookSourceRepository.kt").read_text(encoding="utf-8")

checks = {
    "reader creates its own RhinoScriptEngine": "private val rhino = RhinoScriptEngine()" in engine and "class ReaderRhinoEngine" in engine,
    "reader evaluation is serialized per source instance": "synchronized(executionLock)" in engine,
    "source fallback and per-book session values use separate stores": "sourceSessionStore = ConcurrentHashMap<String, Any>()" in engine and "bookSessionStores = LinkedHashMap<String, ConcurrentHashMap<String, Any>>" in engine,
    "standalone JS evaluation binds Reader bridge": 'put("java", ReaderRhinoJavaBridge(this@ReaderRhinoEngine))' in engine,
    "Java string bridge values are normalized before script return": "JSON.parse(__json)" in engine and "__json.charAt(0)" in engine,
    "direct eval preserves expression-returning Legado rules": "var __r = eval(__script);" in engine and "rhino.eval(wrapped, bindings)?.toString()" in engine,
    "Reader ajax is routed through Reader-owned bounded bridge": "fun ajax(url: String, options: Any? = null): String? = readerAjax(url, options)" in engine and "MAX_AJAX_RESPONSE_BYTES" in engine and "MAX_AJAX_REQUEST_BYTES" in engine,
    "engine close clears source and book sessions": "override fun close()" in engine and "sourceSessionStore.clear()" in engine and "bookSessionStores.clear()" in engine,
    "same source operations are serialized by pool mutex": "entry.mutex.lock()" in repo and "entry.mutex.unlock()" in repo,
    "music QuickJS is absent from Reader runtime": "com.whl.quickjs" not in engine and "QuickJSContext" not in engine,
}
for name, passed in checks.items():
    print(f"{'PASS' if passed else 'FAIL'}  {name}")
print(f"{sum(checks.values())}/{len(checks)} Reader Rhino lifecycle assertions passed")
raise SystemExit(0 if all(checks.values()) else 1)
