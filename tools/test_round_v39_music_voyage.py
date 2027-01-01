#!/usr/bin/env python3
"""Round v39 静态回归：音乐 Voyage 视觉统一、播放页/发现页增强与真实组件预览。"""
from pathlib import Path
import hashlib

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
SRC = ROOT / "app/src/screenshotTestDebug/reference/com/toolbox/allinone/ui/preview/MusicVoyageShowcaseScreenshotTestKt"
ALBUM = ROOT.parent / "界面设计图-v2.6"

checks = []


def check(name, cond):
    checks.append((name, bool(cond)))


def read(rel):
    return (APP / rel).read_text(encoding="utf-8")


comp = read("media/MusicVoyageComponents.kt")
ui = read("media/MusicVoyageUi.kt")
ed = read("media/MusicEditorialUi.kt")
cover = read("media/SongCoverImage.kt")
mini = read("media/MediaMiniPlayer.kt")
mine = read("media/MusicMineScreen.kt")
home = read("media/MusicHomeScreen.kt")
pl = read("media/PlaylistScreen.kt")
cloud = read("media/MusicCloudScreen.kt")
player = read("media/MediaPlayerScreen.kt")
disc = read("media/MusicDiscoverScreen.kt")
preview = (ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/MusicVoyageShowcaseScreenshotTest.kt").read_text(encoding="utf-8")
gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")

# ---- 共享组件库 ----
for name in [
    "MusicVoyageCoverArt", "MusicVoyageHaloIcon", "MusicVoyageSectionHeader",
    "MusicVoyageTrackRow", "MusicVoyageVinylDisc",
    "MusicVoyageAlbumSleeve", "MusicVoyageControlDeck", "MusicVoyageActionDock",
    "MusicVoyageProfileHeader", "MusicVoyageStatStrip", "MusicVoyageEntryGroup",
    "MusicVoyagePlaylistCard", "MusicVoyageEmptyState", "MusicVoyagePrimaryButton",
]:
    check(f"共享组件 {name}", f"fun {name}(" in comp)

# ---- 缺省封面艺术 ----
check("无封面 Voyage 走 MusicVoyageCoverArt 兜底", "MusicVoyageCoverArt(" in cover and "else if (voyage)" in cover)
check("SongCoverImage 支持 corner 参数", "corner: Dp = 10.dp" in cover and "val coverShape = RoundedCornerShape(corner)" in cover)
check("预览模式跳过封面网络协程", "LocalInspectionMode.current" in cover)

# ---- 发现页编辑感 ----
check("Hero 大封面 18dp 圆角", "corner = 18.dp" in ui)
check("Hero 移除封面底部 SIDE A 叠字", "SIDE A · 01" not in ui)
check("刊头版次签/引语/账簿统计", "EVENING EDITION" in ui and "poem: String" in ui and "MusicVoyageMasthead(" in ui)
check("分区标题不写死编号（避免动态顺序错位）", '"COLLECTION"' in ui and 'DAILY NOTES' in ed and '"CHARTS"' in ed and "· 02" not in ui and "· 03" not in ed)
check("每日推荐/榜单统一 SectionHeader 与叠层封面", "MusicVoyageSectionHeader(" in ed and "MusicVoyageCoverArt(" in ed)
check("发现页歌曲行 Voyage 走统一行", "MusicVoyageTrackRow(" in disc)
check("骨架屏 Voyage 化", "DiscoverListSkeleton" in disc)

# ---- 迷你播放器 ----
check("暖纸迷你播放器保留全主题统一播放条", "MusicVoyageMiniPlayer(" not in mini and "onCollapseToBall" in mini and "miniSwipeModifier" in mini)

# ---- 我的页 ----
check("我的页 Voyage 分支含资料卡/统计/分组", all(t in mine for t in ["MusicVoyageProfileHeader(", "MusicVoyageStatStrip(", "MusicVoyageEntryGroup("]))
check("我的页统计与入口可点击", "onOpenLocal" in mine and "onOpenLocal" in home)

# ---- 歌单与收藏 ----
check("歌单列表 Voyage 分支完整", all(t in pl for t in ["MusicVoyageSectionHeader(", "MusicVoyagePlaylistCard(", "MusicVoyagePrimaryButton(", "MusicVoyageEmptyState("]))
check("收藏页 Voyage 标题/空态/行", "COLLECTION · 收藏夹" in cloud and "MusicVoyageEmptyState(" in cloud)

# ---- 播放页 ----
check("播放页接入唱片/封套/控制岛/操作坞", all(t in player for t in ["MusicVoyageVinylDisc(", "MusicVoyageAlbumSleeve(", "MusicVoyageControlDeck(", "MusicVoyageActionDock(", "MusicVoyageCoverArt("]))
check("播放页缺省封面 seed 含歌手", '"${state.title}|${state.artist}"' in player)

# ---- 预览脚手架 ----
check("预览关闭动效保证布局稳定", "CompositionLocalProvider(LocalMotionEnabled provides false)" in preview)
check("六个预览用例齐全", preview.count("@PreviewTest") == 6 and all(t in preview for t in ["音乐首页Voyage", "音乐播放页Voyage", "音乐我的Voyage", "音乐歌单Voyage", "音乐歌单空态Voyage", "音乐收藏Voyage"]))
_home_prev = preview[preview.index("fun MusicVoyageHomeShowcaseScreenshot"):preview.index("fun MusicVoyagePlayerShowcaseScreenshot")]
check("首页预览顺序对齐真实发现页且无重复标题", _home_prev.index("MusicDailyShelf(") < _home_prev.index("MusicChartShelf(") < _home_prev.index("MusicVoyagePlaylistShelf(") and _home_prev.count("MusicVoyagePlaylistShelf(") == 1 and _home_prev.count("MusicVoyageSectionHeader(") == 1)
check("播放页预览垂直居中且统一 seed", "heightDp = 844" in preview and 'seed = "晨雾里的海|林屿"' in preview and "verticalArrangement = Arrangement.Center" in preview)

# ---- 版本冻结 ----
check("版本保持 2.6 / 26 未升版", 'versionName = "2.6"' in gradle and "versionCode = 26" in gradle)

# ---- 图册产物与索引一致 ----
album_names = ["75-音乐首页.png", "76-音乐播放页.png", "77-音乐我的.png", "78-音乐歌单.png", "79-音乐歌单空态.png", "80-音乐收藏.png"]
idx = (ALBUM / "索引.txt").read_text(encoding="utf-8")
for n in album_names:
    p = ALBUM / n
    ok = p.exists() and p.stat().st_size > 200_000
    if ok:
        b = p.read_bytes()
        h = hashlib.sha256(b).hexdigest()[:12]
        ok = f"{n}\t{len(b)} bytes\t{h}" in idx
    check(f"图册产物及索引 {n}", ok)

failed = [n for n, ok in checks if not ok]
for i, (n, ok) in enumerate(checks, 1):
    print(f"[{'PASS' if ok else 'FAIL'}] {i:02d} {n}")
print(f"\n{len(checks) - len(failed)}/{len(checks)} passed")
raise SystemExit(1 if failed else 0)
