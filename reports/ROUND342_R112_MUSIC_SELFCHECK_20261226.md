# ROUND342 · R112 音源自检（真实取链）

- 日期：2026-12-26
- 版本：v2.6 / versionCode 26（不变）
- 约束：未运行 Gradle；未使用平台浏览器；未复制 APK 代码或资源；未新增依赖 / 权限 / Service

## 1. 目标

把「这个音源到底能不能播」从「放首歌试」变成「点一下看结论」，并且失败要能说清是哪一环断的。

## 2. 落地

- 新增 `media/MusicSourceSelfCheck.kt`：`SelfCheckOutcome` + `run/runAll/record/lastLine/log`，链路 = 握手 → 平台搜索「晴天」 → `musicUrl` 取链，平台顺序 `tx/qq → kw → kg → wy → mg`，音质固定 128k。
- `LxJsEngine`：新增 `lastOutcomes`（`sourceId|action` → outcome）与 `lastActionOutcome(...)`，供自检把失败翻成原因。
- `MusicEcosystemSheet`：云端音源卡片加「自检」按钮与「上次自检」摘要；结果持久化在 `qf_self_check`，并写入 LX 诊断日志。

## 3. 失败原因映射

| outcome | 卡片文案 |
| --- | --- |
| `encrypted_unsupported` | 返回加密地址（QMCv2），本应用不解密 |
| `timeout` | 脚本 10s 内没有回结果 |
| `empty` | 脚本返回空 |
| `invalid_result` | 返回内容不是可播地址 |
| 其它 | 取链失败（后端可能失效或该曲目无版权） |

另有前置分支：脚本未加载 / 源清单为空 / 脚本未声明 musicUrl / 搜不到样例曲。

## 4. 验证

- `test_round342_music_selfcheck.py` PASS；339/340/341 PASS；325–337 PASS。
- `lh validate` 145 节点 / 239 边；门禁 `can_stop=YES`；`校验索引.py` 通过。
- 版本仍 2.6 / versionCode 26，工具中心仍 125 项。

## 5. 未做 / 风险

- 未编译真机：按钮布局（卡片尾部两个 TextButton）、样例搜索可用性、QuickJS 取链在真机上的耗时都需实测。
- 「全部自检」只留了 `runAll`，UI 未接，避免一次触发 3 源 × 5 平台的连环请求。
- 自检会真实访问公网搜索接口，属于既有能力复用，不新增域名白名单变更。
