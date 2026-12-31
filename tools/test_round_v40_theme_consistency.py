#!/usr/bin/env python3
"""Round v40 静态回归：四套音乐主题（暖纸/原生/液态玻璃/iOS）共用同一信息排版，仅样式按主题切换。"""
from pathlib import Path
import hashlib

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
checks = []


def check(name, cond):
    checks.append((name, bool(cond)))


def read(rel):
    return (APP / rel).read_text(encoding="utf-8")


comp = read("media/MusicVoyageComponents.kt")
ui = read("media/MusicVoyageUi.kt")
ed = read("media/MusicEditorialUi.kt")
disc = read("media/MusicDiscoverScreen.kt")
mine = read("media/MusicMineScreen.kt")
pl = read("media/PlaylistScreen.kt")
cloud = read("media/MusicCloudScreen.kt")
player = read("media/MediaPlayerScreen.kt")
gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")

# ---- 主题自适应令牌 ----
for fn in ["musicUiInk", "musicUiMuted", "musicUiAccent", "musicUiOnAccent", "musicUiCard", "musicUiLine", "musicUiDisplayFamily"]:
    check(f"存在主题令牌 {fn}", f"internal fun {fn}(" in comp)
check("令牌按 isVoyage 分流 Voyage / MaterialTheme", "if (MusicThemeState.isVoyage())" in comp and "MaterialTheme.colorScheme.onSurface" in comp and "MaterialTheme.colorScheme.primary" in comp)
check("非 Voyage 卡片保持透明约定", "else Color.Transparent" in comp[comp.index("internal fun musicUiCard"):comp.index("internal fun musicUiLine")])
check("非 Voyage 使用默认字体", "else FontFamily.Default" in comp[comp.index("internal fun musicUiDisplayFamily"):comp.index("internal fun musicUiDisplayFamily") + 220])

# ---- 共享组件不再把 Voyage 色硬编码进主体样式（保留 Voyage 分支） ----
def region(text, start_tok, end_tok):
    a = text.find(start_tok)
    b = text.find(end_tok, a + 1) if a >= 0 else -1
    return text[a:b] if a >= 0 and b > a else ""


sec = region(comp, "fun MusicVoyageSectionHeader(", "// ───────────────────────── 歌曲行")
for tok in ["MusicVoyage.accent(dark)", "MusicVoyage.ink(dark)", "MusicVoyage.DisplayFamily"]:
    check(f"SectionHeader 去除硬编码 {tok}", tok not in sec)
check("SectionHeader 使用自适应令牌", "musicUiAccent(dark)" in sec and "musicUiInk(dark)" in sec and "musicUiDisplayFamily()" in sec)

prof = region(comp, "fun MusicVoyageProfileHeader(", "data class MusicVoyageStat")
check("ProfileHeader 使用主题令牌", "musicUiCard(" in prof and "musicUiAccent(dark)" in prof and "musicUiLine(dark)" in prof)
check("ProfileHeader 头像非 Voyage 走 Material 渐变", "MaterialTheme.colorScheme.primary" in prof and "MaterialTheme.colorScheme.tertiary" in prof)
stats = region(comp, "fun MusicVoyageStatStrip(", "data class MusicVoyageEntry")
check("StatStrip 使用主题令牌", all(t in stats for t in ["musicUiCard(", "musicUiLine(dark)", "musicUiAccent(dark)", "musicUiInk(dark)"]))
group = region(comp, "fun MusicVoyageEntryGroup(", "fun MusicVoyagePlaylistCard(")
check("EntryGroup 使用主题令牌", all(t in group for t in ["musicUiAccent(dark)", "musicUiCard(", "musicUiLine(dark)", "musicUiInk(dark)"]))
pcard = region(comp, "fun MusicVoyagePlaylistCard(", "fun MusicVoyageEmptyState(")
check("PlaylistCard 非 Voyage 用主题色图标而非 Voyage 封面艺术", "if (voyage)" in pcard and "MusicVoyageCoverArt(" in pcard and "Icons.Default.QueueMusic" in pcard and "musicUiCard(" in pcard)
empty = region(comp, "fun MusicVoyageEmptyState(", "fun MusicVoyagePrimaryButton(")
check("EmptyState 使用主题令牌", "musicUiAccent(dark)" in empty and "musicUiInk(dark)" in empty and "musicUiMuted(dark)" in empty)
btn = comp[comp.index("fun MusicVoyagePrimaryButton("):]
check("PrimaryButton 非 Voyage 用主题主色", "MaterialTheme.colorScheme.primary" in btn and "musicUiOnAccent()" in btn)

