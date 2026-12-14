# Round251：按 Voyage 许可清单继续移植（HivisionIDPhotos 构图 + 墨澜音源）

日期：2026-12-12
范围：只做源码与资源改动，执行 `:app:compileDebugKotlin` 编译验证；**未打包 APK**，未真机验收。

## 1. 依据

Voyage APK `assets/licenses/` 中与“已有功能增强”相关、且尚未落地的条目：

- `id-photo.txt` → HivisionIDPhotos（Apache-2.0），负责证件照构图与 6 寸排版。
- `online-music.txt` → 墨澜聚合音源 2.3.4（MIT，白姬9527），负责 QQ/网易云/酷我/酷狗/咪咕多后端取链与音质列表。

其余条目（`fastboot`、`cube-run`、`dino`、`flipside`、`tank-trouble`）属于新功能或游戏，本轮不纳入“增强原有功能”；`online-music` 的 native core（墨澜 C++ + Signalsmith Stretch + libebur128）未移植，继续使用现有 QuickJS LX 运行时。

## 2. HivisionIDPhotos 构图模型

上游源码（浅克隆 `https://github.com/Zeyi-Lin/HivisionIDPhotos`）关键文件：

- `hivision/creator/photo_adjuster.py`：`crop_measure = face_measure / head_measure_ratio`；`y1 = face_center.y - crop_size.height * head_height_ratio`；`head_top_range` 二次校正。
- `hivision/creator/context.py`：默认 `size=(413,295)`、`head_measure_ratio=0.2`、`head_height_ratio=0.45`、`head_top_range=(0.12,0.1)`。
- `hivision/creator/layout_calculator.py`：6 寸画布 `1795×1205`、`PHOTO_INTERVAL=30`、`SIDES_INTERVAL_H=50`、`SIDES_INTERVAL_W=70`，横竖两种排法取张数多者。

清风实现：

- `ImageToolbox.kt`
  - `CropSpec.faceAlign` 与 `FaceBox`、`detectFaceBox()`：`android.media.FaceDetector`（RGB_565、最长边 ≤1024）取第一张正脸，按 2.1×/2.9× 瞳距估算脸框；失败返回 null。
  - `cropRect()`：人脸可用时按“头高约 62%、眼线 42%”构图，保留 offsetX/offsetY 微调；无脸回退中心裁剪。
  - `IdPhotoSheetSpec(width=1795,height=1205,gapPx=30,marginX=70,marginY=50)`、`Options.idPhotoSheet`、`buildIdPhotoSheet()`：白底画布、横竖两种排法取张数多者、旋转 90°、居中平铺。
  - `plannedSize()` 对排版照直接返回 1795×1205，UI 不误显示单张尺寸。
- `ImageToolboxScreen.kt`
  - 证件照预设：小一寸 260×378、一寸 295×413、大一寸 390×567、小二寸 413×531、二寸 413×579、大二寸 413×626、护照 390×567、签证 354×472。
  - “人脸对齐”开关（证件照默认开）与“6 寸排版照”开关；提示明确“不自动换背景”。
- 未引入：MODNet / ONNX / `hivision_modnet.onnx` / `face_detection_yunet_2023mar.onnx`，不做抠图、换背景、换装、美颜。

## 3. 墨澜聚合音源 2.3.0

- 上游：`https://github.com/baiji6/molanyinyueyuan`，MIT，作者白姬9527。
- 资源：`app/src/main/assets/lx_sources/molan_2.3.0.js`（87 KB，原样）。
- `MusicSourceStore.installBundledMolan()`：从 assets 读取 → `parseLxJs()` → 固定 id `lx_bundled_molan` → `upsertLxSource()` → 尝试设为主音源。重复点击只更新，不堆多份。
- `MusicEcosystemSheet`：新增“内置 · 墨澜聚合音源 2.3.0”卡片，点击安装；若同时启用数已达 `LxRuntime.MAX_ENGINES`，明确提示“已安装但未设为主音源”。
- 运行边界：脚本仍走现有 QuickJS 运行时与 LX API 子集；90+ 后端、Cookie 高音质、平台可用性由上游与各平台决定，清风不保证。
- 许可：`licenses/MolanMusic/MIT.txt`、`NOTICE.txt`、`app/src/main/assets/licenses/MOLAN_MIT.txt`、`MOLAN_NOTICE.txt`；`THIRD_PARTY_NOTICES.md` 与 `OpenSourceScreen` 已登记。

## 4. 音质标签补足

- `LxQualityPolicy.qualityOrder` 增加 `master` / `atmos_plus` / `atmos`，并识别“臻品母带/母带/全景声/全景声+”别名；未知标签仍不猜测。
- `musicQualityTagForVariants()` 增加 母带 / 全景声 / Hi-Res 角标，避免墨澜列表里的高音质被显示成空白或误标 SQ。

## 5. 验证

- 命令：`./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=640m -XX:ReservedCodeCacheSize=256m -XX:+UseSerialGC"`
- 结果：`BUILD SUCCESSFUL`（多次局部编译，最近一次 3m02s），Kotlin 错误 0。
- 未执行：`:app:assembleDebug`、Lint、单元测试、真机/模拟器安装与功能验收。

## 6. 已知边界 / 未完成

- `android.media.FaceDetector` 只支持正脸 RGB_565；侧脸、遮挡、多人合影可能检不到脸，回退中心裁剪。
- 6 寸排版照未验证实际冲印尺寸与打印机边距；未画裁剪线，不做多尺寸混排。
- 墨澜脚本未在真机跑通取链/搜索；QuickJS 兼容性、平台后端可用性、Cookie 配置均需上机验证。
- 墨澜 2.3.4 native core、Signalsmith Stretch、libebur128 未移植。
- 本轮未打包 APK，未复制产物到项目根。
