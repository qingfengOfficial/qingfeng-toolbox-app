# Round168：PDF 工具箱

日期：2026-12-06  
版本：2.7.2 / versionCode 40（源码，未编译）  
状态：源码已写入，未运行 Gradle、未出 APK

## 1. 这轮做了什么

新增独立的 PDF 工具箱，不再只把 PDF 当作“能预览/能转换的文件”：

- 多文件合并：按选择顺序合并，支持上移/下移调整顺序。
- 提取 / 删除页面：输入 `1-3,5,8-` 这类页码范围，可保留选中页或删除选中页。
- 页面旋转：对指定页批量旋转 90 / 180 / 270 度。
- 标准密码加密：权限密码必填，打开密码可留空；128 位 PDFBox 标准加密。
- 全部通过 SAF 选择输入和输出位置，不联网、不写应用私有中间文件。

## 2. 文件

- 新增 `app/src/main/java/com/toolbox/allinone/filetools/PdfToolbox.kt`
  - `merge()` / `extract()` / `rotate()` / `encrypt()`
  - `parsePageSelection()`：1-based、支持范围/逗号/顿号/空格、重复去重、越界拒绝。
- 新增 `app/src/main/java/com/toolbox/allinone/filetools/PdfToolboxScreen.kt`
  - 模式切换、输入列表排序/移除、页码设置、旋转角度、密码输入、输出选择、状态提示。
- 修改 `ui/QfRoutes.kt`：新增 `PDF_TOOLBOX = "tool_pdf"`。
- 修改 `ui/MainScreen.kt`：注册 `PdfToolboxScreen`。
- 修改 `ui/screens/ToolsScreen.kt`：工具中心新增「PDF 工具箱」目录项。
- 修改 `filetools/FileToolsScreen.kt`：文件工具页和快捷操作条新增 PDF 入口。

## 3. 验证

已做：

- `PdfToolbox.kt` 用 Kotlin 2.2.20 + Android 36 `android.jar` + `pdfbox-android 2.0.27` 的 `classes.jar` 独立编译通过。
- `parsePageSelection` JVM smoke 4 组通过：`1-3,5,8-`、重复去重、`-2`、越界拒绝。
- PDFBox JVM smoke：两份单页 PDF 合并为 2 页；加密后以空打开密码重新加载仍为 2 页。
- 路由、工具目录、文件工具入口静态检查。

未做：

- 未运行 Android Gradle 全工程编译，未生成 APK。
- 未在真机上验收 SAF 输出、PDFBox 大文件内存和 Compose 页面。
- 未实现 PDF 压缩、签名、批注、PDF/A；本轮只做合并/提取/旋转/加密。
- 已加密的输入 PDF 会提示先解除密码，未做“输入密码后直接处理”。

## 4. 下一步

按 Round167 审议顺序继续：

1. 图片工具箱：裁剪、旋转、缩放、压缩、PNG/JPG/WebP、拼图、证件照。
2. 网络诊断：多目标 Ping、DNS、TCP 端口连通性。
3. 再评估 API 调试器、TOTP 和阅读换源。

## 5. 已知技术债

- `AppVersion.kt` 仍为 `2.3/5`，Gradle 为 `2.7.2/40`；关于页和诊断页版本显示不一致，下一轮开工前应统一。
- PDF 压缩暂未实现，不要把它宣传成“压缩 PDF”；当前“加密”只支持新建密码，不支持解密已有密码文件。
