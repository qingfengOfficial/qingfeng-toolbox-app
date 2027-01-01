#!/usr/bin/env python3
"""R109 静态核对：音源改云端获取（清单在云端 / GitHub 加速复用 / 进音乐提醒）。"""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    doc_exists,
    JAVA, MEDIA, ROOT, check, check_brand_free, check_common, brackets_balanced, read,
)

cloud_src = read(MEDIA / "MusicCloudSources.kt")
store_src = read(MEDIA / "MusicSourceStore.kt")
sheet_src = read(MEDIA / "MusicEcosystemSheet.kt")
home_src = read(MEDIA / "MusicHomeScreen.kt")
prompt_src = read(MEDIA / "MusicSourcePrompt.kt")

# 新代码不许出现参考品牌词（老文件豁免）
check_brand_free([MEDIA / "MusicCloudSources.kt", MEDIA / "MusicSourcePrompt.kt"])
for path in [
    MEDIA / "MusicCloudSources.kt",
    MEDIA / "MusicSourcePrompt.kt",
    MEDIA / "MusicEcosystemSheet.kt",
    MEDIA / "MusicHomeScreen.kt",
    MEDIA / "MusicSourceStore.kt",
    JAVA / "core/AppVersion.kt",
    JAVA / "ui/screens/OpenSourceScreen.kt",
]:
    check(brackets_balanced(read(path)), f"{path.name} brackets unbalanced")

# ---- 云端清单模型 ----
for token in [
    "    NOT_INSTALLED,",
    "    INSTALLED,",
    "    OUTDATED,",
    "    LOCAL_NEWER,",
    "data class MusicCloudSource(",
    "val recommended: Boolean = false,",
    # R114 起多了 LOCAL_NEWER（本机版本高于清单时阻止降级），R120 又加了 CONTENT_CHANGED
    # （同版本号内容被换），枚举改成多行声明，这里逐个状态校验而不是比整行文本
    "enum class MusicCloudState {",
    "data class MusicCloudCatalog(",
    "val fromRemote: Boolean,",
    'private const val ID_PREFIX = "lx_cloud_"',
    "val CATALOG_URLS: List<String>",
    # 清单仓库独立于安装包仓库
    "qingfengOfficial/qingfeng-music-sources/main/music-sources.json",
    "val FALLBACK: List<MusicCloudSource>",
    "fun isCloud(sourceId: String): Boolean",
    "fun installedOf(sources: List<LxJsSource>, cloud: MusicCloudSource): LxJsSource?",
    "fun stateOf(sources: List<LxJsSource>, cloud: MusicCloudSource): MusicCloudState",
    "fun summary(sources: List<LxJsSource>, cloud: List<MusicCloudSource>): String",
    # R120 起多了一个可选参 localSha8（本机内容摘要前 8 位），签名不再单行
    "fun statusLabel(",
    "localSha8: String? = null,",
    "fun candidateUrls(source: MusicCloudSource): List<String>",
    # R110 起线路生成统一委托 GithubAccel（探活最快优先），这里只校验委托关系
    "GithubAccel.candidates(url).map { it.url }",
    # 清单本身也走加速层（raw 直连不通时自动换线）；R114 起带 force 参数供强制刷新绕过缓存
    "GithubAccel.orderedUrls(primary, force)",
    "suspend fun orderedUrls(source: MusicCloudSource): List<String>",
    "suspend fun loadCatalog(context: Context): MusicCloudCatalog",
    "suspend fun install(context: Context, cloud: MusicCloudSource): Result<LxJsSource>",
    "suspend fun installRecommended(",
    "MusicSourceStore.parseLxJs(text, url) == null",
    "MusicSourceStore.installRemoteScript(",
    "fun compareVersion(a: String?, b: String?): Int",
    "object MusicSourcePromptPrefs",
    'private const val KEY_SNOOZE_UNTIL = "lx_prompt_snooze_until"',
    "fun snooze(context: Context)",
    "fun isSnoozed(context: Context): Boolean",
]:
    check(token in cloud_src, f"MusicCloudSources.kt missing: {token}")

# 兜底清单只允许存 URL，不允许把脚本字节塞进代码
check("assets/lx_sources" not in cloud_src, "cloud sources must not reference bundled assets")
check(len(re.findall(r"https://", cloud_src)) >= 8, "fallback should carry raw + jsDelivr urls")

# ---- Store：远端安装入口取代内置资产入口 ----
check("fun installRemoteScript(" in store_src, "installRemoteScript missing")
check("installBundledScript" not in store_src and "installBundledMolan" not in store_src,
      "bundled installers must be gone")
