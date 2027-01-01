#!/usr/bin/env python3
"""R103–R106 共用静态核对辅助（不执行任何构建）。"""
from __future__ import annotations

import html
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
MEDIA = JAVA / "media"
XML = Path("/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml")
README = ROOT / "README.md"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
GRADLE = ROOT / "app/build.gradle.kts"
TOOLS = JAVA / "ui/screens/ToolsScreen.kt"
APP_VERSION = JAVA / "core/AppVersion.kt"
OPEN_SOURCE = JAVA / "ui/screens/OpenSourceScreen.kt"
EXPERIENCE = Path("/home/user/.doubao/agent_mode/workspace/experience")
BRAND_WORDS = ["Voyage", "彩云", "Open-Meteo", "国家预警", "MeloX", "Moodist"]


_CHANGELOG_TEXT_CACHE = None


def _changelog_archive_text() -> str:
    global _CHANGELOG_TEXT_CACHE
    if _CHANGELOG_TEXT_CACHE is None:
        archive = ROOT / "CHANGELOG_v2.6.md"
        _CHANGELOG_TEXT_CACHE = archive.read_text(encoding="utf-8") if archive.exists() else ""
    return _CHANGELOG_TEXT_CACHE


def archived_changelog_section(name: str):
    """R64–R122 单轮 changelog 已合并进 CHANGELOG_v2.6.md；按标记切回原单轮内容。"""
    m = re.search(
        rf"<!-- CHANGELOG_START:{re.escape(name)} -->(.*?)<!-- CHANGELOG_END:{re.escape(name)} -->",
        _changelog_archive_text(), re.S)
    return m.group(1) if m else None


def doc_exists(name: str) -> bool:
    if (ROOT / name).exists():
        return True
    if re.fullmatch(r"CHANGELOG_v2\.6_R\d+\.md", name):
        return archived_changelog_section(name) is not None
    return False


def read(p: Path) -> str:
    p = Path(p)
    if not p.exists() and re.fullmatch(r"CHANGELOG_v2\.6_R\d+\.md", p.name):
        section = archived_changelog_section(p.name)
        if section is not None:
            return section
    return p.read_text(encoding="utf-8")


def strip_kotlin(src: str) -> str:
    out = []
    i, n = 0, len(src)
    while i < n:
        ch = src[i]
        nxt = src[i + 1] if i + 1 < n else ""
        if ch == "/" and nxt == "/":
            i += 2
            while i < n and src[i] != "\n":
                i += 1
            continue
        if ch == "/" and nxt == "*":
            i += 2
            while i + 1 < n and not (src[i] == "*" and src[i + 1] == "/"):
                i += 1
            i += 2
            continue
        if ch == '"' and src.startswith('"""', i):
            j = src.find('"""', i + 3)
            i = n if j < 0 else j + 3
            out.append('""')
            continue
        if ch in "\"'":
            quote = ch
            i += 1
            while i < n:
                if src[i] == "\\":
                    i += 2
                    continue
                if src[i] == quote:
                    i += 1
                    break
                i += 1
            out.append('""' if quote == '"' else "''")
            continue
        out.append(ch)
        i += 1
    return "".join(out)


def brackets_balanced(src: str) -> bool:
    cleaned = strip_kotlin(src)
    pairs = {")": "(", "]": "[", "}": "{"}
    stack = []
    for ch in cleaned:
        if ch in "([{":
            stack.append(ch)
        elif ch in pairs:
            if not stack or stack[-1] != pairs[ch]:
                return False
            stack.pop()
    return not stack


def voyage_strings() -> dict[str, str]:
    text = read(XML)
    result = {}
    for m in re.finditer(r'<string name="([^"]+)">(.*?)</string>', text):
        result[m.group(1)] = html.unescape(m.group(2).replace('\\"', '"').replace("\\'", "'"))
    return result


def decode_kotlin(lit: str) -> str:
    out = []
    i = 0
    while i < len(lit):
        if lit[i] == "\\" and i + 1 < len(lit):
            out.append(lit[i + 1])
            i += 2
        else:
            out.append(lit[i])
            i += 1
    return "".join(out)


def const_map(path: Path) -> dict[str, str]:
    result = {}
    for m in re.finditer(r'^\s*const val (\w+) = "(.*)"\s*$', read(path), re.M):
        result[m.group(1)] = decode_kotlin(m.group(2))
    return result


def expected_ident(suffix: str) -> str:
    ident = re.sub(r"[^A-Za-z0-9]+", "_", suffix).upper().strip("_")
    return "V_" + ident if (not ident or ident[0].isdigit()) else ident


