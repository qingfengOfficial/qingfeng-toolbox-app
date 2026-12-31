# ROUND341 · R111 音源清单独立仓库 / sha256 校验 / 加密源识别

- 日期：2026-12-26
- 版本：v2.6 / versionCode 26（不变）
- 约束：未获「允许编译」，全程未运行 Gradle；未使用平台浏览器；未复制任何 APK 代码或资源

## 1. 目标

1. 把云端音源清单放到一个**真正可取的仓库**里（此前 `qingfeng-kit` 路径 404，应用只能走兜底清单）。
2. 清单能约束脚本内容：加 `sha256`，下载后先校验再落盘。
3. 修掉「对象返回一律判不合法」的模糊失败：QMCv2 系源要能被识别成「加密地址、不支持」，而不是 `invalid_result`。

## 2. 落地

### 2.1 仓库

- 新建 `qingfengOfficial/qingfeng-music-sources`（public，`main`）：`music-sources.json` + `README.md`。
- 只放清单，不托管脚本；README 写清字段表、读取顺序、更新约定（含「不要悄悄删条目」）。
- 排错记录：`PUT /contents/README.md` 首次失败 `"sha" wasn't supplied` —— `auto_init: true` 已生成 README，更新已存在文件必须先 `GET` 拿 `sha`。

### 2.2 应用侧

- `CATALOG_URLS` 三条 + 代码内 `FALLBACK`；主地址先过 `GithubAccel.orderedUrls`。
- `MusicCloudSource` 加 `sha256`，`parseCatalog` 读取，`install()` 校验；`FALLBACK` 三条内置哈希。
- `MusicEcosystemSheet.CloudSourceCard` 的 meta 行显示「校验 xxxxxxxx / 未声明校验值」。
- `LxJsEngine`：JS 侧对象返回打包 `{url, encrypted}`；原生 `normalizeUrlResult` / `isEncryptedUrlResult` + 新 outcome `encrypted_unsupported`。

### 2.3 清单内容

| id | 版本 | sha256 前 16 |
| --- | --- | --- |
| lx_cloud_stellarwave | 4.0.2 | d186346cec8f813d |
| lx_cloud_molan | 2.4.0 | 0caf26e8d20b6546 |
| lx_cloud_molan_old | 2.3.0 | 9667af5501684e69 |

## 3. 实测

| 项 | 结果 |
| --- | --- |
| 仓库内清单 | 2436 B，SHA-256 `496e8ddfde0b10a5…`，含 3 条 `sha256` |
| jsDelivr（purge 后） | 200，2436 B，哈希一致 |
| gh-proxy.com / gh-proxy.org / ghproxy.net | 200，2436 B，哈希一致 |
| raw 直连 | 边缘缓存，改完后数分钟内仍返旧 2123 B（旧版无 sha256），不影响功能 |
| 脚本三份 | 字节哈希 == 清单 sha256；且 UTF-8 解码再编码后哈希不变 |
| 静态测试 | test_round341 PASS；339/340 PASS；325–337 PASS |

## 4. 结论与后续

- 「云端清单真的能取到」这条从「计划」变成「实测」：仓库、路径、字节、哈希全部可复现。
- 版本号 2.6 / versionCode 26 不变，工具中心仍 125 项，无新增依赖 / 权限 / Service。
- 剩余风险按优先级：清单无签名（可加 GPG 或公钥白名单）> CDN 缓存导致改清单不立即生效（已知，有 purge 手段）> 真机未验。
- 未做：Gradle 编译、真机安装、QMCv2 解密（不做）、更多音源条目（缺许可的不收）。
