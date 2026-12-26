---
id: "lesson-20261226-r115ecdsarandom"
type: "lesson"
created: "2026-12-26T21:20:00"
updated: "2026-12-26T21:20:00"
status: "active"
edges:
  - target: "task-20261226-r115catalogsig"
    relation: "learned_from"
tags: ["R115","ECDSA","签名","校验口径","踩坑"]
weight: 0.85
---

# ECDSA 每次签名不同，线上回读不能比字节；BOM/CRLF 会让签名静默失效

## Content

两个真踩到的坑：

1. **`cmp` 比对线上 `.sig` 是伪判据**：ECDSA 每次签名带随机 k，同一内容重签必然产生不同字节，两份都合法。第一版 `sign_catalog.sh` 按字节比对，重签一次就误报「CDN 旧副本」。判据要语义化：下载线上清单 + 线上签名，用公钥真验签（`openssl dgst -sha256 -verify`）。只有 RSA PKCS#1 v1.5 才确定性可比字节。
2. **BOM / CRLF 让签名静默失效**：App 侧是「HTTP 字节 → String(UTF-8) → `toByteArray(UTF_8)`」再验签，openssl 签的是文件原始字节；带 BOM/CRLF 时两者不等，验签必失败而现象只是「清单不可用」。签名脚本第一步必须断言无 BOM、无 CRLF、合法 UTF-8。
3. 附带：`.sig` 后缀必须插在查询串**之前**（`signedUrl`），否则 `...json?nocache=169….sig` 是 404 路径 → fail closed → 全体回退兜底。

## Context

这三条都在 R115 同一个下午内实际踩到，且都属于「现象看起来像网络问题、根因在字节或 URL 拼接」的类型。

## Backlinks
