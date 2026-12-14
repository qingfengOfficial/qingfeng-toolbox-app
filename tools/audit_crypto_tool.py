#!/usr/bin/env python3
"""Round284–285 本机加密与哈希静态审计：算法、信封、文件格式、识别、边界、注册与离线约束。"""

from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
checks = []


def read(rel: str) -> str:
    path = ROOT / rel
    if not path.is_file():
        return ""
    return path.read_text(encoding="utf-8", errors="replace")


def check(name: str, ok: bool, detail: str = "") -> None:
    checks.append((name, bool(ok), detail))


ENGINE = "app/src/main/java/com/toolbox/allinone/security/CryptoEngine.kt"
SCREEN = "app/src/main/java/com/toolbox/allinone/security/CryptoHashScreen.kt"
TEST = "app/src/test/java/com/toolbox/allinone/security/CryptoEngineTest.kt"
ROUTES = "app/src/main/java/com/toolbox/allinone/ui/QfRoutes.kt"
MAIN = "app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt"
HUBS = "app/src/main/java/com/toolbox/allinone/ui/screens/ToolHubs.kt"
TOOLS = "app/src/main/java/com/toolbox/allinone/ui/screens/ToolsScreen.kt"
GRADLE = "app/build.gradle.kts"

engine = read(ENGINE)
screen = read(SCREEN)
test = read(TEST)
routes = read(ROUTES)
main = read(MAIN)
hubs = read(HUBS)
tools = read(TOOLS)
gradle = read(GRADLE)

check("新增 CryptoEngine", bool(engine))
check("新增 CryptoHashScreen", bool(screen))
check("使用 javax.crypto.Cipher", "import javax.crypto.Cipher" in engine)
check("使用 MessageDigest", "MessageDigest.getInstance" in engine)
check("使用 Mac 做 HMAC", "Mac.getInstance" in engine)
check("PBKDF2-HMAC-SHA256 派生", '"PBKDF2WithHmacSHA256"' in engine)
check("使用 SecureRandom 生成 salt/iv", "SecureRandom" in engine and "nextBytes" in engine)
check("密文信封前缀 QFC1", '"QFC1"' in engine and "ENVELOPE_PREFIX" in engine)
check("信封严格六段", "parts.size == 6" in engine)
check("信封带迭代次数", "iterations.toString()" in engine)
check("AES-GCM 使用 128 位认证标签", "GCMParameterSpec(128" in engine)
check("AES-256-GCM 为默认算法", 'id = "AESGCM"' in engine and engine.find('id = "AESGCM"') < engine.find('id = "AESCBC"'))
check("算法覆盖五种", all(f'id = "{i}"' in engine for i in ("AESGCM", "AESCBC", "DESEDE", "DES", "BLOWFISH")))
check("旧算法标记 legacy", engine.count("legacy = true") >= 3)
check("哈希覆盖 MD5/SHA-1/SHA-256/SHA-512/HMAC", all(f'HashAlgorithm("{i}"' in engine for i in ("MD5", "SHA1", "SHA256", "SHA512", "HMACSHA256")))
check("输入上限 MAX_INPUT_CHARS", "MAX_INPUT_CHARS" in engine and "400_000" in engine)
check("迭代下限校验", "iterations in 10_000..1_000_000" in engine)
check("解密失败统一文案", "口令不正确或密文已损坏，无法解密" in engine)
check("解密结果可打印性粗检", "suspicious <=" in engine)
check("文件摘要流式读取", "64 * 1024" in engine and "stream.use" in engine)
check("文件摘要一次算四路", all(f'"{a}"' in engine for a in ("MD5", "SHA-1", "SHA-256", "SHA-512")))
check("Base64 兼容标准与 URL-safe", "getUrlDecoder" in engine and "getDecoder" in engine)
check("Base64 自动补 padding", "padBase64" in engine)
check("Hex 奇偶与非法字符校验", "长度必须是偶数" in engine and "Hex 含非法字符" in engine)
check("引擎不联网", not re.search(r"https?://|OkHttp|HttpURLConnection|URL\(", engine))
check("引擎不持久化", "SharedPreferences" not in engine and "writeText" not in engine and "FileOutputStream" not in engine)