check('tag = "云端"' in store_src, "remote source should be tagged 云端")
check("LxRuntime.closeEngine(source.id)" in store_src, "remote update must drop stale engine")
check("MAX_LX_SCRIPT_BYTES" in store_src, "remote install must keep size guard")

# ---- 面板：内置音源分区改为云端音源 ----
for token in [
    "var installingCloudId by remember",
    # R121 起初始态也按日期排序（云端与兜底同一口径），断言保留「初始值来自 FALLBACK」这一点
    "var cloudSources by remember { mutableStateOf(MusicCloudSources.sortedByDate(MusicCloudSources.FALLBACK)) }",
    "LaunchedEffect(Unit) {\n        cloudLoading = true",
    "MusicCloudSources.loadCatalog(context)",
    'Text("云端音源"',
    "MusicCloudSources.summary(lxSources, cloudSources)",
    "CloudSourceCard(",
    "MusicCloudSources.install(context, cloud)",
    # R120 起调用多传本机内容摘要，改为校验「调用点 + 新参」两段
    "MusicCloudSources.statusLabel(",
    "installed?.let { MusicCloudSources.contentSha(it)?.take(8) },",
]:
    check(token in sheet_src, f"MusicEcosystemSheet.kt missing: {token}")
check("MusicBundledSources" not in sheet_src and "BundledSourceCard" not in sheet_src,
      "sheet still references removed bundled sources")

# ---- 进入音乐页的提醒 ----
for token in [
    "fun MusicSourcePromptDialog(",
    # R121 起改「云端清单 + 勾选」：一键 installRecommended 与「一键获取推荐」文案均已移除，
    # 改为断言「真读清单 + 勾选框 + 按勾选逐条安装」这条新链路
    "MusicCloudSources.loadCatalog(context)",
    "Checkbox(",
    "chosen.forEach { source ->",
    "MusicSourcePromptPrefs.snooze(context)",
    "还没有音源脚本",
    "稍后",
]:
    check(token in prompt_src, f"MusicSourcePrompt.kt missing: {token}")
for token in [
    "var showSourcePrompt by rememberSaveable",
    "MusicSourceStore.activeSources(context).isEmpty() && !MusicSourcePromptPrefs.isSnoozed(context)",
    "showSourcePrompt = true",
    "MusicSourcePromptDialog(",
    "onDismiss = { showSourcePrompt = false }",
]:
    check(token in home_src, f"MusicHomeScreen.kt missing: {token}")
# 提醒必须挂在 warmup 同一处，避免二次进入时重复弹
warm = home_src.index("LxRuntime.warmup(context)")
gate = home_src.index("MusicSourceStore.activeSources(context).isEmpty()")
check(abs(gate - warm) < 400, "prompt gate should live next to warmup")

# ---- 本地化资产与旧模型已清理 ----
check(not (ROOT / "app/src/main/assets/lx_sources").exists(), "assets/lx_sources must be removed")
check(not (MEDIA / "MusicBundledSource.kt").exists(), "MusicBundledSource.kt must be removed")
check(not doc_exists("CHANGELOG_v2.6_R108.md"), "R108 changelog should be replaced by R109")
check(not (ROOT / "reports/ROUND338_R108_BUILTIN_SOURCES_20261226.md").exists(),
      "R108 report should be replaced by R109")

# ---- 待发布清单 JSON：字段必须与 parseCatalog 对齐 ----
catalog_path = ROOT / "deploy/music-sources.json"
check(catalog_path.exists(), "deploy/music-sources.json missing")
catalog = json.loads(catalog_path.read_text(encoding="utf-8"))
check(isinstance(catalog.get("sources"), list) and len(catalog["sources"]) == 3,
      "catalog should carry 3 sources")
# R121 起清单多两个字段：added（收录日期，排序用）/ risk（风险标注，UI 红字显示）
allowed = {"id", "name", "version", "author", "license", "platforms", "note", "urls",
           "recommended", "sha256", "added", "risk"}
for item in catalog["sources"]:
    check(set(item) <= allowed, f"catalog item has unknown keys: {set(item) - allowed}")
    check(item["id"].startswith("lx_cloud_"), "catalog id should carry lx_cloud_ prefix")
    check(len(item["urls"]) >= 2 and all(u.startswith("https://") for u in item["urls"]),
          "catalog urls must be https")
    check(any("raw.githubusercontent.com" in u for u in item["urls"]), "catalog needs raw url")
    # R111：清单必须带脚本 sha256（64 位小写十六进制），应用下载后据此校验
    digest = item.get("sha256", "")
    check(isinstance(digest, str) and len(digest) == 64 and digest == digest.lower()
          and all(ch in "0123456789abcdef" for ch in digest),
          f"{item['id']} sha256 must be 64-char lowercase hex")
