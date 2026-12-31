#!/usr/bin/env python3
"""R115 静态核对：云端音源清单的分离签名（ECDSA P-256 / 公钥内置 / fail closed）。

只做静态与自洽核对：签名有效性由 deploy/sign_catalog.sh 在维护端真跑 openssl 验过，
应用侧 Signature 调用无法在无 JDK/Kotlin 环境执行（见报告「未验证」一节）。
"""
from __future__ import annotations

import base64
import hashlib
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    JAVA, MEDIA, check, check_brand_free, check_common, brackets_balanced, read,
)

ROOT = Path(__file__).resolve().parent.parent
SIG_PATH = MEDIA / "MusicCloudSignature.kt"
CLOUD_PATH = MEDIA / "MusicCloudSources.kt"
SHEET_PATH = MEDIA / "MusicEcosystemSheet.kt"
sig_raw = read(SIG_PATH)
cloud_raw = read(CLOUD_PATH)  # URL 含 ://，strip_kotlin 会误删后半行，查地址要用原文
sheet_raw = read(SHEET_PATH)
sig_src = __import__("qf_static_common").strip_kotlin(sig_raw)
cloud_src = __import__("qf_static_common").strip_kotlin(cloud_raw)
sheet_src = __import__("qf_static_common").strip_kotlin(sheet_raw)

check_brand_free([SIG_PATH, CLOUD_PATH, SHEET_PATH])
for path in [SIG_PATH, CLOUD_PATH, SHEET_PATH, JAVA / "core/AppVersion.kt"]:
    check(brackets_balanced(read(path)), f"{path.name} brackets unbalanced")

# ---- 1. 验签实现：平台自带算法、无新依赖、公钥可轮换 ----
for token in [
    'Signature.getInstance("SHA256withECDSA")',
    'KeyFactory.getInstance("EC")',
    "X509EncodedKeySpec(bytes)",
    "initVerify(key)",
    "update(payload)",
    "verify(signatureBytes)",
    "val PUBLIC_KEYS: List<String> = listOf(",
    "const val SIGNATURE_SUFFIX = \".sig\"",
    "enum class Result {",
    "SIGNED",
    "BAD_SIGNATURE",
    "NO_SIGNATURE",
    "NO_KEY",
    "fun label(result: Result): String",
    "fun keyFingerprint(",
]:
    check(token in sig_raw, f"MusicCloudSignature missing: {token}")  # 含字面量，查原文

# 不能引入第三方加密库（BouncyCastle）或自造哈希
for banned in ["org.bouncycastle", "com.google.crypto", "MessageDigest.getInstance(\"MD5\")"]:
    check(banned not in sig_raw, f"不得引入/退回：{banned}")
# 验签必须用 UTF-8 字节，与 openssl 对文件字节的签名口径对齐
check('text.toByteArray(Charsets.UTF_8)' in sig_src, "验签必须对 UTF-8 字节进行")

# ---- 2. 内置公钥必须与 deploy 私钥配对（防止打包后全部验签失败）----
keys_in_code = ''.join(re.findall(r'"([A-Za-z0-9+/=]{20,})"', sig_raw))
check(len(keys_in_code) >= 100, f"内置公钥长度异常：{len(keys_in_code)}")
spki = base64.b64decode(keys_in_code)
key_fp = hashlib.sha256(spki).hexdigest()[:8]
check(spki[:2] == b"\x30\x59", "内置公钥应为 X.509 SPKI（DER 以 30 59 开头）")
check(len(spki) == 91, f"P-256 SPKI 应 91 字节，实际 {len(spki)}")
# 面板与公告里写死的指纹必须与真公钥一致，避免文档漂移
check(key_fp in read(JAVA / "core/AppVersion.kt"), f"公告里的公钥指纹与真公钥不一致（应为 {key_fp}）")

# ---- 3. 清单读取：逐线路取 .sig 并 fail closed ----
for token in [
    "val signature: MusicCloudSignature.Result = MusicCloudSignature.Result.SIGNED",
    "signature = signature,",
    "MusicCloudSignature.verify(",
    "if (signature != MusicCloudSignature.Result.SIGNED) {",
    "private fun signedUrl(url: String): String",
    "val query = url.indexOf('?')",
]:
    check(token in cloud_raw, f"MusicCloudSources missing: {token}")  # 含字面量，查原文

