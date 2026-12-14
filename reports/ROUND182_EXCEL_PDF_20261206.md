# Round182：Excel 转 PDF（v2.9.0 / versionCode 53）

日期：2026-12-06
主线：按 Voyage 的效率办公结构，补上 Excel 工作簿到 PDF 的完整工作流，而不是继续增加图片小模式。

## 1. 本轮交付

- 新增 `.xlsx` 读取器：`app/src/main/java/com/toolbox/allinone/filetools/ExcelWorkbook.kt`
- 新增分页与 PDF 渲染器：`app/src/main/java/com/toolbox/allinone/filetools/ExcelPdfEngine.kt`
- 新增完整页面：`app/src/main/java/com/toolbox/allinone/filetools/ExcelPdfScreen.kt`
- 新增路由：`QfRoutes.EXCEL_PDF = "tool_excel_pdf"`
- 入口：
  - 工具中心 → 文件 →「Excel 转 PDF」
  - 文件工具 →「Excel 转 PDF」
- 版本：`2.9.0` / `53`
- 公告：`v2_9_0_round182_excel_pdf_2026_12_06`

## 2. 读取范围

- 只支持 `.xlsx`（OOXML ZIP）。
- 读取 `xl/workbook.xml`、`xl/_rels/workbook.xml.rels`、`xl/sharedStrings.xml`、`xl/styles.xml`、`xl/worksheets/*.xml`。
- 多工作表、共享字符串、inline string、布尔、错误值、数值和日期序列。
- 合并单元格 `mergeCells`，列宽 `cols`，行高 `row/ht`，默认行高 `sheetFormatPr`。
- 常用样式：
  - 字体名称不参与渲染，但字号、粗体、斜体、字色参与。
  - 实色填充。
  - 左/右/上/下边框，thin / medium / thick / hair 映射为线宽。
  - 水平/垂直对齐、自动换行标记。
  - 常用内置数字格式和自定义格式中的 0 / `#,##0` / 百分比 / 货币符号 / 常见日期时间。
- 公式：
  - 优先使用文件缓存值（Excel 保存时通常已有）。
  - 无缓存时只计算算术以及 `SUM / AVERAGE / MIN / MAX / COUNT / COUNTA`。
  - 其他公式按 `=公式` 原样显示，避免显示空白。
- 明确跳过：`.xls`、加密工作簿、宏、图表、图片、批注、透视表、条件格式、迷你图、数据透视缓存。

## 3. 分页与 PDF

- 纸张：A4、Letter；纵向/横向。
- 页边距：6–25 mm。
- 最大缩放：50%–150%；实际缩放同时受页面宽度限制，宽表不会被右侧裁掉。
- 按行分页，可选每页重复首行。
- 可选浅灰网格线；单元格自身边框优先。
- 页眉显示工作表名和「Excel 转 PDF」，页脚显示「第 n / 总页数 页」。
- 预览：96 DPI 位图，支持上一页/下一页。
- 导出：150 DPI 位图逐页写入 PDFBox，JPEG 质量 0.9；单页渲染后立即回收 Bitmap。
- 上限：5000 行 × 100 列、20 万个单元格、300 页；超过时停止并提示。
- 中文策略：使用 Android Canvas 绘制后用图片写入 PDF，避免 PDFBox 标准字体缺 CJK 字形；因此表格文字不可选中、不可检索，这是本轮明确的取舍。

## 4. 界面流程

选择 `.xlsx` → 解析工作簿 → 切换工作表 → 预览第一页 → 调整纸张/方向/边距/缩放/重复首行/网格线 → 预览翻页 → 导出 PDF。

状态覆盖：

- 读取中、读取失败、非 `.xlsx`、加密工作簿、空工作表。
- 预览生成中、预览失败、页数超限。
- 导出中、导出成功（页数与体积）、导出失败。
- 更换工作簿时重置工作表索引和预览页。

## 5. 验证

已执行：

```bash
cd /home/user/Doubao/chats/38458298403296514/src
JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2 ./gradlew :app:compileDebugKotlin \
  --offline --console=plain --no-daemon --max-workers=2 \
  -Dorg.gradle.jvmargs="-Xmx2048m -XX:MaxMetaspaceSize=512m -Dfile.encoding=UTF-8"
```

结果：`:app:compileDebugKotlin` 与 `:app:assembleDebug` 均 `BUILD SUCCESSFUL`。

未执行：模拟器/真机导入真实工作簿、打印店打印机验收。当前结论到 Kotlin 编译和 Debug APK 打包通过；真机上的字体、内存和分页效果仍需用户侧验收。

## 6. 已知边界与下一轮候选

- `.xls` 需要额外 OLE/BIFF 解析，本轮不做。
- 自动行高未实现：显式行高优先，长文本按单元格宽度换行，必要时截断。
- 横向超宽表不做多列拼接，统一缩小到页宽。
- 图表、图片、批注、条件格式不渲染；如需完整还原，需要引入更重的表格渲染库或自建 DrawingML 渲染。
- 下一步候选：
  1. `.xls` / CSV 导入与导出；
  2. Excel 打印区域、分页预览和横向拼接；
  3. 表格转图片/长图；
  4. Voyage 影像线的 `exifedit` / `imageblur` / `imagesplit` 本地能力。

## 7. 文件清单

- `app/src/main/java/com/toolbox/allinone/filetools/ExcelWorkbook.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/ExcelPdfEngine.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/ExcelPdfScreen.kt`
- `app/src/main/java/com/toolbox/allinone/ui/QfRoutes.kt`
- `app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt`
- `app/src/main/java/com/toolbox/allinone/ui/screens/ToolsScreen.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/FileToolsScreen.kt`
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
- `app/build.gradle.kts`
