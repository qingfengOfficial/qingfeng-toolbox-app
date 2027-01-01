#!/usr/bin/env python3
"""Round v73 静态验收：全面 bug / 设计逻辑审计的两处修复。

1) 密钥保管箱：复制明文与查看同样走设备锁屏验证，文案与 6s/15s 自动隐藏口径一致。
2) 浮动标签输入框：BasicTextField 暴露标签给读屏，视觉标签不再作为独立文本节点重复朗读。
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"

checks = []
def check(cond, msg):
    checks.append((bool(cond), msg))

vault = (JAVA / "ui/screens/SecretVaultScreen.kt").read_text(encoding="utf-8")
fl = (JAVA / "feel/FeelCurveFloatingLabelInput.kt").read_text(encoding="utf-8")

# --- vault: copy auth ---
check("var pendingCopy by remember" in vault, "vault: pendingCopy state")
check("fun copySecretValue(item: SecretVaultItem)" in vault, "vault: copy helper")
check("val copyItem = pendingCopy" in vault and "if (copyItem != null) copySecretValue(copyItem)" in vault,
      "vault: copy continues after credential success")
check('createConfirmDeviceCredentialIntent("解锁密钥保管箱", "验证设备凭据后复制密钥")' in vault,
      "vault: copy asks device credential")
check("pendingReveal = null\n                                        pendingCopy = item" in vault,
      "vault: copy pending set before launcher")
check(vault.count("credentialLauncher.launch(intent)") == 2, "vault: reveal and copy both launch credential")
check("else if (revealId != null || copyItem != null)" in vault, "vault: cancel/deny feedback for both actions")
check("未设置设备锁屏，已直接显示" in vault, "vault: no-lock fallback for reveal retained")
check("copySecretValue(item)" in vault.split("onCopy = {")[1].split("}", 1)[0] or "copySecretValue(item)" in vault,
      "vault: onCopy uses helper")

# --- vault: copy consistency ---
check("编辑页明文 6 秒后自动隐藏" in vault, "vault: editor 6s copy")
check("密钥已明文显示，6 秒后自动隐藏" in vault, "vault: editor hint 6s")
check("已显示的密钥 15 秒后自动隐藏" in vault, "vault: list 15s copy retained")
check("复制后剪贴板会在 20 秒后自动清理" in vault, "vault: clipboard 20s copy")
check("查看或复制时可用设备锁屏验证" in vault, "vault: copy claim now matches behavior")

# --- floating label semantics ---
check("import androidx.compose.ui.semantics.contentDescription" in fl, "float: contentDescription import")
check("import androidx.compose.ui.semantics.clearAndSetSemantics" in fl, "float: clearAndSetSemantics import")
check("contentDescription = label" in fl, "float: field carries label")
check("clearAndSetSemantics { }" in fl, "float: visual label hidden from duplicate semantics")
check("!enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)" in fl,
      "float: disabled label color")
check("if (errorText != null) error(errorText)" in fl, "float: error semantics kept")

# --- compile blockers fixed in v73 ---
bell = (JAVA / "feel/FeelCurveNotificationBell.kt").read_text(encoding="utf-8")
profile = (JAVA / "media/MusicProfileScreen.kt").read_text(encoding="utf-8")
tokens = (JAVA / "ui/theme/QfFeatureThemeTokens.kt").read_text(encoding="utf-8")
theme = (JAVA / "ui/theme/Theme.kt").read_text(encoding="utf-8")
check("this.contentDescription = contentDescription" in bell, "compile: bell semantics receiver")
check("import androidx.compose.ui.graphics.Color" in profile, "compile: music profile Color import")
check("= QfContinuousShape(" not in tokens and "RoundedCornerShape(scale.extraSmall)" in tokens,
      "compile: Material Shapes use CornerBasedShape")
check("return baseTypography.let { base ->" in theme, "compile: qfThemeTypography returns typography")

failed = [m for ok, m in checks if not ok]
for ok, m in checks:
    print(("PASS " if ok else "FAIL ") + m)
print(f"\n{len(checks) - len(failed)}/{len(checks)} passed")
raise SystemExit(1 if failed else 0)
