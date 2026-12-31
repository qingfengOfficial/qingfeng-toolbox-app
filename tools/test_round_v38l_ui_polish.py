#!/usr/bin/env python3
"""Round v38l 静态回归：A 方案界面打磨（自动化顶栏避让、批处理按钮与任务链、Hero 标题、工具工作台 Pager、网盘解析中文预览）。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
SHOT = ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/FeatureTourPart2ScreenshotTest.kt"


def read(rel: str) -> str:
    return (APP / rel).read_text(encoding="utf-8")


checks = []


def check(name: str, cond: bool):
    checks.append((name, bool(cond)))


automation = read("automation/AutomationScreen.kt")
batch = read("filetools/BatchTaskScreen.kt")
file_tools = read("filetools/FileToolsScreen.kt")
feature_ui = read("ui/theme/FeatureUi.kt")
tools = read("ui/screens/ToolsScreen.kt")
shot = SHOT.read_text(encoding="utf-8")
shot1 = (ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/FeatureTourScreenshotTest.kt").read_text(encoding="utf-8")
hans = ROOT / "feature-yunx/src/main/res/values-b+zh+Hans/strings_resolve.xml"
hant = ROOT / "feature-yunx/src/main/res/values-b+zh+Hant/strings_resolve.xml"

# 1. 自动化页消费 Scaffold padding，内容不再压到顶栏下方
check("自动化 LazyColumn 应用 Scaffold padding", "Modifier.fillMaxSize().padding(padding)" in automation)
check("自动化列表顶部保留 8dp 间距", "PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 28.dp)" in automation)

# 2. 批处理页按钮不再相互挤压，保存模板可见
check("批处理保存模板按钮占满整行", 'Text("保存模板")' in batch and 'modifier = Modifier.fillMaxWidth(),\n                        enabled = operations.isNotEmpty()' in batch)
check("批处理加入队列按钮占满整行", 'Text("加入队列并执行")' in batch and 'modifier = Modifier.fillMaxWidth(),\n                        enabled = selectedUris.isNotEmpty()' in batch)
check("批处理按钮不再放在同一 Row 中互相抢宽", "Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {\n                    OutlinedButton(" not in batch)

# 3. 任务链改为全宽步骤卡：序号 + 描述 + 上下移，去掉重复执行顺序清单
check("任务链按操作索引显示执行序号", "val index = operations.indexOf(operation)" in batch and 'Text(\n                                                "${index + 1}"' in batch)
check("任务链步骤卡全宽并带选中描边", "modifier = Modifier.fillMaxWidth(),\n                            shape = RoundedCornerShape(16.dp)" in batch and "BorderStroke(" in batch)
check("任务链支持卡片内上下调整顺序", 'contentDescription = "上移"' in batch and 'contentDescription = "下移"' in batch and "add(index - 1, removeAt(index))" in batch and "add(index + 1, removeAt(index))" in batch)
check("任务链不再使用宽窄不一的 FilterChip 和重复执行顺序块", "FilterChip(" not in batch and 'Text("执行顺序"' not in batch and "ElevatedCard(Modifier.fillMaxWidth())" not in batch)
check("任务链保留至少一个重命名步骤兜底", "operations.filterNot { it == operation }.ifEmpty { listOf(BatchOperation.RENAME) }" in batch)

# 4. FeatureHero 标题允许两行，文件与文档标题缩短
check("FeatureHero 标题允许两行省略", "maxLines = 2," in feature_ui.split("fun FeatureHero")[1].split("fun QfSectionHeader")[0])
check("文件与文档页标题缩短为一行可读", 'title = "文件与文档工作台"' in file_tools and "一个独立的文件与文档工作台" not in file_tools)

# 5. 全部工具页工作台改整卡 Pager + 页码指示 + 流式标签
check("工具工作台使用整卡 HorizontalPager", "HorizontalPager(" in tools and "rememberPagerState(pageCount = { toolBundles.size })" in tools and "pageSpacing = 10.dp" in tools)
check("工具工作台提供胶囊页码指示", "repeat(toolBundles.size) { index ->" in tools and "workbenchPagerState.currentPage == index" in tools and "width = if (selected) 18.dp else 6.dp" in tools)
check("工具工作台卡片不再固定 250dp 半截裁切", "ToolBundleCard(bundle = bundle, onOpen = { route -> navController.navigate(route) })" not in tools and "width(250.dp)" not in tools)
check("工具工作台标签改 FlowRow 换行", "FlowRow(" in tools and "bundle.routes.take(3).forEach { (label, route) ->" in tools and "label = { Text(label, maxLines = 1) }" in tools)

# 6. 网盘解析预览固定简体中文 locale，避免 layoutlib 命中 values-en
check("网盘解析预览固定 zh-rCN", 'name = "网盘解析", widthDp = 390, heightDp = 1200, showBackground = true, locale = "zh-rCN"' in shot)
check("网盘模块补齐 zh-Hans 简体资源，避免 zh-CN 命中 Hant", hans.exists() and "粘贴分享链接或口令，一键解析分享内容" in hans.read_text(encoding="utf-8"))
check("网盘模块 zh-Hant 繁体资源保留", hant.exists() and "貼上分享連結或口令，一鍵解析分享內容" in hant.read_text(encoding="utf-8"))
check("全部工具预览关闭入场动画以避免首帧空白", "CompositionLocalProvider(LocalMotionEnabled provides false)" in shot1)


def main():
    failed = 0
    for name, ok in checks:
        print(("PASS " if ok else "FAIL ") + name)
        if not ok:
            failed += 1
    print(f"\n{len(checks) - failed}/{len(checks)} passed")
    return 1 if failed else 0


if __name__ == "__main__":
    raise SystemExit(main())