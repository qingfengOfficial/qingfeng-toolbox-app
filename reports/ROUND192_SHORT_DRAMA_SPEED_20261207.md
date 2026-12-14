# Round192 · 竖屏长按 2 倍速与倍速记忆

- 版本：v2.9.10 / versionCode 63
- 日期：2026-12-07
- 基线：Round191 v2.9.9（竖屏换线、发现榜单翻页缓存）

## 一、本轮目标

竖屏页此前只有播放/暂停与拖动，长剧集观看效率低。本轮补上倍速：可循环选择、可长按临时加速、选择能记住。

## 二、实现 `VideoShortDramaScreen.kt`

- 状态：
  - `baseSpeed`（0.75 / 1 / 1.5 / 2，从 `qf_short_drama` 的 `playback_speed` 读取，非法值回落 1）；
  - `holdSpeed`（长按期间为 true）。
- 生效：`LaunchedEffect(player, holdSpeed, baseSpeed)` 调 `player.setPlaybackSpeed(if (holdSpeed) 2f else baseSpeed)`。ExoPlayer 的倍速是播放器级设置，切集、换线、重试不会重置。
- 手势：原来的 `clickable` 换成 `pointerInput + detectTapGestures`：
  - `onTap` → 暂停/继续；
  - `onLongPress` → `holdSpeed = true`；
  - `onPress { tryAwaitRelease(); holdSpeed = false }` → 松手恢复。
  - `onTap` 与 `onLongPress` 互斥，长按结束不会触发暂停。
- UI：右上角新增倍速按钮，按 0.75x → 1x → 1.5x → 2x 循环，长按时显示 `2x`；底部提示改为“上滑切换 · 长按 2 倍速”。
- 持久化：`SharedPreferences("qf_short_drama")` 只存一个 float，不涉及片源、账号或观看内容。

## 三、验证

- `:app:compileDebugKotlin` BUILD SUCCESSFUL（3m 02s，`round192_compile.log`）。
- Round191 的 20 个媒体单元测试未改动数据层，继续保持通过（本轮只动 Compose 层）。
- 质量门禁仍为既有 1 ERROR + 1 WARNING，非本轮引入。

## 四、未做 / 风险

- 只有竖屏页有倍速；横屏播放页仍是 1x。
- 长按判定依赖 Compose 默认 `viewConfiguration.longPressTimeoutMillis`，不同 ROM 手感未真机验收。
- 倍速不影响 HLS 码率选择，低倍速时缓存策略未调整。