check(sum(1 for i in catalog["sources"] if i["recommended"]) == 2, "two recommended sources expected")

# ---- 线路顺序镜像：每条 URL 先 6 条加速前缀，再官方直连 ----
updater = read(JAVA / "update/Updater.kt")
mirrors = re.findall(r'UpdateMirror\(\s*"([^"]+)",\s*"([^"]+)"\)', updater)
check(len(mirrors) == 6, f"expected 6 accel mirrors, got {len(mirrors)}")


def candidate_urls(urls):
    out, seen = [], set()
    for url in urls:
        if "githubusercontent.com" in url or "github.com/" in url:
            for _label, prefix in mirrors:
                cand = prefix + url
                if cand not in seen:
                    seen.add(cand)
                    out.append(cand)
        if url not in seen:
            seen.add(url)
            out.append(url)
    return out


urls = catalog["sources"][0]["urls"]
cands = candidate_urls(urls)
# 第一条是 raw（走 6 条加速），第二条是 jsDelivr（原样）→ 6 + 1 + 1 = 8
check(len(cands) == 8, f"expected 8 candidates (6 mirrors + raw + jsDelivr), got {len(cands)}")
check(cands[0].startswith("https://gh-proxy.org/"), "first candidate must be gh-proxy.org prefix")
check(cands[5].startswith("https://ghproxy.net/"), "sixth candidate must be ghproxy.net prefix")
check(cands[6] == urls[0], "raw url must follow its mirror block")
check(cands[-1] == urls[1] and "jsdelivr" in cands[-1], "jsDelivr url must stay untouched at the tail")
# 非 GitHub 地址（jsDelivr）不应被加速前缀污染
check(candidate_urls(["https://cdn.jsdelivr.net/gh/a/b@main/x.js"]) ==
      ["https://cdn.jsdelivr.net/gh/a/b@main/x.js"], "jsDelivr url must stay untouched")

# ---- 版本比较镜像（与 Kotlin compareVersion 同约定）----
def compare(a, b):
    def parts(raw):
        raw = (raw or "").strip().lstrip("vV").split("-")[0]
        return [int(re.match(r"\d*", seg).group() or 0) for seg in raw.split(".")]
    left, right = parts(a), parts(b)
    for i in range(max(len(left), len(right))):
        l = left[i] if i < len(left) else 0
        r = right[i] if i < len(right) else 0
        if l != r:
            return -1 if l < r else 1
    return 0


check(compare("2.3.0", "2.4.0") < 0, "2.3.0 < 2.4.0")
check(compare("v4.0.2", "4.0.2") == 0, "v prefix should be ignored")
check(compare("2.4.0", "2.4.0-beta") == 0, "suffix should be ignored")
check(compare("4.0.2", "4.0") > 0, "missing segment counts as 0")

check_common(
    "R109", "v2_6_music_cloud_sources_r109_2026_12_26", "v2_6_music_search_r107_2026_12_26",
    "ANNOUNCEMENT_BODY_2026_12_26_R109", "ANNOUNCEMENT_BODY_2026_12_26_R107",
    "R109 音源云端获取（清单在云端 / GitHub 加速 / 不随包内置）",
    "R107 Voyage 1.1.5 音乐搜索增强（资料库中 / 全部平台 / 相关搜索）",
    "R109 增强（音源改为云端获取 / GitHub 加速 / 进音乐提醒）", "R107 增强（Voyage 1.1.5 音乐搜索增强 / 资料库中与全部平台）",
    "CHANGELOG_v2.6_R109.md", "reports/ROUND339_R109_CLOUD_SOURCES_20261226.md",
    "qingfeng-toolbox-r109-cloud-sources.md",
    ["音乐", "云端", "MusicCloudSources.kt", "MusicSourcePrompt.kt", "assets/lx_sources", "125 项",
     "2.6 / versionCode 26", "未运行 Gradle"],
    ["MusicCloudSources.kt", "ACCEL_MIRRORS", "gh-proxy", "jsDelivr", "原始地址", "固定 id"],
    ["CHANGELOG_v2.6_R109.md", "ROUND339_R109_CLOUD_SOURCES_20261226.md", "MusicCloudSources.kt",
     "MusicSourcePrompt.kt", "125 项", "未编译", "assets/lx_sources"],
    ["R109", "云端", "MusicCloudSources.kt", "MusicSourcePrompt.kt", "ACCEL_MIRRORS", "未运行 Gradle",
     "125 项", "assets/lx_sources"],
    ["ROUND339", "R109", "MusicCloudSources.kt", "ACCEL_MIRRORS", "未运行 Gradle", "125 项",
     "music-sources.json"],
)
print("PASS R109: 云端音源静态核对")
