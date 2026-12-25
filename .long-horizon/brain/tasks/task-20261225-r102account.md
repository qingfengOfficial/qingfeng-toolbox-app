---
id: "task-20261225-r102account"
type: "task"
created: "2026-12-25T23:59:00"
updated: "2026-12-25T23:59:00"
status: "active"
edges:
  - target: "decision-20261225-e102a01"
    relation: "implements"
  - target: "milestone-20261225-h102d04"
    relation: "leads_to"
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R102", "Voyage", "未编译"]
weight: 0.9
---

# R102 Voyage 1.1.5 平台账号工具（核实登录 / Cookie 导入 / 错误映射）
## Content
- 依据 Voyage 1.1.5 music_account_*（81 条）新增 MusicAccountText.kt、MusicAccount.kt、MusicAccountSheet.kt；MusicAccountRules 提供错误映射、登录方式可用性、Cookie 请求头/cookies.txt/JSON 解析、主机与登录标记校验及脱敏；MusicAccountController.verify 调 forceRefreshProfile、importCookies 调 saveCookies、logout 调 logout；MusicAccountCenterSheet 新增入口；扫码/短信验证与全部导入未接入；工具 125、版本 2.6/26，未运行 Gradle。
- 静态测试：`tools/test_round332_music_account.py`；文档：CHANGELOG_v2.6_R102.md、ROUND 报告、README、AppVersion 公告、OpenSourceScreen R102 分组、经验文件；未新增工具（仍 125 项）/依赖/权限/Service/资产。

## Context
用户持续「继续下一步开发」推进 Voyage 1.1.5 音乐规格移植；R99–R102 为用户已确认的四组。

## Backlinks
- context-20261224-qfroot → related
- decision-20261225-e102a01 → implements
- milestone-20261225-h102d04 → leads_to
