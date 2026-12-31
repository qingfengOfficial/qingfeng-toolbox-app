# 清风工具箱 v2.6（R69 持续增强）更新公告记录

> 记录时间：2026-12-22（UTC+8）  
> 版本基线：**versionName 2.6 / versionCode 26（保持 2.6 不变）**  
> 主题：按用户要求直接移植上游源码——ImageToolbox ASCII 字符画与 CryptX 文件隐写

## 一、ASCII 字符画（直接移植 ImageToolbox）

- 上游：`T8RIN/ImageToolbox`（Apache-2.0），文件 `lib/ascii/src/main/java/com/t8rin/ascii/ASCIIConverter.kt`。
- 直接复制到工程 `app/src/main/java/com/t8rin/ascii/ASCIIConverter.kt`，保留原包名 `com.t8rin.ascii`、原版权/许可头与全部转换实现（`convertToAscii`、`convertToAsciiBitmap`、`AsciiMapper`、`Gradient` 8 套字符梯度），不改写算法。
- 新增 `media/AsciiArtScreen.kt`：图片选择（复用 `ImageStegoEngine.loadBitmap` 800 万像素上限）、字号 8–36px、8 套梯度、反相亮度、字符文本 / 字符图像两种输出、复制字符画、保存 TXT、保存 PNG（等宽字体、黑色背景）。生成时按宽度 ≤1200px 采样，避免超大字符矩阵造成卡顿。
- 路由 `QfRoutes.TOOL_ASCII = "tool_ascii"`；工具中心「设计」分类新增「ASCII 字符画」。
- 许可证：`licenses/ImageToolbox-Apache-2.0.txt`、`app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt`；未引入上游其他模块、Gradle 插件或资源。

## 二、文件隐写（直接移植 CryptX）

- 上游：`PersonX-46/CryptX`（MIT），文件 `cryptography/src/main/java/com/example/cryptography/utils/SteganographyUtils.kt`。
- 直接复制到工程 `app/src/main/java/com/example/cryptography/utils/SteganographyUtils.kt`，保留原包名、上游蓝通道 LSB 写入格式（`fileSize` + `fileNameSize` 两个大端 int + UTF-8 文件名 + 文件字节，每像素蓝色通道 1 bit）。
- 标注三处必要安全修复（`QF-PORT-FIX`，写入格式不变）：
  1. `canEmbed` 去掉上游把字节容量再次除以 8 的问题；
  2. 提取前校验文件名长度 ≤512 字节与总长度不超过图片容量，普通图片返回 null 而不是触发负数数组/OOM；
  3. 提取时按位直读像素，不再把整张图所有位装箱进 `List<Int>`；嵌入也改为从字节数组按位读取。
- 新增 `security/FileStegoScreen.kt`：任意文件选择（单文件上限约 976 KB，与 800 万像素封面容量匹配）、文件名显示、容量与所需字节实时校验、封面选图、生成并保存 PNG、从无损 PNG 提取文件名与内容、保存提取文件。文件读取限制在容量范围内，避免一次性读入超大文件。
- 路由 `QfRoutes.FILE_STEGO = "file_stego"`；工具中心「安全」分类新增「文件隐写」。
- 许可证：`licenses/CryptX-MIT.txt`、`app/src/main/assets/licenses/CRYPTX_MIT.txt`。

## 三、公告与文档

- `core/AppVersion.kt` 新增置顶公告 `v2_6_upstream_port_ascii_file_stego_2026_12_22`。
- `README.md` 更新为 R69；`THIRD_PARTY_NOTICES.md` 新增第三十节并记录上游文件、许可证与三处修改。
- 新增本文件与 `reports/ROUND298_R69_UPSTREAM_PORT_20261222.md`。
- 版本号保持 2.6 / versionCode 26 未变；未新增 Gradle 依赖。

## 四、验证与边界

- Release 编译、三 ABI 打包、签名与 DEX 校验见 ROUND298 报告。
- 无真机/模拟器：ASCII 文本朝向/字符密度/导出编码、文件隐写选文件与保存提取结果尚未真机实测；本轮未执行 JVM 单测（4GB 构建机限制）。
- 文件隐写页面只读取 CryptX 格式，与 R67 图片隐写页的文字格式互不通用；LSB 不提供加密，敏感文件需先 AES-256-GCM 加密。