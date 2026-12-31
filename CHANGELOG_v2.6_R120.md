# R120：音源更新按内容哈希判定（不再只看版本号）

> 版本号仍 **2.6 / versionCode 26**，工具中心仍 125 项，无新增依赖 / 权限 / Service / 资产。

## 一、问题：版本号是作者随手写的字符串，内容才是事实

原判定（R109–R119）：

```kotlin
compareVersion(installed.version, cloud.version) < 0 -> OUTDATED
compareVersion > 0 -> LOCAL_NEWER
else -> INSTALLED            // 版本号相同 → 判定「已一致」
```

三个现实情况让「版本号相同 = 内容相同」不成立：

1. **作者原地改脚本不升版本号**——修 bug、换接口、改加密，版本号还是 `4.0.2`；
2. **版本号写在脚本头里**（`@version`），清单里的 `version` 是手工抄的，两边经常不一致；
3. **同一版本号多渠道分发**——raw 分支被强推、jsDelivr 缓存旧、作者回滚。

结果是：用户永远看到「已获取 v4.0.2（与清单一致）」，实际内容是三天前的。

## 二、改法：内容哈希优先，版本号降级为「区分语义」

```kotlin
fun stateOf(sources, cloud): MusicCloudState {
    val installed = installedOf(...) ?: return NOT_INSTALLED
    val cloudSha = cloud.sha256  // 清单声明
    val localSha = contentSha(installed)  // 本机脚本实际内容的 SHA-256
    if (cloudSha != null && localSha != null) {
        if (localSha == cloudSha) return INSTALLED              // 内容一致才算已一致
        return if (compareVersion(installed.version, cloud.version) < 0)
            OUTDATED                                            // 有新版
        else
            CONTENT_CHANGED                                     // 同版本内容被换
    }
    // 清单没哈希 / fileUri 无文本缓存 → 退回版本号比较
    ...
}
```

- **`CONTENT_CHANGED` 是新状态**：文案「v4.0.2 版本号没变，但内容已不同（本机 3f2a1b9c），点击按内容更新」，
  按钮「按内容更新」，状态色同 `LOCAL_NEWER`（tertiary，提醒「看起来一样其实不一样」）；
- **`needsUpdate(state)`** 把 `OUTDATED` + `CONTENT_CHANGED` 统一成「需要更新」，
  「更新全部」的计数、卡片按钮、状态色全部走这一个判定，避免两处口径漂移；
- **`contentVerified(installed, cloud)`** 供 UI 说明「是不是内容级核对」；
  清单没写 `sha256` 时卡片显示「未声明校验值（只能比版本号）」，不假装核对过。

### 顺带的省流量：内容一致就不下载

```kotlin
if (cloudSha != null && localSha != null && cloudSha == localSha) return Result.success(installed)
return download(context, cloud)
```

「重新获取」是高频误点，以前每次都会完整下一次；现在内容一致直接返回。

## 三、保留与放弃

| 项 | 处置 |
| --- | --- |
| 本机版本高于清单 → 阻止降级 | **保留**（R114 的 `LOCAL_NEWER`）。哈希不同但清单版本更低时仍拒绝，要旧版走「回滚到兜底」 |
| 下载后按清单 `sha256` 校验 | **保留**（R111）。本轮改的是「是否需要更新」的判定，不是「下载内容是否可信」 |
| 清单签名（R115） | 不动。签的是清单，清单里的 `sha256` 因此可信 |
| 版本号 | 仍显示，用来区分「有新版」和「同版本被换内容」 |

## 四、验证（无编译条件下）

- 静态测试 `tools/test_round350_content_hash.py`：
  - `stateOf` 里哈希比较在版本号比较**之前**；
  - `CONTENT_CHANGED` 分支只在「哈希不同 且 版本不更低」时出现；
  - `needsUpdate` 覆盖两态；`install` 的短路在 `download` 之前；
  - UI 三处口径（批量筛选、按钮文案、状态色）都走 `needsUpdate` / 新状态；
  - 清单无哈希时的退回路径仍存在；
- **Python 复刻判定表**跑六种组合（见下表）；
- R109–R119 十一轮回归全 PASS。

| 本机哈希 | 清单哈希 | 版本关系 | 期望状态 |
| --- | --- | --- | --- |
| A | A | 相同 | INSTALLED |
| A | A | 本机更高 | INSTALLED（内容一致，不判降级） |
| A | B | 清单更高 | OUTDATED |
| A | B | 相同 | CONTENT_CHANGED |
| A | B | 本机更高 | LOCAL_NEWER（保持防降级） |
| 算不出 | B | 相同 | INSTALLED（退回版本号，卡片标注只比版本） |

## 五、边界与风险

1. **未编译、未真机**：`stateOf` 在每张卡片都会调一次 `sha256Hex(content)`——脚本 74–127KB，
   列表 3 条时开销可接受，但若用户导入十几个源，每次重组都全量哈希会卡。真机需实测滚动帧率；
   若掉帧，下一步加「按 (id, content.length, sha) 记忆化」。
2. **`fileUri` 模式仍只能比版本号**：脚本内容每次从文件读，没有缓存文本，算不出哈希（本轮不做读文件哈希，避免每帧 IO）。
3. **清单没写 `sha256` 就不算内容级核对**：这不是「假装安全」，UI 明确写着。
4. **`CONTENT_CHANGED` 不触发防降级**：同版本双向改动都会提示更新，用户可能被「改回旧内容」误导——
   这是「作者不升版本号」的代价，靠清单签名（谁改的清单）与用户判断兜底。
5. 未新增依赖 / 权限 / Service / 资产；版本仍 2.6 / 26；工具中心 125 项；未运行 Gradle。

## 六、下一轮接口

- **哈希记忆化**：`contentSha` 加 `LruCache(id + length → sha)`；
- **fileUri 源的内容哈希**：读取时顺手算一次并缓存（需处理 SAF 权限失效）；
- **清单侧治理**：`deploy/sign_catalog.sh` 已能在发布时校验「清单 sha256 = 线上脚本实际 sha256」，可加进发布前检查。
