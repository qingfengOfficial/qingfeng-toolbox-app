# Round169：图片工具箱

日期：2026-12-06  
版本：2.7.2 / versionCode 40（源码，未编译 APK）  
状态：源码已写入；本地 Compose 编译检查通过，未运行 Gradle 全工程编译、未出 APK

## 1. 这轮做了什么

新增图片工具箱，把原来分散在格式转换、批量任务里的图片能力收成一个独立工作台：

- 裁剪：按 1:1 / 4:3 / 3:4 / 16:9 / 1 寸 / 2 寸比例居中裁剪，可左右、上下微调裁剪窗口。
- 旋转：0 / 90 / 180 / 270 度，支持水平镜像。
- 缩放：10%–200% 保持宽高比缩放，超过 100% 明确提示不会增加细节。
- 压缩 / 格式转换：JPEG、PNG、WebP；JPEG / WebP 可调质量，PNG 无损。
- 拼图：最多 4 张，横向、纵向、网格三种排列，白底等大单元格，可调间距。
- EXIF 方向：读取手机照片的 EXIF 方向并先旋转到正确方向，再进行裁剪/缩放。
- 全部通过 SAF 选择输入和输出，不联网、不写应用私有中间文件。

## 2. 文件

- 新增 `app/src/main/java/com/toolbox/allinone/filetools/ImageToolbox.kt`
  - `process()`：解码、EXIF 方向修正、裁剪、旋转/镜像、缩放、拼图、编码。
  - `readMeta()`：读取源图尺寸并处理 EXIF 旋转后的宽高。
  - `plannedSize()`：与处理流程一致的输出尺寸预估。
  - 安全上限：单图 12MP / 8192px；拼图每张 4MP / 2400px，画布 8192px 内。
- 新增 `app/src/main/java/com/toolbox/allinone/filetools/ImageToolboxScreen.kt`
  - 模式切换、缩略图选择/移除、参数卡、输出格式/质量、SAF 保存与状态提示。
- 修改 `ui/QfRoutes.kt`：新增 `IMAGE_TOOLBOX = "tool_image"`。
- 修改 `ui/MainScreen.kt`：注册 `ImageToolboxScreen`。
- 修改 `ui/screens/ToolsScreen.kt`：工具中心新增「图片工具箱」。
- 修改 `filetools/FileToolsScreen.kt`：文件工具页与快捷操作条新增图片入口。

## 3. 验证

已做：

- `ImageToolbox.kt` 用 Kotlin 2.4.21 + Android 36 `android.jar` + coroutines 1.10.2 独立编译通过。
- `ImageToolboxScreen.kt` 用 Kotlin 2.4.21 + Compose 编译器插件 2.4.21 + 现有工程 classpath 做 Compose 编译检查，无错误；只有 Material 图标 `RotateRight` / `ArrowBack` 的自动镜像弃用警告。
- `plannedSize()` JVM smoke：
  - 4000×3000 原图 1:1 居中裁剪 → 3000×3000。
  - 1 寸裁剪 → 295×413。
  - 旋转 90° + 50% 缩放 → 1500×2000。
  - 4 张横向拼图、间距 12px → 3660×924。
  - 3 张网格、间距 12px → 1836×1836。
- 静态质量门禁：Kotlin 496 个文件，Composable destination 90 个，重复路由 0，未解析资源 0；既有版本号不一致仍存在。

未做：

- 未运行 Android Gradle 全工程编译，未生成 APK。
- 未在真机验收 Bitmap 内存、SAF 输出、Coil 缩略图、Compose 页面滚动和大图处理。
- 未实现自由拖拽裁剪框；当前是居中窗口 + 左右/上下偏移。
- 不支持 RAW、GIF 逐帧、图层编辑、抠图/换背景；证件照只裁目标像素，不自动换背景或修脸。
- JPEG 输出会把透明区域铺白；PNG 为无损，质量滑块不生效。

## 4. 下一步

按 Round167 的 P0 顺序，图片工具箱之后还剩：

1. 网络诊断：多目标 Ping、DNS、TCP 端口连通性。
2. 再评估 API 调试器、TOTP、阅读换源/更新提醒。

## 5. 已知技术债

- `AppVersion.kt` 仍为 `2.3/5`，Gradle 为 `2.7.2/40`；关于页和诊断页版本显示不一致，需单独统一。
- 图片处理目前是单图工作流；批量图片仍走文件工具的“批量处理 → 转为 WebP / 加水印”。
- 大图峰值内存没有真机数据；12MP 上限是保守保护，不是性能承诺。
