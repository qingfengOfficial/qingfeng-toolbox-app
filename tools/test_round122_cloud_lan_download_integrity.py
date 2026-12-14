from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

def read(rel: str) -> str:
    return (ROOT / rel).read_text(encoding="utf-8")

client = read("app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanShareClient.kt")
guard = read("app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanDownloadLengthGuard.kt")
resume_guard = read("app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanDownloadResumeGuard.kt")
screen = read("app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanShareScreen.kt")

checks = {
    "download accepts the directory's expected byte size": "expectedBytes: Long = -1L" in client,
    "known-size downloads validate both full and partial HTTP responses": "validateFullResponse(" in client and "validatePartialResponse(" in client,
    "unknown-size download still checks actual bytes against HTTP length": "validateReceived(-1L, responseLength, receivedBytes)" in client,
    "known-size staged file must match directory metadata": "dataFile.length() != checkpoint.expectedBytes" in client,
    "HTTP range metadata validates total response bounds": "range.total != expectedTotalBytes" in resume_guard and "range.end != expectedTotalBytes - 1L" in resume_guard,
    "unknown-size direct download counts actual streamed bytes": "receivedBytes += count.toLong()" in client,
    "length guard rejects changed and truncated files": "expectedBytes >= 0L && receivedBytes != expectedBytes" in guard and "responseLength >= 0L && receivedBytes != responseLength" in guard,
    "destination is flushed only after SHA-256 validation": client.index("CloudLanDownloadSha256Guard.validate(expectedSha256, actualSha256)") < client.index("output.flush()", client.index("private fun verifyCheckpoint")),
    "screen passes listed node size and modification time": "expectedBytes = node.size" in screen and "expectedModified = node.modified" in screen,
    "screen attempts to delete a failed partial SAF document": "DocumentsContract.deleteDocument(context.contentResolver, destination)" in screen,
    "screen distinguishes retained checkpoint from failed destination": "已保留续传进度" in screen and "目标文件可能保留了不完整内容" in screen,
}

for name, ok in checks.items():
    print(f"{'PASS' if ok else 'FAIL'}: {name}")
failed = [name for name, ok in checks.items() if not ok]
print(f"RESULT: {len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    raise SystemExit(1)
