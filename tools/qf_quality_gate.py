#!/usr/bin/env python3
"""Offline static quality gate for the Qingfeng Toolbox Android source tree.

Uses only Python's standard library. It never edits project files or changes Gradle repositories.
Run from the project root: python3 tools/qf_quality_gate.py
"""
from __future__ import annotations
import re
import sys
import xml.etree.ElementTree as ET
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app"
ERRORS: list[str] = []
WARNINGS: list[str] = []


def fail(message: str) -> None:
    ERRORS.append(message)


def warn(message: str) -> None:
    WARNINGS.append(message)


def check_xml() -> tuple[int, int]:
    files = list((APP / "src/main/res").rglob("*.xml")) + list((ROOT / "module-chart/src/main/res").rglob("*.xml"))
    parsed = 0
    resources: dict[tuple[str, str], list[Path]] = defaultdict(list)
    for path in files:
        try:
            tree = ET.parse(path)
            parsed += 1
        except ET.ParseError as exc:
            fail(f"XML parse error: {path.relative_to(ROOT)}: {exc}")
            continue
        rel = path.relative_to(ROOT).as_posix()
        resource_type = path.parent.name
        if resource_type.startswith("values"):
            root = tree.getroot()
            for child in root:
                name = child.attrib.get("name")
                typ = child.attrib.get("type") if child.tag == "item" else child.tag
                if name and typ:
                    resources[(typ, name)].append(path)
    for (typ, name), paths in resources.items():
        unique_paths = sorted({str(x.relative_to(ROOT)) for x in paths})
        if len(unique_paths) > 1:
            # Same resource in different values-* qualifier directories is an intentional
            # Android configuration override; only duplicates inside the same directory are errors.
            dirs = {Path(x).parent.name for x in unique_paths}
            if len(dirs) == len(unique_paths):
                continue
            fail(f"Duplicate resource {typ}/{name}: {', '.join(unique_paths)}")
    return len(files), parsed


def source_files() -> list[Path]:
    return list((APP / "src/main/java").rglob("*.kt")) + list((ROOT / "module-chart/src/main/java").rglob("*.kt"))


def check_versions() -> None:
    app_version = APP / "src/main/java/com/toolbox/allinone/core/AppVersion.kt"
    gradle_file = APP / "build.gradle.kts"
    text_version = app_version.read_text(encoding="utf-8")
    text_gradle = gradle_file.read_text(encoding="utf-8")
    app_name = re.search(r'const\s+val\s+NAME\s*=\s*"([^"]+)"', text_version)
    app_code = re.search(r'const\s+val\s+CODE\s*=\s*(\d+)', text_version)
    gradle_name = re.search(r'versionName\s*=\s*"([^"]+)"', text_gradle)
    gradle_code = re.search(r'versionCode\s*=\s*(\d+)', text_gradle)
    if not all((app_name, app_code, gradle_name, gradle_code)):
        fail("Could not read versionName/versionCode from AppVersion.kt and app/build.gradle.kts")
        return
    if app_name.group(1) != gradle_name.group(1):
        fail(f"Version mismatch: AppVersion.NAME={app_name.group(1)} vs Gradle={gradle_name.group(1)}")
    if app_code.group(1) != gradle_code.group(1):
        fail(f"Version-code mismatch: AppVersion.CODE={app_code.group(1)} vs Gradle={gradle_code.group(1)}")
    if not re.fullmatch(r"\d+(?:\.\d+)+", gradle_name.group(1)):
        fail(f"versionName '{gradle_name.group(1)}' is not a dotted numeric version")


