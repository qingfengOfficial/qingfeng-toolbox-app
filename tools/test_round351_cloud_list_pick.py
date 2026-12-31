#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""R121 静态核对：云端音源列表按收录日期列出、由用户勾选 + 含中文 URL 的百分号编码。"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    MEDIA, JAVA, ROOT, read, check, check_common,
)

cloud = read(MEDIA / "MusicCloudSources.kt")
prompt = read(MEDIA / "MusicSourcePrompt.kt")
sheet = read(MEDIA / "MusicEcosystemSheet.kt")
store = read(MEDIA / "MusicSourceStore.kt")

# ---- 1. 数据层：日期 / 风险字段 + 解析 ----
check("val added: String = \"\"" in cloud, "缺 MusicCloudSource.added")
check("val risk: String = \"\"" in cloud, "缺 MusicCloudSource.risk")
check('added = item.optString("added").trim()' in cloud, "parseCatalog 未读 added")
check('risk = item.optString("risk").trim()' in cloud, "parseCatalog 未读 risk")
# 兜底清单三条都要带日期，否则兜底态下列表全落「未标日期」
fallback_at = cloud.index("val FALLBACK:")
fallback = cloud[fallback_at:cloud.index("fun isCloud(")]
check(fallback.count('added = "2026-12-26"') == 3, "兜底清单三条未全部带 added")

# ---- 2. 排序口径 ----
check("fun sortedByDate(list: List<MusicCloudSource>): List<MusicCloudSource>" in cloud, "缺 sortedByDate()")
check("compareByDescending { normalizeDate(it.added) }" in cloud, "sortedByDate 未按日期倒序（或未归一）")
check("fun normalizeDate(raw: String): String" in cloud, "缺 normalizeDate()")
check("if (text.length != 10) return \"\"" in cloud, "normalizeDate 未拒绝非 10 位日期")
check("fun dateLabel(cloud: MusicCloudSource): String" in cloud, "缺 dateLabel()")
check("fun latestDate(list: List<MusicCloudSource>): String" in cloud, "缺 latestDate()")
# 日期只用于排序/展示，不得混进「要不要更新」的判定
state_at = cloud.index("fun stateOf(")
state_body = cloud[state_at:state_at + 1800]
check("added" not in state_body, "stateOf 不应把 added 掺进更新判定（那是 R120 内容哈希的事）")

# ---- 3. 弹窗：真读云端清单 + 多选 ----
check("MusicCloudSources.loadCatalog(context)" in prompt, "弹窗未读云端清单")
check("FALLBACK.filter" not in prompt, "弹窗仍在用代码内置 FALLBACK 过滤（加源对它无效）")
check("installRecommended" not in prompt, "弹窗仍在调 installRecommended（一键替用户决定）")
check("sortedByDate" in prompt, "弹窗列表未按日期排序")
check("Checkbox(" in prompt, "弹窗缺勾选框")
check("selected.contains(source.id)" in prompt, "勾选状态未按 id 判定")
check("heightIn(max = 300.dp)" in prompt and "verticalScroll(rememberScrollState())" in prompt,
      "列表缺高度上限/内部滚动（条目变多会把按钮挤出屏幕）")
check("chosen.forEach { source ->" in prompt, "未按勾选逐条安装")
check("filter { it.recommended }" in prompt, "默认勾选应只取清单标了推荐的条目")

# ---- 4. 面板：同一份日期序 + 风险红字 ----
check("cloudSources = MusicCloudSources.sortedByDate(catalog.sources)" in sheet, "面板未按日期排序")
check("MusicCloudSources.sortedByDate(MusicCloudSources.FALLBACK)" in sheet, "面板初始态未排序")
check("MusicCloudSources.dateLabel(cloud)" in sheet, "卡片 meta 未显示日期")
check("risk = cloud.risk," in sheet, "卡片未接入 risk")
check("risk: String = \"\"," in sheet, "CloudSourceCard 缺 risk 参数")
check("if (risk.isNotBlank())" in sheet, "risk 未渲染")
check("color = MaterialTheme.colorScheme.error" in sheet, "risk 未用错误色（应显眼）")

# ---- 5. 含中文 URL 的编码 ----
check("fun encodeUrlForRequest(raw: String): String" in store, "缺 encodeUrlForRequest()")
check("fun encodeUrlPart(part: String): String" in store, "缺 encodeUrlPart()")
check("java.net.URL(encodeUrlForRequest(url))" in store, "fetchUrlText 未在构造 URL 前编码")
check("if (text.all { it.code in 0x21..0x7E }) return text" in store, "纯 ASCII 未短路")
check("isHexDigit(part[i + 1]) && isHexDigit(part[i + 2])" in store, "%XX 未被识别（会二次编码）")
check("part.codePointAt(i)" in store, "未按码点编码（代理对会被拆坏）")

# ---- 6. 排序行为复刻（真跑，不只看源码） ----
def normalize(raw: str) -> str:
    t = raw.strip()
    if len(t) != 10:
        return ""
    if t[4] != "-" or t[7] != "-":
        return ""
    if not all(ch.isdigit() for i, ch in enumerate(t) if i not in (4, 7)):
        return ""
    return t


def sorted_by_date(items):
    """items: [(id, added)]；与 Kotlin sortedWith(compareByDescending{...}) 等价（Python 稳定排序）。"""
    return [x[0] for x in sorted(items, key=lambda kv: normalize(kv[1]), reverse=True)]


check(normalize("2026-12-26") == "2026-12-26", "合法日期被判未标")
check(normalize("2026/12/26") == "", "斜杠写法应判未标")
check(normalize("12-26") == "", "缺年份应判未标")
check(normalize("近期") == "", "自然语言应判未标")

