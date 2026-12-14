# Round7 JS 音源链专项整改

## 根因
1. LX 启用后，搜索入口无视用户选择的平台，直接 `detectSourceId()` 取脚本首个 source；多源脚本通常首个是 `kg`，导致 QQ/酷我 UI 选择与实际搜索源不一致。
2. `kw` 被错误映射为 `KUGOU`，导致拿到酷狗 hash 后交给酷我 source 取链，出现“能搜到、播放/取链失败”。
3. `wy` 被错误映射为 `QQ`，网易云 JS source 无法得到符合预期的原生 ID。
4. JS HTTP bridge 没有 Cookie 会话保持，一些需要多跳请求/风控 Cookie 的脚本会在第一跳成功、第二跳失效。
5. JS Promise 取链失败被静默吞掉，日志无法区分脚本 reject 与返回非法 URL。

## 修复
- `LxRuntime.search()` 按搜索平台选择 `wy/tx/kw/kg` source；没有对应 source 就回退原生平台搜索。
- `LxMusicResolver` 修正平台映射，并增加网易云 `wy` 搜索适配。
- JS bridge 增加按 host 隔离的 Cookie jar 与多值响应头保存。
- JS 取链结果统一 trim/URL 基础校验，Promise reject 写入详细日志。
- 音源生态 UI 明确提示 LX 搜索源与回退行为，避免“开了 JS 后平台选择失效”的认知误差。
