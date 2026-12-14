#!/usr/bin/env python3
"""Round273 FastShare v1 命名与依赖契约。

只读源码，不编译、不联网。确认文件快传不再使用 LocalSend：
- Gradle 不再 include 或依赖 localsend-core；
- 生产 Kotlin 没有 LocalSend 类名/方法名/运行端点；
- LanShareService 只走 filetools/direct 的 FastShare v1；
- 端口仍是 UDP 39772 / TCP 39771；
- 架构文档的当前实现段落明确写 FastShare，旧 LocalSend 段落标注历史。
"""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
checks: list[tuple[str, bool, str]] = []


def check(name: str, ok: bool, detail: str = "") -> None:
    checks.append((name, bool(ok), detail))


def read(rel: str) -> str:
    return (ROOT / rel).read_text(encoding="utf-8")


settings = read("settings.gradle.kts")
app_gradle = read("app/build.gradle.kts")
lan = read("app/src/main/java/com/toolbox/allinone/filetools/LanShareService.kt")
tls = read("app/src/main/java/com/toolbox/allinone/filetools/LanShareTlsIdentity.kt")
protocol = read("app/src/main/java/com/toolbox/allinone/filetools/direct/DirectProtocol.kt")
cloudlan = read("app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanShareService.kt")
route = read("app/src/main/java/com/toolbox/allinone/ui/QfRoutes.kt")
arch = read("ARCHITECTURE.md")
center = (JAVA / "filetools/LanTransferCenterScreen.kt")
old_center = (JAVA / "filetools/LocalSendHostEntryScreen.kt")

# --- 构建与目录 ---
check("settings 不 include localsend-core", "localsend" not in settings.lower())
check("app 依赖不含 localsend", "localsend" not in app_gradle.lower())
check("旧 localsend-core 目录已删除", not (ROOT / "localsend-core").exists())
check("旧 integrations/localsend 已删除", not (ROOT / "integrations/localsend").exists())
check("旧 third_party LocalSend 参考已删除", not (ROOT / "third_party/LocalSend-reference").exists())

# --- 生产 Kotlin 命名 ---
production = "\n".join(
    path.read_text(encoding="utf-8", errors="ignore")
    for path in (ROOT / "app/src/main/java").rglob("*.kt")
)
for token in ["LocalSend", "localsend", "LocalSendProtocol", "LocalSendServer", "PinAuthenticator", "/api/localsend", "53317"]:
    check(f"生产 Kotlin 不含 {token}", token not in production)

check("旧 LocalSendHostEntryScreen.kt 已改名", center.exists() and not old_center.exists())
check("LanTransferCenterScreen 提供传输中心", "fun LocalTransferCenterScreen(" in center.read_text(encoding="utf-8"))
check("旧包装函数已删除", "fun LocalSendHostEntryScreen(" not in production)
check("TLS 身份类不再用 LocalSend 方法名", "localSendCompatible" not in tls)
check("TLS 自签名 mTLS 方法已就位", "fun createSelfSignedMutualTlsServerSocketUnbound()" in tls)
check("云枢目录共享调用新 mTLS 方法", "createSelfSignedMutualTlsServerSocketUnbound()" in cloudlan)
check("路由注释指向 FastShare", "FastShare LAN transfer hub" in route)

# --- 运行链路 ---
for name in ["DirectClient", "DirectDiscovery", "DirectServer", "DirectProtocol"]:
    check(f"LanShareService 依赖 {name}", f"direct.{name}" in lan)
check("DirectStore 文件存在", (JAVA / "filetools/direct/DirectStore.kt").exists())
check("DirectServer 使用 DirectStore", "DirectStore" in read("app/src/main/java/com/toolbox/allinone/filetools/direct/DirectServer.kt"))
check("UDP 发现端口 39772", "DISCOVERY_PORT = 39_772" in protocol)
check("TCP 直连端口 39771", "TCP_PORT = 39_771" in protocol)
check("FastShare MIT 版权头保留", "XNova-FastShare" in protocol and "MIT License" in protocol)
check("LanShareService 文案说明 FastShare v1", "FastShare v1" in lan)
check("LanShareService 不再提 HTTP 兼容", "HTTP 53317" not in lan and "严格兼容模式" in lan)

# --- 文档 ---
check("架构顶部当前实现写 FastShare", "文件快传当前为 FastShare v1 直连实现" in arch)
check("架构说明旧 localsend 已删除", "旧的 `localsend-core/`" in arch or "已彻底移除" in arch)
check("Round95 段落标注历史", "Round95 历史方案" in arch and "Round228 已彻底移除" in arch)
check("Round104 段落标注历史", "Round104 历史方案记录" in arch and "Round228 已改为 FastShare" in arch)

privacy = read("PRIVACY.md")
security = read("SECURITY.md")
check("隐私文档说明设备互传已改 FastShare", "Round228 后设备互传已替换为 FastShare v1" in privacy)
check("隐私文档把 LocalSend AAR 标为历史", "Round104 时 LocalSend 上游 Flutter AAR 尚未构建" in privacy and "Round228 已取消该路线" in privacy)
check("安全文档标注 LocalSend 历史已移除", "Round95–104 历史，Round228 已移除" in security)
check("安全文档说明当前为 FastShare", "Round228 后设备互传改为 FastShare v1" in security)
check("安全文档不再声称当前中心用 LocalSend", "当前中心同时提供 LocalSend" not in security)

failed = [item for item in checks if not item[1]]
for name, ok, detail in checks:
    suffix = f"  [{detail}]" if detail else ""
    print(("PASS  " if ok else "FAIL  ") + name + suffix)
print(f"\n{len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    sys.exit(1)
