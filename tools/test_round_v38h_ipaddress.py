#!/usr/bin/env python3
"""Round v38h: verify IPAddress subnet calculator wiring."""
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
check("依赖已声明 ipaddress 5.6.2", "com.github.seancfoley:ipaddress:5.6.2" in gradle)

calc = text(APP / "network/IpSubnetCalculator.kt")
for token in ["IPAddressString", "toPrefixBlock", "toZeroHost", "toMaxHost", "getNetworkMask" if False else "networkMask", "hostMask", "increment()", "decrement()", "classify(", "formatCount(", "私有地址", "全球单播地址", "唯一本地地址（私有）", "链路本地地址"]:
    check(f"子网计算器包含 {token}", token in calc)

screen = text(APP / "ui/screens/NetworkDiagnosticsScreen.kt")
for token in ['SUBNET("IP 子网")', "IpSubnetPanel", "IpSubnetCalculator.calculate", "IpSubnetCalculator.formatCount", 'SubnetDetailRow("网络地址"', 'SubnetDetailRow("广播地址"', 'SubnetDetailRow("可用主机范围"', 'SubnetDetailRow("子网掩码"', 'SubnetDetailRow("反掩码（通配符）"', 'SubnetDetailRow("地址总数"', 'SubnetDetailRow("可用主机数"', "ContentCopy", "LocalClipboardManager", "2001:db8::1/64"]:
    check(f"网络诊断页接入 {token}", token in screen)
for preserved in ['PING("Ping")', 'DNS("DNS")', 'TCP("TCP 端口")', "NetworkDiagnostics.ping", "NetworkDiagnostics.dns", "NetworkDiagnostics.tcp", "ResultCard", "EmptyHint"]:
    check(f"原有诊断功能保留 {preserved}", preserved in screen)

oss = text(APP / "ui/screens/OpenSourceScreen.kt")
check("开源合规页登记 IPAddress", "IPAddress 5.6.2" in oss and "seancfoley/IPAddress" in oss)
check("SunCalc 条目已指向天气页", "天气页日月天象" in oss and "指南针页「日月天象」" not in oss)
notices = text(ROOT / "THIRD_PARTY_NOTICES.md")
check("第三方声明包含 Round v38h", "Round v38h" in notices and "seancfoley" in notices)
for lic in ["licenses/IpAddress/Apache-2.0.txt", "app/src/main/assets/licenses/IPADDRESS_APACHE-2.0.txt"]:
    p = ROOT / lic
    check(f"许可文件存在且非空 {Path(lic).name}", p.is_file() and p.stat().st_size > 0)
check("子网组件单元测试存在", (ROOT / "app/src/test/java/com/toolbox/allinone/network/IpSubnetCalculatorTest.kt").is_file())
check("公告包含 IP 子网更新", "网络诊断 IP 子网" in text(APP / "core/AppVersion.kt"))
check("变更日志包含 Round v38h", "Round v38h" in text(ROOT / "CHANGELOG_v2.6.md"))
check("网络入口描述同步", "IP 子网" in text(APP / "ui/screens/ToolHubs.kt") and "CIDR" in text(APP / "ui/screens/ToolsScreen.kt") and "IP 子网计算" in text(APP / "ui/screens/SettingsScreen.kt"))

failed = [n for n, ok in checks if not ok]
print(f"\nRound v38h ipaddress: {len(checks) - len(failed)}/{len(checks)} PASS")
raise SystemExit(1 if failed else 0)