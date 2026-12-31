#!/usr/bin/env python3
"""Static checks for Round v2.6 follow-up: text tool enhancements and hex decode fix."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SCREEN = ROOT / "app/src/main/java/com/toolbox/allinone/ui/screens/TextToolsScreen.kt"
VERSION = ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt"
CHANGELOG = ROOT / "CHANGELOG_v2.6.md"

text = SCREEN.read_text()
version = VERSION.read_text()
changelog = CHANGELOG.read_text()

checks = [
    ("line processing mode registered and routed",
     'listOf("统计", "转换", "行处理", "编码", "JSON", "正则")' in text
     and "2 -> item { LinePanel(text)" in text and 'private fun LinePanel(' in text),
    ("line tools cover dedupe empty lines sort reverse numbering",
     "去重（保序）" in text and "去重并去空行" in text and "删除空行" in text
     and "倒序行" in text and "升序排序" in text and "降序排序" in text
     and "去首尾空白" in text and "添加行号" in text and "移除行号" in text),
    ("stats add empty nonempty longest and unique line tiles",
     '"空行" to' in text and '"非空行" to' in text and '"最长行" to' in text and '"不重复行" to' in text),
    ("result supports one-step undo snapshot",
     "fun applyOutput(value: String)" in text and "fun undoLast()" in text
     and "if (lastSnapshot != null)" in text and '{ Text("撤销") }' in text),
    ("regex adds position find match stats keep and delete matches",
     '"位置 ${it.range.first + 1}: ${it.value}"' in text
     and '"匹配统计"' in text and '"仅保留匹配"' in text and '"删除匹配"' in text
     and "超过 10000 处匹配" in text),
    ("hex decode accepts continuous pairs and rejects invalid input",
     'val cleaned = input.filterNot { it.isWhitespace() }' in text
     and "cleaned.length % 2 == 0" in text
     and "cleaned.substring(index * 2, index * 2 + 2).toInt(16)" in text),
    ("announcement records text tool upgrades",
     "文字工具增强：新增「行处理」模式" in version and "修复连续十六进制解码错误" in version),
    ("changelog records text tool upgrades",
     "文字工具：新增「行处理」模式" in changelog and "修复连续十六进制解码错误" in changelog),
]

passed = 0
for name, ok in checks:
    print(("PASS  " if ok else "FAIL  ") + name)
    passed += 1 if ok else 0
print(f"{passed}/{len(checks)} text-tool checks passed")
raise SystemExit(0 if passed == len(checks) else 1)