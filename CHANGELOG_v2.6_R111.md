# R111：音源清单独立仓库 + 脚本 sha256 校验 + 加密源识别（v2.6 / versionCode 26）

> 版本号仍为 **2.6 / versionCode 26**。本轮的判定标准是**可验证的取证**：清单在网络上真能取到、字节与本地一致，脚本哈希能对得上，加密结果被明确识别而不是当成可播地址。

## 一、清单仓库真正落地

| 项 | 内容 |
| --- | --- |
| 仓库 | `github.com/qingfengOfficial/qingfeng-music-sources`（public，默认分支 `main`） |
| 内容 | `music-sources.json`（清单）+ `README.md`（字段与更新约定） |
| 不做什么 | **不托管任何第三方脚本**，清单里只有上游原始地址与元信息，脚本在用户点击时才下载 |
| 为什么独立 | 安装包仓库 `qingfeng-kit` 只放 Release 资产；清单单独一个仓库，改条目不会碰到发行流程 |

应用侧 `MusicCloudSources.CATALOG_URLS` 顺序：

1. `https://raw.githubusercontent.com/qingfengOfficial/qingfeng-music-sources/main/music-sources.json`
2. `https://cdn.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/music-sources.json`
3. `https://raw.githubusercontent.com/qingfengOfficial/qingfeng-kit/main/music-sources.json`（仓库搬迁兜底）
4. 代码内 `FALLBACK`

`loadCatalog` 读主地址前先过 `GithubAccel.orderedUrls(...)`：raw 在部分网络直连不通时自动换镜线路，探活结果复用 10 分钟缓存。

## 二、脚本 sha256 校验（新增）

- `MusicCloudSource` 新增 `sha256: String?`；`parseCatalog` 读清单字段；`FALLBACK` 三条也内置了哈希。
- `install()` 顺序：取文本 → **比对 sha256** → `parseLxJs` 格式校验 → 落盘。哈希不符直接记「内容校验失败（上游可能已改动）@ 主机」并试下一条线路，**不会把未校验内容写进源列表**。
- 比对口径：脚本全文按 **UTF-8** 取 SHA-256，小写十六进制。实测三份脚本「原始字节哈希 == 解码再编码后哈希」，因此文本比对与字节比对等价。
- 云端音源卡片 meta 行显示「校验 `<前 8 位>`」，清单未带哈希时显示「未声明校验值」。

当前写入清单的哈希：

| id | 版本 | 字节 | SHA-256 |
| --- | --- | --- | --- |
| `lx_cloud_stellarwave` | 4.0.2 | 74,386 | `d186346cec8f813d…70eaf2` |
| `lx_cloud_molan` | 2.4.0 | 126,684 | `0caf26e8d20b6546…c8cc2e` |
| `lx_cloud_molan_old` | 2.3.0 | 88,879 | `9667af5501684e69…053dd2` |

## 三、加密源识别（不再误判为「结果不合法」）

`LxJsEngine` 的 JS 桥接 `__lx_call_async__` 原先只接受 `musicUrl`/`pic` 返回**字符串**，遇到 QMCv2 系返回 `{ url, ekey, qmc2_ekey, format }` 会整体丢成 `invalid_result`，日志里看不出原因。现在：

- JS 侧：对象形态若含 `url`，打包成 `{ url, encrypted }`（`encrypted` = 有 `qmc2_ekey`/`ekey`/`encrypted:true`）。
- 原生侧：`normalizeUrlResult()` 解包——**带加密标记一律不接受**（`url` 指向 .qmc2 加密文件，需要 ekey 解密，交给播放器只会得到放不出来的文件）；`isEncryptedUrlResult()` 让日志 outcome 记为 `encrypted_unsupported`，与 `invalid_result` / `timeout` / `empty` 区分开。
- 结论不变：**不解密、不破解**，只是把「为什么不播」说清楚。

## 四、验证记录

| 检查 | 结果 |
| --- | --- |
| 仓库 README/清单上传 | 清单 2436 B（含 sha256），commit `0fd3dcc0` |
| raw 直连（穿透缓存后） | 见下方「缓存实测」说明 |
| jsDelivr（purge 后） | 2436 B，SHA-256 `496e8ddfde0b10a5…`，与本地一致 |
| gh-proxy.com / gh-proxy.org / ghproxy.net 取清单 | 2436 B，哈希一致（说明仓库内容已生效，直连慢只是边缘缓存） |
| 三份脚本哈希 | 与清单 `sha256` 完全一致 |
| 静态测试 | `tools/test_round341_source_integrity.py` PASS；`test_round339`/`test_round340` 同步 PASS；325–337 回归 PASS |

**缓存实测（重要，写清边界）**：清单改完后，`raw.githubusercontent.com` 的边缘缓存会继续返回旧版本（实测约数分钟），`cdn.jsdelivr.net` 的 `@main` 最长可缓存 12 小时，需要 `https://purge.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/music-sources.json` 主动清理（本次已 purge 并验证为新版）。影响可控：旧清单只是少了 `sha256` 字段，应用按「未声明校验值」处理，不会误拦。

## 五、边界与未做

- 未运行 Gradle：没有编译、没有装机、没有真机验证；`normalizeUrlResult` 的加密判定、`sha256Hex` 的 UTF-8 口径、卡片文案都要真机再看一眼。
- 哈希是「清单 ↔ 脚本」的一致性校验，不是签名：清单仓库本身被改，仍可指向任意脚本。要更强保证需要 GPG 签名清单或内置公钥白名单，属于后续可选增强。
- `encrypted_unsupported` 只解决「说清楚」，不解密播放；QMCv2 系源在 QQ 上仍不可播。
- 版本号 2.6 / versionCode 26 不变，工具中心仍 125 项，无新增依赖 / 权限 / Service。
