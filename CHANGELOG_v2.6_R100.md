# 清风工具箱 v2.6 · R100 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_sound_*`（94 条）落地「音效增强与十段均衡预设」

### 新增
- `media/MusicSoundText.kt`：94 条 `music_sound_*` 中文文案常量（均衡器 10 预设、压缩器/限幅器、3D 环绕、设备适配、动态模式、电平与重置等）。
- `media/MusicSound.kt`
  - `MusicSoundPreset` / `MusicSoundSettings` / `MusicSoundDeviceProfile` 模型。
  - `MusicSoundRules`：10 个十段 EQ 预设（平直/流行/摇滚/古典/电子/爵士/轻柔/低音/高音/人声）、3 个设备适配、5 个动态模式、压缩自动补偿估算、输出峰值估算、电平与状态摘要、参数钳制、重置自定义、与 `MusicEqualizerPreferences.Settings` 双向映射。
  - `MusicSoundStore`：`qf_music_sound` 本机持久化。
  - `MusicSoundController`：`importFromEqualizer` 从旧均衡器导入启用/预设状态，`apply` 保存后写入 `MusicEqualizerPreferences` 并调用 `MusicEqualizerHub.reapply()`，让所选 EQ 预设通过现有系统 `Equalizer` 真实生效。
- `media/MusicSoundSheet.kt`：音效增强面板（总开关、10 个均衡预设、设备适配、动态模式、压缩器开关与自动补偿/阈值/比率/启动/释放回显、限幅器天花板、3D 环绕与强度、估算电平、重置二次确认、部分效果暂不支持说明）。

### 接线
- `media/MusicEqualizerSheet.kt`：顶部新增「音效增强」入口，关闭音效增强面板后重读均衡器状态，保持原有 10 段滑杆与预设行为。

### 边界与未做
- 真实 DSP 仅有现有 Android 系统 `Equalizer` 十段增益与前级；压缩器、限幅器、3D 环绕、设备适配、声场/电平等只保存配置与界面回显，**没有新增音频引擎或依赖，不产生实际压限/环绕处理**；面板内已明确显示「此音效的部分效果暂不支持」。
- 「音效增强」的峰值/电平为设置估算，不是实时音频测量；重置自定义保留设备适配与电平开关并关闭音效。
- 不新增工具（工具中心仍 125 项）、不新增依赖/权限/Service/资产；未复制 APK 代码或资源，未接入参考在线接口；版本仍为 2.6 / versionCode 26。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round330_music_sound.py`）不能替代编译与真机验收。