check("界面用主题顶栏", "QfTopAppBarBack" in screen)
check("界面四个分页", all(t in screen for t in ("加密解密", "哈希", "编码", "文件工具")))
check("界面口令可隐藏", "PasswordVisualTransformation" in screen and "visibility" not in screen.lower()[:1])
check("界面不保存口令", "SharedPreferences" not in screen and "getSharedPreferences" not in screen)
check("界面在后台线程做加密", "Dispatchers.Default" in screen and "withContext(Dispatchers.IO)" in screen)
check("文件摘要走 SAF", "ActivityResultContracts.OpenDocument" in screen)
check("旧算法风险提示", "旧算法" in screen and "AES-256-GCM" in screen)
check("Base64 非加密提示", "Base64 不是加密" in screen)
check("界面不联网", not re.search(r"https?://|OkHttp|HttpURLConnection", screen))

check("单测覆盖 MD5/SHA 向量", "900150983cd24fb0d6963f7d28e17f72" in test and "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad" in test)
check("单测覆盖 HMAC RFC4231", "5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843" in test)
check("单测覆盖 PBKDF2 向量", "120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b" in test)
check("单测覆盖全算法往返", "everyAlgorithmRoundTrips" in test and "CryptoEngine.algorithms.forEach" in test)
check("单测覆盖错误口令", "wrongPassphraseFailsCleanly" in test)
check("单测覆盖 GCM 篡改", "tamperedGcmPayloadIsRejected" in test)
check("单测覆盖信封非法输入", "envelopeRejectsMalformedInput" in test)
check("单测覆盖编码往返", "base64AndHexRoundTrip" in test)
check("单测覆盖文件摘要", "fileDigestsStreamMatchesByteVectors" in test)

check("路由常量注册", 'const val TOOL_CRYPTO = "tool_crypto"' in routes)
check("MainScreen 注册页面", "CryptoHashScreen(navController)" in main and "QfRoutes.TOOL_CRYPTO" in main)
check("安全合集加入口", 'ToolHubItem("加密与哈希"' in hubs and "QfRoutes.TOOL_CRYPTO" in hubs)
check("工具中心有条目且不占一级网格", 'ToolItem("加密与哈希"' in tools and "hiddenInGrid = true" in tools)
check("版本号 97 / 2.7", "versionCode = 97" in gradle and 'versionName = "2.7"' in gradle)

# —— Round285：哈希识别 + 文件加解密 ——
check("新增哈希类型识别", "fun identifyHash" in engine and "HashGuess" in engine)
check("识别覆盖 hex 位数表", "32 to Triple(\"MD5\"" in engine and "128 to Triple(\"SHA-512\"" in engine)
check("识别覆盖 Base64 摘要", "Base64 编码的 16 字节摘要" in engine)
check("识别覆盖 bcrypt/Argon2 前缀", "bcrypt" in engine and "Argon2" in engine)
check("纯 hex 不重复报 Base64", "!looksHex" in engine)
check("文件加密入口 encryptFile", "fun encryptFile" in engine)
check("文件解密入口 decryptFile", "fun decryptFile" in engine)
check("QFF1 文件头与版本", '"QFF1"' in engine and "FILE_VERSION = 1" in engine)
check("文件分块默认 256KB", "FILE_CHUNK_BYTES = 256 * 1024" in engine)
check("文件块含独立 iv 与认证标签", "GCMParameterSpec(128, iv)" in engine and "data.writeInt(payload.size)" in engine)
check("文件分块大小有上下限", "4 * 1024..4 * 1024 * 1024" in engine)
check("文件解密口令错统一文案", "口令不正确或文件已损坏，无法解密" in engine)
check("文件流不整包进内存", "readFully(input, buffer)" in engine and "BufferedOutputStream(output, 64 * 1024)" in engine)
check("界面文件加密分区", 'QfSectionHeader(title = "文件加密与解密"' in screen)
check("界面有哈希识别入口", "哈希类型识别" in screen and "identifyHash(hashIdentifyInput)" in screen)
check("界面文件选择用 SAF 打开/新建", "ActivityResultContracts.CreateDocument" in screen and "fileSaveLauncher" in screen)
check("失败时尝试删除半成品", "contentResolver.delete(target" in screen)
check("单测覆盖识别", "identifyHashGuessesByShape" in test)
check("单测覆盖文件多块往返", "fileEncryptionRoundTripsAcrossChunks" in test)
check("单测覆盖文件错误口令与篡改", "fileEncryptionRejectsWrongPassphraseAndTamper" in test)

failed = [c for c in checks if not c[1]]
for name, ok, detail in checks:
    print(("PASS  " if ok else "FAIL  ") + name + (f"  [{detail}]" if detail and not ok else ""))
print()
print(f"{len(checks) - len(failed)}/{len(checks)} passed")
sys.exit(0 if not failed else 1)
