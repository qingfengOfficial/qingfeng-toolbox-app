#!/usr/bin/env python3
"""Round77 regression checks for LX request actions, crypto bridge, and player integration."""
from pathlib import Path
import re
import subprocess
import shutil
import tempfile
import textwrap

ROOT = Path(__file__).resolve().parents[1]
MEDIA = ROOT / "app/src/main/java/com/toolbox/allinone/media"
engine = (MEDIA / "LxJsEngine.kt").read_text(encoding="utf-8")
runtime = (MEDIA / "LxRuntime.kt").read_text(encoding="utf-8")
resolver = (MEDIA / "LxMusicResolver.kt").read_text(encoding="utf-8")
api = (MEDIA / "MusicApiClient.kt").read_text(encoding="utf-8")
store = (ROOT / "app/src/main/java/com/toolbox/allinone/media/MusicSourceStore.kt").read_text(encoding="utf-8")

checks = []
def check(name: str, condition: bool) -> None:
    checks.append((name, bool(condition)))
    print(("PASS" if condition else "FAIL") + " | " + name)

# LX User API contract and response validation.
check("shared script action bridge supports musicUrl lyric pic", 'action !in setOf("musicUrl", "lyric", "pic")' in engine)
check("LX bridge validates musicUrl and pic as bounded HTTP URLs", "action === 'musicUrl' || action === 'pic'" in engine and "value.length <= 2048" in engine)
check("LX bridge preserves lyric translations and romanization", all(k in engine for k in ("tlyric:", "rlyric:", "lxlyric:")))
check("native invocation sends source action and musicInfo envelope", all(k in engine for k in ('put("source", sourceId)', 'put("action", action)', 'put("musicInfo", musicInfo)')))
check("action candidate collection cancels slow engines after first hit", "delay(160)" in runtime and "jobs.forEach { it.cancelAndJoin() }" in runtime)
check("action capability gate distinguishes lyric and pic", 'private fun LxJsEngine.LxSourceMeta.supportsAction(action: String)' in runtime and 'meta.supportsAction(action)' in runtime)
check("empty lyric objects are not treated as successful results", "value.lyric.trim().length > 0" in engine and 'obj.optString("lxlyric").isNotBlank()' in engine)
check("lyric output maps to unified payload", all(k in runtime for k in ('translation = json.optString("tlyric")', 'roman = json.optString("rlyric")', 'yrc = json.optString("lxlyric")')))
check("player lyric path executes imported LX script first", 'LxRuntime.resolveLyric(ctx, resolvedLx)' in api and 'LxMusicResolver.lyricDetailed(resolvedLx)' in api)
check("cover path executes LX pic action after cached cover", 'LxRuntime.resolvePic(context, item)' in api and 'restoreLxItem(context, songId)' in api)

# LX old MusicInfo compatibility and binary/crypto shims.
check("legacy musicInfo includes platform source and quality metadata", all(k in resolver for k in ('put("source", platform)', 'put("types", types)', 'put("_types", qualityMap)')))
check("QQ musicInfo carries media/album IDs", all(k in resolver for k in ('strMediaMid =', 'albumMid =', 'sourceSongId =')))
check("LX types and _types follow upstream object shapes", 'put("type", variant.type)' in resolver and 'qualityMap.put(variant.type, meta)' in resolver)
check("Kugou and Kuwo retain their correct song ID semantics", 'songmid = s.optString("Audioid")' in resolver and 'songmid = id' in resolver and 'platform == "kg"' in resolver)
check("Buffer bridge supports bytes, hex and base64 encodings", all(k in engine for k in ("const _bufferFrom", "enc === 'base64'", "enc === 'hex'", "case 'base64'")))
check("LX MD5 uses encoded input", "encodeURIComponent(value)" in engine)
check("LX AES bridge supports CBC PKCS7 and ECB NoPadding", all(k in engine for k in ("AES/CBC/PKCS5Padding", "AES/ECB/NoPadding", "aesEncryptBase64Native")))
check("LX RSA bridge supports X509 public key NoPadding", 'Cipher.getInstance("RSA/ECB/NoPadding")' in engine and "X509EncodedKeySpec" in engine)
check("randomBytes uses bounded native SecureRandom", 'SecureRandom().nextBytes(it)' in engine and 'coerceIn(0, 65_536)' in engine)
check("request bridge serializes form and multipart fields", all(k in engine for k in ("opts.form", "opts.formData", "multipart/form-data; boundary=")))

# Source import safety; this is size-based abuse protection, not content whitelist tightening.
check("single JS source import is bounded", "MAX_LX_SCRIPT_BYTES = 2 * 1024 * 1024" in store and "readBounded(it, MAX_LX_SCRIPT_BYTES)" in store)
check("ZIP import bounds archive size and expanded bytes", "MAX_LX_ARCHIVE_BYTES = 16 * 1024 * 1024" in store and "MAX_LX_ARCHIVE_EXPANDED_BYTES = 8 * 1024 * 1024" in store)
check("ZIP import bounds entries and per-script size", "MAX_LX_ARCHIVE_ENTRIES = 64" in store and "entryBytes <= MAX_LX_SCRIPT_BYTES" in store)
check("readBounded enforces rather than ignores maxBytes", "require(total <= maxBytes)" in store)

