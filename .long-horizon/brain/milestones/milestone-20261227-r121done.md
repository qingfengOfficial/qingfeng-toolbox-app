---
id: "milestone-20261227-r121done"
type: "milestone"
created: "2026-12-27T02:30:00"
updated: "2026-12-27T02:30:00"
status: "active"
edges:
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R121", "milestone", "未编译"]
weight: 0.85
---

# R121 里程碑

## Content
- 列表：云端清单全量列出、按收录日期倒序、勾几个装几个。
- 修结构缺陷：弹窗此前读的是代码内置 `FALLBACK`，加源对它无效。
- 修真 bug：含中文路径的 URL 未编码 → GitHub raw 400（curl 与原始 socket 双复现；编码后 200/126,684B）。
- 清单重签发布：jsDelivr 2698B + 72B DER 验签通过且与本地字节一致；raw 边缘缓存仍返旧副本（fail closed 会跳过它）。
- 静态测试 `tools/test_round351_cloud_list_pick.py` PASS；R109–R120 回归 PASS；历史断言 R109/R86 按新语义修正。

## Context
未编译、未真机；日期排序因三条同日收录暂时看不出差异。

## Backlinks
- [context-20261224-qfroot] → related
