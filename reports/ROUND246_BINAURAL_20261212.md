# Round246 · Moodist 双耳节拍移植

日期：2026-12-12
状态：代码与音频资源已写入，**未编译、未打包 APK**（延续“先不编译”）

## 来源

- Voyage APK `assets/whitenoise/catalog.json`：19 类、725 条音景，其中 `binaural` 5 条，来源标记 `moodist`。
- 上游：`https://github.com/remvze/moodist` v3.1.1，`public/sounds/binaural/`，MIT。
- 许可说明：Voyage `assets/licenses/white-noise.txt`（Moodist MIT + Freesound CC0）。

## 本地新增

| 文件 | 内容 |
|---|---|
| `app/src/main/assets/whitenoise/binaural/binaural-{delta,theta,alpha,beta,gamma}.wav` | 5 段循环 WAV，共约 13 MB，原样离线分发 |
| `app/src/main/java/com/toolbox/allinone/ui/screens/WhiteNoiseScreen.kt` | 新增 `BINAURAL_*` 枚举、`BinauralPlayer`（MediaPlayer + AssetFileDescriptor 循环）、双耳节拍分组、耳机提示、失败回退 |
| `app/build.gradle.kts` | `androidResources { noCompress += "wav" }`，保证 `AssetManager.openFd()` 可读取 |
| `licenses/Moodist/MIT.txt` | MIT 全文 |
| `app/src/main/assets/licenses/MOODIST_MIT.txt` | 运行时许可副本 |
| `THIRD_PARTY_NOTICES.md` / `OpenSourceScreen.kt` | 来源、许可与移植范围 |

## 行为

- 实时合成仍为白/粉/棕/风扇 4 种，走原 `AudioTrack`，不读取音频文件。
- 新增 δ/θ/α/β/γ 5 种双耳节拍，走 `MediaPlayer`，循环播放；需耳机才能听到左右耳差频。
- 切换类型时同时停止两个播放器，再启动目标播放器；启动失败则 `playing=false`，不会假装在播。
- 音量滑杆同时更新两个播放器；离开页面 `DisposableEffect` 停止两个播放器。
- 定时关闭逻辑不变，对两种播放器都生效。

## 未完成

- 未编译；`MediaPlayer` 读取未压缩 WAV、`noCompress` DSL、`NoiseType` when 穷尽性均需编译确认。
- 未真机验证 WAV 循环无缝性、耳机差频、音量与后台行为。
- 未引入 Moodist 的 Freesound 环境音（636 条，体积/许可清单更大）；如需要可做按需下载与缓存。
- 双耳节拍不是医疗手段，页面已注明。
