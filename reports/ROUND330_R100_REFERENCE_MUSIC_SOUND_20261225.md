# ROUND330 · R100 参考 Voyage 1.1.5 music_sound_*（94 条）音效与均衡器

## 目标
- 对齐 1.1.5 `music_sound_*` 94 条中文文案，落十段均衡预设与音效增强设置面板。

## 落地
- 新增 `MusicSoundText.kt`（94 条）、`MusicSound.kt`（模型 + 规则 + `MusicSoundStore` + `MusicSoundController`）、`MusicSoundSheet.kt`。
- 10 个均衡预设真实桥接到现有 `MusicEqualizerPreferences` 并调用 `MusicEqualizerHub.reapply()`；`MusicEqualizerSheet.kt` 顶部新增「音效增强」入口。
- 公告 `v2_6_music_sound_r100_2026_12_25`、OpenSource R100 分组、README、CHANGELOG `CHANGELOG_v2.6_R100.md`。

## 边界 / 未做
- 压缩器、限幅器、3D 环绕、设备适配只保存配置与回显，无真实 DSP 引擎；不新增依赖；面板已标注部分效果暂不支持；电平/峰值为估算。
- 不新增工具（仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码/资源；未接参考在线接口；版本 2.6 / 26。
- **未运行 Gradle 编译/测试/打包**，静态测试 `tools/test_round330_music_sound.py` 通过，不能替代编译与真机验收。

## 静态验证
`python3 tools/test_round330_music_sound.py`：文案 94 条全覆盖、EQ 映射、面板/接线、公告/文档、括号配平通过。
