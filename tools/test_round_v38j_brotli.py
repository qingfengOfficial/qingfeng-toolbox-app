#!/usr/bin/env python3
"""Round v38j: verify Brotli (.br / .tar.br) extraction wiring."""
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
check("依赖已声明 org.brotli:dec:0.1.2", "org.brotli:dec:0.1.2" in gradle)

tools = text(APP / "filetools/FileBrowserTools.kt")
for token in ["import org.brotli.dec.BrotliInputStream", 'lower.endsWith(".br")', 'lower.endsWith(".tar.br")', 'lower.endsWith(".xz") || lower.endsWith(".br")', 'lower.endsWith(".tar.br") || lower.endsWith(".br") ->\n            BrotliInputStream(input)', "BrotliInputStream"]:
    check(f"解压工具接入 {token.splitlines()[0]}", token in tools)
for preserved in ["extractZipSecurely", "extractRarSecurely", "extractTarSecurely", "extractSingleCompressedSecurely", "copyArchiveStream", "safeZipEntryPath", "MAX_ZIP_ENTRIES", "MAX_ZIP_TOTAL_BYTES", "entry.isSymbolicLink || entry.isLink", "created.asReversed().forEach"]:
    check(f"原安全解压机制保留 {preserved}", preserved in tools)

parser = text(APP / "filetools/FileParser.kt")
for token in ["import org.brotli.dec.BrotliInputStream", 'lowerName.endsWith(".tar.br") ->\n                        parseTar(resolver, file, TarCompression.BROTLI)', "TarCompression { NONE, GZIP, XZ, BROTLI }", "TarCompression.BROTLI -> BrotliInputStream(raw)", "MAX_ARCHIVE_ENTRIES = 500"]:
    check(f"归档预览接入 {token.splitlines()[0]}", token in parser)

ftype = text(APP / "filetools/FileType.kt")
check("文件类型识别 br 为归档", '"br"' in ftype and '"tar.br"' in ftype and "archiveExt" in ftype)

screen = text(APP / "filetools/FileBrowserScreen.kt")
for token in ['lowerArchiveName.endsWith(".tar.br")', "TAR.BR 与单文件 GZ/XZ/BR", '"xz", "br")', 'Icons.Default.FolderOpen']:
    check(f"文件浏览器界面接入 {token}", token in screen)

oss = text(APP / "ui/screens/OpenSourceScreen.kt")
check("开源合规页登记 Brotli Decoder", "Brotli Decoder 0.1.2" in oss and "github.com/google/brotli" in oss)
notices = text(ROOT / "THIRD_PARTY_NOTICES.md")
check("第三方声明包含 Round v38j", "Round v38j" in notices and "org.brotli:dec:0.1.2" in notices)
for lic in ["licenses/Brotli/MIT.txt", "app/src/main/assets/licenses/BROTLI_MIT.txt"]:
    p = ROOT / lic
    check(f"许可文件存在且非空 {Path(lic).name}", p.is_file() and p.stat().st_size > 0)
for res in ["app/src/test/resources/brotli/sample.txt.br", "app/src/test/resources/brotli/sample.tar.br"]:
    p = ROOT / res
    check(f"测试样本存在且非空 {Path(res).name}", p.is_file() and p.stat().st_size > 0)
check("Brotli 单元测试存在", (ROOT / "app/src/test/java/com/toolbox/allinone/filetools/BrotliDecodeTest.kt").is_file())
check("公告包含 Brotli 解压更新", "Brotli 解压" in text(APP / "core/AppVersion.kt") and "文件浏览器新增 BROTLI 支持" in text(APP / "core/AppVersion.kt"))
check("变更日志包含 Round v38j", "Round v38j" in text(ROOT / "CHANGELOG_v2.6.md"))

failed = [n for n, ok in checks if not ok]
print(f"\nRound v38j brotli: {len(checks) - len(failed)}/{len(checks)} PASS")
raise SystemExit(1 if failed else 0)