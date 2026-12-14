#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT
kotlinc \
  "$ROOT/app/src/main/java/com/toolbox/allinone/reader/ReaderCrossChapterSelection.kt" \
  "$ROOT/tools/round117_cross_chapter_smoke.kt" \
  -include-runtime -d "$TMP_DIR/round117-cross-chapter-smoke.jar"
java -jar "$TMP_DIR/round117-cross-chapter-smoke.jar"
