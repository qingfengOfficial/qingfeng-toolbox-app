# R115：云端音源清单签名（ECDSA P-256 / 公钥内置 / fail closed）

> 版本号仍 **2.6 / versionCode 26**，工具中心仍 125 项，无新增依赖 / 权限 / Service / 资产。

## 一、动机：sha256 是自证的

R111 给清单加了 `sha256`：应用下载脚本后比对哈希，不符就换线路。它解决的是「清单 ↔ 脚本」一致。
但它把信任根留在了「清单仓库的写权限」上——**谁能改 `music-sources.json`，谁就能把自己的脚本哈希写进去**，
哈希校验照样通过。整条链 R111+R114 缺的正好是最前面那一段。

签名要补的就是这一段：把信任根从「GitHub 账号」换到**安装包里内置的公钥**。

```
内置公钥（随 APK） → 验签清单（.sig） → 清单里的脚本 sha256 → 下载到的脚本
```

三段都不可伪造：改清单要私钥，改脚本要撞哈希。

## 二、实现

### 1. `media/MusicCloudSignature.kt`（新文件，不引依赖）

| 成员 | 作用 |
| --- | --- |
| `PUBLIC_KEYS` | 内置公钥列表（X.509 SPKI base64），**第一个是当前主键**，轮换时新键排最前、旧键保留一个版本过渡 |
| `Result` | `SIGNED` / `BAD_SIGNATURE` / `NO_SIGNATURE` / `NO_KEY`：把「没签名」「签名不对」「公钥坏了」分开，才能给出可执行的提示 |
| `verify(text, signatureBase64)` | 对清单文本的 UTF-8 字节验签；逐把内置公钥试，任一把通过即 `SIGNED` |
| `keyFingerprint()` | 公钥 SHA-256 前 8 位（当前 `faca2206`），用于面板显示与文档核对 |
| `label(result)` | 面板文案 |

只用平台自带的 `Signature.getInstance("SHA256withECDSA")` + `KeyFactory.getInstance("EC")` + `X509EncodedKeySpec`，
**没有**引入 BouncyCastle 或任何加密库（测试里对 `org.bouncycastle` / `com.google.crypto` 有反向断言）。

签名格式选**分离签名**（同目录 `<清单>.sig`，单行 base64），不把签名塞进 JSON：
JSON 里塞签名会陷入「签名要不要包含签名字段」的鸡生蛋问题，分离文件没有这个坑。

### 2. `MusicCloudSources.readCatalog`：逐线路验签，fail closed

在「解析出条目」之后、「返回清单」之前插入：

```kotlin
val signature = MusicCloudSignature.verify(text, fetchCatalogText(signedUrl(target)))
if (signature != MusicCloudSignature.Result.SIGNED) {
    lastError = "清单" + MusicCloudSignature.label(signature) + " @ " + hostOf(target)
    continue
}
```

- 先解析再验签：格式都不对的线路没必要多花一次请求取 `.sig`；
- **一条线路不过就换下一条，全不过就回退代码内置的 `FALLBACK`**（`fromRemote=false`，`signature` 记为 `SIGNED`，
  因为它就在 APK 里，与公钥同级可信），并把逐线路原因带回 `signatureNote`；
- `signedUrl(url)` 把 `.sig` **插在查询串之前**：`...json?nocache=169…` 后面直接拼 `.sig` 会请求
  `...json?nocache=169….sig` 这种不存在的路径（R114 的 `nocache` 与 R115 的 `.sig` 正好会撞上）。
- `MusicCloudCatalog` 增 `signature` / `signatureNote`；`catalogLine()` 末尾追加签名结论，
  兜底清单显示「内置兜底（无需签名）」。

### 3. 面板：签名失败要看得见

`MusicEcosystemSheet` 在既有 `cloudNote` 之下加一条**仅当回退兜底且 `signatureNote` 非空**时出现的红字：

> 清单签名未通过（清单未签名（按策略不采用） @ raw.githubusercontent.com）。为避免被替换成伪造清单，
> 已用内置兜底清单；若你刚改过清单仓库，请重新执行 deploy/sign_catalog.sh 并上传 .sig。

为什么不并进 `cloudNote`：被拒签与「网络不可用」的处置完全不同——前者要人去看仓库，后者等会儿再试。

### 4. 维护端：`deploy/sign_catalog.sh`

```
bash deploy/sign_catalog.sh              # 签名 + 本地验签 + 指纹比对
bash deploy/sign_catalog.sh --publish    # 追加：上传 .sig + 线上回读验签
```

脚本把「改完清单忘记重签」这类事故尽量挡在本地：

