# Round179 PDF 工具箱：按 Voyage 的 PdfToolsEngine / PdfToolGroup 结构重做

日期：2026-12-06
版本：2.8.7 / versionCode 50
范围：文件工具 → PDF 工具箱

## 这轮做了什么

上一轮把 6 个轻工具页做深，这轮按 Voyage 1.0.17 APK 的 PDF 模块结构重做清风 PDF 工具箱：

- Voyage 的 `PdfToolKind` 共 24 个工具，分 5 组：查看与转换、页面整理、标注与签署、优化与修复、安全与信息。
- 清风原来只有 4 个操作：合并、提取/删除、旋转、加密，页面只是「选文件 + 选输出 + 一个按钮」。
- 本轮扩展到 12 个操作，并按 APK 的四组结构组织：整理页面、转换与标注、优化与修复、安全与信息。

## 1. 引擎：PdfToolbox.kt

文件：`app/src/main/java/com/toolbox/allinone/filetools/PdfToolbox.kt`（176 → 623 行）

新增/保留能力：

| 操作 | 说明 |
| --- | --- |
| `merge` | 多 PDF 按列表顺序合并 |
| `extract` | 按 `1-3,5,8-` 页码保留或删除页面 |
| `rearrange` | 按 `3,1,2,4-` 重建页序，未列出的页面丢弃 |
| `rotate` | 指定页面 90/180/270 度 |
| `crop` | 按毫米裁掉四边，只改 CropBox |
| `imagesToPdf` | 多图按顺序生成 PDF，A4/Letter/原图比例，适应/铺满裁切/拉伸 |
| `addPageNumbers` | `{n}` / `{total}` 格式，六种位置，起始页与字号 |
| `addWatermark` | 文字、不透明度、字号、水平/±45°、平铺、页码范围 |
| `rasterize` | 整页重绘：灰度 / 展平 / 压缩，120/150/200 DPI |
| `readMetadata` | 标题、作者、主题、关键词、创建/修改时间、生成器、页数 |
| `updateMetadata` | 修改标题、作者、主题、关键词 |
| `encrypt` | 128 位标准加密，打印/复制/修改权限开关 |
| `unlock` | 去掉打开密码与权限限制，保存无保护副本 |

实现细节：

- 所有 PDF 解析走 `PDDocument.load(InputStream)` / `PDDocument.load(InputStream, password)`，加密文件可以输入原密码继续处理。
- 页码和水印不依赖 PDF 内置字体：先用 Android Canvas 把文字栅格化成透明 Bitmap，再用 `LosslessFactory` 嵌入。这样中文不会因为设备缺 CJK 字体变成方框。
- 图片转 PDF 先做 `inJustDecodeBounds` 采样，单张长边压到 2800 px 以内；按 A4/Letter 或原图比例建立页面，三种摆放模式分别处理 contain、cover 裁剪和拉伸。
- 整页重绘用 PDFBox Android 的 `PDFRenderer.renderImageWithDPI` 直接返回 Android Bitmap；灰度用 `ImageType.GRAY`，展平用无损，压缩用 `JPEGFactory` 质量 0.78。
- 裁剪只改 `CropBox`，原页面内容不删除；边距过大导致页面小于 36pt 时拒绝执行。
- 所有操作仍在 `Dispatchers.IO` 完成，只读写 SAF 选择的文件，不联网、不落中间文件。

## 2. 界面：PdfToolboxScreen.kt

文件：`app/src/main/java/com/toolbox/allinone/filetools/PdfToolboxScreen.kt`（约 550 → 1003 行）

- 工具选择改为 4 个分组、每行横向滚动的 FilterChip，和 Voyage 的 `PdfToolGroup` 分组一致。
- 输入区区分「输入 PDF」和「输入图片」；合并/图片模式支持上移、下移、删除；PDF 单文件模式只取第一个并明确提示。
- 处理设置随工具动态切换：
  - 合并：列表顺序说明。
  - 提取：页码/范围、保留/删除选中页。
  - 调整页序：新页序输入与「未列出页面会丢弃」提示。
  - 旋转：页码范围、90/180/270。
  - 裁剪：上/下/左/右毫米输入。
  - 图片转 PDF：纸张、摆放方式、图片顺序。
  - 页码：格式、`{n}`/`第 {n} 页`/`{n} / {total}` 快捷、六种位置、起始页、字号、范围。
  - 水印：文字、不透明度滑杆、字号、水平/±45°、平铺开关、范围。
  - 整页重绘：灰度/展平/压缩、DPI、文字变图片提示。
  - 文档信息：读取按钮、页数/大小/加密状态、创建/修改时间、生成器、四个可编辑字段。
  - 加密：权限密码、打开密码、打印/复制/修改开关。
  - 解除密码：原密码输入与副本说明。
- 除合并、图片转 PDF、加密外，统一显示「PDF 打开密码（未加密留空）」，避免加密文件必须先另存。
- 输出仍用 `CreateDocument("application/pdf")`，默认文件名按工具区分，不覆盖原文件。
- 结果条显示页数与输出大小；失败显示具体原因（密码错误、页码越界、边距过大等）。

## 3. Voyage 对照与剩余差距

已按 APK 结构落地的 12 项：合并、提取、调整页序、旋转、裁剪、图片转 PDF、页码、水印、整页重绘、文档信息、加密、解除密码。

Voyage `PdfToolKind` 还有以下工具未在本轮落地：

- `PdfToImages`：PDF 转 PNG/JPEG/WebP，需要目录选择和多文件输出。
- `Ocr`：文字识别并叠加可搜索文字层，需要 OCR 引擎。
- `ExtractImages`：提取文档内嵌原图，需要遍历 `PDResources` 并处理多种滤镜。
- `ZipConvert` / `Split`：按页数拆分多份并打包 ZIP，需要目录输出和 ZIP 写入。
- `Print`：多页合一打印排版。
- `Signature`：手写/导入签名并放到页面。
- `RemoveAnnotations`：按类型清除链接、注释与标记。
- `Repair`：重建损坏文档结构。
- `Preview`：连续阅读、搜索、目录与打印。

这些不是本轮遗漏的“按钮”，而是需要独立输出模型或额外引擎的能力；后续继续按 APK 补。

## 4. 同步修改

- `ui/screens/ToolsScreen.kt`：PDF 工具箱描述改为 12 种操作，徽标从「新」改为「加强」。
- `filetools/FileToolsScreen.kt`：文件工具页 PDF 描述同步。
- `core/AppVersion.kt`：2.8.7 / 50，新增 Round179 公告。
- `app/build.gradle.kts`：versionCode 50、versionName 2.8.7。

## 5. 编译与验收

编译命令：

```bash
cd /home/user/Doubao/chats/38458298403296514/src
JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2 ./gradlew :app:compileDebugKotlin \
  --offline --console=plain --no-daemon --max-workers=2 \
  -Dorg.gradle.jvmargs="-Xmx2048m -XX:MaxMetaspaceSize=512m -Dfile.encoding=UTF-8"
```

结果：`BUILD SUCCESSFUL`，73 tasks。首次加入 11 项时 3m 9s，加入整页重绘后 5m 10s；均为 Kotlin 编译，未构建 APK。

未做：APK 构建、真机 UI/交互验收、真实 PDF 样本回归（加密、损坏、扫描件、超大文件）。源码包不是 APK。
