#!/usr/bin/env python3
"""Round v38d: verify the five ported open-source components stay wired in."""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
checks = []


def check(name, cond):
    checks.append((name, bool(cond)))
    print(("PASS: " if cond else "FAIL: ") + name)


def text(path):
    return path.read_text(encoding="utf-8")


gradle = text(ROOT / "app/build.gradle.kts")
for dep in [
    "net.lingala.zip4j:zip4j:2.11.6",
    "com.github.junrar:junrar:8.1.2",
    "com.github.f4b6a3:uuid-creator:6.1.1",
    "com.github.f4b6a3:ulid-creator:5.2.4",
    "com.github.albfernandez:juniversalchardet:2.5.1",
]:
    check(f"依赖已声明 {dep}", dep in gradle)

tools = text(APP / "filetools/FileBrowserTools.kt")
for token in [
    "compressToZip(",
    "decompressZip(",
    "compressToZipEncrypted",
    "extractArchive",
    "extractZipSecurely",
    "extractRarSecurely",
    "listRarEntries",
    "Archive(input, password)",
    "Zip4jFile(tempZip, password.toCharArray())",
    "EncryptionMethod.AES",
    "AesKeyStrength.KEY_STRENGTH_256",
    "safeZipEntryPath",
    "MAX_ZIP_ENTRIES",
    "MAX_ZIP_ENTRY_BYTES",
    "MAX_ZIP_TOTAL_BYTES",
]:
    check(f"压缩/解压实现保留并接入 {token}", token in tools)
check("RAR 不再使用过晚的 setPassword 路径", "archive.setPassword(password)" not in tools)

screen = text(APP / "filetools/FileBrowserScreen.kt")
for token in ["extractArchive", "compressToZipEncrypted", "压缩密码", "解压密码"]:
    check(f"文件浏览器界面接入 {token}", token in screen)

parser = text(APP / "filetools/FileParser.kt")
check("文件预览支持 RAR 列表并捕获加密/损坏异常", 'parseRar' in parser and 'endsWith(".rar") -> parseRar' in parser and 'RAR 已加密或无法读取' in parser)

decoder = text(APP / "filetools/FileTextDecoder.kt")
check("文本解码接入 UniversalDetector 兜底", "UniversalDetector" in decoder and "detectCharset" in decoder)

random_screen = text(APP / "ui/screens/RandomScreen.kt")
for token in ["标识符", "UUID v4", "UUID v7", "ULID", "UuidCreator.getTimeOrderedEpoch", "UlidCreator.getMonotonicUlid"]:
    check(f"随机工具接入 {token}", token in random_screen)

open_source = text(APP / "ui/screens/OpenSourceScreen.kt")
for token in ["zip4j", "junrar", "uuid-creator", "ulid-creator", "juniversalchardet"]:
    check(f"开源与合规页登记 {token}", token in open_source)

notices = text(ROOT / "THIRD_PARTY_NOTICES.md")
for token in ["Round v38d", "UnRAR License", "zip4j", "junrar", "uuid-creator", "ulid-creator", "juniversalchardet"]:
    check(f"第三方声明包含 {token}", token in notices)

for lic in [
    "licenses/Zip4j/Apache-2.0.txt",
    "licenses/Junrar/UnRAR.txt",
    "licenses/UuidCreator/MIT.txt",
    "licenses/UlidCreator/MIT.txt",
    "licenses/JUniversalChardet/LICENSE.LGPL-2.1-or-later.txt",
    "app/src/main/assets/licenses/ZIP4J_APACHE-2.0.txt",
    "app/src/main/assets/licenses/JUNRAR_UNRAR.txt",
    "app/src/main/assets/licenses/UUID_CREATOR_MIT.txt",
    "app/src/main/assets/licenses/ULID_CREATOR_MIT.txt",
    "app/src/main/assets/licenses/JUNIVERSALCHARDET_NOTICE.txt",
]:
    p = ROOT / lic
    check(f"许可文件存在且非空 {Path(lic).name}", p.is_file() and p.stat().st_size > 0)

check("JUnit 组件实测存在", (ROOT / "app/src/test/java/com/toolbox/allinone/filetools/GithubPortLibrariesTest.kt").is_file())
check("RAR 测试样本存在", (ROOT / "app/src/test/resources/junrar/rar4-encrypted-junrar.rar").is_file())
check("公告包含本次更新", "压缩、标识符与编码识别" in text(APP / "core/AppVersion.kt"))
check("变更日志包含 Round v38d", "Round v38d" in text(ROOT / "CHANGELOG_v2.6.md"))

failed = [n for n, ok in checks if not ok]
print(f"\nRound v38d GitHub components: {len(checks) - len(failed)}/{len(checks)} PASS")
raise SystemExit(1 if failed else 0)