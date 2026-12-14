from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

def read(rel: str) -> str:
    return (ROOT / rel).read_text(encoding="utf-8")

client = read("app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanShareClient.kt")
screen = read("app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanShareScreen.kt")
server = read("app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanShareService.kt")
store = read("app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanDownloadResumeStore.kt")
guard = read("app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanDownloadResumeGuard.kt")

checks = {
    "known-size downloads use resumable path": "downloadResumable(pairing, nodeId, openOutput, expectedBytes, expectedModified)" in client,
    "unknown-size documents retain verified one-shot path": "downloadUnknownLength(pairing, nodeId, openOutput)" in client,
    "client sends byte Range from saved offset": 'setRequestProperty("Range", "bytes=$offset-")' in client,
    "client safely restarts if server ignores Range": "offset > 0L && code == 200" in client and "checkpoint.dataFile.writeBytes(byteArrayOf())" in client,
    "client validates partial HTTP 206 and Content-Range": "validatePartialResponse(" in client and 'getHeaderField("Content-Range")' in client,
    "HTTP 416 removes a stale checkpoint instead of retrying it forever": "if (code == 416)" in client and "resumeStore.remove(checkpoint)" in client and "HTTP 416" in client,
    "client pins same full-file SHA-256 across retries": "checkpoint.sha256 != responseSha256" in client and "validDigestHeader(connection)" in client,
    "client validates complete staged file before opening the SAF destination": (lambda verify: verify.index("CloudLanDownloadSha256Guard.validate(expectedSha256, actualSha256)") < verify.index("openOutput().use { output ->"))(client[client.index("private fun verifyCheckpoint"):]),
    "client stages data in app-private files directory": 'File(appContext.filesDir, "cloudlan_resume")' in client,
    "checkpoint identity binds peer certificate and remote node": '"${pairing.host}:${pairing.port}|${pairing.fingerprint}|$nodeId"' in client,
    "checkpoint stores metadata and SHA but not pairing token": "expectedBytes" in store and "sha256" in store and "token" not in store,
    "checkpoint persistence uses atomic file replacement and fsync": "output.fd.sync()" in store and "StandardCopyOption.ATOMIC_MOVE" in store and "StandardCopyOption.REPLACE_EXISTING" in store,
    "store reserves a slot before creating a new checkpoint": "trimCheckpoints(MAX_CHECKPOINTS - 1)" in store,
    "stale and excess checkpoints are bounded": "MAX_CHECKPOINTS = 5" in store and "MAX_AGE_MS" in store,
    "UI passes directory modified timestamp into resume identity": "expectedModified = node.modified" in screen,
    "UI reports retained resume progress after interrupted download": "已保留续传进度" in screen and "client.resumableBytes" in screen,
    "server supports standard HTTP Range responses": '"Accept-Ranges" to "bytes"' in server and 'headers["Content-Range"] = "bytes $start-$end/$length"' in server,
    "server keeps full-file SHA-256 header on range responses": '"X-Content-SHA256" to sha256' in server,
}

for name, ok in checks.items():
    print(f"{'PASS' if ok else 'FAIL'}: {name}")
failed = [name for name, ok in checks.items() if not ok]
print(f"RESULT: {len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    raise SystemExit(1)
