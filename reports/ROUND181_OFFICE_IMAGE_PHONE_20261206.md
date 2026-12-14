# Round181 · 效率办公、影像处理、手机与检测

日期：2026-12-06  
版本：v2.8.9 / versionCode 52  
编译：`:app:compileDebugKotlin` 通过（Gradle 9.0，JDK 17，离线，`--no-daemon --max-workers=2`）

## 本轮目标

按 Voyage 1.0.17 的工具分类补三块能力，不再继续只扩 PDF：

- 影像处理：长图拼接、文字水印、图片信息/EXIF。
- 效率办公：多页文档扫描，增强后合成 PDF。
- 手机与检测：屏幕尺子、分贝仪、屏幕检测。

## 影像处理

`ImageToolbox` 原有裁剪、旋转、缩放、压缩、拼图 5 种模式，本轮扩到 8 种。

### 长图拼接

- 纵向：以最宽图片为基准统一宽度，按原比例计算高度，依次向下排列。
- 横向：以最高图片为基准统一高度，按原比例计算宽度，依次向右排列。
- 最多 8 张，间距 0–24 dp，白底补边。
- 先计算最终画布尺寸，再分配 Bitmap；单张解码上限 3MP / 2400px，最终长边不超过 8192px、总像素不超过 12MP。
- 不做裁剪，不改变单张图片的宽高比。

### 文字水印

- 九宫格位置：左上、上中、右上、左中、居中、右中、左下、下中、右下。
- 颜色：白、黑、红；透明度 5%–100%；字号 2%–12% 短边；旋转 0°/15°/30°/45°/−30°。
- 支持平铺水印，按文字尺寸计算步长，铺满整张图片。
- 使用 Android Canvas 绘制，不依赖外部字体；水印绘制在独立 Bitmap 上，不改原图。
- 不做图片 Logo、矢量导出、图层编辑。

### 图片信息

只读展示：

- 尺寸、MIME、文件大小。
- 厂商、机型、拍摄时间、方向。
- ISO、光圈、快门、焦距、闪光灯、白平衡、软件。
- GPS（仅文件本身含定位时显示）。

EXIF 使用 Android `ExifInterface` 读取；缺失字段显示“—”。不申请存储权限，不修改文件。

## 效率办公：文档扫描

新增 `DocScanEngine` 与 `DocScanScreen`。

### 工作流

1. 从相册导入 1–20 页图片。
2. 缩略图选中后可上移/下移调整页序，可单页移除或清空。
3. 选择页面增强：原图、灰度、增强、黑白。
4. 选择纸张：A4、Letter、适应图片。
5. 设置四周去边 0%–10%、JPEG 质量 55%–95%。
6. 导出多页 PDF 到系统文件选择器指定位置。

### 处理细节

- 灰度：ColorMatrix 饱和度置 0。
- 增强：RGB 1.35 倍对比度 + 8 亮度偏移，压暗阴影。
- 黑白：按亮度阈值 168 做二值化，适合印刷体。
- 去边：按百分比裁掉四边，不做透视矫正。
- PDF：逐页解码、增强、去边、JPEG 编码后嵌入；A4/Letter 留 18pt 页边距，适应图片按长边 1440pt 计算页面。
- 单页解码上限约 4MP / 3000px；逐页回收 Bitmap，避免一次加载全部原图。
- 不覆盖原图；不联网；不申请存储权限。

### 明确边界

- 不做自动边缘识别、透视矫正、OCR、手写签名。
- 黑白模式是固定阈值，不适合照片和彩色图表。
- 不是相机扫描器，没有拍摄取景、自动连拍或闪光灯控制。

## 手机与检测

新增 `PhoneLabScreen`，入口在“工具 → 测量 → 手机检测”。

### 屏幕尺子

- 横向尺与纵向尺，短刻度 1mm，长刻度 1cm。
- 使用系统 `xdpi` / `ydpi`，异常值回退到 `densityDpi`。
- 校准系数 80%–120%，可用标准银行卡宽度 85.6mm 做实物校准。
- 显示系统 DPI 和当前银行卡对应的 dp 宽度。
- 只适合粗略测量，不替代卷尺或专业量具。

### 分贝仪

- `AudioRecord` 读取麦克风 PCM 16bit / 44.1kHz / 单声道。
- 计算 RMS，按 `20·log10(RMS) + 校准偏移` 换算相对声压级。
- 显示当前值、峰值、采样平均、采样次数。
- 校准偏移 70–110 dB，默认 94 dB。
- 运行时权限引导；不保存音频，不上传。
- 未做 A 计权、未做声压计校准，不能作为噪音执法或健康诊断依据。

### 屏幕检测

- 纯色轮播：白、黑、红、绿、蓝、青、品红、黄，轻触切换。
- 灰阶：0%、10%、25%、50%、75%、90%、100% 七级。
- 触摸网格：8×16 共 128 格，点过的格子高亮，显示已点亮数量。
- 全屏 Dialog，隐藏普通界面；右上角退出。
- 用于坏点、漏光、偏色和触控盲区初筛，不修改系统设置。

## 变更文件

- `app/src/main/java/com/toolbox/allinone/filetools/ImageToolbox.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/ImageToolboxScreen.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/DocScanEngine.kt`（新增）
- `app/src/main/java/com/toolbox/allinone/filetools/DocScanScreen.kt`（新增）
- `app/src/main/java/com/toolbox/allinone/ui/screens/PhoneLabScreen.kt`（新增）
- `app/src/main/java/com/toolbox/allinone/ui/QfRoutes.kt`
- `app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt`
- `app/src/main/java/com/toolbox/allinone/ui/screens/ToolsScreen.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/FileToolsScreen.kt`
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
- `app/build.gradle.kts`

## 代码规模

- `ImageToolbox.kt`：644 行
- `ImageToolboxScreen.kt`：881 行
- `DocScanEngine.kt`：241 行
- `DocScanScreen.kt`：390 行
- `PhoneLabScreen.kt`：605 行

## 验证与边界

- 已运行 `:app:compileDebugKotlin`，BUILD SUCCESSFUL。
- 未生成 APK，未做真机/模拟器验收；分贝仪、屏幕尺子和全屏检测需要真机确认权限、传感器 DPI 与触控。
- 源码索引 `PACKAGE_FILE_INDEX.sha256` 已重建并通过 `sha256sum -c`。
- 源码包只包含源码与文档，不包含 `app/build`、`.gradle`、`.tmp`、`local.properties`、签名文件。
