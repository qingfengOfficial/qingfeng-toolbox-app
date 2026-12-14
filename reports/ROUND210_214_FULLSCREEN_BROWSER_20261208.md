# R210–R214 · 全屏横屏、浏览器打开与短剧进度（源码轮，未编译）

日期：2026-12-08
版本：v2.9.32 / versionCode 85

## 改动

- **R210 全屏横屏**：`OnlineCinemaPlayerScreen.applyFullscreen` 进入全屏时 `requestedOrientation = SENSOR_LANDSCAPE`，退出恢复进入前的方向；`DisposableEffect` 退出播放页也恢复。`AndroidManifest.xml` 给 `.MainActivity` 加 `configChanges="orientation|screenSize|smallestScreenSize|screenLayout|keyboardHidden"`，旋转不重建 Activity，ExoPlayer 与 Compose 状态保留。
- **R211 浏览器打开**：`CloudLanShareScreen` 的浏览器地址行新增“打开”按钮，`Intent.ACTION_VIEW` 调系统浏览器；失败静默忽略。
- **R212 短剧进度条**：选集面板里 `resumeByUrl[episode.url] > 0` 且不是当前集时，在格子底部画 18dp×2dp 珊瑚色横条。
- **R213 下一线路**：播放失败卡片在 `sourceIndex < urls.lastIndex` 时显示“下一线路”，切换前把 `currentPosition` 写入 `pendingSeekMs`。
- **R214 主题色**：`YunshuShareWebPage` 注入 `<meta name="theme-color" content="#faf6ed">`（页面没有时才加），手机浏览器顶栏与纸本底色一致。

## 未验证项

1. 未执行 `:app:compileDebugKotlin`。
2. R210 依赖 `configChanges` 不重建 Activity；若设备/系统强制重建，播放器状态仍可能丢失，需真机确认。
3. 横屏后返回竖屏，Compose 布局重排与控制器位置未逐机型验证。
4. R213 三个按钮在窄屏可能换行拥挤。

## 静态检查

Kotlin 括号配平通过；`AndroidManifest.xml` 可被 XML 解析（`qf_quality_gate.py` 的 157 个 XML 检查在上一轮通过，本轮新增属性为合法枚举）。
