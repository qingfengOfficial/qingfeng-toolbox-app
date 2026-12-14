#!/usr/bin/env python3
"""Offline structural audit for Legado book-source JSON packs.

This script never contacts source URLs and never executes imported JavaScript.
It emits aggregate counts only (no source names, domains, URLs, cookies or rule bodies).
"""
from __future__ import annotations

import argparse
import collections
import json
import re
from pathlib import Path

BLOCKS = ("ruleSearch", "ruleBookInfo", "ruleToc", "ruleContent", "ruleExplore")
SCRIPT_RE = re.compile(r"<js>|@js:|(?<![\w])js:", re.I)
OPTIONS_RE = re.compile(r",\s*(\{[\s\S]*\})\s*$")


def nonblank(value: object) -> bool:
    return isinstance(value, str) and bool(value.strip())


def option_keys(search_url: str) -> list[str]:
    match = OPTIONS_RE.search(search_url)
    if not match:
        return []
    text = match.group(1)
    # Key-only scan; the values may contain secrets or opaque site-specific data and are
    # intentionally never printed or executed.
    return re.findall(r"['\"]([A-Za-z_][A-Za-z0-9_-]*)['\"]\s*:", text)


def audit(path: Path) -> dict[str, object]:
    payload = json.loads(path.read_text(encoding="utf-8-sig"))
    if isinstance(payload, dict):
        for wrapper in ("bookSources", "sources", "bookSourceList", "data", "list", "items"):
            if isinstance(payload.get(wrapper), list):
                payload = payload[wrapper]
                break
    if not isinstance(payload, list):
        raise ValueError("top-level source payload must be a JSON array")

    source_rows = [row for row in payload if isinstance(row, dict)]
    block_presence: dict[str, int] = {}
    field_presence: dict[str, int] = {}
    block_types: dict[str, collections.Counter[str]] = {}
    source_types = collections.Counter(str(row.get("bookSourceType", "(missing)")) for row in source_rows)
    option_counter: collections.Counter[str] = collections.Counter()
    option_rows = 0
    script_rows = 0
    invalid_rule_blocks = 0
    max_rule_len = 0

    for row in source_rows:
        search_url = row.get("searchUrl") if isinstance(row.get("searchUrl"), str) else ""
        has_options = bool(OPTIONS_RE.search(search_url))
        keys = option_keys(search_url)
        if has_options:
            option_rows += 1
            option_counter.update(keys)

        has_script = False
        for field in ("searchUrl", "exploreUrl", *BLOCKS):
            value = row.get(field)
            if isinstance(value, (dict, list)):
                raw = json.dumps(value, ensure_ascii=False)
            else:
                raw = str(value or "")
            has_script = has_script or bool(SCRIPT_RE.search(raw))
            max_rule_len = max(max_rule_len, len(raw))
        if has_script:
            script_rows += 1

        for block in BLOCKS:
            value = row.get(block)
            block_types.setdefault(block, collections.Counter())[type(value).__name__] += 1
            if isinstance(value, dict):
                block_presence[block] = block_presence.get(block, 0) + 1
                if not all(isinstance(v, str) for v in value.values()):
                    invalid_rule_blocks += 1

        checks = {
            "searchUrl": nonblank(row.get("searchUrl")),
            "ruleSearch.bookList": isinstance(row.get("ruleSearch"), dict) and nonblank(row["ruleSearch"].get("bookList")),
            "ruleSearch.name": isinstance(row.get("ruleSearch"), dict) and nonblank(row["ruleSearch"].get("name")),
            "ruleSearch.bookUrl": isinstance(row.get("ruleSearch"), dict) and nonblank(row["ruleSearch"].get("bookUrl")),
            "ruleBookInfo.name": isinstance(row.get("ruleBookInfo"), dict) and nonblank(row["ruleBookInfo"].get("name")),
            "ruleBookInfo.author": isinstance(row.get("ruleBookInfo"), dict) and nonblank(row["ruleBookInfo"].get("author")),
            "ruleBookInfo.tocUrl": isinstance(row.get("ruleBookInfo"), dict) and nonblank(row["ruleBookInfo"].get("tocUrl")),
            "ruleToc.chapterList": isinstance(row.get("ruleToc"), dict) and nonblank(row["ruleToc"].get("chapterList")),
            "ruleToc.chapterName": isinstance(row.get("ruleToc"), dict) and nonblank(row["ruleToc"].get("chapterName")),
            "ruleToc.chapterUrl": isinstance(row.get("ruleToc"), dict) and nonblank(row["ruleToc"].get("chapterUrl")),
            "ruleContent.content": isinstance(row.get("ruleContent"), dict) and nonblank(row["ruleContent"].get("content")),
        }
        for key, ok in checks.items():
            field_presence[key] = field_presence.get(key, 0) + int(bool(ok))

    return {
        "input_count": len(payload),
        "object_count": len(source_rows),
        "non_object_count": len(payload) - len(source_rows),
        "source_types": dict(sorted(source_types.items())),
        "block_presence": dict(sorted(block_presence.items())),
        "field_presence": dict(sorted(field_presence.items())),
        "block_types": {k: dict(sorted(v.items())) for k, v in sorted(block_types.items())},
        "request_options_source_count": option_rows,
        "request_option_keys": dict(option_counter.most_common()),
        "sources_with_script_markers": script_rows,
        "non_string_rule_blocks": invalid_rule_blocks,
        "max_single_rule_field_chars": max_rule_len,
    }