# ---- 刊头 / 主推 / 歌单架 / 每日推荐 / 榜单 ----
mh = region(ui, "fun MusicVoyageMasthead(", "fun VoyageStat(")
check("Masthead 使用主题令牌", "musicUiAccent(dark)" in mh and "musicUiInk(dark)" in mh and "musicUiCard(" in mh and "musicUiDisplayFamily()" in mh)
hero = region(ui, "fun MusicVoyageHero(", "fun MusicVoyagePlaylistShelf(")
check("Hero 非 Voyage 走主题渐变与 onSurface 文本", "val voyage = MusicThemeState.isVoyage()" in hero and "MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)" in hero and "MaterialTheme.colorScheme.onSurface" in hero)
shelf = region(ui, "fun MusicVoyagePlaylistShelf(", "private fun voyageCount")
check("歌单架使用主题令牌", "musicUiCard(" in shelf and "musicUiLine(dark)" in shelf and "musicUiInk(dark)" in shelf and "musicUiDisplayFamily()" in shelf)
check("歌单架播放角标非 Voyage 用主题主色", "MaterialTheme.colorScheme.primary" in shelf and "MaterialTheme.colorScheme.onPrimary" in shelf)
daily = region(ed, "fun MusicDailyShelf(", "fun MusicChartShelf(")
check("DailyShelf 使用主题令牌", "musicUiCard(" in daily and "musicUiInk(dark)" in daily and "musicUiAccent(dark)" in daily and "if (voyage)" in daily)
chart = region(ed, "fun MusicChartShelf(", "fun PlaylistDetailHero(")
check("ChartShelf 使用主题令牌与主题徽标", "musicUiCard(" in chart and "musicUiDisplayFamily()" in chart and "MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)" in chart)

# ---- 发现页：四主题同序 ----
check("发现页不再为 Voyage 单独分支刊头/主推", "if (MusicThemeState.isVoyage()) {\n                                    MusicVoyageMasthead" not in disc and "Spacer(Modifier.height(6.dp))" not in disc)
check("发现页所有主题显示 Masthead", disc.count("MusicVoyageMasthead(") >= 2 and "songLabel = \"热歌\"" in disc and "songLabel = \"本榜\"" in disc)
check("发现页所有主题显示 Hero 主推", "MusicVoyageHero(" in disc and "if (channel == 0 && heroSong != null)" in disc)
check("发现页所有主题使用 ChartShelf（不再回退 ToplistSection）", "MusicChartShelf(" in disc and "ToplistSection(toplists, navController)" not in disc)
check("发现页所有主题使用 PlaylistShelf 且位于热歌榜之前", "if (channel == 0 && playlists.isNotEmpty()) {\n                                item {\n                                    MusicVoyagePlaylistShelf(" in disc and disc.index("MusicVoyagePlaylistShelf(") < disc.index('SectionHeader("热歌榜"'))
check("纵向歌单列表只保留给歌单频道避免重复", "if (channel == 3 && playlists.isNotEmpty())" in disc)
check("发现页顺序：每日推荐→排行榜→歌单架→热歌榜→新歌速递", disc.index("MusicDailyShelf(") < disc.index("MusicChartShelf(") < disc.index("MusicVoyagePlaylistShelf(") < disc.index('SectionHeader("热歌榜"') < disc.index('SectionHeader("新歌速递"'))

