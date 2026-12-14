# Round197 · 投屏成功自动暂停本机（源码轮，未编译）

日期：2026-12-08
版本：v2.9.15 / versionCode 68

## 改动

- `DlnaCastSheet` 新增可选参数 `onCast: (() -> Unit)? = null`；`DlnaCast.cast` 成功分支在更新提示文案前调用该回调。
- `OnlineCinemaPlayerScreen` 打开投屏面板时传入 `onCast = { exoPlayer.pause() }`，推送到电视成功后本机立即暂停，避免双设备同时出声。
- 其他 `DlnaCastSheet` 调用点不传回调，保持原行为（默认参数兼容）。

## 未验证项

- 未执行 `:app:compileDebugKotlin`。
- DLNA 推送成功与暂停的时序未真机验证；部分电视返回 200 但实际未起播时也会暂停本机。
- 投屏后本机没有自动恢复按钮，需要用户手动点播放器控制条恢复。
