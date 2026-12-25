---
id: "decision-20261226-sourcesrepo"
type: "decision"
created: "2026-12-26T17:05:00"
updated: "2026-12-26T17:05:00"
status: "active"
edges:
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R109","仓库","清单","发布"]
weight: 0.85
---

# 清单仓库独立于安装包仓库

## Content

清单仓库与安装包仓库分开：新建 public 仓库 qingfengOfficial/qingfeng-music-sources，只放 music-sources.json + README，不托管任何第三方脚本；CATALOG_URLS 顺序为新仓库 raw → 新仓库 jsDelivr → 旧 qingfeng-kit 路径 → 代码内 FALLBACK。主地址读取前先过 GithubAccel.orderedUrls 探活换线。

实测（2026-12-26）：raw 200/579ms、jsDelivr 200/1205ms，均 2123 B，SHA-256 前 16 位 8f9c4daf7f349788，与 src/deploy/music-sources.json 字节一致。

要点：GitHub PUT contents 更新已存在文件必须带 sha（auto_init 会先建 README，首次直传会报 "sha wasn't supplied"）。

## Context

R109 的云端清单原先计划放 qingfeng-kit（安装包仓库），实测该路径一直 404；改为独立仓库后应用侧只需换 CATALOG_URLS，逻辑不变。

## Backlinks
