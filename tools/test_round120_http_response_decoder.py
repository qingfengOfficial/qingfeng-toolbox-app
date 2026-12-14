#!/usr/bin/env python3
"""Compile and run the Reader HTTP response decoder's standalone JVM regression checks."""
from pathlib import Path
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
KOTLINC = shutil.which("kotlinc")
if not KOTLINC:
    raise SystemExit("SKIP: kotlinc is not available; run this check in an environment with Kotlin compiler")

source = ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderSourceResponseDecoder.kt"
smoke = ROOT / "tools/Round120ReaderResponseDecoderSmoke.kt"
with tempfile.TemporaryDirectory(prefix="qf-reader-round120-") as tmp:
    jar = Path(tmp) / "reader-decoder-smoke.jar"
    subprocess.run([KOTLINC, str(source), str(smoke), "-include-runtime", "-d", str(jar)], check=True, cwd=ROOT)
    subprocess.run(["java", "-jar", str(jar)], check=True, cwd=ROOT)
