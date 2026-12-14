#!/usr/bin/env python3
"""Regression guard: music QuickJS and Reader Rhino source chains are disjoint."""
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
reader_files = list((JAVA / "reader").rglob("*.kt"))
music_files = list((JAVA / "media").rglob("*.kt"))
reader_text = "\n".join(p.read_text(encoding="utf-8") for p in reader_files)
music_text = "\n".join(p.read_text(encoding="utf-8") for p in music_files)
analyze_rule = (ROOT / "app/src/main/java/io/legado/app/model/analyzeRule/AnalyzeRule.kt").read_text(encoding="utf-8")
analyze_url = (ROOT / "app/src/main/java/io/legado/app/model/analyzeRule/AnalyzeUrl.kt").read_text(encoding="utf-8")

checks = {
    "reader package has no imports from music package": not re.search(r"^import com\.toolbox\.allinone\.media\.", reader_text, re.M),
    "music package has no imports from reader package": not re.search(r"^import com\.toolbox\.allinone\.reader\.", music_text, re.M),
    "reader has its own book-source engine": "class ReaderBookSourceEngine(" in reader_text,
    "reader runtime is Rhino, not QuickJS": "RhinoScriptEngine()" in reader_text and "QuickJSContext" not in reader_text and "com.whl.quickjs" not in reader_text,
    "reader has per-source engine/session isolation": "class ReaderBookSourceEnginePool" in reader_text and "entries.getOrPut(sourceId)" in reader_text and "private val sessionStore" in reader_text,
    "Legado AnalyzeRule supports injected Reader evaluator": "scriptEvaluator: RuleScriptEvaluator?" in analyze_rule and "evaluator.eval(jsStr, bindings)" in analyze_rule,
    "Legado AnalyzeUrl supports injected Reader evaluator": "scriptEvaluator: RuleScriptEvaluator?" in analyze_url and "evaluator.eval(jsStr, bindings)" in analyze_url,
    "book-source engine injects Reader evaluator and bounded ajax": "scriptEvaluator = readerRhinoEngine" in reader_text and "ajaxOverride = readerRhinoEngine::ajax" in reader_text,
    "music source runtime remains QuickJS in media package": "com.whl.quickjs.wrapper.QuickJSContext" in (JAVA / "media/LxJsEngine.kt").read_text(encoding="utf-8") and "class LxJsEngine" in music_text,
    "reader rule engine has no music-domain dependency": "NcmCrypto" not in reader_text and "com.toolbox.allinone.media" not in reader_text,
}
for name, passed in checks.items():
    print(f"{'PASS' if passed else 'FAIL'}  {name}")
print(f"{sum(checks.values())}/{len(checks)} reader/music boundary assertions passed")
raise SystemExit(0 if all(checks.values()) else 1)