# Extract and syntax-check the QuickJS JavaScript bridge with Node when available.
match = re.search(r'private val bridgeJs = """(.*?)"""\.trimIndent\(\)', engine, re.S)
shutil_which = shutil.which('node')
if match and shutil_which:
    js = textwrap.dedent(match.group(1)).replace("__BRIDGE_KEY__", "test_key")
    with tempfile.NamedTemporaryFile("w", suffix=".js", encoding="utf-8", delete=False) as f:
        f.write(js)
        js_path = f.name
    result = subprocess.run([shutil_which, "--check", js_path], capture_output=True, text=True, timeout=15)
    check("QuickJS bridge JavaScript parses cleanly", result.returncode == 0)
    if result.returncode:
        print(result.stderr)
    # Run the bridge under Node with a deterministic native stub: byte encodings, crypto input
    # contracts, form serialization and the async lyric response envelope.
    harness = r'''const NativeBuffer = globalThis.Buffer
const nativeCalls = []
let asyncResult = null
let capturedRequest = null
globalThis.__lx_native__ = (key, action, raw) => {
  if (action === 'str2b64') return NativeBuffer.from(String(raw), 'utf8').toString('base64')
  if (action === 'b64_encode_bytes') return NativeBuffer.from(JSON.parse(raw).bytes).toString('base64')
  if (action === 'b64_decode_bytes') return JSON.stringify(Array.from(NativeBuffer.from(JSON.parse(raw).value, 'base64')))
  if (action === 'md5') return 'md5:' + raw
  if (action === 'aes_b64' || action === 'rsa_public_b64') return JSON.parse(raw).data
  if (action === 'random_bytes') return JSON.stringify([1, 2, 3])
  if (action === 'request') { capturedRequest = JSON.parse(raw); return null }
  if (action === 'async_result') { asyncResult = JSON.parse(raw); return null }
  nativeCalls.push(action)
  return ''
}
''' + js + r''';(async () => {
  const decoded = lx.utils.buffer.from('aGVsbG8=', 'base64').toString('utf8')
  if (decoded !== 'hello') throw new Error('buffer base64 decode failed')
  if (Buffer.from('aabb', 'hex').toString('hex') !== 'aabb') throw new Error('Buffer hex failed')
  if (btoa('abc') !== 'YWJj' || atob('YWJj') !== 'abc') throw new Error('btoa/atob failed')
  if (lx.utils.crypto.md5('a b') !== 'md5:a%20b') throw new Error('MD5 URI encoding failed')
  const aes = lx.utils.crypto.aesEncrypt('payload', 'aes-128-cbc', '1234567890123456', '1234567890123456')
  if (aes.toString('utf8') !== 'payload') throw new Error('AES byte contract failed')
  lx.request('https://example.invalid/test', { method: 'post', form: { q: 'a b' } }, () => {})
  if (!capturedRequest || capturedRequest.options.body !== 'q=a%20b') throw new Error('form request failed')
  if (!/application\/x-www-form-urlencoded/i.test(capturedRequest.options.headers['Content-Type'])) throw new Error('form Content-Type failed')
  await lx.on('request', async req => ({ lyric: 'line', tlyric: 'translation', rlyric: '', lxlyric: '' }))
  __lx_call_async__('77', { source: 'kg', action: 'lyric', info: { type: 'music', musicInfo: {} } })
  await Promise.resolve(); await Promise.resolve(); await Promise.resolve()
  if (!asyncResult || asyncResult.id !== '77' || JSON.parse(asyncResult.result).lyric !== 'line') throw new Error('lyric async response failed')
  console.log('Round77 bridge functional smoke: 7/7 passed')
})().catch(err => { console.error(err.stack || err); process.exitCode = 1 })
'''
    with tempfile.NamedTemporaryFile("w", suffix=".js", encoding="utf-8", delete=False) as f:
        f.write(harness)
        harness_path = f.name
    executed = subprocess.run([shutil_which, harness_path], capture_output=True, text=True, timeout=15)
    Path(harness_path).unlink(missing_ok=True)
    check("QuickJS bridge byte/crypto/request/action smoke passes", executed.returncode == 0 and "7/7 passed" in executed.stdout)
    if executed.returncode:
        print(executed.stdout)
        print(executed.stderr)
    Path(js_path).unlink(missing_ok=True)
else:
    check("QuickJS bridge JavaScript parse validation available", False)

failed = [name for name, ok in checks if not ok]
print(f"Round77 LX source chain: {len(checks) - len(failed)}/{len(checks)} checks passed")
if failed:
    raise SystemExit(1)
