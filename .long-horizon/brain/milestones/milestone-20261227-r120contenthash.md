---
id: "milestone-20261227-r120contenthash"
type: "milestone"
created: "2026-12-27T01:30:00"
updated: "2026-12-27T01:30:00"
status: "active"
edges:
  - target: "task-20261227-r120contenthash"
    relation: "caused_by"
  - target: "milestone-20261227-r119relearn"
    relation: "related"
tags: ["R120","内容哈希","里程碑","未编译"]
weight: 0.9
---

# R120 完成：音源更新看内容，不看版本号

## Content

- 「同版本号被原地改过」现在能被发现：卡片显示「版本号没变，但内容已不同（本机 3f2a1b9c）」+「按内容更新」按钮。
- 判定单一出口 `needsUpdate`，批量更新与单卡按钮同口径；内容一致时「重新获取」不再重复下载。
- 防降级（LOCAL_NEWER）与清单签名（R115）保护均保留；算不出哈希时 UI 明确「只能比版本号」。
- 静态测试 + 六例判定表复刻 + R109–R119 十一轮回归全 PASS（三条历史断言按新语义重写）；未编译、未真机。

## Context

用户指出「音源可能一直不一样」——这是分发层的根本事实，R120 把判定基准从作者填的字符串换成了内容本身。

## Backlinks