1. 字节自检：**无 BOM、LF、合法 UTF-8**——带 BOM 或 CRLF 时，App 读成 String 再 `toByteArray(UTF_8)` 的字节与原文件不同，
   签名必然对不上；
2. `openssl dgst -sha256 -sign` 生成签名，立刻 `-verify` 自检；
3. **App 内置公钥指纹比对**：从 `MusicCloudSignature.kt` 抠出 base64 与本地公钥 DER 逐字节比，不一致直接报错退出
   （否则会「本地签得好好的，装机全灭」）；
4. `--publish` 上传 `contents/music-sources.json.sig`（已存在必须带既有 `sha`），然后按 raw / jsDelivr
   两条线上地址**下载清单+签名做真验签**。

> 关掉一个伪判据：线上回读**不比字节**。ECDSA 每次签名带随机数 k，重签同内容必然产生不同字节，两者都合法；
> 早期版本按 `cmp` 比对，重签一次就误报「CDN 旧副本」。现在只判「线上清单 + 线上签名能否用本地公钥验通」。

## 三、实测

本机 `openssl` + Python `cryptography` + `OpenJDK 11`（**只有 JRE，没有 javac**）。

| 项 | 结果 |
| --- | --- |
| 生成密钥 | P-256，私钥 227 B（chmod 600，只在 `~/.config/qingfeng/`，不进仓库），公钥 SPKI DER 91 B / base64 124 字符 |
| 分离签名 | 96 字符 base64 / DER 71 B（以 `MEUCIC…` / `0x30 0x45` 开头） |
| `openssl dgst -sha256 -verify` | **Verified OK** |
| Python `cryptography`（ECDSA P-256 + SHA-256，DER 签名） | 通过；把 `updated` 里一个字符改掉后**拒绝** |
| App 内置公钥拼接复原 | 与 `deploy` 公钥逐字节一致，DER 可解析为 `secp256r1` |
| 上传仓库 | `music-sources.json.sig` commit `da240c166b`（首次 `8fd8d41b12`） |
| 线上 raw 回读 | 200 / 96 B / **验签通过** · 清单与本地字节一致 |
| 线上 jsDelivr 回读 | 200 / 96 B / **验签通过** · 清单与本地字节一致 |
| 清单仓库 README | 新增「签名（自 R115 起强制）」一节：改完必须 `--publish`，否则所有用户回退兜底 |
| 静态核对 | `tools/test_round345_catalog_signature.py` 全 PASS（含内置公钥真解码、91 B SPKI、指纹与公告一致） |

## 四、未验证 / 边界（按约束如实列出）

1. **Kotlin 侧未编译**（用户未给编译许可；本机也只有 JRE 无 `javac`，无法跑等价 Java 程序）。
   因此 `Signature.getInstance("SHA256withECDSA") + KeyFactory EC + X509EncodedKeySpec` 这一路径属于**静态核对**：
   代码用的是 JCA 标准用法，签名格式为 DER（`0x30 0x45`，Java 默认接受的 ECDSA 编码），
   但「真机验签通过」需要等编译与装机验证。
2. **fail closed 的代价**：清单改完忘了重签 → 所有用户的云端清单一律失效、回退到 3 条内置兜底。这是有意选择
   （宁可少功能不可被替换），已写进仓库 README、脚本结尾提示与面板红字三处。
3. **未做**：签名对 `sources[].urls` 的逐脚本二次签名（脚本仍靠清单里的 sha256，属链内传递，不需独立签名）；
   公钥吊销/过期机制（当前只有轮换顺序）；`NO_KEY` 分支无实机复现路径。
4. 版本号仍 2.6 / versionCode 26，工具中心 125 项，未新增依赖 / 权限 / Service / 资产；
   未运行 Gradle 编译与打包，静态核对不能替代编译与真机验收。

## 五、给下一轮的接口

- 若要「按平台汇总自检」（如「QQ 3/3」）：`MusicSourceSelfCheck.runAll` 已有逐源 `outcomes`，只需在 `summarize` 外
  再加一层按平台分组，但要接受「5 平台 × N 源」的请求量翻数倍。
- 若要轮换公钥：新键 `PUBLIC_KEYS` 排最前 → 用新私钥重签并上传 → 旧键保留到用户覆盖安装完成后再删。
- 若要「未签名仍可用但标注」：把 `readCatalog` 里的 `!= SIGNED → continue` 改成 `!= BAD_SIGNATURE → continue`，
  但那样等于放弃这一轮的意义（任何 MITM 去掉 `.sig` 即可绕过），不建议。