def render(result: dict[str, object], source: Path) -> str:
    lines = [
        "# Round100 书源数据离线结构审计",
        "",
        f"- 输入文件：`{source.name}`",
        f"- JSON 项数：{result['input_count']}",
        f"- 对象项数：{result['object_count']}",
        f"- 非对象项数：{result['non_object_count']}",
        f"- 含脚本标记的来源数：{result['sources_with_script_markers']}（仅扫描标记，不执行脚本）",
        f"- 带请求选项对象的搜索地址来源数：{result['request_options_source_count']}",
        f"- 非字符串规则值块数：{result['non_string_rule_blocks']}",
        f"- 单个规则字段最大长度：{result['max_single_rule_field_chars']} 字符",
        "",
        "## 书源类型分布",
    ]
    for key, value in result["source_types"].items():
        lines.append(f"- 类型 `{key}`：{value}")
    lines += ["", "## 五类规则组存在数量"]
    for key, value in result["block_presence"].items():
        lines.append(f"- `{key}`：{value}")
    lines += ["", "## 关键规则字段非空数量"]
    for key, value in result["field_presence"].items():
        lines.append(f"- `{key}`：{value}")
    lines += ["", "## 搜索请求选项键名频次（仅字段名）"]
    for key, value in result["request_option_keys"].items():
        lines.append(f"- `{key}`：{value}")
    lines += [
        "",
        "## 解释与边界",
        "",
        "这份报告只检查 JSON 数据结构、字段存在性和规则标记。没有请求任何书源网站，没有执行导入文件中的 JS，也没有输出站点名称、域名、URL、Cookie 或规则正文。字段缺失不等于书源无效；某些来源可以使用直链、整页正文或特定站点规则。真实网络可用性和四阶段提取结果仍需在合适的测试环境逐项验证。",
        "",
    ]
    return "\n".join(lines)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("input", type=Path, help="Legado book-source JSON file")
    parser.add_argument("--out", type=Path, help="optional Markdown report output")
    args = parser.parse_args()
    result = audit(args.input)
    report = render(result, args.input)
    print(report)
    if args.out:
        args.out.parent.mkdir(parents=True, exist_ok=True)
        args.out.write_text(report, encoding="utf-8")
    return 0 if result["non_object_count"] == 0 and result["non_string_rule_blocks"] == 0 else 1


if __name__ == "__main__":
    raise SystemExit(main())