def check_routes(files: list[Path]) -> tuple[int, int]:
    main_screen = APP / "src/main/java/com/toolbox/allinone/ui/MainScreen.kt"
    if not main_screen.exists():
        fail("MainScreen.kt is missing")
        return 0, 0
    text = main_screen.read_text(encoding="utf-8")
    routes_text = (APP / "src/main/java/com/toolbox/allinone/ui/QfRoutes.kt").read_text(encoding="utf-8")
    nav_text = (APP / "src/main/java/com/toolbox/allinone/ui/Navigation.kt").read_text(encoding="utf-8")
    qf_map = dict(re.findall(r'const\s+val\s+(\w+)\s*=\s*"([^"]+)"', routes_text))
    screen_map = dict(re.findall(r'object\s+(\w+)\s*:\s*Screen\("([^"]+)"', nav_text))
    qf_declared_names = set(qf_map)

    # Read the first argument of each composable declaration, including multiline route declarations.
    expressions = re.findall(r'\bcomposable\s*\(\s*(?:route\s*=\s*)?([^,\n)]+)', text)
    resolved_routes: list[tuple[str, str]] = []
    for raw in expressions:
        expr = raw.strip()
        if expr.startswith('"') and expr.endswith('"'):
            route = expr[1:-1]
        elif expr.startswith('QfRoutes.'):
            name = expr.split('.', 1)[1]
            route = qf_map.get(name, "")
            if not route:
                fail(f"MainScreen references QfRoutes.{name}, but no constant is declared")
                route = expr
        elif expr.startswith('Screen.') and expr.endswith('.route'):
            name = expr[len('Screen.'): -len('.route')]
            route = screen_map.get(name, "")
            if not route:
                warn(f"Could not statically resolve composable route expression {expr}")
                route = expr
        else:
            # Parameterized route helpers (FileReaderRoute.pattern, etc.) are verified as unique expressions.
            route = expr
        resolved_routes.append((expr, route))

    counts: dict[str, list[str]] = defaultdict(list)
    for expr, route in resolved_routes:
        counts[route].append(expr)
    duplicates = {route: exprs for route, exprs in counts.items() if route and len(exprs) > 1}
    for route, exprs in duplicates.items():
        fail(f"Duplicate composable destination route '{route}': {'; '.join(exprs)}")

    all_declared = {route for _, route in resolved_routes} | set(qf_map.values()) | set(screen_map.values())
    route_refs: list[str] = []
    for source_path in files:
        source_text = source_path.read_text(encoding="utf-8", errors="replace")
        route_refs.extend(re.findall(r'\bnavigate\s*\(\s*"([^"\n$]+)"', source_text))
    unresolved = sorted({route for route in route_refs if route not in all_declared and not any(x in route for x in ("?", "{", "}"))})
    if unresolved:
        warn("Literal navigation targets to verify (some are destinations declared by shared helpers): " + ", ".join(unresolved[:20]))
    return len(expressions), len(duplicates)


def check_resource_references(files: list[Path]) -> tuple[int, int]:
    names: dict[str, set[str]] = defaultdict(set)
    for values_dir in [APP / "src/main/res/values", ROOT / "module-chart/src/main/res/values"]:
        if not values_dir.exists():
            continue
        for path in values_dir.glob("*.xml"):
            try:
                root = ET.parse(path).getroot()
            except ET.ParseError:
                continue
            for child in root:
                name = child.attrib.get("name")
                typ = child.attrib.get("type") if child.tag == "item" else child.tag
                if name and typ:
                    names[typ].add(name)
    refs_checked = 0
    unresolved: set[str] = set()
    for path in files:
        source = path.read_text(encoding="utf-8", errors="replace")
        # Resource references inside commented-out legacy code are not compiled references.
        source = re.sub(r"/\*.*?\*/", "", source, flags=re.S)
        source = re.sub(r"(?m)//.*$", "", source)
        for typ, name in re.findall(r'R\.(dimen|integer|string|color|drawable|mipmap|bool|array|plurals)\.(\w+)', source):
            refs_checked += 1
            if typ in {"drawable", "mipmap"}:
                resdir = APP / "src/main/res" / ("drawable" if typ == "drawable" else "mipmap")
                if not any(resdir.parent.glob(f"{typ}*/*{name}.*")) and not any((APP / "src/main/res").glob(f"{typ}*/*{name}.*")):
                    unresolved.add(f"{typ}/{name} referenced by {path.relative_to(ROOT)}")
            elif name not in names.get(typ, set()):
                # Generated IDs are beyond values resources (e.g. layout/menu); keep only known scalar types here.
                unresolved.add(f"{typ}/{name} referenced by {path.relative_to(ROOT)}")
    for item in sorted(unresolved):
        fail("Unresolved resource reference: " + item)
    return refs_checked, len(unresolved)


