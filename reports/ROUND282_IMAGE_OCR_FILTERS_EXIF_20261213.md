# Round282：图片模块补齐离线 OCR、GPU 滤镜与 EXIF 写入

日期：2026-12-13
状态：源码完成，静态审计 40/40、Kotlin 编译、`:app:assembleDebug --offline` 通过；已升到 94 / 2.4；未真机验收。

## 做了什么

Round281 的 GitHub 开源补缺清单里，图片模块的 A 组缺口是“离线 OCR、GPU 滤镜、EXIF 编辑”。本轮按“能借就借”直接接现成库，不自己写识别/渲染/EXIF 轮子。

### 1. 依赖与模型

`app/build.gradle.kts` 新增：

- `cz.adaptech.tesseract4android:tesseract4android:4.9.0`（Apache-2.0）
- `jp.co.cyberagent.android:gpuimage:2.1.0`（Apache-2.0）
- `androidx.exifinterface:exifinterface:1.4.2`（Apache-2.0）

版本号从 `93 / 2.3` 升到 `94 / 2.4`。

OCR 模型放进 `app/src/main/assets/tessdata/`：

- `chi_sim.traineddata` 2,469,156 字节
- `eng.traineddata` 4,113,088 字节

### 2. 离线 OCR

新增 `ImageOcrEngine.kt`：

- 语言：中文 `chi_sim`、英文 `eng`、中英混合 `chi_sim+eng`。
- 用 `TessBaseAPI`，模型首次使用时从 `assets/tessdata` 解压到 `filesDir/tesseract/tessdata`；目标文件小于 1024 字节时重拷，避免半截文件。
- 识别前把图片最长边压到 3000px，控制内存。
- 返回 UTF-8 文本、平均置信度、实际语言。
- 只处理静态图片，不接相机流，不上传。

### 3. GPU 滤镜

新增 `ImageFilterEngine.kt`：

- 底层 `GPUImage` + `getBitmapWithFilterApplied(source, false)`，结束 `deleteImage()`。
- 12 个预设：原图、黑白、怀旧、对比度、亮度、饱和度、暗角、素描、卡通、像素、浮雕、锐化。
- 解码/编码复用 `ImageToolbox.loadForEdit` / `encodeBitmap`，原图不覆盖。

### 4. EXIF 写入

`ImageToolbox.kt`：

- 平台 `android.media.ExifInterface` 改为 `androidx.exifinterface.media.ExifInterface`。
- 新增 `ExifSpec` 与 `Options.exif`。
- `process()` 新增 `cacheDir`；EXIF 非空时先编码到临时 JPEG，`applyExif` 后复制到输出，最后删临时文件。
- 写入方向、拍摄时间、Make、Model、Software、描述、GPS 经纬度。
- 只允许 JPEG 输出 EXIF；日期必须 `yyyy:MM:dd HH:mm:ss`，GPS 必须成对且在范围内。
- 新增 `loadForEdit()`、`encodeBitmap()` 给滤镜和 OCR 复用。

### 5. 界面

`ImageToolboxScreen.kt`：

- `ImageMode` 新增 `FILTER("滤镜")`、`OCR("OCR 取字")`、`EXIF("EXIF 编辑")`。
- 滤镜：12 个预设 chips + 说明，明确“保存时 GPU 渲染，不用假缩略图”。
- OCR：语言 chips、识别按钮、置信度/字数、可选择文本、复制全文；界面最多显示前 20000 字，复制仍为全文。
- EXIF：拍摄时间、Make、Model、Software、描述、经纬度输入；从当前图片信息预填，换图重置；保存前校验日期、GPS 成对、数值范围。
- OCR 不显示保存区；EXIF 强制 JPEG 并传 `context.cacheDir`；其他模式仍走原 `ImageToolbox.process`。

## 怎么验的

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/audit_image_ocr_filters_exif.py
# 40/40 passed

export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx1792m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"
# BUILD SUCCESSFUL

./gradlew :app:assembleDebug --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx1792m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"
# BUILD SUCCESSFUL
```

产物：

| APK | 大小 | 版本 |
|---|---:|---|
| `app-arm64-v8a-debug.apk` | 约 200 MB | 94 / 2.4 |
| `app-universal-debug.apk` | 约 259 MB | 94 / 2.4 |
| `app-x86_64-debug.apk` | 约 207 MB | 94 / 2.4 |

APK 内已确认：

- `lib/arm64-v8a/libtesseract.so`、`lib/x86_64/libtesseract.so`
- `assets/tessdata/chi_sim.traineddata`、`assets/tessdata/eng.traineddata`

OCR 模型冒烟：

```bash
tesseract /tmp/qf_ocr_test.png stdout \
  --tessdata-dir app/src/main/assets/tessdata -l chi_sim
# 清风工具箱 OCR 测试 2026
```

这是 Linux 系统 `tesseract 4.1.1` 对同一份模型的验证，不等于 Android 端 `TessBaseAPI` 已验证。

## 没做什么 / 风险

- **未真机验收**：当前无 ADB 设备/模拟器。GPUImage 的 GL 渲染、`TessBaseAPI` 在 Android 上的模型解压与识别、AndroidX EXIF `saveAttributes()` 都没有设备级验证。
- **GPUImage 后台线程**：`getBitmapWithFilterApplied` 在非主线程调用；若某些机型 GL 上下文不稳定，回退方案是 ColorMatrix 4 个基础滤镜，并在报告中说明，不伪装成 GPU 滤镜。本轮未触发回退。
- **EXIF 兼容性**：只写 JPEG；部分厂商图库、SAF 输出或重新编码后的 JPEG 可能读不到全部字段，需要真机复核。
- **OCR 范围**：只做静态图片，不做相机实时取字、不做批量、不做版面分析/表格还原；模型只有中英文。
- **滤镜范围**：12 个预设，不做参数微调、不做滤镜预览缩略图、不做自定义 LUT。
- **未接 WebDAV/Sardine**：Round281 的云备份项仍未做。
- **未做全量 QA**：只跑与本轮改动直接相关的静态审计、Kotlin 编译和 debug 打包；未跑全量单元测试、lint、仪器测试。
- `DocScanEngine.kt` 仍用平台 `android.media.ExifInterface`，与图片工具箱的 AndroidX 版本并存；本轮未统一。

## 下一步

- 继续 A 组第 3 项：`thegrizzlylabs/sardine-android` 接 WebDAV 云备份。
- 或转其他单模块深化；图片方向可做抠图/HDR/滤镜参数微调。
