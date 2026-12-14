# 清风工具箱 v2.2 · Round80 LX 取链链路防截断

日期：2026-11-05 · 基线：Round79 · 参考：lx-music-mobile 1.9.2（`core/music/online.ts`、`core/music/utils.ts`、`core/player/player.ts`）

## LX 的取链流程（被对照的行为）

缓存命中直接用 → 原平台取链 → 失败则 `getOtherSource`（12s 限时找同曲）→ 逐个来源尝试，已试过的来源和不支持当前音质的来源跳过，失败立即换下一个，仅“请求过多”才停下并 2–6s 后重试 → 播放层先试记住的切源信息（`toggleMusicInfo`），整体失败后再重试一次；整个加载超时 100s。LX 不预先探测链接。

## 清风“总是截断”的原因

1. **总闸与回退链共用截止时刻**：`resolveUrlAnySource` 把外层 16s/12s 总闸的全部预算交给 `MusicPlaybackResolver.resolve`，而最后的 `neteaseFallback` 在同一总闸内，链路跑满后它一毫秒都拿不到（日志“取链总闸截断”）。
2. **`resolveUrlAll` 空等**：所有 JS 源秒失败时 `receive()` 仍阻塞 8s，共享预算被白白烧光。
3. **层间互相饿死**：第一层可占用全部剩余预算；某层超时会连同已返回的候选一起丢弃；跨源搜索要等最慢平台。
4. **试听误判**：`isTrialFragment` 用请求码率估整曲体积，请求无损/320k 而源只给 128k 时，完整歌曲被当成试听弃用，候选全部落选。
5. **预算耗尽的候选被丢弃**：从未被探测的候选没有任何机会。

## 改动

`MusicApiClient.resolveUrlAnySource`（总闸=回退链+6s 兜底预留，截止时刻反推）、`MusicRequestCoordinator`（硬上限 30s）、`LxRuntime.resolveUrlAll`（全部结束即关闭通道）、`MusicPlaybackResolver`（分层时间片、单平台限时、按实际音质判试听、未探测候选兜底、切源记忆排序）、新增 `MusicToggleSourceMemory`。另修三处编译错误（见更新记录）。

## 未移植 / 取舍

- LX 的“请求过多 2–6s 延时重试”：清风已有按主机冷却的限流处理，未重复实现。
- LX 的整体失败后整链重试一次：清风由 `MediaPlaybackRepository` 在线恢复负责，未叠加。
- LX 的 `otherSourceCache`（同曲匹配缓存）：收益小，未做。
- 保留清风自有的并发取链、探针与“试听自动切换”策略；LX 无预探测，但清风的试听过滤是用户明确要求。

## 验证与风险

Round80 静态断言 25/25，质量门禁与全部旧测试通过；R71 的 TTL 断言随硬上限同步更新。未执行 Kotlin/Gradle 编译与真机，**请先本地编译**。失败场景的最坏等待由 16s 增至 24s（AUTO），成功场景不受影响。
