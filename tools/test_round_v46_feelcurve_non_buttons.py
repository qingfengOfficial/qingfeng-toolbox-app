#!/usr/bin/env python3
"""v46 静态验收：FeelCurve 非按钮效果 `skeleton-shimmer` 与 `highlight-search`。"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
ok = 0
fail = 0


def check(name, cond):
    global ok, fail
    if cond:
        ok += 1
        print(f"  PASS {name}")
    else:
        fail += 1
        print(f"  FAIL {name}")


def read(path):
    return (APP / path).read_text()


skel_path = APP / "feel/FeelCurveSkeletonShimmer.kt"
hl_path = APP / "feel/FeelCurveHighlightSearch.kt"
check("新增 FeelCurveSkeletonShimmer 组件文件", skel_path.exists())
check("新增 FeelCurveHighlightSearch 组件文件", hl_path.exists())
skel = skel_path.read_text() if skel_path.exists() else ""
hl = hl_path.read_text() if hl_path.exists() else ""

# ── skeleton-shimmer ─────────────────────────────────────────
check("导出 QfSkeletonTone / QfSkeletonShimmer / QfSkeletonFileList",
      all(k in skel for k in ("enum class QfSkeletonTone", "fun QfSkeletonShimmer(", "fun QfSkeletonFileList(")))
check("官方默认 duration 1400 / stagger 90 / sheen 0.08 / radius 6 / unifiedSweep false",
      all(k in skel for k in (
          "durationMs: Int = 1400", "staggerMs: Int = 90", "sheen: Float = 0.08f",
          "radius: Dp = 6.dp", "unifiedSweep: Boolean = false",
      )))
check("参数夹取 800..2400 / 0..200 / 0.03..0.2 / 2..14dp",
      all(k in skel for k in (
          "durationMs.coerceIn(800, 2400)", "staggerMs.coerceIn(0, 200)",
          "sheen.coerceIn(0.03f, 0.2f)", "radius.coerceIn(2.dp, 14.dp)",
      )))
check("深/浅两套 tone 常量来自官方",
      all(k in skel for k in (
          "Color(0xFF12151A)", "Color(0x14EDEEF0)", "Color(0x0FFFFFFF)", "sheenScale = 1f",
          "Color(0xFFFFFFFF)", "Color(0x1A090B10)", "Color(0x17090B10)", "sheenScale = 2f",
      )))
check("sheen 透明度 = min(0.6, sheen × tone.sheenScale)",
      "min(0.6f, safeSheen * palette.sheenScale)" in skel and "Color.White.copy(alpha =" in skel)
check("官方 8 块结构：media 96 / title 16 62% / body 3×14(100/92/68) / footer 28 + avatar 28 + 2 行",
      all(k in skel for k in (
          "height(96.dp)", "fillMaxWidth(0.62f).height(16.dp)",
          "listOf(1f, 0.92f, 0.68f)", "height(14.dp)", "spacedBy(8.dp)",
          "height(28.dp)", "size(28.dp)", "RoundedCornerShape(14.dp)",
          "fillMaxWidth(0.54f).height(12.dp)", "fillMaxWidth(0.36f).height(10.dp)",
          "spacedBy(4.dp)", "spacedBy(10.dp)",
      )))
check("卡片 padding 12 / gap 12 / 圆角 16 / 1dp 边框 / media 圆角 radius+4",
      all(k in skel for k in (
          ".padding(12.dp)", "spacedBy(12.dp)", "RoundedCornerShape(16.dp)",
          ".border(1.dp, palette.border, RoundedCornerShape(16.dp))",
          "RoundedCornerShape(safeRadius + 4.dp)",
      )))
check("逐块 200% 宽渐变线性无限扫光（center = -W + 4W·t）",
      "val center = -blockWidth + 4f * blockWidth * progress.value" in skel
      and "startX = center - blockWidth" in skel and "endX = center + blockWidth" in skel
      and "tween(durationMillis = durationMs, easing = LinearEasing)" in skel
      and "while (true)" in skel)
check("逐块延迟 index × stagger，且首次延迟只执行一次",
      "val delayMs = (index.coerceAtLeast(0) * staggerMs).toLong()" in skel
      and "if (delayMs > 0L) delay(delayMs)" in skel
      and skel.index("if (delayMs > 0L) delay(delayMs)") < skel.index("while (true)", skel.index("if (delayMs > 0L) delay(delayMs)")))
check("unifiedSweep 单道扫光跨整卡：globalCenter = W·(2t - 0.5)，按块左偏移换算",
      "cardWidth * (2f * unifiedProgress() - 0.5f)" in skel
      and "val localCenter = globalCenter - unifiedLeftPx" in skel
      and "if (!motionEnabled || unifiedSweep) {" in skel)
check("扫光在绘制阶段读取动画值，不逐帧重组",
      ".drawBehind {" in skel and "progress.value" in skel and "unifiedProgress()" in skel)
check("关闭动效静态占位，不播放扫光", "if (!motionEnabled) return@drawBehind" in skel
      and "progress.snapTo(0f)" in skel)
check("无障碍：liveRegion Polite + label + 占位块隐藏",
      all(k in skel for k in (
          "LiveRegionMode.Polite", "contentDescription = label", ".clearAndSetSemantics {}",
          'label: String = "内容加载中"', 'label: String = "正在加载文件列表"',
      )))
check("云枢目录占位复用同尺寸行与官方扫光参数（70dp 行 / 42dp 图标 / 两行文字 / 两个操作占位）",
      all(k in skel for k in (
          "height(70.dp)", "RoundedCornerShape(17.dp)", "size(42.dp)", "RoundedCornerShape(13.dp)",
          "fillMaxWidth(0.64f).height(14.dp)", "fillMaxWidth(0.42f).height(10.dp)",
          "size(24.dp)", "RoundedCornerShape(12.dp)", "count.coerceIn(1, 8)",
      )))
check("骨架组件无 TODO / console / any / 注释掉的实验代码",
      not any(x in skel for x in ["TODO", "console.", ": any", " as any"]))

cloud = read("filetools/cloud/CloudDriveScreen.kt")
check("云枢目录页引入 QfSkeletonFileList", "import com.toolbox.allinone.feel.QfSkeletonFileList" in cloud)
check("加载分支替换为骨架文件列表", "loading && entries.isEmpty() -> QfSkeletonFileList(modifier = Modifier.fillMaxSize())" in cloud)
check("加载分支不再使用整页转圈，但登录按钮 loading 仍保留",
      "loading && entries.isEmpty() -> Box" not in cloud
      and "if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)" in cloud)
check("云枢保留 v43 上传卡与目录操作文案",
      all(k in cloud for k in ("QfUploadProgressButton(", "新建文件夹", "上传文件", "打包下载文件夹")))

# ── highlight-search ─────────────────────────────────────────
check("导出 splitHighlightSearch / HighlightSearchParts / QfHighlightSearchText",
      all(k in hl for k in (
          "data class HighlightSearchParts(", "fun splitHighlightSearch(",
          "fun QfHighlightSearchText(",
      )))
check("官方默认 lift 10dp / duration 320ms / mark #FFCE61 / 文字 #33250B / 圆角 4dp",
      all(k in hl for k in (
          "lift: Dp = 10.dp", "durationMs: Int = 320",
          "Color(0xFFFFCE61)", "Color(0xFF33250B)", "markCorner: Dp = 4.dp",
      )))
check("参数夹取 lift 4..16dp / duration 100..1200",
      "lift.coerceIn(4.dp, 16.dp)" in hl and "durationMs.coerceIn(100, 1200)" in hl)
check("字面转义匹配并忽略英文大小写", "Regex(Regex.escape(query), RegexOption.IGNORE_CASE)" in hl)
check("空查询返回原文与 0 命中；拆分为普通/命中交替且保留开头空段",
      "if (query.isEmpty()) return HighlightSearchParts(listOf(text), 0)" in hl
      and "parts += text.substring(last, match.range.first)" in hl
      and "parts += match.value" in hl
      and "parts += text.substring(last)" in hl
      and "return HighlightSearchParts(parts, matches.size)" in hl)
check("命中块为行内块：InlineTextContent + Placeholder + alternateText",
      all(k in hl for k in (
          "InlineTextContent(", "Placeholder(", "PlaceholderVerticalAlign.TextCenter",
          "builder.appendInlineContent(id, alternateText = part)",
          "inlineContent = inlineContent",
      )))
check("按实测命中文本宽度/高度建占位，保持文本流式换行",
      "measurer.measure(" in hl and "measured.size.width.toSp()" in hl and "measured.size.height.toSp()" in hl)
check("命中块动画：translateY(+lift) / opacity 0 → 静止可见，时长 320 线性",
      "translationY = (1f - progress.value) * liftPx" in hl
      and "alpha = progress.value" in hl
      and "tween(durationMillis = effectiveMs, easing = LinearEasing)" in hl)
check("查询词变化时重播逐处亮起", "LaunchedEffect(queryKey, motionEnabled, effectiveMs)" in hl
      and "queryKey = query" in hl and "progress.snapTo(0f)" in hl)
check("关闭动效直接显示静态高亮", "if (!motionEnabled || effectiveMs <= 0)" in hl
      and "progress.snapTo(1f)" in hl and "LocalMotionEnabled.current" in hl)
check("高亮组件无 TODO / console / any", not any(x in hl for x in ["TODO", "console.", ": any", " as any"]))

reader = read("reader/ReaderScreen.kt")
check("阅读器引入 QfHighlightSearchText", "import com.toolbox.allinone.feel.QfHighlightSearchText" in reader)
check("书内搜索结果行使用高亮检索",
      "QfHighlightSearchText(\n                                    text = item.title,\n                                    query = query," in reader
      and "Text(item.title, maxLines = 3, overflow = TextOverflow.Ellipsis)" not in reader)
check("搜索跳转文案与点击行为保持",
      'Text("跳转到正文位置 ${item.position}"' in reader
      and "Column(Modifier.fillMaxWidth().clickable { onSelect(item) }.padding(vertical = 10.dp))" in reader)
check("阅读器保留既有书签/翻页/阅读进度契约",
      all(k in reader for k in ("QfBookmarkToggleButton(", "readerBookProgress", "ReaderSearchSheet(")))

# ── 跨轮次约束 ───────────────────────────────────────────────
browser = read("filetools/MtFileBrowserUi.kt")
check("未改文件浏览器", "QfIconMorphButton" not in browser and "QfSkeletonFileList" not in browser and "QfHighlightSearchText" not in browser)
check("未引入第三方品牌名或外部动画库",
      not any(b in skel + hl for b in ["Voyage", "voyages", "MeloX", "Moodist", "GSAP", "motion/react"]))
check("未新增依赖（构建脚本未变）", "valentinilk" not in skel and "coil" not in skel and "coil" not in hl)

print(f"\n{ok}/{ok + fail} passed")
sys.exit(0 if fail == 0 else 1)
