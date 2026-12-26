---
id: "task-20261226-r115catalogsig"
type: "task"
created: "2026-12-26T21:20:00"
updated: "2026-12-26T21:20:00"
status: "active"
edges:
  - target: "context-20261224-qfroot"
    relation: "related"
  - target: "decision-20261226-r115failclosed"
    relation: "implements"
  - target: "lesson-20261226-r115ecdsarandom"
    relation: "learned_from"
tags: ["R115","音源清单","签名","ECDSA","fail closed","未编译"]
weight: 0.93
---

# R115 云端清单分离签名（ECDSA P-256 / 公钥内置 / fail closed）

## Content

- 新增 `media/MusicCloudSignature.kt`：`PUBLIC_KEYS`（X.509 SPKI base64，可轮换）、`Result` 四态（SIGNED/BAD_SIGNATURE/NO_SIGNATURE/NO_KEY）、`verify(text, sigBase64)`、`keyFingerprint()`、`label()`；只用 `Signature.getInstance("SHA256withECDSA")` + `KeyFactory.getInstance("EC")`，不引 BouncyCastle。
- 接线 `MusicCloudSources.readCatalog`：解析后按 `signedUrl(target)` 取 `.sig` 验签，`!= SIGNED` 即 `continue`；`MusicCloudCatalog` 增 `signature`/`signatureNote`，`catalogLine` 输出签名结论，兜底标「内置兜底（无需签名）」。
- 面板 `MusicEcosystemSheet`：回退兜底且 `signatureNote` 非空时单列红字（原因 + 该怎么做）。
- 维护端 `deploy/sign_catalog.sh`（新，可执行）：BOM/CRLF 自检 → openssl 签名 → 本地验签 → App 内置公钥指纹比对（当前 `faca2206`）→ `--publish` 上传 + raw/jsDelivr 线上回读验签。
- 产物：`deploy/music-sources.json.sig`（96 字符 base64 / DER 71B），清单仓库 commit `da240c166b`；仓库 README 增「签名（自 R115 起强制）」。
- 实测：openssl `Verified OK`；Python cryptography 原样通过、篡改一个字节被拒；两条线上地址回读均验签通过且清单字节一致。
- 测试：`tools/test_round345_catalog_signature.py` PASS；339–344 全 PASS。
- 边界：Kotlin 侧未编译未执行（本机仅 JRE 无 javac），属静态核对；未做逐脚本独立签名 / 公钥吊销 / 按平台汇总。

## Context

R111 的 sha256 只保证「清单↔脚本」一致，能改清单仓库的人可把任意脚本写成「校验通过」，等于自证。签名把信任根换到 APK 内置公钥，补齐「公钥 → 清单 → 脚本 sha256 → 脚本」整条链。

## Backlinks