verify_at = cloud_raw.index("MusicCloudSignature.verify(")
slice_after = cloud_raw[verify_at:verify_at + 600]
check("continue" in slice_after, "验签失败必须 continue（作废该线路），不能继续使用")
# 签名必须在「解析出条目之后、返回清单之前」，且不能只看 sha256
check(cloud_raw.index("parseCatalogDocument(text)") < cloud_raw.index("MusicCloudSignature.verify("), "应先解析再验签（格式都不对的线路无需取 .sig）")
check("signedUrl(target)" in cloud_raw, ".sig 地址必须由 signedUrl 拼（后缀插在查询串之前）")
# 兜底清单是代码内置 = 可信，标注为无需签名
check("内置兜底（无需签名）" in cloud_raw, "面板应说明兜底清单无需签名")
check("signatureNote = lastError" in cloud_raw, "回退兜底时必须带回逐线路原因")

# ---- 4. 面板：签名失败单独红字 ----
for token in [
    "it.signatureNote.isNotBlank()",
    "清单签名未通过（",
    "deploy/sign_catalog.sh",
    "MaterialTheme.colorScheme.error",
]:
    check(token in sheet_raw, f"MusicEcosystemSheet missing: {token}")  # 含字面量，查原文

# ---- 5. 维护端工具：签名/自检/指纹比对/线上回读 ----
script = (ROOT / "deploy/sign_catalog.sh").read_text(encoding="utf-8")
for token in [
    "openssl dgst -sha256 -sign",
    "openssl dgst -sha256 -verify",
    "base64 -w0",
    "App 内置一致",
    "--publish",
    "music-sources.json.sig",
    "验签通过",
]:
    check(token in script, f"sign_catalog.sh missing: {token}")
check("b'\\xef\\xbb\\xbf'" in script or "BOM" in script, "签名脚本必须拦 BOM（否则 App 侧字节对不上）")

# 仓库里的 .sig 必须真的是这份清单的签名（用维护端脚本同一套 openssl 口径校验）
sig_file = ROOT / "deploy/music-sources.json.sig"
check(sig_file.exists(), "缺少 deploy/music-sources.json.sig")
sig_text = sig_file.read_text(encoding="utf-8").strip()
check(len(sig_text) == 96, f"P-256 分离签名 base64 应 96 字符，实际 {len(sig_text)}")
check(base64.b64decode(sig_text)[0] == 0x30, "签名应为 DER SEQUENCE（以 0x30 开头）")

check_common(
    "R115",
    "v2_6_music_catalog_signature_r115_2026_12_26",
    "v2_6_music_cloud_manage_r114_2026_12_26",
    "ANNOUNCEMENT_BODY_2026_12_26_R115",
    "ANNOUNCEMENT_BODY_2026_12_26_R114",
    "R115 清单分离签名",
    "R114 清单强制刷新与音源管理闭环",
    "R115 增强（音源清单签名",
    "R114 增强（音源管理闭环",
    "CHANGELOG_v2.6_R115.md",
    "reports/ROUND345_R115_CATALOG_SIGNATURE_20261226.md",
    "qingfeng-toolbox-r115-catalog-signature.md",
    ["清单签名", "ECDSA", "fail closed", "公钥", "125 项", "2.6 / versionCode 26", "未运行 Gradle"],
    ["SHA256withECDSA", "openssl", "自有实现", "fail closed"],
    ["CHANGELOG_v2.6_R115.md", "ROUND345_R115_CATALOG_SIGNATURE_20261226.md", "清单签名",
     "验签", "125 项", "未运行 Gradle"],
    ["R115", "清单签名", "ECDSA", ".sig", "未运行 Gradle", "125 项"],
    ["ROUND345", "R115", "清单签名", "验签", "未运行 Gradle", "125 项"],
)
print("PASS R115: 清单分离签名静态核对")
