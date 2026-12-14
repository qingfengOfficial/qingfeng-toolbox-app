# Round195 · 播放器续播、线路条与分类下钻（源码轮，未编译）

日期：2026-12-08
版本：v2.9.13 / versionCode 66
约束：按用户要求只改源码，**未执行 Gradle 编译**，没有 APK。

## 在线影视播放器（`OnlineCinemaPlayerScreen.kt`）

1. **续播**
   - `DisposableEffect` 退出时把点播进度写入 `VideoCenterStore.updateProgress`（`id = cinema:<url>`）；
   - 用 `rememberUpdatedState` 取最新 url/title/live，换线后退出不会写错条目；
   - 进入时按当前 URL 在最近记录里查上次进度，以 `MediaItem` 起始位置传给 `prepare()`；
   - 进度 ≥ 95% 视为看完，从 0 开始；直播不记录也不续播。
2. **线路**
   - 底部新增横向可滑动的线路条，点非当前线路直接切换，点当前线路且处于错误态等于重试；
   - 自动切换、手动切线路、错误弹窗重试都会把 `currentPosition` 写入 `pendingSeekMs`，新线路沿用该位置；
   - 错误弹窗的「重试」不再强制回到第 1 条线路。
3. **生命周期**
   - 新增 `LifecycleEventObserver`：`ON_STOP` 记录是否在播并暂停，`ON_START` 恢复；
   - `sourceIndex`、`fullscreen` 改 `rememberSaveable`；
   - `LaunchedEffect(fullscreen)` 在恢复后重新对齐系统栏；
   - 顶栏返回键在全屏时先退全屏。
4. **投屏**
   - 点播右上角新增「投屏」入口，复用 `DlnaCastSheet`；直播不显示。

## 发现榜单（`VideoDiscoveryScreen.kt`）

- 一级分类自身有子类时展开其子类（原来只看 `parentId`，一级分类永远展不开子类）；二级分类平铺同级，方便在兄弟分类间切换。
- `loadCategories` 在缓存判断之前先 `++categorySeq`，缓存命中时也置 `categoriesLoading=false`，切换源时旧请求无法覆盖新分类。

## 云枢分享（`CloudLanShareService.kt`）

- `/files` 列表缓存签名改为构建结束后的 `registry.size`：`listChildren` 遍历时会补登记条目，用构建前规模会导致下一次签名必然不同、缓存永不命中。

## 未验证项

1. 全部改动未过 `:app:compileDebugKotlin`。
2. 投屏入口未在真机验证 DLNA 推送与本地播放是否互斥（目前投屏后本地仍继续播放，需用户手动暂停）。
3. 续播依赖 `VideoCenterStore.recent` 的 URL 完全匹配，CMS 带签名/时效参数的直链可能匹配不到。
4. 云枢 `/zip`、`POST /downloads` 仍未实现；TLS 侧仍只认 Bearer。

## 静态检查

括号配平检查通过；`tools/qf_quality_gate.py` 仍只有既有的 1 ERROR（主题多限定符重复）与 1 WARNING（版本期望 2.3）。
