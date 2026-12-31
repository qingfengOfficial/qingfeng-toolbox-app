# ROUND345 · R115 云端音源清单签名（ECDSA P-256 / 公钥内置 / fail closed）

- 日期：2026-12-26
- 版本：v2.6 / versionCode 26（未递增），工具中心 125 项
- 约束：未获「允许编译」→ 未运行 Gradle 编译 / 测试 / 打包 / 真机；本轮为源码 + 维护工具 + 线上实测 + 静态核对

## 1. 做了什么

| 层 | 文件 | 变更 |
| --- | --- | --- |
| 验签核心 | `app/.../media/MusicCloudSignature.kt`（新） | `PUBLIC_KEYS`（X.509 SPKI base64，可轮换）、`Result` 四态、`verify(text, sigBase64)`、`keyFingerprint()`、`label()`；仅用 `java.security` |
| 清单读取 | `media/MusicCloudSources.kt` | 每条线路取 `signedUrl(target)` 的 `.sig` 并验签；不过则 `continue`；`MusicCloudCatalog` 增 `signature` / `signatureNote`；`catalogLine` 输出签名结论；兜底清单标「内置兜底（无需签名）」 |
| 面板 | `media/MusicEcosystemSheet.kt` | 回退兜底且 `signatureNote` 非空时，单独一条红字说明「签名未通过 + 逐线路原因 + 该怎么做」 |
| 维护工具 | `deploy/sign_catalog.sh`（新，可执行） | BOM/CRLF 自检 → 签名 → 本地验签 → App 内置公钥指纹比对 → `--publish` 上传 + 线上回读验签 |
| 签名产物 | `deploy/music-sources.json.sig` | 96 字符 base64（DER 71 B），已上传清单仓库 |
| 公告 | `core/AppVersion.kt` | R115 常量 + 列表项（置 R114 之上） |
| 致谢 | `ui/screens/OpenSourceScreen.kt` | 新分组「R115 清单分离签名」3 条（JCA 验签实现 / OpenSSL / fail closed 策略） |
| 清单仓库 | `qingfeng-music-sources/README.md` | 新增「签名（自 v2.6 R115 起强制）」：信任链、指纹 `faca2206`、改完必须 `--publish` |
| 文档 | `README.md`、本文件、`CHANGELOG_v2.6_R115.md` | 轮次条目与设计/实测/边界 |
| 测试 | `tools/test_round345_catalog_signature.py`（新） | 26 项静态断言 + `check_common` 全套 |

## 2. 怎么验的（可复现）

```bash
cd /home/user/Doubao/chats/38458298403296514/src

# ① 维护端签名 + 自检 + 指纹比对（真跑 openssl）
bash deploy/sign_catalog.sh
#   字节自检：无 BOM / LF / 合法 UTF-8 · 2436 B
#   Verified OK
#   公钥指纹： faca2206 （App 内置一致：True）

# ② 发布 + 线上回读真验签
bash deploy/sign_catalog.sh --publish
#   已上传 .sig · commit da240c166b
#   回读 https://raw.githubusercontent.com/... -> 验签通过 · 清单与本地一致
#   回读 https://cdn.jsdelivr.net/gh/...@main -> 验签通过 · 清单与本地一致

# ③ 篡改检测（Python cryptography，与 openssl/JCA 同一 DER 签名口径）
python3 - <<'PY'
import base64
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec
raw=open('deploy/music-sources.json','rb').read()
sig=base64.b64decode(open('deploy/music-sources.json.sig').read())
pub=serialization.load_pem_public_key(open('/home/user/.config/qingfeng/music-catalog-signing-key.pub.pem','rb').read())
pub.verify(sig, raw, ec.ECDSA(hashes.SHA256())); print('原样 OK')
bad=bytearray(raw); i=bad.find(b'"updated"'); bad[i+10]=ord('2') if bad[i+10]==ord('1') else ord('1')
try: pub.verify(sig, bytes(bad), ec.ECDSA(hashes.SHA256())); print('篡改未被发现 !!')
except Exception: print('篡改被拒')
PY

# ④ 静态核对
python3 tools/test_round345_catalog_signature.py   # PASS R115
```

实际输出（本轮）：

```
  字节自检：无 BOM / LF / 合法 UTF-8 · 2436 B
Verified OK
  分离签名：deploy/music-sources.json.sig（96 B base64）
  公钥指纹： faca2206 （App 内置一致：True）
  已上传 .sig · commit da240c166b
  回读 .../raw.../ -> 验签通过 · 清单与本地一致
  回读 .../jsdelivr.../ -> 验签通过 · 清单与本地一致
```

## 3. 关键判断与踩到的坑

1. **为什么必须是签名而不是再叠一层 sha256**：sha256 的信任根是「清单仓库的写权限」。谁改了清单，谁就能让任意脚本
   「校验通过」。签名把根移到 APK 内置公钥，才闭合整条链。
2. **分离签名而非 JSON 内嵌签名**：内嵌会陷入「签名字段是否参与签名」的自指问题。
3. **`.sig` 必须插在查询串之前**：R114 的 `?nocache=<秒>` 会造成 `...json?nocache=169….sig` 这种不存在的路径。
   `signedUrl()` 先找 `?` 再插后缀，测试里有对应断言。
4. **线上回读不能比字节**：ECDSA 每次签名带随机 k，重签同内容必然不同字节。第一版脚本按 `cmp` 比对，
   重签一次就报「CDN 旧副本」，差点把正常状态误判成故障——改成「线上清单+线上签名真验签」。
5. **BOM / CRLF 会让签名静默失效**：App 是 `String` → `toByteArray(UTF_8)`，带 BOM 或 CRLF 时字节与原文件不同，
   验签必失败且原因极难看出。脚本第一步就拦。
6. **内置公钥必须与签名私钥配对**：`sign_catalog.sh` 会从 Kotlin 源码抠公钥与本地公钥 DER 比对，不一致直接退出，
   避免「本地验签 OK、装机全灭」。
7. **fail closed 是有代价的**：忘记重签 = 所有用户回退 3 条兜底。这是刻意取舍，已写进 README、脚本输出、面板红字三处。

## 4. 没做 / 风险

- **未编译、未装机**：`Signature` 调用属静态核对（本机只有 JRE 无 `javac`，无法跑等价 Java 程序）。
  依赖「JCA 标准用法 + DER(`0x30 0x45`) 签名编码是 Java 默认接受格式」这一判断，标【推测-高置信】，需真机确认。
- 未做逐脚本独立签名（脚本仍靠清单内 sha256，属链内传递）、未做公钥吊销/过期、`NO_KEY` 分支无实机路径。
- 未做「按平台汇总自检」（请求量翻数倍）。
- 未新增依赖 / 权限 / Service / 资产；版本仍 2.6 / 26；工具中心 125 项。

## 5. 长程节点

`.long-horizon` 新增本轮 task / decision / lesson / milestone 四类节点，`lh validate` 与门禁 `--can-stop` 见收尾记录。
