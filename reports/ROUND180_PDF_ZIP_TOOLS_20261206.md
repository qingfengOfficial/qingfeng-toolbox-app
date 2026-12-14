# Round180 PDF 进阶：PDF 转图片、拆分打包、提取内嵌图片、移除批注

日期：2026-12-06
版本：2.8.8 / versionCode 51
范围：文件工具 → PDF 工具箱

## 这轮做了什么

Round179 已按 Voyage 的 `PdfToolGroup` 结构把 PDF 工具箱从 4 个操作扩到 12 个。这轮继续补 Voyage 里需要“多文件输出”的 PDF 工具，并统一改成 ZIP 输出，避免连续弹出多个 SAF 保存框。

PDF 工具箱现在有 **16 种操作**，新增 4 个：

| 新工具 | 输出 | 说明 |
| --- | --- | --- |
| PDF 转图片 | ZIP | 按页码范围把每页渲染成 PNG / JPEG / WebP，120/150/200 DPI |
| 拆分打包 | ZIP | 按每份页数分卷，或按 `1-3;4-8;9` 自定义范围拆分 |
| 提取图片 | ZIP | 遍历页面资源，提取内嵌位图，按最小宽度过滤图标 |
| 移除批注 | PDF | 清除全部批注、仅链接、仅注释与标记、仅表单控件 |

## 1. 引擎新增

文件：`app/src/main/java/com/toolbox/allinone/filetools/PdfToolbox.kt`（623 → 791 行）

### PDF 转图片

- `PDFRenderer.renderImageWithDPI(pageIndex, dpi, ImageType.RGB)` 逐页渲染。
- 格式：PNG（无损）、JPEG（质量 92）、WebP（质量 92）。
- ZIP 内部命名 `page_001.png` / `page_002.jpg`，按导出顺序编号。
- `CountingOutputStream` 包住 `ZipOutputStream`，完成后返回 ZIP 实际字节数。
- 不写入相册，不申请 `WRITE_EXTERNAL_STORAGE`，只写用户选择的 ZIP URI。

### 拆分打包

- `EVERY_N`：`(1..pageCount).chunked(pagesPerFile)`，每份按页数分卷。
- `RANGES`：用分号/换行分隔每份页码范围，例如 `1-3;4-8;9`，每段复用 `parsePageSelection`。
- 每份用独立 `PDDocument` 导入页面，直接 `part.save(zip)` 写入 `part_01.pdf`、`part_02.pdf`。
- 最终只生成一个 ZIP，不产生多个输出 URI。

### 提取内嵌图片

- 遍历 `PDPage.resources.xObjectNames`，只处理 `PDImageXObject`。
- 按 `width/height` 过滤小于 64/128/256 px 的图标。
- 用 `System.identityHashCode(cosObject)` 去重，避免同一图片对象重复导出。
- 带透明通道输出 PNG，其余输出 JPEG 92；ZIP 内部路径 `images/p001_01.png`。
- 明确限制：矢量图形、线条、文字不会出现在提取结果里。

### 移除批注

- `ALL`：移除页面上全部 `PDAnnotation`。
- `LINKS`：只移除 `PDAnnotationLink`。
- `MARKUP`：只移除 `PDAnnotationMarkup`。
- `WIDGETS`：只移除 `PDAnnotationWidget`。
- 输出新 PDF，不改原文件；移除表单控件会同时去掉交互。

## 2. 界面新增

文件：`app/src/main/java/com/toolbox/allinone/filetools/PdfToolboxScreen.kt`（1003 → 1199 行）

- 工具分组扩为：
  - 整理页面：合并、拆分打包、提取/删除、页序、旋转、裁剪
  - 转换与标注：图片转 PDF、PDF 转图片、提取图片、页码、水印、移除批注
  - 优化与修复：整页重绘
  - 安全与信息：文档信息、加密、解除密码
- 输出类型跟随工具：
  - ZIP 工具使用 `CreateDocument("application/zip")`，按钮显示“选择输出 ZIP”。
  - PDF 工具继续使用 `CreateDocument("application/pdf")`。
  - 默认文件名按工具生成，ZIP 工具自动带 `.zip` 后缀。
- 新增设置：
  - PDF 转图片：PNG/JPEG/WebP、120/150/200 DPI、导出范围。
  - 拆分打包：按每份页数 / 按自定义范围、页数输入、分号范围输入。
  - 提取图片：最小宽度 64/128/256 px。
  - 移除批注：全部/链接/注释与标记/表单控件。
- 结果条改为区分输出类型：ZIP 工具显示“完成：N 个文件，大小”，PDF 工具显示“完成：N 页，大小”。

## 3. Voyage 对照

Voyage `PdfToolKind` 的 24 个工具中，清风目前落地 16 个入口；其中 `RasterRebuild` 一个入口覆盖 Voyage 的 `Compress` / `Flatten` / `Grayscale` 三种模式：

`Merge`、`Split`、`RemovePages`、`Rotate`、`Rearrange`、`Crop`、`ImagesToPdf`、`PdfToImages`、`ExtractImages`、`PageNumbers`、`Watermark`、`RemoveAnnotations`、`RasterRebuild`（灰度/展平/压缩）、`Protect`、`Unlock`、`Metadata`。

仍未落地：

- `Ocr`：需要 OCR 引擎与文字层写入。
- `Signature`：需要手写画板或签名图片导入与页面放置。
- `Print`：多页合一打印排版。
- `Repair`：损坏文档结构重建。
- `Preview`：连续阅读、搜索、目录与打印。
- `ZipConvert` 的独立入口：当前已由“拆分打包”覆盖。

## 4. 同步修改

- `ui/screens/ToolsScreen.kt`：PDF 描述改为 16 种操作，能力标签更新。
- `filetools/FileToolsScreen.kt`：文件工具页描述同步。
- `core/AppVersion.kt`：2.8.8 / 51，新增 Round180 公告。
- `app/build.gradle.kts`：versionCode 51、versionName 2.8.8。

## 5. 编译与验收

编译命令：

```bash
cd /home/user/Doubao/chats/38458298403296514/src
JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2 ./gradlew :app:compileDebugKotlin \
  --offline --console=plain --no-daemon --max-workers=2 \
  -Dorg.gradle.jvmargs="-Xmx2048m -XX:MaxMetaspaceSize=512m -Dfile.encoding=UTF-8"
```

结果：`BUILD SUCCESSFUL in 3m 11s`，73 tasks（2 executed，71 up-to-date）。

未做：APK 构建、真机 UI/交互验收、真实 PDF 样本回归（加密、损坏、扫描件、超大文件、含透明通道图片）。源码包不是 APK。
