# ROUND331 · R101 参考 Voyage 1.1.5 music_lx_*（107 条）自定义音源检测

## 目标
- 对齐 1.1.5 `music_lx_*` 107 条中文文案，落自定义音源优选模式、握手检测、音质矩阵占位、运行日志与加密格式识别。

## 落地
- 新增 `MusicLxText.kt`（107 条，`sealed_value` 因源码品牌禁用写为「加密格式」，为非逐字唯一例外）、`MusicLx.kt`（模型 + 规则 + `MusicLxStore` + `MusicLxController`）、`MusicLxSheet.kt`。
- `MusicEcosystemSheet.kt` 音源工作台新增「音质检测 · 运行日志」入口；检测只调用既有 `LxRuntime.inspectCompatibility`，日志脱敏并环形存储。
- 公告 `v2_6_music_lx_r101_2026_12_25`、OpenSource R101 分组、README、CHANGELOG `CHANGELOG_v2.6_R101.md`。

## 边界 / 未做
- 不做脚本导入/删除/在线更新（沿用既有生态页）；检测不搜索/不取链/不发外部请求，因此音质格不伪造通过，保持「待测」；测速未触发真实取链。
- 不新增工具（仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码/资源；未接参考在线接口；版本 2.6 / 26。
- **未运行 Gradle 编译/测试/打包**，静态测试 `tools/test_round331_music_lx.py` 通过，不能替代编译与真机验收。

## 静态验证
`python3 tools/test_round331_music_lx.py`：文案 107 条全覆盖（含唯一品牌例外）、矩阵/日志/脱敏规则、面板/接线、公告/文档、括号配平通过。
