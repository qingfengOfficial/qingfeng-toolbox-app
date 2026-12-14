# Round199 · 播放器亮度/音量手势（源码轮，未编译）

日期：2026-12-08
版本：v2.9.17 / versionCode 70

## 改动

- `OnlineCinemaPlayerScreen` 的 `GestureDetector` 增加 `onScroll`：
  - 纵向位移累计到播放器高度 1/7 触发一档；
  - 起点在屏幕左半边调亮度（`Window.attributes.screenBrightness`，每档 ±10%，夹在 5%–100%）；
  - 起点在右半边调音量（`AudioManager.STREAM_MUSIC`，每次一档）；
  - 横向位移大于纵向时直接放行，不抢进度条与控制条操作；
  - 直播不启用亮度/音量手势。
- 顶部提示复用 `seekHint`，显示“亮度 60% / 音量 5/15”，900ms 自动消失。
- 进入播放器记录原始 `screenBrightness`，退出时无条件写回（-1 表示跟随系统），避免把窗口亮度留在播放器里。

## 未验证项

- 未执行 `:app:compileDebugKotlin`。
- `GestureDetector.onScroll` 在 `PlayerView` 上的手感、与系统音量 UI 的叠加未真机验证。
- 亮度恢复只在播放页 dispose 时执行；进程被杀不会恢复（系统窗口随 Activity 销毁自然恢复）。

## 静态检查

括号配平通过。