def check_motion_tokens() -> None:
    dimens = ET.parse(APP / "src/main/res/values/dimens.xml").getroot()
    integers = ET.parse(APP / "src/main/res/values/integers.xml").getroot()
    dimen_names = {item.attrib.get("name") for item in dimens}
    integer_names = {item.attrib.get("name") for item in integers}
    required_dimens = {"qf_space_2xs", "qf_space_xs", "qf_space_sm", "qf_space_md", "qf_space_lg", "qf_space_xl", "qf_space_2xl", "qf_page_horizontal_padding", "qf_card_inner_padding", "qf_radius_large"}
    required_integers = {"qf_nav_enter_ms", "qf_nav_exit_ms", "qf_press_ms", "qf_item_enter_ms", "qf_item_stagger_ms", "qf_item_stagger_limit", "qf_success_ms"}
    for item in sorted(required_dimens - dimen_names):
        fail(f"Missing shared dimension token: {item}")
    for item in sorted(required_integers - integer_names):
        fail(f"Missing motion token: {item}")
    all_source = "\n".join(p.read_text(encoding="utf-8", errors="replace") for p in source_files())
    if "MOTION_ENABLED" not in all_source or "LocalMotionEnabled provides motionEnabled" not in all_source:
        fail("Global motion toggle is not wired through ToolboxTheme")



def check_performance_hotspots(files: list[Path]) -> None:
    app_sources = [p for p in files if "app/src/main/java" in p.as_posix()]
    blocking_calls: list[str] = []
    sleep_calls: list[Path] = []
    for path in app_sources:
        source = path.read_text(encoding="utf-8", errors="replace")
        if re.search(r"\brunBlocking\s*\(", source):
            blocking_calls.append(str(path.relative_to(ROOT)))
        if re.search(r"Thread\.sleep\s*\(", source) or re.search(r"SystemClock\.sleep\s*\(", source):
            sleep_calls.append(path)
    if blocking_calls:
        warn("runBlocking usage needs main-thread review: " + ", ".join(blocking_calls[:10]))
    if sleep_calls:
        # The current IR adapter contains a protocol retry gap. Verify all UI sends move this sync call to IO.
        for path in sleep_calls:
            if path.name != "InfraredManager.kt":
                warn(f"Blocking sleep should be reviewed: {path.relative_to(ROOT)}")
        ir_screen = APP / "src/main/java/com/toolbox/allinone/ui/screens/InfraredRemoteScreen.kt"
        source = ir_screen.read_text(encoding="utf-8", errors="replace") if ir_screen.exists() else ""
        direct_transmit = len(re.findall(r"service\.transmitter\.transmit\(", source))
        io_transmit = len(re.findall(r"withContext\(Dispatchers\.IO\)\s*\{\s*service\.transmitter\.transmit\(", source))
        if direct_transmit != io_transmit:
            fail(f"IR transmit calls not fully isolated on IO: {io_transmit}/{direct_transmit}")

def main() -> int:
    xml_count, xml_ok = check_xml()
    files = source_files()
    check_versions()
    routes, duplicate_routes = check_routes(files)
    resource_refs, resource_errors = check_resource_references(files)
    check_motion_tokens()
    check_performance_hotspots(files)

    print("Qingfeng Toolbox — offline static quality gate")
    print(f"XML files parsed: {xml_ok}/{xml_count}")
    print(f"Kotlin source files scanned: {len(files)}")
    print(f"Composable destination declarations inspected: {routes}; duplicate destination routes: {duplicate_routes}")
    print(f"Android resource references inspected: {resource_refs}; unresolved resource references: {resource_errors}")
    print("Performance hotspot scan: runBlocking and synchronous sleep sites checked")
    print(f"Errors: {len(ERRORS)}; warnings: {len(WARNINGS)}")
    for message in ERRORS:
        print("ERROR: " + message)
    for message in WARNINGS:
        print("WARNING: " + message)
    if ERRORS:
        return 1
    print("Static checks passed. This does not replace Android/Kotlin compilation or device testing.")
    return 0

if __name__ == "__main__":
    sys.exit(main())
