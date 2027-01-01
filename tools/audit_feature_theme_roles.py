#!/usr/bin/env python3
"""功能与全局主题色角色 / 样式隔离深度审计。

检查两类易被忽略的"风格没统一"：
1) 任何自定义 dark/lightColorScheme 漏写 surfaceContainer* / inverse* / error* 等角色时，
   Material3 会回退到紫色基线（菜单、弹层、卡片突然变紫）；
2) 功能主题作用域只换 ColorScheme 时，shapes / typography / LocalThemeStyle / Mochi 主题仍继承全局，
   导致全局暖纸衬线、iOS 连续圆角、玻璃风格渗入音乐 / 视频 / 阅读 / 影厅。
"""
from __future__ import annotations
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/java/com/toolbox/allinone"
errors: list[str] = []

REQUIRED_ROLES = [
    "primary", "onPrimary", "primaryContainer", "onPrimaryContainer", "inversePrimary",
    "secondary", "onSecondary", "secondaryContainer", "onSecondaryContainer",
    "tertiary", "onTertiary", "tertiaryContainer", "onTertiaryContainer",
    "background", "onBackground", "surface", "onSurface", "surfaceVariant", "onSurfaceVariant",
    "surfaceTint", "surfaceBright", "surfaceDim",
    "surfaceContainerLowest", "surfaceContainerLow", "surfaceContainer", "surfaceContainerHigh", "surfaceContainerHighest",
    "inverseSurface", "inverseOnSurface", "outline", "outlineVariant",
    "error", "onError", "errorContainer", "onErrorContainer", "scrim",
]


def read(rel: str) -> str:
    return (ROOT / rel).read_text(encoding="utf-8", errors="ignore")


# 1) 所有 ColorScheme 调用块角色完整性
scheme_files = []
for path in ROOT.rglob("*.kt"):
    text = path.read_text(encoding="utf-8", errors="ignore")
    if re.search(r'(?:androidx\.compose\.material3\.)?(?:dark|light)ColorScheme\(', text):
        scheme_files.append(path)
for path in sorted(scheme_files):
    text = path.read_text(encoding="utf-8", errors="ignore")
    rel = path.relative_to(ROOT).as_posix()
    for m in re.finditer(r'(?:androidx\.compose\.material3\.)?(dark|light)ColorScheme\(', text):
        i = m.end() - 1
        depth = 0
        j = i
        while j < len(text):
            if text[j] == '(':
                depth += 1
            elif text[j] == ')':
                depth -= 1
                if depth == 0:
                    break
            j += 1
        block = text[i:j + 1]
        line = text.count("\n", 0, m.start()) + 1
        missing = [role for role in REQUIRED_ROLES if not re.search(rf"\b{role}\s*=", block)]
        if missing:
            errors.append(f"{rel}:{line} {m.group(1)}ColorScheme 缺少角色：{', '.join(missing)}")

# 2) 功能主题作用域必须覆盖形状 / 字阶 / Qf 风格 / Mochi 桥
scope_specs = [
    ("media/MusicGlass.kt", "fun MusicThemeScope(", "音乐"),
    ("media/VideoTheme.kt", "fun VideoThemeScope(dark: Boolean", "视频"),
    ("media/onlinecinema/CinemaTheme.kt", "fun CinemaThemeScope(dark: Boolean", "影厅"),
    ("reader/ReaderHubScreen.kt", "fun ReaderHubTheme(", "阅读空间"),
    ("reader/ReaderPalette.kt", "fun ReaderThemeScope(", "阅读器"),
]
required_scope_tokens = [
    "qfShapesForStyle(style, scale)",
    "qfThemeTypography(style, fontChoice)",
    "LocalThemeStyle provides style",
    "LocalQfShapeScale provides scale",
    "LocalQfPopupCorner provides",
    "MochiMaterialTheme(useMochiControls = true)",
]
for rel, marker, label in scope_specs:
    text = read(rel)
    if marker not in text:
        errors.append(f"{label}主题作用域缺失：{rel} 未找到 {marker!r}")
        continue
    start = text.index(marker)
    # 截到下一个顶层 @Composable 或文件尾，检查作用域体内包含全部令牌
    end_candidates = [text.find("\n@Composable", start + len(marker)), text.find("\ninternal fun ", start + len(marker)), text.find("\nfun ", start + len(marker))]
    ends = [e for e in end_candidates if e != -1]
    block = text[start:min(ends)] if ends else text[start:]
    for token in required_scope_tokens:
        if token not in block:
            errors.append(f"{label}主题作用域未覆盖 {token!r}：{rel}")

# 3) 功能页面 / 弹层不得直接使用全局 MaterialTheme 包自有配色（应走完整作用域）
for rel, needle, label in [
    ("media/VideoCenterScreen.kt", "MaterialTheme(colorScheme = videoColorScheme(", "视频中心"),
    ("media/onlinecinema/OnlineCinemaScreen.kt", "MaterialTheme(colorScheme = cinemaColorScheme(", "影厅页"),
    ("reader/ReaderHubScreen.kt", "MaterialTheme(colorScheme = readerColorScheme(", "阅读空间"),
    ("reader/ReaderSourceCenterScreen.kt", "MaterialTheme(colorScheme = readerColorScheme(", "换源更新页"),
    ("ui/MainScreen.kt", "MaterialTheme(colorScheme = musicColorScheme(", "音乐独立路由"),
]:
    if needle in read(rel):
        errors.append(f"{label}仍直接包 MaterialTheme 而非完整功能主题作用域：{rel}")

# 4) 全局字阶抽取与字体偏好透传
theme = read("ui/theme/Theme.kt")
if "fun qfThemeTypography(style: ThemeStyle, fontFamilyChoice: String = \"default\"): Typography" not in theme:
    errors.append("Theme.kt 缺少可复用的 qfThemeTypography")
if "LocalThemeFontFamilyChoice provides fontFamilyChoice" not in theme:
    errors.append("ToolboxTheme 未提供 LocalThemeFontFamilyChoice")
if "val appTypography = remember(style, fontFamilyChoice) { qfThemeTypography(style, fontFamilyChoice) }" not in theme:
    errors.append("全局 appTypography 未复用 qfThemeTypography")

if errors:
    print("功能主题角色隔离审计：失败")
    for e in errors:
        print("  -", e)
    sys.exit(1)
print(f"功能主题角色隔离审计：通过（{len(scheme_files)} 个配色文件、{len(scope_specs)} 个功能作用域）")
