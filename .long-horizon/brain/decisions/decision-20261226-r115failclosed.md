---
id: "decision-20261226-r115failclosed"
type: "decision"
created: "2026-12-26T21:20:00"
updated: "2026-12-26T21:20:00"
status: "active"
edges:
  - target: "task-20261226-r115catalogsig"
    relation: "leads_to"
tags: ["R115","策略","fail closed","签名"]
weight: 0.9
---

# 远端清单一律 fail closed：未签名即不采用

## Content

三条互斥策略里选「必须签名」，拒绝「未签名仍可用但标注」：

1. **必须签名，未签名/验不过即作废并回退内置兜底**（采纳）；
2. 未签名仍可用但标注（否决）：任何 MITM 或 CDN 代理去掉 `.sig` 即可绕过，等于没做；
3. 只对「清单内脚本 URL 白名单」做约束（否决）：白名单要发版才能改，与「改清单不发版」直接冲突。

代价已明确并三处告知（仓库 README、签名脚本输出、面板红字）：**改完清单忘记重签 = 所有用户回退 3 条兜底**。

签名格式选**分离签名**（同目录 `<清单>.sig`）而非 JSON 内嵌：内嵌会陷入「签名字段是否参与签名」的自指问题。

## Context

R115 的信任模型是「APK 内置公钥是唯一根」。任何允许绕过验签的分支都会把这个根降级成「建议」。

## Backlinks
