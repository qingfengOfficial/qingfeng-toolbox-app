#!/usr/bin/env python3
"""R102 静态核对：平台账号与歌单（music_account_* 81 条）。"""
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
BRAND_WORDS = ["Voyage", "彩云", "Open-Meteo", "国家预警", "MeloX", "Moodist"]


def read(p: Path) -> str:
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


def check_brand_free(paths):
    for path in paths:
        src = read(path)
        for word in BRAND_WORDS:
            check(word not in src, f"{path.name} contains reference brand word: {word}")


def count_tools(src: str) -> int:
    return src[src.index("val toolItems = listOf("):src.index("data class ToolBundle")].count("ToolItem(")


def check_common(round_tag, ann_id, prev_ann_id, body_marker, prev_body_marker,
                 group_title, prev_group_title, readme_heading, prev_readme_heading,
                 changelog_name, report_name, experience_name,
                 ann_needles, oss_needles, readme_needles, changelog_needles, report_needles):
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
        check((ROOT / name).exists(), f"missing {round_tag} doc: {name}")
    exp = Path("/home/user/.doubao/agent_mode/workspace/experience") / experience_name
    check(exp.exists(), f"missing {round_tag} experience file")
    changelog = read(ROOT / changelog_name)
    for needle in changelog_needles:
        check(needle in changelog, f"{changelog_name} missing: {needle}")
    report = read(ROOT / report_name)
    for needle in report_needles:
        check(needle in report, f"{report_name} missing: {needle}")

META = 'music_account'
VOYAGE = voyage_strings()
keys = {k: v for k, v in VOYAGE.items() if k.startswith(META + "_")}
check(len(keys) == 81, f"Voyage should have 81 music_account_* strings, got {len(keys)}")
text_file = MEDIA / "MusicAccountText.kt"
text_map = const_map(text_file)
check(len(text_map) == 81, f"MusicAccountText.kt should define 81 constants, got {len(text_map)}")
for full_key, value in keys.items():
    suffix = full_key[len(META) + 1:]
    ident = expected_ident(suffix)
    expected_value = value

    check(ident in text_map, f"MusicAccountText.kt missing constant {ident} for {full_key}")
    check(text_map[ident] == expected_value, f"{ident} mismatch: {text_map[ident]!r} != {expected_value!r}")

new_files = [
    MEDIA / "MusicAccountText.kt", MEDIA / "MusicAccount.kt", MEDIA / "MusicAccountSheet.kt",

]
check_brand_free(new_files)
for path in new_files:
    check(brackets_balanced(read(path)), f"{path.name} brackets unbalanced")

model_src = read(MEDIA / "MusicAccount.kt")
sheet_src = read(MEDIA / "MusicAccountSheet.kt")
for token in ['data class MusicAccountMethod(', 'data class CookieParseResult(', 'data class MusicAccountVerifyState(', 'object MusicAccountRules', 'const val METHOD_WEB_ID = "web"', 'const val METHOD_COOKIE_ID = "cookie"', 'fun errorMessage(raw: String?): String', 'MusicAccountText.ERROR_QR_BLOCKED', 'MusicAccountText.ERROR_NO_SESSION', 'fun methods(platform: MusicAccountPlatform)', 'fun supportedMethods(platform: MusicAccountPlatform)', 'fun qrHint(methodId: String)', 'fun qrStateText(code: Int)', 'fun verifyHint(phone: String)', 'fun verifyResend(seconds: Int)', 'fun verifyUpHint(', 'fun signedInToast(name: String)', 'fun importProgress(done: Int, total: Int)', 'fun importDone(count: Int)', 'fun importFailed(name: String)', 'fun hostAllowed(', 'fun hasLoginMarker(', 'fun parseCookieInput(raw: String, platform: MusicAccountPlatform)', 'cookies.txt', 'JSONObject(text)', 'JSONArray(text)', '#HttpOnly_', 'fun redactCookie(cookie: String)', 'fun verifyStatusLabel(status: String)', 'fun signedOutState(platformId: String)', 'fun stateSummary(state: MusicAccountVerifyState?)', 'object MusicAccountStore', 'private const val PREFS = "qf_music_account"', 'fun states(context: Context): Map<String, MusicAccountVerifyState>', 'fun state(context: Context, platform: MusicAccountPlatform)', 'fun saveState(', 'fun preferredMethod(', 'fun preferredMethods(', 'fun savePreferredMethod(', 'object MusicAccountController', 'forceRefreshProfile(context, platform)', 'MusicAccountRepository.saveCookies(', 'MusicAccountRepository.logout(context, platform)', 'MusicAccountRules.parseCookieInput(raw, platform)', 'fun errorText(error: Throwable?)', 'fun latestErrorText(raw: String?)']:
    check(token in model_src, f"MusicAccount.kt missing: {token}")
