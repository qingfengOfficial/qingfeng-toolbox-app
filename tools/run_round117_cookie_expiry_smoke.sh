#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT
kotlinc \
  "$ROOT/app/src/main/java/com/toolbox/allinone/reader/ReaderCookieExpiry.kt" \
  "$ROOT/tools/round117_cookie_expiry_smoke.kt" \
  -include-runtime -d "$TMP_DIR/round117-cookie-expiry-smoke.jar"
java -jar "$TMP_DIR/round117-cookie-expiry-smoke.jar"