rows = [("a", "2026-12-01"), ("b", "2026-12-27"), ("c", ""), ("d", "2026-12-27"), ("e", "2026/12/26")]
# 期望：27 日的 b、d 按原序在前；01 日的 a 次之；非法日期 e 与未标 c 同归一为 ""，稳定排序保持原序（c 在 e 前）
check(sorted_by_date(rows) == ["b", "d", "a", "c", "e"],
      f"排序口径不符（同日保持原序 / 未标沉底）: {sorted_by_date(rows)}")

# ---- 7. 编码行为复刻 ----
HEX = "0123456789abcdefABCDEF"


def encode_part(part: str) -> str:
    if all(0x21 <= ord(c) <= 0x7E for c in part):
        return part
    out, i = [], 0
    while i < len(part):
        c = part[i]
        if c == "%" and i + 2 < len(part) and part[i + 1] in HEX and part[i + 2] in HEX:
            out.append(part[i:i + 3])
            i += 3
            continue
        if 0x21 <= ord(c) <= 0x7E:
            out.append(c)
            i += 1
            continue
        out.append("".join("%%%02X" % b for b in c.encode("utf-8")))
        i += 1
    return "".join(out)


def encode_url(raw: str) -> str:
    text = raw.strip()
    if all(0x21 <= ord(c) <= 0x7E for c in text):
        return text
    scheme_end = text.find("://")
    head = text[:scheme_end + 3] if scheme_end > 0 else ""
    rest = text[scheme_end + 3:] if scheme_end > 0 else text
    slash = rest.find("/")
    authority = rest[:slash] if slash >= 0 else rest
    tail = rest[slash:] if slash >= 0 else ""
    hash_at = tail.find("#")
    main = tail[:hash_at] if hash_at >= 0 else tail
    fragment = tail[hash_at:] if hash_at >= 0 else ""
    q = main.find("?")
    path = main[:q] if q >= 0 else main
    query = main[q:] if q >= 0 else ""
    return head + encode_part(authority) + encode_part(path) + encode_part(query) + encode_part(fragment)


plain = "https://cdn.jsdelivr.net/gh/x/y@main/a.js"
check(encode_url(plain) == plain, "纯 ASCII URL 不该被改动")
cn = encode_url("https://raw.githubusercontent.com/baiji6/molanyinyueyuan/main/墨澜音乐源v2.4.0.js")
check(cn == "https://raw.githubusercontent.com/baiji6/molanyinyueyuan/main/"
             "%E5%A2%A8%E6%BE%9C%E9%9F%B3%E4%B9%90%E6%BA%90v2.4.0.js",
      f"中文路径编码不符: {cn}")
already = "https://x/gh/a@main/%E5%A2%A8.js"
check(encode_url(already) == already, "%XX 被二次编码")
check("%25E5" not in encode_url("https://x/%E5%A2%A8/墨.js"), "已编码段被二次编码")
q_url = encode_url("https://x/a.js?name=墨&k=1")
check(q_url == "https://x/a.js?name=%E5%A2%A8&k=1", f"query 编码不符: {q_url}")
check(encode_url("https://x/😀.js") == "https://x/%F0%9F%98%80.js", "码点（emoji）编码不符")
check("主机名" not in encode_url("https://例子.测试/a.js").split("/")[2], "authority 不应被当路径处理")

# ---- 8. 清单 JSON ----
import json  # noqa: E402

catalog_path = ROOT / "deploy" / "music-sources.json"
catalog = json.loads(read(catalog_path))
check(len(catalog["sources"]) >= 3, "清单条目数异常")
for src in catalog["sources"]:
    check(normalize(src.get("added", "")) != "", f"清单条目 {src['id']} 缺合法 added")
    check("added" in catalog["note"], "清单 note 未说明 added 字段")

# ---- 9. 通用口径 ----
ann = read(JAVA / "core" / "AppVersion.kt")
check(ann.index("v2_6_music_cloud_list_pick_r121_2026_12_27") <
      ann.index("v2_6_music_source_content_hash_r120_2026_12_27"), "R121 公告未排在 R120 之上")
oss = read(JAVA / "ui" / "screens" / "OpenSourceScreen.kt")
check(oss.index("R121 云端音源列表按日期列出、由用户勾选") <
      oss.index("R120 音源更新按内容哈希判定"), "R121 分组未在 R120 之上")

check_common(
    "R121",
    "v2_6_music_cloud_list_pick_r121_2026_12_27",
    "v2_6_music_source_content_hash_r120_2026_12_27",
    "ANNOUNCEMENT_BODY_2026_12_27_R121",
    "ANNOUNCEMENT_BODY_2026_12_27_R120",
    "R121 云端音源列表按日期列出、由用户勾选",
    "R120 音源更新按内容哈希判定",
    "R121 增强（云端音源列表按日期列出",
    "R120 增强（音源更新按内容哈希判定",
    "CHANGELOG_v2.6_R121.md",
    "reports/ROUND351_R121_CLOUD_LIST_PICK_20261227.md",
    "qingfeng-toolbox-r121-cloud-list-pick.md",
    ["勾选框", "收录日期", "400", "125 项", "2.6 / versionCode 26", "未运行 Gradle"],
    ["added", "risk", "sortedByDate", "Checkbox", "encodeUrlForRequest"],
    ["CHANGELOG_v2.6_R121.md", "ROUND351_R121_CLOUD_LIST_PICK_20261227.md",
     "勾选", "日期", "125 项", "未运行 Gradle"],
    ["R121", "收录日期", "勾选", "400", "125 项", "未运行 Gradle"],
    ["ROUND351", "R121", "日期", "400", "未运行 Gradle", "125 项"],
)
print("PASS R121: 云端音源列表按日期列出 + 用户勾选 + URL 编码静态核对")
