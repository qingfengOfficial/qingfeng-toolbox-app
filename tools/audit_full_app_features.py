#!/usr/bin/env python3
"""Round271 全 App 功能补齐静态契约。

只读源码，不编译、不联网。覆盖本轮新增的四条真实功能链：
八字大运/流年、生活工具本机记录、设备网络细项、PDF 提取文字。
"""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"

checks: list[tuple[str, bool, str]] = []


def check(name: str, ok: bool, detail: str = "") -> None:
    checks.append((name, bool(ok), detail))


def read(rel: str) -> str:
    return (JAVA / rel).read_text(encoding="utf-8")


bazi = read("bazi/BaziCalculator.kt")
bazi_screen = read("ui/screens/BaziScreen.kt")
life = read("lifetools/LifeToolWorkspaceScreen.kt")
device = read("ui/screens/DeviceScreen.kt")
pdf_screen = read("filetools/PdfToolboxScreen.kt")
pdf_engine = read("filetools/PdfToolbox.kt")
main = read("ui/MainScreen.kt")
catalog = read("lifetools/LifeToolCatalog.kt")

# --- 八字：大运 / 流年 ---
check("八字有 BaziLuckCycle 模型", "data class BaziLuckCycle(" in bazi)
check("八字结果携带大运列表", "val luckCycles: List<BaziLuckCycle>" in bazi)
check("八字计算接收性别", "gender: String = \"男\"" in bazi)
check("八字按阳年男/阴年女顺排", "val forward = (yangYear && gender != \"女\")" in bazi)
check("八字起运按三天折一年", "daysToBoundary * 4.0" in bazi)
check("八字生成八步大运", "(0 until 8).map { index ->" in bazi)
check("八字生成十年流年", "(0 until 10).map { offset ->" in bazi)
check("八字页有性别选择", 'FilterChip(selected = gender == "男"' in bazi_screen)
check("八字页传入性别", "engine?.calculate(date, time, zone, city, useTrueSolar, gender)" in bazi_screen)
check("八字页展示大运卡", "BaziLuckCard(result)" in bazi_screen)
check("八字页有大运与流年标题", '"大运 · 流年"' in bazi_screen)

# --- 生活工具：写入 Room 并展示历史 ---
check("生活工具接入 AppContainer", "AppContainer.from(context).lifeTools" in life)
check("生活工具保存到仓储", "lifeToolGateway.save(" in life)
check("生活工具读取本工具记录", "lifeToolGateway.byTool(tool.id)" in life)
check("生活工具删除记录", "lifeToolGateway.delete(record.id)" in life)
check("生活工具有本机记录区", '"本机记录"' in life)
check("生活工具历史可回填结果", "result = record.payload" in life)
check("生活工具保存后提示写入记录", "并写入本机记录" in life)
check("生活工具通用路由仍在", 'composable("life_tool/{toolId}"' in main or 'life_tool/{toolId}' in main)

# 25 个生活工具都能走通用工作台：目录项数与 id 唯一性。
life_ids = re.findall(r'LifeToolDefinition\("([^"]+)"', catalog)
check("生活工具目录至少 24 项", len(life_ids) >= 24, f"count={len(life_ids)}")
check("生活工具 id 不重复", len(life_ids) == len(set(life_ids)), f"count={len(life_ids)}")

# --- 设备网络细项 ---
for label in ["本机 IP", "DNS", "带宽估算", "Wi-Fi 名称", "Wi-Fi 信号", "Wi-Fi 频段", "Wi-Fi 链接速率"]:
    check(f"设备页展示 {label}", f'"{label}"' in device)
check("设备页读取链路地址", "activeLink?.linkAddresses" in device)
check("设备页读取 DNS", "activeLink?.dnsServers" in device)
check("设备页读取 Wi-Fi 信息", "wifiManager?.connectionInfo" in device)
check("设备页读取带宽估算", "linkDownstreamBandwidthKbps" in device)

# --- PDF 提取文字 ---
check("PDF 输出类型含 TXT", "TXT," in pdf_screen and "PdfOutputKind.TXT" in pdf_screen)
check("PDF 模式含提取文字", 'EXTRACT_TEXT("提取文字"' in pdf_screen)
check("PDF 文字模式归入转换组", "PdfMode.EXTRACT_TEXT," in pdf_screen)
check("PDF 页有 TXT 保存器", "textOutputPicker" in pdf_screen)
check("PDF 页调用 extractText", "PdfToolbox.extractText(" in pdf_screen)
check("PDF 页文案为 19 种操作", "19 种操作" in pdf_screen)
check("PDF 引擎导入 PDFTextStripper", "import com.tom_roush.pdfbox.text.PDFTextStripper" in pdf_engine)
check("PDF 引擎实现 extractText", "suspend fun extractText(" in pdf_engine)
check("PDF 提取按页写分隔标题", "===== 第 $pageNumber 页 =====" in pdf_engine)

# PDF 17 个模式都应声明 outputKind 或走默认 PDF；这里只校验枚举数量与名称。
mode_block = pdf_screen.split("private enum class PdfMode(", 1)[1].split("private val pdfModeGroups", 1)[0]
mode_names = re.findall(r"^\s{4}([A-Z_]+)\(", mode_block, re.M)
check("PDF 模式数量为 19", len(mode_names) == 19, f"count={len(mode_names)}")

failed = [item for item in checks if not item[1]]
for name, ok, detail in checks:
    suffix = f"  [{detail}]" if detail else ""
    print(("PASS  " if ok else "FAIL  ") + name + suffix)
print(f"\n{len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    sys.exit(1)
