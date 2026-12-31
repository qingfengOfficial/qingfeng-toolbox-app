#!/usr/bin/env python3
"""Updater 选包规则回放：用真实 GitHub latest release 资产名验证 universal → 设备 ABI → 任意。"""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
FIXTURE = json.loads((ROOT / "tools/fixtures/github_latest_release_v2_5.json").read_text(encoding="utf-8"))
UPDATER = (ROOT / "app/src/main/java/com/toolbox/allinone/update/Updater.kt").read_text(encoding="utf-8")
APP_VERSION = (ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt").read_text(encoding="utf-8")
GRADLE = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
APP_NAME = re.search(r'versionName\s*=\s*"([^"]+)"', GRADLE).group(1)


def abi_token(abi: str) -> str:
    """镜像 Updater.kt 里的 SUPPORTED_ABIS 归一化。"""
    if abi.startswith("arm64"):
        return "arm64"
    if abi.startswith("armeabi"):
        return "armeabi"
    if abi.startswith("x86_64"):
        return "x86_64"
    if abi.startswith("x86"):
        return "x86"
    return abi


def pick_apk(assets: list[dict], abis: list[str]) -> str | None:
    """镜像 Updater.kt 的 candidates 选择顺序：universal → ABI 匹配 → 任意。"""
    tokens = [abi_token(a) for a in abis]
    candidates = [(a["name"], a["browser_download_url"]) for a in assets if a["name"].lower().endswith(".apk")]
    for name, url in candidates:
        if "universal" in name.lower():
            return url
    for name, url in candidates:
        if any(t.lower() in name.lower() for t in tokens):
            return url
    return candidates[0][1] if candidates else None


def parse_version(v: str):
    core = [int(x) for x in re.findall(r"\d+", v.split("-")[0])]
    return core, ("-" in v)


def compare_version(a: str, b: str) -> int:
    """镜像 Updater.compareVersion 的数值段/预发布语义。"""
    (ac, apre), (bc, bpre) = parse_version(a), parse_version(b)
    n = max(len(ac), len(bc))
    ac += [0] * (n - len(ac))
    bc += [0] * (n - len(bc))
    if ac != bc:
        return 1 if ac > bc else -1
    if apre != bpre:
        return -1 if apre else 1
    return 0


checks = {}
assets = FIXTURE["assets"]
names = [a["name"] for a in assets]

checks["fixture holds the real v2.5 release with three apk assets"] = (
    FIXTURE["tag_name"] == "v2.5" and len([n for n in names if n.endswith(".apk")]) == 3
)
checks["universal asset is chosen first on arm64 phones"] = pick_apk(assets, ["arm64-v8a", "armeabi-v7a"]).endswith("universal.apk")
checks["universal asset is chosen first on x86_64 devices"] = pick_apk(assets, ["x86_64"]).endswith("universal.apk")
checks["arm64 asset is chosen when a release has no universal build"] = (
    pick_apk([a for a in assets if "universal" not in a["name"]], ["arm64-v8a"]).endswith("arm64-v8a.apk")
)
checks["x86_64 asset is chosen when a release has no universal build"] = (
    pick_apk([a for a in assets if "universal" not in a["name"]], ["x86_64"]).endswith("x86_64.apk")
)
checks["unknown abi falls back to any apk"] = pick_apk(assets, ["riscv64"]).endswith(".apk")
checks["empty asset list yields no download url"] = pick_apk([], ["arm64-v8a"]) is None

checks["updater source keeps universal → abi → any order"] = all(
    s in UPDATER
    for s in [
        'it.first.contains("universal", ignoreCase = true)',
        "abiTokens.any { token -> name.contains(token, ignoreCase = true) }",
        "candidates.firstOrNull()?.second",
        "abi.startsWith(\"arm64\") -> \"arm64\"",
        "abi.startsWith(\"x86_64\") -> \"x86_64\"",
    ]
)
checks["updater only accepts apk assets from trusted download hosts"] = (
    'name.endsWith(".apk", ignoreCase = true) && isTrustedDownloadUrl(candidate)' in UPDATER
    and '"github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com"' in UPDATER
)

current = re.search(r'const val NAME = "([^"]+)"', APP_VERSION).group(1)
checks["app version matches build.gradle"] = current == APP_NAME
checks["installed 2.6 sees published v2.5 as older (no downgrade prompt)"] = (
    compare_version(FIXTURE["tag_name"].lstrip("vV"), current) < 0
)
checks["version 2.6 vs 2.5 ordering matches compareVersion"] = compare_version("2.6", "2.5") > 0
checks["prerelease sorts below same core"] = compare_version("2.6-beta", "2.6") < 0

failed = [name for name, ok in checks.items() if not ok]
for name, ok in checks.items():
    print(f"{'PASS' if ok else 'FAIL'}  {name}")
if failed:
    raise SystemExit(f"{len(failed)} updater asset selection check(s) failed")
print(f"Updater asset selection replay vs real v2.5 release: {len(checks)}/{len(checks)} PASS")
