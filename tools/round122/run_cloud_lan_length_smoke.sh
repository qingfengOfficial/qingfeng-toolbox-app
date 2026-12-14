#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT
kotlinc \
  "$ROOT/app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanDownloadLengthGuard.kt" \
  "$ROOT/tools/round122/CloudLanDownloadLengthSmoke.kt" \
  -include-runtime -d "$OUT/cloud-lan-length-smoke.jar"
java -jar "$OUT/cloud-lan-length-smoke.jar"