for token in ['fun MusicAccountSheet(', 'MusicAccountRepository.isLoggedIn(context, it)', 'MusicAccountStore.states(context)', 'MusicAccountController.verify(context, platform)', 'MusicAccountController.logout(context, platform)', 'MusicAccountController.importCookies(context, platform, cookieInput)', 'MusicAccountStore.savePreferredMethod(', 'MusicAccountRules.supportedMethods(platform)', 'MusicAccountRules.qrHint(preferred)', 'MusicAccountRules.errorMessage(err)', 'MusicAccountText.VERIFY', 'MusicAccountText.COOKIE_SUBMIT', 'MusicAccountText.SIGN_OUT_CONFIRM', 'MusicAccountText.ERROR_UNSUPPORTED', 'OutlinedTextField(', 'ModalBottomSheet(']:
    check(token in sheet_src, f"MusicAccountSheet.kt missing: {token}")
for path_name, needle in [('MusicAccountCenterSheet.kt', 'var showAccountTools by remember { mutableStateOf(false) }'), ('MusicAccountCenterSheet.kt', 'MusicAccountText.TITLE + " · " + MusicAccountText.VERIFY + " / " + MusicAccountText.METHOD_COOKIE'), ('MusicAccountCenterSheet.kt', 'showAccountTools = true'), ('MusicAccountCenterSheet.kt', 'MusicAccountSheet(\n            onDismiss = { showAccountTools = false }')]:
    check(needle in read(MEDIA / path_name), f"{path_name} missing wiring: {needle}")

check_common(
    'R102', 'v2_6_music_account_r102_2026_12_25', 'v2_6_music_lx_r101_2026_12_25',
    'ANNOUNCEMENT_BODY_2026_12_25_R102', 'ANNOUNCEMENT_BODY_2026_12_25_R101',
    'R102 Voyage 1.1.5 平台账号工具（核实登录 / Cookie 导入 / 错误映射）', 'R101 Voyage 1.1.5 自定义音源检测（优选模式 / 握手矩阵 / 运行日志）',
    'R102 增强（Voyage 1.1.5 平台账号工具 / 核实登录与 Cookie 导入）', 'R101 增强（Voyage 1.1.5 自定义音源检测 / 优选模式与运行日志）',
    'CHANGELOG_v2.6_R102.md', 'reports/ROUND332_R102_VOYAGE_MUSIC_ACCOUNT_20261225.md', 'qingfeng-toolbox-r102-music-account.md',
    ['平台账号工具', 'music_account_*', '81 条', 'MusicAccount.kt', 'MusicAccountSheet.kt', 'MusicAccountCenterSheet', '125 项', '2.6 / versionCode 26', '未运行 Gradle', '扫码', '未接入', '资料接口', 'Keystore'], ['music_account_*', '81 条', 'MusicAccount.kt', 'MusicAccountSheet.kt', 'MusicAccountCenterSheet', 'cookies.txt', 'Keystore', '未新增依赖/权限/Service/资产', '未接入参考在线接口'], ['CHANGELOG_v2.6_R102.md', 'ROUND332_R102_VOYAGE_MUSIC_ACCOUNT_20261225.md', 'MusicAccount.kt', 'MusicAccountSheet.kt', '125 项', '未编译', '扫码', 'Cookie'],
    ['R102', 'music_account_*', 'MusicAccount.kt', 'MusicAccountStore', 'MusicAccountController', 'MusicAccountSheet.kt', 'MusicAccountCenterSheet', '未运行 Gradle', '81 条', '125 项', '扫码', 'cookies.txt'], ['ROUND332', 'R102', 'music_account_*', '81 条', '未运行 Gradle', '125 项', '扫码', 'Cookie'],
)
print("PASS " + 'R102' + ": music_account_* 81 条静态核对")