def check(cond: bool, msg: str) -> None:
    if not cond:
        raise AssertionError(msg)


def check_brand_free(paths) -> None:
    for path in paths:
        src = read(path)
        for word in BRAND_WORDS:
            check(word not in src, f"{path.name} contains reference brand word: {word}")


def count_tools(src: str) -> int:
    return src[src.index("val toolItems = listOf("):src.index("data class ToolBundle")].count("ToolItem(")


def check_text_map(text_file: Path, prefix: str, expected_count: int, extra: dict[str, str] | None = None) -> dict[str, str]:
    voyage = voyage_strings()
    keys = {k: v for k, v in voyage.items() if k.startswith(prefix + "_")}
    check(len(keys) == expected_count, f"Voyage should have {expected_count} {prefix}_* strings, got {len(keys)}")
    text_map = const_map(text_file)
    total = expected_count + len(extra or {})
    check(len(text_map) == total, f"{text_file.name} should define {total} constants, got {len(text_map)}")
    for full_key, value in keys.items():
        suffix = full_key[len(prefix) + 1:]
        ident = expected_ident(suffix)
        check(ident in text_map, f"{text_file.name} missing constant {ident} for {full_key}")
        check(text_map[ident] == value, f"{ident} mismatch: {text_map[ident]!r} != {value!r}")
    for ident, value in (extra or {}).items():
        check(ident in text_map, f"{text_file.name} missing manual constant {ident}")
        check(text_map[ident] == value, f"{ident} mismatch: {text_map[ident]!r} != {value!r}")
    return text_map


def check_common(
    round_tag, ann_id, prev_ann_id, body_marker, prev_body_marker,
    group_title, prev_group_title, readme_heading, prev_readme_heading,
    changelog_name, report_name, experience_name,
    ann_needles, oss_needles, readme_needles, changelog_needles, report_needles,
):
    app_version = read(APP_VERSION)
    check(body_marker in app_version, f"{round_tag} body missing")
    check(ann_id in app_version, f"{round_tag} announcement id missing")
    check(app_version.find(f'id = "{ann_id}"') < app_version.find(f'id = "{prev_ann_id}"'),
          f"{round_tag} must be above previous round")
    ann = app_version[app_version.index(body_marker):app_version.index(prev_body_marker)]
    for needle in ann_needles:
        check(needle in ann, f"{round_tag} announcement missing: {needle}")
    open_source = read(OPEN_SOURCE)
    check(group_title in open_source and prev_group_title in open_source, f"OpenSource {round_tag} groups missing")
    check(open_source.find(group_title) < open_source.find(prev_group_title),
          f"OpenSource {round_tag} must be above previous round")
    section = open_source[open_source.index(group_title):open_source.index(prev_group_title)]
    for needle in oss_needles:
        check(needle in section, f"OpenSource {round_tag} missing: {needle}")
    readme = read(README)
    check(re.search(r"当前版本（v2\.6 / versionCode 26，R(?:9\d|1\d{2,}) 持续增强）", readme) is not None,
          "README version header must be R99+")
    check(readme.find(readme_heading) >= 0 and readme.find(prev_readme_heading) >= 0,
          "README round headings missing")
    check(readme.find(readme_heading) < readme.find(prev_readme_heading),
          f"README {round_tag} must be above previous round")
    for needle in readme_needles:
        check(needle in readme, f"README {round_tag} missing: {needle}")
    check(count_tools(read(TOOLS)) == 125, "tool count must remain 125")
    gradle = read(GRADLE)
    check("versionCode = 26" in gradle and 'versionName = "2.6"' in gradle, "version must stay 2.6/26")
    manifest = read(MANIFEST)
    for perm in ["BIND_NOTIFICATION_LISTENER_SERVICE", "SYSTEM_ALERT_WINDOW",
                 "REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", "FOREGROUND_SERVICE_SPECIAL_USE"]:
        check(perm not in manifest, f"{round_tag} must not add permission: {perm}")
    for name in [changelog_name, report_name]:
        check(doc_exists(name) if name == changelog_name else (ROOT / name).exists(),
              f"missing {round_tag} doc: {name}")
    exp = EXPERIENCE / experience_name
    check(exp.exists(), f"missing {round_tag} experience file")
    changelog = read(ROOT / changelog_name)
    for needle in changelog_needles:
        check(needle in changelog, f"{changelog_name} missing: {needle}")
    report = read(ROOT / report_name)
    for needle in report_needles:
        check(needle in report, f"{report_name} missing: {needle}")