# ---- 我的页：统一结构 ----
check("我的页无 Voyage 分支巨块", "if (voyageUI)" not in mine and "else LazyColumn" not in mine)
check("我的页统一 资料卡→统计→健康→两组入口", mine.index("MusicVoyageProfileHeader(") < mine.index("MusicVoyageStatStrip(") < mine.index("MusicSourceHealthCard(") < mine.index("LIBRARY · 音乐功能") < mine.index("PREFERENCES · 设置"))
check("我的页两组入口均为 MusicVoyageEntryGroup", mine.count("MusicVoyageEntryGroup(") == 2)
check("我的页统计三项可点击跳转", all(t in mine for t in ["onOpenFavorites()", "LOCAL_PLAYLISTS", "onOpenLocal()"]))

# ---- 歌单页：统一结构 ----
check("歌单页无 Voyage/Scaffold 双分支", "if (MusicThemeState.isVoyage())" not in pl and "} else Scaffold(" not in pl)
check("歌单页统一 顶栏→分区标题→卡片/空态→新建按钮", all(t in pl for t in ["MusicVoyageSectionHeader(", "MusicVoyagePlaylistCard(", "MusicVoyageEmptyState(", "MusicVoyagePrimaryButton("]))
check("歌单页顶栏/返回/标题使用主题令牌", "musicUiLine(dark)" in pl and "musicUiInk(dark)" in pl and "musicUiAccent(dark)" in pl)

# ---- 收藏页：统一结构 ----
check("收藏页无 Voyage 双分支", "if (voyage)" not in cloud and "val voyage =" not in cloud)
check("收藏页统一 引题+大标题+播放全部", "COLLECTION · 收藏夹" in cloud and "MusicVoyagePrimaryButton(" in cloud and "musicUiDisplayFamily()" in cloud)
check("收藏页空态/搜索无结果统一 EmptyState", cloud.count("MusicVoyageEmptyState(") >= 2)
check("收藏页歌曲行统一主题令牌", "musicUiCard(dark, if (dark) 0.90f else 0.80f)" in cloud and "musicUiAccent(dark)" in cloud and "musicUiMuted(dark)" in cloud)

# ---- 播放页：信息顺序本已一致 ----
voyage_block = region(player, "if (voyageAudio) {", "} else {\n    Spacer(Modifier.height(8.dp))")
non_block = region(player, "} else {\n    Spacer(Modifier.height(8.dp))", "    }\n    Spacer(Modifier.height(6.dp))")
check("播放页 Voyage 分支含 封面→标题→进度/播控→歌词/定时/队列/更多", all(t in voyage_block for t in ["MusicVoyageControlDeck(", "MusicVoyageActionDock(", '"歌词"', '"更多"', "onToggleFavorite"]))
check("播放页非 Voyage 分支含同一组信息", all(t in non_block for t in ["AudioProgressSlider(", "FeelPlayButton(", '"歌词"', '"定时', '"队列', '"更多"', "BurstStar("]))
check("播放页两条分支共用封面舞台与标题元信息", "MusicVoyageVinylDisc(" in player and "MusicVoyageAlbumSleeve(" in player and "state.title.ifBlank" in player and "metaChips" in player)

# ---- 图册产物与索引一致 ----
ALBUM = ROOT.parent / "界面设计图-v2.6"
idx = (ALBUM / "索引.txt").read_text(encoding="utf-8")
for n in ["81-原生主题-发现页排版.png", "82-iOS主题-我的歌单排版.png"]:
    fp = ALBUM / n
    ok = fp.exists() and fp.stat().st_size > 200_000
    if ok:
        b = fp.read_bytes()
        ok = f"{n}\t{len(b)} bytes\t{hashlib.sha256(b).hexdigest()[:12]}" in idx
    check(f"图册一致性预览及索引 {n}", ok)

# ---- 版本冻结 ----
check("版本保持 2.6 / 26 未升版", 'versionName = "2.6"' in gradle and "versionCode = 26" in gradle)

failed = [n for n, ok in checks if not ok]
for i, (n, ok) in enumerate(checks, 1):
    print(f"[{'PASS' if ok else 'FAIL'}] {i:02d} {n}")
print(f"\n{len(checks) - len(failed)}/{len(checks)} passed")
raise SystemExit(1 if failed else 0)
