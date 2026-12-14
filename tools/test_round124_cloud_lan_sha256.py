from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
service = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanShareService.kt").read_text()
client = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanShareClient.kt").read_text()
guard = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanDownloadSha256Guard.kt").read_text()
checks = {
    "server computes SHA-256 from SAF stream": "sha256Document(uri)" in service and "MessageDigest.getInstance(\"SHA-256\")" in service,
    "server publishes digest header for known and unknown lengths": service.count("X-Content-SHA256") >= 2,
    "client rejects missing or malformed digest": "远端未提供有效的 SHA-256" in client and "[a-f0-9]{64}" in client,
    "client hashes streamed bytes": "digest.update(buffer, 0, count)" in client,
    "client verifies digest before reporting success": client.index("CloudLanDownloadSha256Guard.validate") < client.index("output.flush()"),
    "constant-time digest comparison": "constantTimeEquals" in guard,
    "digest mismatch fails explicitly": "文件 SHA-256 校验失败" in guard,
}
for name, ok in checks.items(): print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(checks.values())}/{len(checks)} passed")
raise SystemExit(0 if all(checks.values()) else 1)
