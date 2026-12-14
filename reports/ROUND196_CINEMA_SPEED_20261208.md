# Round196 · 点播播放器倍速记忆（源码轮，未编译）

日期：2026-12-08
版本：v2.9.14 / versionCode 67

## 改动

- `OnlineCinemaPlayerScreen` 右上角新增倍速按钮：1x → 1.25x → 1.5x → 2x 循环，按钮直接显示当前倍速。
- 选择写入 `qf_cinema` SharedPreferences（`speed`），下次进入点播沿用；直播不显示该入口。
- `LaunchedEffect(exoPlayer, speed)` 统一套用；切换线路 / 重试后在新 MediaItem prepare 后重新 `setPlaybackSpeed`，避免回到 1x。
- 与 Round195 的续播、线路条、后台暂停、全屏返回、投屏入口合并生效。

## 未验证项

1. 未执行 `:app:compileDebugKotlin`。
2. 倍速在不同片源（HLS / 直链）下的音画同步未真机验收。
3. 直播隐藏倍速入口是 UI 约束，未在 IPTV 播放路径单独回归。

## 静态检查

括号配平通过；质量门禁仍只有既有的 1 ERROR + 1 WARNING。
