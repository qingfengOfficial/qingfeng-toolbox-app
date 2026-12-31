# 清风工具箱 v2.9 更新公告记录

> 记录时间：2026-12-20（UTC+8）  
> 版本基线：versionName 2.9 / versionCode 29（R59）  
> 主题：全功能静态审查 + 参考开源项目的四处能力补全

## 一、全功能审查结论

- **工具入口**：`ui/screens/ToolsScreen.kt` 的 `toolItems` 共 66 个条目，`ui/MainScreen.kt` 共 108 处 `composable(...)` 路由注册；对照 `QfRoutes` 与 `Screen` 枚举逐项核对，除 `tool_hub/*` 合并入口及 `tool_music` / `tool_reader` 别名跳转外全部可达。
- **占位排查**：全仓库检索 `TODO / FIXME / 待实现 / 尚未实现 / 暂未实现 / NotImplementedError / 开发中 / 敬请期待 / 即将上线 / 暂未开放`，命中 0 处；页面主体均已实现，无空壳页。
- **上一轮审计残留**：修复 `ROUND287` 指出的四处过小触控目标——音乐发现页「更多」36→44dp、工具管理上移/下移 28→40dp、快捷工具移除与选择 36→44dp。
- **文档同步**：根目录 `README.md` 顶部从过时的 v2.5 / Round286 描述更新为 v2.9 当前状态，并保留历史章节。

## 二、视频处理新增四种操作

参考开源 Android FFmpeg 项目的能力与配方（仅参考思路与 FFmpeg 滤镜，不新增依赖；当前工程使用既有 FFmpegKit）：

- `yangjie10930/EpMedia`（MIT）：支持剪辑、滤镜、倒放音视频等；<https://github.com/yangjie10930/EpMedia>
- `microshow/RxFFmpeg`：支持倒放音视频、添加滤镜等；<https://github.com/microshow/RxFFmpeg>

落地内容：

- `VideoToolkitEngine.Operation` 新增 `BRIGHTEN`（提亮）、`CONTRAST`（对比度）、`DENOISE`（降噪）、`REVERSE`（倒放）。
- 新增 `EffectLevel` 三档：轻度 / 标准 / 强力；`effectFilter(operation, level)` 生成并展示实际滤镜：
  - 提亮：`eq=brightness=...`（0.080 / 0.160 / 0.240）
  - 对比度：`eq=contrast=...`（1.150 / 1.300 / 1.450）
  - 降噪：`hqdn3d=s:s:3s:3s`（0.5 / 1.0 / 1.5 档）
- 倒放：有音轨时使用 `-vf reverse -af areverse`，无音轨仅 `reverse`；界面提示会缓存整段画面、长视频更慢且占内存。
- `VideoToolkitScreen` 增加对应选项面板、滤镜预览文本、图标穷举分支与输出文件名后缀（`brighten_*` / `contrast_*` / `denoise_*` / `reversed`）。

## 三、文字工具新增进制转换

- 新增 `texttools/BaseConverter.kt`：支持 2–36 任意进制互转，使用 `BigInteger` 支持负数与超过 `Long` 范围的大数；匹配输入进制时识别 `0x / 0b / 0o / 0d` 前缀；非法字符与空输入给出中文错误。
- `TextToolsScreen` 模式列表新增「进制」：输入/输出进制芯片（2/8/10/16/32/36）、转换、交换进制按钮。

## 四、网络诊断新增 Wake-on-LAN

- 新增 `network/WakeOnLan.kt`：解析冒号/短横线/点分/纯 12 位十六进制 MAC；构造标准 102 字节魔术包（6×`0xFF` + MAC 重复 16 次）；通过 UDP 9 发送并可指定广播地址。
- `NetworkDiagnosticsScreen` 新增「唤醒」Tab：MAC 输入、广播地址（默认 `255.255.255.255`）、说明文案、发送按钮与结果卡片；MAC 校验失败直接提示。

## 五、二维码新增相册识图

- `QRCodeScreen` 扫描页新增「从相册识别」按钮（相机权限拒绝页也可用），通过 `PickVisualMedia` 选图。
- 使用系统 `ImageDecoder` 软件解码并限制长边 1600px，`RGBLuminanceSource + HybridBinarizer + MultiFormatReader(TRY_HARDER)` 识别；识别成功回填结果并锁住相机重复解析。

## 六、验证

- `:app:compileDebugKotlin`：首轮报 `Float`/`Double` 类型不匹配（`effectFilter`），修正后 BUILD SUCCESSFUL 4m40s（`/home/user/qf_r59_compile2.log`；首轮 `/home/user/qf_r59_compile1.log`）。
- `:app:testDebugUnitTest`：全量 155 项通过（0 失败 0 错误 0 跳过，33 个测试套件，`/home/user/qf_r59_test1.log`）。
- 新增单测：`BaseConverterTest`（3 项）、`WakeOnLanTest`（2 项）、`VideoEffectRecipeTest`（2 项），共 7 项。
- Release 打包与 APK 校验：首轮 `-Xmx1536m` 在 `:app:mergeDexRelease` 因 D8 堆内存不足失败（`/home/user/qf_r59_release1.log`）；单独 `-Xmx2300m` 重跑 `:app:mergeDexRelease` 成功（`/home/user/qf_r59_release2.log`），再以 `-Xmx1536m` 增量 `:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease` BUILD SUCCESSFUL 3m29s（`/home/user/qf_r59_release3.log`）。三包 `aapt2` 确认为 2.9/29、签名 SHA-256 `8252166e...a6362d`，dex 标记命中新类与公告 ID。
- **未验证边界**：无真机/模拟器，未实际点按新面板、未在真实局域网唤醒设备、未用真实相册图片识别二维码、未在真机 FFmpeg 执行新滤镜/倒放；上述仅通过编译、JVM 单测与静态核对确认。